package com.magearena.voice;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AudioPreprocessorTest {
	private static float[] sine(int length, double amplitude, double freqHz, double dcOffset) {
		float[] out = new float[length];
		for (int i = 0; i < length; i++) {
			out[i] = (float) (dcOffset + amplitude * Math.sin(2.0 * Math.PI * freqHz * i / 16_000.0));
		}
		return out;
	}

	@Test
	void silentRoomNoiseBelowFloorIsNeverAmplified() {
		AudioPreprocessor pp = new AudioPreprocessor();
		AudioPreprocessor.Settings s = AudioPreprocessor.Settings.defaults();
		float[] hiss = sine(1600, 0.005, 440.0, 0.0); // RMS ~0.0035 < 0.012 floor
		double inRms = AudioPreprocessor.rms(hiss);
		float[] out = pp.process(hiss, s);
		double outRms = AudioPreprocessor.rms(out);
		assertTrue(outRms <= inRms * 1.05, "noise below floor must not be amplified: in=" + inRms + " out=" + outRms);
		assertTrue(pp.lastGain() <= 1.0 + 1e-6);
	}

	@Test
	void quietWeakMicSpeechIsBoostedSafelyWithinMaxAutoGain() {
		AudioPreprocessor pp = new AudioPreprocessor();
		AudioPreprocessor.Settings s = AudioPreprocessor.Settings.defaults();
		float[] quiet = sine(1600, 0.045, 300.0, 0.0); // RMS ~0.032 > 0.012 floor
		double inRms = AudioPreprocessor.rms(quiet);
		float[] out = null;
		for (int i = 0; i < 6; i++) {
			out = pp.process(quiet, s);
		}
		double outRms = AudioPreprocessor.rms(out);
		assertTrue(outRms > inRms * 1.8, "quiet speech must be boosted: in=" + inRms + " out=" + outRms);
		assertTrue(pp.lastGain() <= s.maxAutoGain() + 1e-6, "gain must stay within maxAutoGain");
		assertTrue(AudioPreprocessor.peak(out) <= AudioPreprocessor.MAX_ABS_SAMPLE + 1e-6f);
	}

	@Test
	void loudSpeechNeverClipsPastMaxAbsSample() {
		AudioPreprocessor pp = new AudioPreprocessor();
		AudioPreprocessor.Settings s = new AudioPreprocessor.Settings(true, 4.0, 8.0, 0.01, 0.65, 0.14, true);
		float[] loud = sine(1600, 0.99, 250.0, 0.0);
		float[] out = pp.process(loud, s);
		assertTrue(AudioPreprocessor.peak(out) <= AudioPreprocessor.MAX_ABS_SAMPLE + 1e-6f,
				"output must never exceed MAX_ABS_SAMPLE");
	}

	@Test
	void dcOffsetIsRemovedWhenEnabled() {
		AudioPreprocessor pp = new AudioPreprocessor();
		AudioPreprocessor.Settings s = new AudioPreprocessor.Settings(false, 1.0, 4.0, 0.012, 0.65, 0.14, true);
		float[] shifted = sine(1600, 0.10, 400.0, 0.25);
		float[] out = pp.process(shifted, s);
		double sum = 0.0;
		for (float v : out) {
			sum += v;
		}
		assertEquals(0.0, sum / out.length, 0.005, "mean should be ~0 after DC removal");
	}

	@Test
	void disabledAutoNormalizeAppliesBoundedInputGain() {
		AudioPreprocessor pp = new AudioPreprocessor();
		AudioPreprocessor.Settings s = new AudioPreprocessor.Settings(false, 2.0, 4.0, 0.012, 0.65, 0.14, false);
		float[] wave = sine(1600, 0.10, 350.0, 0.0);
		float[] out = pp.process(wave, s);
		assertEquals(0.20, AudioPreprocessor.peak(out), 0.005);
	}

	@Test
	void handlesEmptyNullAndNonFiniteSamples() {
		AudioPreprocessor pp = new AudioPreprocessor();
		assertEquals(0, pp.process(null, AudioPreprocessor.Settings.defaults()).length);
		assertEquals(0, pp.process(new float[0], AudioPreprocessor.Settings.defaults()).length);
		float[] bad = new float[] { Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, 0.1f };
		float[] out = pp.process(bad, new AudioPreprocessor.Settings(false, 1.0, 4.0, 0.01, 0.65, 0.14, false));
		for (float v : out) {
			assertTrue(Float.isFinite(v) && Math.abs(v) <= AudioPreprocessor.MAX_ABS_SAMPLE);
		}
	}

	@Test
	void resetRestoresUnitGain() {
		AudioPreprocessor pp = new AudioPreprocessor();
		float[] quiet = sine(1600, 0.04, 300.0, 0.0);
		pp.process(quiet, AudioPreprocessor.Settings.defaults());
		assertTrue(pp.lastGain() > 1.0);
		pp.reset();
		assertEquals(1.0, pp.lastGain(), 1e-6);
	}

	@Test
	void normalSpeechHoldsUnityAcrossTrailingTailsAndAvoidsSoftClipWarp() {
		AudioPreprocessor pp = new AudioPreprocessor();
		AudioPreprocessor.Settings s = AudioPreprocessor.Settings.defaults();
		// Loud normal-mic vowel chunk with peak 0.92 (above old 0.85 soft-knee, below 0.98 hard limit).
		float[] loudVowel = sine(1600, 0.92, 220.0, 0.0);
		float[] vowelOut = pp.process(loudVowel, s);
		assertEquals(1.0, pp.lastGain(), 1e-6, "normal speech must lock at unity gain");
		assertEquals(0.92f, AudioPreprocessor.peak(vowelOut), 0.005f,
				"unboosted peaks below 0.98 must not be compressed by softClip");

		// Trailing quiet consonant/release tail (RMS ~0.028 > noise floor) right after normal speech must NOT boost.
		float[] tail = sine(1600, 0.04, 800.0, 0.0);
		pp.process(tail, s);
		assertEquals(1.0, pp.lastGain(), 1e-6,
				"release tail immediately after normal speech must stay at unity gain");
	}
}
