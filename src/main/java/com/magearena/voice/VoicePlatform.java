package com.magearena.voice;

import java.util.Locale;
import java.util.Optional;

/**
 * The six platforms of the bundled native JARs (spec 03, S02). Pure logic: no client classes, so it is unit-tested.
 *
 * <p>Platform names and library file names follow the release workflow "Build Minimal Natives (Mage Arena)":
 * {@code sherpa-onnx/native/<id>/} inside each JAR holds the ONNX Runtime and the sherpa-onnx JNI library.
 */
public enum VoicePlatform {
	LINUX_X64("linux-x64", "libonnxruntime.so", "libsherpa-onnx-jni.so", true),
	LINUX_AARCH64("linux-aarch64", "libonnxruntime.so", "libsherpa-onnx-jni.so", true),
	OSX_X64("osx-x64", "libonnxruntime.dylib", "libsherpa-onnx-jni.dylib", true),
	OSX_AARCH64("osx-aarch64", "libonnxruntime.dylib", "libsherpa-onnx-jni.dylib", true),
	WIN_X64("win-x64", "onnxruntime.dll", "sherpa-onnx-jni.dll", true),
	/** The release workflow does not run the JNI smoke test for this platform. Voice may fail; the game still runs. */
	WIN_ARM64("win-arm64", "onnxruntime.dll", "sherpa-onnx-jni.dll", false);

	public static final String NATIVES_VERSION = "2.0.4";

	private final String id;
	private final String onnxLibrary;
	private final String jniLibrary;
	private final boolean smokeTestedInCi;

	VoicePlatform(String id, String onnxLibrary, String jniLibrary, boolean smokeTestedInCi) {
		this.id = id;
		this.onnxLibrary = onnxLibrary;
		this.jniLibrary = jniLibrary;
		this.smokeTestedInCi = smokeTestedInCi;
	}

	public String id() {
		return id;
	}

	public String onnxLibrary() {
		return onnxLibrary;
	}

	public String jniLibrary() {
		return jniLibrary;
	}

	public boolean smokeTestedInCi() {
		return smokeTestedInCi;
	}

	/** File name of the release JAR, for example {@code sherpa-onnx-native-lib-linux-x64-2.0.4.jar}. */
	public String jarName() {
		return "sherpa-onnx-native-lib-" + id + "-" + NATIVES_VERSION + ".jar";
	}

	/** Classpath location of the bundled JAR (copied in by the build from the verified release). */
	public String jarResource() {
		return "assets/mage_arena/voice/natives/" + jarName();
	}

	/** Entry names of the two native libraries inside the JAR. */
	public String onnxEntry() {
		return "sherpa-onnx/native/" + id + "/" + onnxLibrary;
	}

	public String jniEntry() {
		return "sherpa-onnx/native/" + id + "/" + jniLibrary;
	}

	/**
	 * Maps {@code os.name} and {@code os.arch} to a platform. Returns empty for anything else (for example a 32-bit
	 * JVM or an unknown OS). Callers then report that voice is unavailable on this machine.
	 */
	public static Optional<VoicePlatform> detect(String osName, String osArch) {
		if (osName == null || osArch == null) {
			return Optional.empty();
		}
		String os = osName.toLowerCase(Locale.ROOT);
		String arch = osArch.toLowerCase(Locale.ROOT);
		boolean x64 = arch.equals("amd64") || arch.equals("x86_64") || arch.equals("x64");
		boolean arm = arch.equals("aarch64") || arch.equals("arm64");
		if (os.contains("win")) {
			return x64 ? Optional.of(WIN_X64) : arm ? Optional.of(WIN_ARM64) : Optional.empty();
		}
		if (os.contains("mac") || os.contains("darwin")) {
			return x64 ? Optional.of(OSX_X64) : arm ? Optional.of(OSX_AARCH64) : Optional.empty();
		}
		if (os.contains("linux")) {
			return x64 ? Optional.of(LINUX_X64) : arm ? Optional.of(LINUX_AARCH64) : Optional.empty();
		}
		return Optional.empty();
	}

	public static Optional<VoicePlatform> current() {
		return detect(System.getProperty("os.name"), System.getProperty("os.arch"));
	}
}
