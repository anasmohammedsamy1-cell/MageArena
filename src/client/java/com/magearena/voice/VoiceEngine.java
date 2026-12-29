package com.magearena.voice;

import com.k2fsa.sherpa.onnx.KeywordSpotter;
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig;
import com.k2fsa.sherpa.onnx.KeywordSpotterResult;
import com.k2fsa.sherpa.onnx.OnlineModelConfig;
import com.k2fsa.sherpa.onnx.OnlineStream;
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig;
import com.k2fsa.sherpa.onnx.SileroVadModelConfig;
import com.k2fsa.sherpa.onnx.Vad;
import com.k2fsa.sherpa.onnx.VadModelConfig;
import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.voice.KeywordTable;
import com.magearena.voice.PreRollBuffer;
import com.magearena.voice.VoiceRouter;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Microphone thread (spec 03). Reads 16 kHz mono audio, runs Silero VAD, and runs the keyword spotter only while
 * speech is active (plus a short hangover). A recognized keyword goes through {@link VoiceRouter} and then to
 * {@code onSpell}. Audio is never stored or sent anywhere; only the spell id leaves this thread.
 *
 * <p>The thread checks {@code listenAllowed} every chunk. When it returns false the microphone line is closed,
 * so nothing is captured while muted, unfocused, or outside a world.
 */
public final class VoiceEngine {
	public enum State { OFF, IDLE, HEARING, UNAVAILABLE }

	private static final int SAMPLE_RATE = 16_000;

	private final VoiceNatives.Models models;
	private final KeywordTable table;
	private final BooleanSupplier listenAllowed;
	private final Consumer<String> onSpell;
	private final Consumer<String> onUnavailable;
	private final Consumer<String> onKeyword;
	private final Consumer<VoiceRouter.RouteResult> onRoute;
	private final String deviceName;

	private volatile State state = State.OFF;
	private volatile boolean stopRequested;
	private Thread thread;

	public VoiceEngine(VoiceNatives.Models models, KeywordTable table, String deviceName, BooleanSupplier listenAllowed,
			Consumer<String> onSpell, Consumer<String> onUnavailable) {
		this(models, table, deviceName, listenAllowed, onSpell, onUnavailable, ignored -> {}, ignored -> {});
	}

	public VoiceEngine(VoiceNatives.Models models, KeywordTable table, String deviceName, BooleanSupplier listenAllowed,
			Consumer<String> onSpell, Consumer<String> onUnavailable, Consumer<String> onKeyword) {
		this(models, table, deviceName, listenAllowed, onSpell, onUnavailable, onKeyword, ignored -> {});
	}

	public VoiceEngine(VoiceNatives.Models models, KeywordTable table, String deviceName, BooleanSupplier listenAllowed,
			Consumer<String> onSpell, Consumer<String> onUnavailable, Consumer<String> onKeyword,
			Consumer<VoiceRouter.RouteResult> onRoute) {
		this.models = models;
		this.table = table;
		this.deviceName = deviceName;
		this.listenAllowed = listenAllowed;
		this.onSpell = onSpell;
		this.onUnavailable = onUnavailable;
		this.onKeyword = onKeyword != null ? onKeyword : ignored -> {};
		this.onRoute = onRoute != null ? onRoute : ignored -> {};
	}

	public State state() {
		return state;
	}

	public synchronized void start() {
		if (thread != null) {
			return;
		}
		stopRequested = false;
		thread = new Thread(this::run, "MageArena-Voice");
		thread.setDaemon(true);
		thread.start();
	}

	public synchronized void stop() {
		stopRequested = true;
		Thread t = thread;
		thread = null;
		if (t != null) {
			t.interrupt();
		}
		state = State.OFF;
	}

	private void run() {
		VoiceRouter router = new VoiceRouter(
				ConfigManager.get().voice.holeWindowSeconds * 1000L,
				ConfigManager.get().voice.debounceMillis);
		KeywordSpotter spotter = null;
		Vad vad = null;
		try {
			spotter = buildSpotter();
			vad = buildVad();
			loop(spotter, vad, router);
		} catch (RuntimeException e) {
			MageArena.LOGGER.error("Voice engine stopped", e);
			state = State.UNAVAILABLE;
			onUnavailable.accept("engine_error");
		} finally {
			if (vad != null) {
				vad.release();
			}
			if (spotter != null) {
				spotter.release();
			}
			state = State.OFF;
		}
	}

	private void loop(KeywordSpotter spotter, Vad vad, VoiceRouter router) {
		MageArenaConfig cfg = ConfigManager.get();
		long hangoverMs = cfg.voice.vadHangoverMillis;
		PreRollBuffer preRoll = new PreRollBuffer(SAMPLE_RATE * cfg.voice.vadPreRollMillis / 1000);
		AudioPreprocessor preprocessor = new AudioPreprocessor();

		MicCapture mic = null;
		OnlineStream stream = null;
		long lastSpeechAt = Long.MIN_VALUE;
		byte[] bytes = new byte[MicCapture.CHUNK_BYTES];
		String keywords = keywordString(cfg);

		while (!stopRequested) {
			if (!listenAllowed.getAsBoolean() || keywords.isEmpty()) {
				if (mic != null) {
					mic.close();
					mic = null;
					closeStream(stream);
					stream = null;
					preRoll.clear(); // audio from before the mic closed is not the start of the next word
					preprocessor.reset();
					router.reset();
				}
				state = State.OFF; // mic closed: the HUD must not show "listening"
				sleep(100);
				continue;
			}
			if (mic == null) {
				try {
					mic = MicCapture.open(deviceName);
				} catch (MicCapture.NoMicrophoneException e) {
					MageArena.LOGGER.warn("Voice: microphone unavailable ({}): {}", e.reason(), e.getMessage());
					state = State.UNAVAILABLE;
					onUnavailable.accept(e.reason());
					sleep(2000);
					continue;
				}
			}
			state = State.IDLE;

			int n = mic.read(bytes);
			if (n <= 0) {
				continue;
			}
			float[] rawSamples = toFloat(bytes, n);
			MageArenaConfig.Voice vCfg = ConfigManager.get().voice;
			float[] samples = preprocessor.process(rawSamples, preprocessSettings(vCfg));
			long now = System.currentTimeMillis();

			vad.acceptWaveform(samples);
			while (!vad.empty()) {
				vad.pop();
			}
			if (vad.isSpeechDetected()) {
				lastSpeechAt = now;
			}
			boolean active = lastSpeechAt != Long.MIN_VALUE && now - lastSpeechAt <= hangoverMs;

			if (active && stream == null) {
				stream = spotter.createStream(keywords);
				float[] before = preRoll.snapshot();
				if (before.length > 0) {
					stream.acceptWaveform(before, SAMPLE_RATE);
				}
			}
			boolean hit = false;
			if (active) {
				state = State.HEARING;
				stream.acceptWaveform(samples, SAMPLE_RATE);
				while (spotter.isReady(stream)) {
					spotter.decode(stream);
					KeywordSpotterResult result = spotter.getResult(stream);
					String id = result.getKeyword();
					if (id != null && !id.isEmpty()) {
						onKeyword.accept(id);
						if (VoiceRouter.WORM.equals(id)) {
							// Keep encoder context warm across the two-word "worm" -> "hole" pair.
							spotter.reset(stream);
						} else {
							// Close the stream (not just reset decoder) so the Zipformer encoder's left-64
							// context does not suppress repeated short spells like "doom ... doom ... doom".
							closeStream(stream);
							stream = null;
							preRoll.clear();
							hit = true;
						}
						VoiceRouter.RouteResult routed = router.route(id, now);
						onRoute.accept(routed);
						routed.spellId().ifPresent(onSpell);
						break;
					}
				}
			} else if (stream != null) {
				closeStream(stream);
				stream = null;
			}
			if (!hit) {
				preRoll.write(samples); // last, so the block that opens a stream is not fed twice
			}
		}
		if (mic != null) {
			mic.close();
		}
		closeStream(stream);
	}

	private String keywordString(MageArenaConfig cfg) {
		List<String> enabled = new ArrayList<>();
		for (String id : table.ids()) {
			MageArenaConfig.SpellKeyword sk = cfg.voice.spells.get(id);
			if (sk != null && sk.enabled && sk.phrase != null && !sk.phrase.isBlank()) {
				enabled.add(id);
			}
		}
		double sensitivity = VoiceSettings.sensitivity().multiplier();
		return table.keywordString(enabled,
				id -> cfg.voice.spells.get(id).boost,
				id -> Math.max(0.05, Math.min(0.99, cfg.voice.spells.get(id).threshold * sensitivity)));
	}

	private KeywordSpotter buildSpotter() {
		OnlineTransducerModelConfig trans = OnlineTransducerModelConfig.builder()
				.setEncoder(models.encoder().toString())
				.setDecoder(models.decoder().toString())
				.setJoiner(models.joiner().toString())
				.build();
		OnlineModelConfig mc = OnlineModelConfig.builder()
				.setTransducer(trans)
				.setTokens(models.tokens().toString())
				.setNumThreads(1)
				.build();
		// Empty keywords file: keywords are per stream (checked in the offline harness, see CONTEXT.md).
		KeywordSpotterConfig kc = KeywordSpotterConfig.builder()
				.setOnlineModelConfig(mc)
				.setKeywordsFile(models.emptyKeywords().toString())
				.setMaxActivePaths(SpeechPipeline.MAX_ACTIVE_PATHS)
				.setNumTrailingBlanks(SpeechPipeline.NUM_TRAILING_BLANKS)
				.build();
		return new KeywordSpotter(kc);
	}

	private Vad buildVad() {
		SileroVadModelConfig silero = SileroVadModelConfig.builder()
				.setModel(models.silero().toString())
				.setThreshold((float) ConfigManager.get().voice.vadThreshold)
				.setMinSilenceDuration(0.25f)
				.setMinSpeechDuration(0.1f)
				.setWindowSize(512)
				.build();
		VadModelConfig vc = VadModelConfig.builder()
				.setSileroVadModelConfig(silero)
				.setSampleRate(SAMPLE_RATE)
				.setNumThreads(1)
				.build();
		return new Vad(vc);
	}

	private static void closeStream(OnlineStream s) {
		if (s != null) {
			s.close();
		}
	}

	/** Little-endian signed 16-bit mono to float in [-1, 1). */
	static float[] toFloat(byte[] bytes, int n) {
		float[] out = new float[n / 2];
		for (int i = 0; i < out.length; i++) {
			int lo = bytes[2 * i] & 0xFF;
			int hi = bytes[2 * i + 1];
			out[i] = ((hi << 8) | lo) / 32768f;
		}
		return out;
	}

	static AudioPreprocessor.Settings preprocessSettings(MageArenaConfig.Voice voice) {
		return new AudioPreprocessor.Settings(
				voice.autoNormalize,
				voice.inputGain,
				voice.maxAutoGain,
				voice.noiseFloorRms,
				voice.normalizeTargetPeak,
				voice.normalizeTargetRms,
				voice.removeDcOffset);
	}

	private static void sleep(long ms) {
		try {
			Thread.sleep(ms);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
