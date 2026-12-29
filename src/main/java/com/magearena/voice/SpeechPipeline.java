package com.magearena.voice;

import com.k2fsa.sherpa.onnx.KeywordSpotter;
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig;
import com.k2fsa.sherpa.onnx.OnlineModelConfig;
import com.k2fsa.sherpa.onnx.OnlineStream;
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig;
import com.k2fsa.sherpa.onnx.SileroVadModelConfig;
import com.k2fsa.sherpa.onnx.Vad;
import com.k2fsa.sherpa.onnx.VadModelConfig;

import java.util.ArrayList;
import java.util.List;

/**
 * Silero VAD gates a sherpa-onnx keyword spotter (spec 03). The spotter runs only while speech is active, plus a
 * hangover. Keywords are per stream. The game does not use this class: it is a copy of the loop in the client's
 * {@code VoiceEngine}, for the offline harness and the recording test. Change both together (merge planned, see
 * CONTEXT.md). Needs the sherpa-onnx native libraries to be loaded first.
 */
public final class SpeechPipeline implements AutoCloseable {
	public static final int SAMPLE_RATE = 16_000;
	/** Beam width for sherpa-onnx KeywordSpotter (16 prevents low-boost keywords like doom from being pruned across 23 rows). */
	public static final int MAX_ACTIVE_PATHS = 16;
	/** Minimum blank tokens after a keyword before trigger finalization (sherpa-onnx default). */
	public static final int NUM_TRAILING_BLANKS = 1;
	private static final long NEVER = Long.MIN_VALUE;

	private final KeywordSpotter spotter;
	private final Vad vad;
	private final String keywords;
	private final long hangoverMs;
	private final PreRollBuffer preRoll;
	private OnlineStream stream;
	private long lastSpeechAt = NEVER;
	private boolean speechActive;

	private SpeechPipeline(KeywordSpotter spotter, Vad vad, String keywords, long hangoverMs, PreRollBuffer preRoll) {
		this.spotter = spotter;
		this.vad = vad;
		this.keywords = keywords;
		this.hangoverMs = hangoverMs;
		this.preRoll = preRoll;
	}

	/**
	 * Builds the spotter and the VAD. {@code keywords} is a sherpa-onnx keyword string (see
	 * {@link KeywordTable#keywordString}) and must not be empty. {@code preRollMs} is the audio from before speech was
	 * detected that the spotter also gets.
	 */
	public static SpeechPipeline create(VoiceModelFiles m, String keywords, float vadThreshold, long hangoverMs,
			int preRollMs) {
		return create(m, keywords, vadThreshold, hangoverMs, preRollMs, MAX_ACTIVE_PATHS, NUM_TRAILING_BLANKS);
	}

	/**
	 * Builds the spotter and VAD with explicit beam width and trailing-blank settings (used by calibration sweeps).
	 */
	public static SpeechPipeline create(VoiceModelFiles m, String keywords, float vadThreshold, long hangoverMs,
			int preRollMs, int maxActivePaths, int numTrailingBlanks) {
		if (keywords == null || keywords.isEmpty()) {
			throw new IllegalArgumentException("no keywords enabled");
		}
		OnlineTransducerModelConfig trans = OnlineTransducerModelConfig.builder()
				.setEncoder(m.encoder().toString())
				.setDecoder(m.decoder().toString())
				.setJoiner(m.joiner().toString())
				.build();
		OnlineModelConfig mc = OnlineModelConfig.builder()
				.setTransducer(trans)
				.setTokens(m.tokens().toString())
				.setNumThreads(1)
				.build();
		// Empty keywords file: keywords are per stream (the offline harness checked this configuration).
		KeywordSpotterConfig kc = KeywordSpotterConfig.builder()
				.setOnlineModelConfig(mc)
				.setKeywordsFile(m.emptyKeywords().toString())
				.setMaxActivePaths(maxActivePaths)
				.setNumTrailingBlanks(numTrailingBlanks)
				.build();
		KeywordSpotter spotter = new KeywordSpotter(kc);
		try {
			SileroVadModelConfig silero = SileroVadModelConfig.builder()
					.setModel(m.silero().toString())
					.setThreshold(vadThreshold)
					.setMinSilenceDuration(0.25f)
					.setMinSpeechDuration(0.1f)
					.setWindowSize(512)
					.build();
			VadModelConfig vc = VadModelConfig.builder()
					.setSileroVadModelConfig(silero)
					.setSampleRate(SAMPLE_RATE)
					.setNumThreads(1)
					.build();
			return new SpeechPipeline(spotter, new Vad(vc), keywords, hangoverMs,
					new PreRollBuffer(SAMPLE_RATE * preRollMs / 1000));
		} catch (RuntimeException e) {
			spotter.release();
			throw e;
		}
	}

	/**
	 * Feeds one chunk of 16 kHz mono float samples taken at {@code nowMillis}. Returns the keyword ids heard in this
	 * chunk (usually none). Silence and noise must return an empty list (checked by the offline harness).
	 */
	public List<String> accept(float[] samples, long nowMillis) {
		vad.acceptWaveform(samples);
		while (!vad.empty()) {
			vad.pop();
		}
		if (vad.isSpeechDetected()) {
			lastSpeechAt = nowMillis;
		}
		boolean active = lastSpeechAt != NEVER && nowMillis - lastSpeechAt <= hangoverMs;
		speechActive = active;
		List<String> hits = new ArrayList<>();
		boolean hit = false;
		if (active) {
			if (stream == null) {
				stream = spotter.createStream(keywords);
				float[] before = preRoll.snapshot();
				if (before.length > 0) {
					stream.acceptWaveform(before, SAMPLE_RATE);
				}
			}
			stream.acceptWaveform(samples, SAMPLE_RATE);
			while (spotter.isReady(stream)) {
				spotter.decode(stream);
				String id = spotter.getResult(stream).getKeyword();
				if (id != null && !id.isEmpty()) {
					if (VoiceRouter.WORM.equals(id)) {
						// Keep encoder context warm across the two-word "worm" -> "hole" pair so the
						// follow-up "hole" spoken immediately after "worm" is not clipped.
						spotter.reset(stream);
					} else {
						// Close the stream (not just reset decoder) so the Zipformer encoder's left-64
						// context does not suppress repeated short spells like "doom ... doom ... doom".
						closeStream();
						preRoll.clear();
						hit = true;
					}
					hits.add(id);
					break;
				}
			}
		} else {
			closeStream();
		}
		if (!hit) {
			preRoll.write(samples); // last, so the block that opens a stream is not fed twice
		}
		return hits;
	}

	/** True while speech is active (VAD plus hangover), as of the last {@link #accept} call. */
	public boolean speechActive() {
		return speechActive;
	}

	/** Forgets the current utterance (used when the mic is closed). */
	public void reset() {
		closeStream();
		lastSpeechAt = NEVER;
		preRoll.clear();
	}

	private void closeStream() {
		if (stream != null) {
			stream.close();
			stream = null;
		}
	}

	@Override
	public void close() {
		closeStream();
		vad.release();
		spotter.release();
	}
}
