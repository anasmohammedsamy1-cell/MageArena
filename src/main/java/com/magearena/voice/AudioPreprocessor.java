package com.magearena.voice;

/**
 * Pure weak-microphone PCM preprocessor (16 kHz mono float samples, local-only).
 *
 * <p>Applies optional DC-offset removal, noise-floor-gated automatic gain normalization,
 * bounded user {@code inputGain}, gentle gain smoothing to avoid pumping/unstable AGC,
 * and soft-knee clipping protection so audio stays inside {@code [-0.98, 0.98]}.
 *
 * <p>Silent/background chunks below {@code noiseFloorRms} are never boosted, preventing
 * room hiss from tripping Silero VAD or the keyword spotter.
 *
 * <p>Zero Minecraft or native imports so it can be unit-tested directly with JUnit.
 */
public final class AudioPreprocessor {
	public static final float MAX_ABS_SAMPLE = 0.98f;
	private static final double SOFT_KNEE_START = 0.85;
	private static final double MIN_GAIN = 0.25;
	private static final double EPS = 1.0e-6;
	private static final double ATTACK_ALPHA = 0.65;
	private static final double RELEASE_ALPHA = 0.28;
	private static final double SILENCE_DECAY_ALPHA = 0.20;
	/** RMS threshold above which audio is clearly normal/loud speech, not a weak microphone. */
	private static final double MIN_NORMAL_SPEECH_RMS = 0.14;
	/** Number of 100 ms chunks (~1.2 s) to hold unity gain after normal speech so word tails are never boosted. */
	private static final int NORMAL_SPEECH_HOLD_CHUNKS = 12;

	/** Immutable snapshot of preprocessing tunables from {@code config.voice}. */
	public record Settings(
			boolean autoNormalize,
			double inputGain,
			double maxAutoGain,
			double noiseFloorRms,
			double normalizeTargetPeak,
			double normalizeTargetRms,
			boolean removeDcOffset) {

		public static Settings defaults() {
			return new Settings(true, 1.0, 4.0, 0.012, 0.65, 0.08, true);
		}
	}

	private double smoothedGain = 1.0;
	private int normalSpeechHoldChunks = 0;

	/** Resets the gain smoother and speech hold state (call when the microphone line closes). */
	public void reset() {
		smoothedGain = 1.0;
		normalSpeechHoldChunks = 0;
	}

	/** Gain applied to the most recently processed chunk. */
	public double lastGain() {
		return smoothedGain;
	}

	/**
	 * Processes one chunk of mono float samples without mutating {@code input}.
	 * Returns a new array containing normalized, clip-protected samples.
	 */
	public float[] process(float[] input, Settings settings) {
		if (input == null || input.length == 0) {
			return new float[0];
		}
		Settings s = settings != null ? settings : Settings.defaults();
		float[] out = new float[input.length];

		double mean = 0.0;
		if (s.removeDcOffset()) {
			for (float sample : input) {
				mean += sample;
			}
			mean /= input.length;
		}

		double sumSq = 0.0;
		double peak = 0.0;
		for (int i = 0; i < input.length; i++) {
			double v = input[i] - mean;
			if (!Double.isFinite(v)) {
				v = 0.0;
			}
			out[i] = (float) v;
			sumSq += v * v;
			double abs = Math.abs(v);
			if (abs > peak) {
				peak = abs;
			}
		}

		double rms = Math.sqrt(sumSq / input.length);
		double maxGain = Math.max(1.0, s.maxAutoGain());
		double baseGain = clamp(s.inputGain(), MIN_GAIN, maxGain);
		double targetGain;

		if (s.autoNormalize()) {
			if (rms < Math.max(0.0, s.noiseFloorRms())) {
				if (normalSpeechHoldChunks > 0) {
					normalSpeechHoldChunks--;
				}
				// Below noise floor: never amplify silence or room hiss; gently return toward 1.0x.
				targetGain = 1.0;
				smoothedGain = smoothedGain + SILENCE_DECAY_ALPHA * (targetGain - smoothedGain);
				smoothedGain = clamp(smoothedGain, MIN_GAIN, maxGain);
				// Never boost quiet noise above unity gain.
				double applyGain = Math.min(1.0, smoothedGain);
				applyGainAndLimit(out, peak, applyGain);
				return out;
			}
			double targetPeak = clamp(s.normalizeTargetPeak(), 0.2, MAX_ABS_SAMPLE);
			double targetRms = clamp(s.normalizeTargetRms(), 0.02, 0.5);
			double normalSpeechRms = Math.max(MIN_NORMAL_SPEECH_RMS, targetRms * 1.75);
			if (rms >= normalSpeechRms) {
				// Normal/loud mic detected: lock immediately to user baseGain so trailing tails and the next
				// word's attack transient are never distorted by leftover weak-mic boost.
				normalSpeechHoldChunks = NORMAL_SPEECH_HOLD_CHUNKS;
				smoothedGain = baseGain;
			} else if (normalSpeechHoldChunks > 0) {
				// Right after normal speech, quiet chunks are unvoiced consonant/release tails, not a weak mic.
				normalSpeechHoldChunks--;
				smoothedGain = baseGain;
			} else {
				double peakLimited = targetPeak / Math.max(peak, EPS);
				double rmsLimited = targetRms / Math.max(rms, EPS);
				// Boost-only AGC for genuinely quiet microphones.
				double autoGain = Math.max(1.0, Math.min(peakLimited, rmsLimited));
				targetGain = clamp(autoGain * baseGain, MIN_GAIN, maxGain);
				// Prevent loud speech from being clipped by enforcing peak headroom after user gain.
				if (peak * targetGain > MAX_ABS_SAMPLE && peak > EPS) {
					targetGain = Math.max(MIN_GAIN, Math.min(targetGain, MAX_ABS_SAMPLE / peak));
				}
				double alpha = targetGain < smoothedGain ? ATTACK_ALPHA : RELEASE_ALPHA;
				smoothedGain = clamp(smoothedGain + alpha * (targetGain - smoothedGain), MIN_GAIN, maxGain);
			}
		} else {
			smoothedGain = baseGain;
		}

		applyGainAndLimit(out, peak, smoothedGain);
		return out;
	}

	private static void applyGainAndLimit(float[] out, double peak, double gain) {
		if (peak * gain > MAX_ABS_SAMPLE && peak > EPS) {
			if (gain <= 1.0 + 1.0e-4) {
				// Unboosted normal speech: use linear headroom scaling so peaks above 0.85 are not warped.
				double safeGain = Math.max(MIN_GAIN, Math.min(gain, MAX_ABS_SAMPLE / peak));
				for (int i = 0; i < out.length; i++) {
					double v = out[i] * safeGain;
					out[i] = (float) Math.max(-MAX_ABS_SAMPLE, Math.min(MAX_ABS_SAMPLE, v));
				}
			} else {
				for (int i = 0; i < out.length; i++) {
					out[i] = softClip(out[i] * gain);
				}
			}
		} else {
			for (int i = 0; i < out.length; i++) {
				out[i] = (float) (out[i] * gain);
			}
		}
	}

	/** Computes root-mean-square amplitude of {@code samples}. */
	public static double rms(float[] samples) {
		if (samples == null || samples.length == 0) {
			return 0.0;
		}
		double sumSq = 0.0;
		for (float s : samples) {
			sumSq += (double) s * s;
		}
		return Math.sqrt(sumSq / samples.length);
	}

	/** Computes maximum absolute amplitude of {@code samples}. */
	public static float peak(float[] samples) {
		if (samples == null || samples.length == 0) {
			return 0.0f;
		}
		float p = 0.0f;
		for (float s : samples) {
			float abs = Math.abs(s);
			if (abs > p) {
				p = abs;
			}
		}
		return p;
	}

	/** Soft-knee saturation above 0.85 with strict clamp to {@code [-0.98, 0.98]}. */
	static float softClip(double sample) {
		if (!Double.isFinite(sample)) {
			return 0.0f;
		}
		double abs = Math.abs(sample);
		if (abs <= SOFT_KNEE_START) {
			return (float) sample;
		}
		double head = MAX_ABS_SAMPLE - SOFT_KNEE_START;
		double over = abs - SOFT_KNEE_START;
		double compressed = SOFT_KNEE_START + head * (over / (over + head));
		double clamped = Math.min(MAX_ABS_SAMPLE, compressed);
		return (float) (sample < 0.0 ? -clamped : clamped);
	}

	private static double clamp(double value, double min, double max) {
		if (!Double.isFinite(value)) {
			return min;
		}
		return Math.max(min, Math.min(max, value));
	}
}
