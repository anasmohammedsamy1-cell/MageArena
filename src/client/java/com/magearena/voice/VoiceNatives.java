package com.magearena.voice;

import com.magearena.MageArena;
import com.magearena.voice.VoiceVariant;
import com.k2fsa.sherpa.onnx.LibraryLoader;

import com.magearena.voice.VoiceAssetPins;
import com.magearena.voice.VoiceHashes;
import com.magearena.voice.VoicePlatform;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Loads the bundled native libraries and models (spec 03 "Rules"). Client only, once per game run.
 *
 * <p>Steps, same order as the workflow's JNI smoke test: check the bundled platform JAR against its pinned SHA-256,
 * extract ONNX Runtime and the sherpa-onnx JNI library to a temp directory, {@code setAutoLoadEnabled(false)}, then
 * {@code System.load} ONNX Runtime first and the JNI library second. The VAD model is checked against its pin too.
 *
 * <p>Failures never throw to the caller. They return a {@link Result} with a reason key, and the game keeps running
 * (voice disabled).
 */
public final class VoiceNatives {
	private static Result cached;

	private VoiceNatives() {
	}

	/** Model file paths, extracted next to the libraries. */
	public record Models(Path silero, Path encoder, Path decoder, Path joiner, Path tokens, Path emptyKeywords) {
	}

	/**
	 * Outcome of {@link #load()}. {@code reason} is the suffix of a translation key
	 * ({@code mage_arena.voice.unavailable.<reason>}) and is null when ok.
	 */
	public record Result(boolean ok, String reason, List<String> args, Models models) {
		static Result fail(String reason, String... args) {
			return new Result(false, reason, List.of(args), null);
		}
	}

	/** Loads once and caches the result. Safe to call from the client thread. */
	public static synchronized Result load() {
		if (cached == null) {
			cached = doLoad();
		}
		return cached;
	}

	private static Result doLoad() {
		Optional<VoicePlatform> platform = VoicePlatform.current();
		if (platform.isEmpty()) {
			MageArena.LOGGER.warn("Voice: unsupported OS/arch {} {}", System.getProperty("os.name"), System.getProperty("os.arch"));
			return Result.fail("unsupported_platform");
		}
		VoicePlatform p = platform.get();
		VoiceVariant.Manifest manifest;
		try {
			manifest = readManifest();
		} catch (IllegalArgumentException | IOException e) {
			MageArena.LOGGER.error("Voice: variant.properties is invalid: {}", e.getMessage());
			return Result.fail("natives_missing");
		}
		VoiceVariant.Decision decision = VoiceVariant.decide(p.id(), manifest);
		if (!decision.included()) {
			MageArena.LOGGER.warn(VoiceVariant.notIncludedMessage(p.id(), decision.suggestedVariant()));
			return Result.fail("not_included", p.id(), decision.suggestedVariant());
		}
		try {
			byte[] jar = resourceBytes(p.jarResource());
			if (jar == null) {
				return Result.fail("natives_missing");
			}
			String want = VoiceAssetPins.nativeJarSha256(p.id());
			String got = VoiceHashes.sha256Hex(new ByteArrayInputStream(jar));
			if (want == null || !want.equalsIgnoreCase(got)) {
				MageArena.LOGGER.error("Voice: native JAR {} hash mismatch (want {}, got {}). Reinstall this Mage Arena jar.",
						p.jarName(), want, got);
				return Result.fail("natives_hash");
			}

			Path dir = Files.createTempDirectory("mage-arena-voice-");
			dir.toFile().deleteOnExit();
			Path jarFile = dir.resolve(p.jarName());
			Files.write(jarFile, jar);
			jarFile.toFile().deleteOnExit();
			Path onnx = dir.resolve(p.onnxLibrary());
			Path jni = dir.resolve(p.jniLibrary());
			try (ZipFile zip = new ZipFile(jarFile.toFile())) {
				extract(zip, p.onnxEntry(), onnx);
				extract(zip, p.jniEntry(), jni);
			}

			LibraryLoader.setAutoLoadEnabled(false);
			loadLibrary(p, onnx);
			loadLibrary(p, jni);

			Models models = extractModels(dir);
			if (models == null) {
				return Result.fail("models_missing");
			}
			String vadWant = VoiceAssetPins.SILERO_VAD_SHA256;
			String vadGot = VoiceHashes.sha256Hex(Files.newInputStream(models.silero()));
			if (!vadWant.equalsIgnoreCase(vadGot)) {
				MageArena.LOGGER.error("Voice: silero_vad.onnx hash mismatch (want {}, got {})", vadWant, vadGot);
				return Result.fail("models_hash");
			}
			MageArena.LOGGER.info("Voice: natives loaded for {} (jar variant {})", p.id(), manifest.name());
			return new Result(true, null, List.of(), models);
		} catch (NativeLoadFailure e) {
			MageArena.LOGGER.error("Voice: native load failed on {}, first missing library: {}. Details: {}",
					p.id(), e.missing, e.getMessage());
			return Result.fail("natives_load", e.missing);
		} catch (IOException | RuntimeException e) {
			MageArena.LOGGER.error("Voice: natives failed to load on {}", p.id(), e);
			return Result.fail("natives_load", "unknown");
		}
	}

	/** A native library could not be loaded. {@code missing} is the library named by the error, or "unknown". */
	private static final class NativeLoadFailure extends RuntimeException {
		private static final long serialVersionUID = 1L;
		final String missing;

		NativeLoadFailure(String missing, String details) {
			super(details);
			this.missing = missing;
		}
	}

	private static void loadLibrary(VoicePlatform p, Path lib) {
		try {
			System.load(lib.toAbsolutePath().toString());
		} catch (UnsatisfiedLinkError e) {
			String msg = String.valueOf(e.getMessage());
			throw new NativeLoadFailure(VoiceDiagnostics.firstMissingLibrary(msg).orElse("unknown"), msg);
		}
	}

	/** Reads variant.properties. A jar without it is a development build and carries every platform. */
	private static VoiceVariant.Manifest readManifest() throws IOException {
		try (InputStream in = VoiceNatives.class.getClassLoader().getResourceAsStream(VoiceVariant.RESOURCE)) {
			if (in == null) {
				return VoiceVariant.developmentBuild();
			}
			Properties props = new Properties();
			props.load(in);
			return VoiceVariant.parse(props);
		}
	}

	private static Models extractModels(Path dir) throws IOException {
		Path silero = copyResource("assets/mage_arena/voice/models/silero_vad.onnx", dir.resolve("silero_vad.onnx"));
		Path encoder = copyResource("assets/mage_arena/voice/models/encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx",
				dir.resolve("encoder.int8.onnx"));
		Path decoder = copyResource("assets/mage_arena/voice/models/decoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx",
				dir.resolve("decoder.int8.onnx"));
		Path joiner = copyResource("assets/mage_arena/voice/models/joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx",
				dir.resolve("joiner.int8.onnx"));
		Path tokens = copyResource("assets/mage_arena/voice/models/tokens.txt", dir.resolve("tokens.txt"));
		Path empty = copyResource("assets/mage_arena/voice/models/empty-keywords.txt", dir.resolve("empty-keywords.txt"));
		if (silero == null || encoder == null || decoder == null || joiner == null || tokens == null || empty == null) {
			return null;
		}
		return new Models(silero, encoder, decoder, joiner, tokens, empty);
	}

	private static Path copyResource(String resource, Path target) throws IOException {
		byte[] bytes = resourceBytes(resource);
		if (bytes == null) {
			return null;
		}
		Files.write(target, bytes);
		target.toFile().deleteOnExit();
		return target;
	}

	private static byte[] resourceBytes(String resource) throws IOException {
		try (InputStream in = VoiceNatives.class.getClassLoader().getResourceAsStream(resource)) {
			return in == null ? null : in.readAllBytes();
		}
	}

	private static void extract(ZipFile zip, String entryName, Path target) throws IOException {
		ZipEntry entry = zip.getEntry(entryName);
		if (entry == null) {
			throw new IOException("missing entry " + entryName);
		}
		try (InputStream in = zip.getInputStream(entry)) {
			Files.copy(in, target);
		}
		target.toFile().deleteOnExit();
	}
}
