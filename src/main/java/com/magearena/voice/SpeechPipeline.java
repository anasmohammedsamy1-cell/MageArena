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
import java.util.Arrays;
import java.util.List;

/**
 * Silero VAD gates a sherpa-onnx keyword spotter (spec 03). The spotter runs only while speech is active, plus a
 * hangover. Keywords are per stream. Used by the client engine and by the offline harness, so the same code is
 * tested on both paths. Needs the sherpa-onnx native libraries to be loaded first.
 */
public final class SpeechPipeline implements AutoCloseable {
	public static final int SAMPLE_RATE = 16_000;
	private static final int PRE_ROLL_SAMPLES = SAMPLE_RATE / 4; // 250 ms kept before VAD opens a stream
	private static final long NEVER = Long.MIN_VALUE;

	private final KeywordSpotter spotter;
	private final Vad vad;
	private final String keywords;
	private final long hangoverMs;
	private final float[] preRoll = new float[PRE_ROLL_SAMPLES];
	private int preRollPos;
	private boolean preRollFull;
	private OnlineStream stream;
	private long lastSpeechAt = NEVER;
	private boolean speechActive;

	private SpeechPipeline(KeywordSpotter spotter, Vad vad, String keywords, long hangoverMs) {
		this.spotter = spotter;
		this.vad = vad;
		this.keywords = keywords;
		this.hangoverMs = hangoverMs;
	}

	/**
	 * Builds the spotter and the VAD. {@code keywords} is a sherpa-onnx keyword string (see
	 * {@link KeywordTable#keywordString}) and must not be empty.
	 */
	public static SpeechPipeline create(VoiceModelFiles m, String keywords, float vadThreshold, long hangoverMs) {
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
			return new SpeechPipeline(spotter, new Vad(vc), keywords, hangoverMs);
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
		for (float s : samples) {
			preRoll[preRollPos] = s;
			preRollPos = (preRollPos + 1) % preRoll.length;
			if (preRollPos == 0) {
				preRollFull = true;
			}
		}
		List<String> hits = new ArrayList<>();
		if (!active) {
			closeStream();
			return hits;
		}
		if (stream == null) {
			stream = spotter.createStream(keywords);
			if (preRollFull) {
				stream.acceptWaveform(rotatedPreRoll(), SAMPLE_RATE);
			} else {
				stream.acceptWaveform(Arrays.copyOf(preRoll, preRollPos), SAMPLE_RATE);
			}
		}
		stream.acceptWaveform(samples, SAMPLE_RATE);
		while (spotter.isReady(stream)) {
			spotter.decode(stream);
		}
		String id = spotter.getResult(stream).getKeyword();
		if (id != null && !id.isEmpty()) {
			spotter.reset(stream);
			hits.add(id);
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
		preRollPos = 0;
		preRollFull = false;
	}

	private void closeStream() {
		if (stream != null) {
			stream.close();
			stream = null;
		}
	}

	private float[] rotatedPreRoll() {
		float[] out = new float[preRoll.length];
		System.arraycopy(preRoll, preRollPos, out, 0, preRoll.length - preRollPos);
		System.arraycopy(preRoll, 0, out, preRoll.length - preRollPos, preRollPos);
		return out;
	}

	@Override
	public void close() {
		closeStream();
		vad.release();
		spotter.release();
	}
}
