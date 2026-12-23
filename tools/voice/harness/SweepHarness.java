import com.k2fsa.sherpa.onnx.KeywordSpotter;
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig;
import com.k2fsa.sherpa.onnx.LibraryLoader;
import com.k2fsa.sherpa.onnx.OnlineModelConfig;
import com.k2fsa.sherpa.onnx.OnlineStream;
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig;
import com.k2fsa.sherpa.onnx.SileroVadModelConfig;
import com.k2fsa.sherpa.onnx.Vad;
import com.k2fsa.sherpa.onnx.VadModelConfig;
import com.magearena.voice.KeywordTable;
import com.magearena.voice.SpeechPipeline;
import com.magearena.voice.VoiceModelFiles;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Offline voice calibration sweep harness (dev-only, never shipped).
 * Sweeps Silero VAD threshold, sherpa-onnx boost, and detection threshold on a real user recording
 * (e.g. "fireball" spoken 5 times at 5 distances), separates VAD misses from KWS misses, checks each
 * phrase variant individually ("fire ball" vs "fireball"), and tests false positives against silence
 * and noise with the full 17-phrase table enabled.
 *
 * Args: <natives_dir> <models_dir> <keywords.tsv> <input_16k_mono.wav> <target_id> <expected_count>
 */
public final class SweepHarness {
	private static final int SAMPLE_RATE = 16_000;
	private static final int CHUNK = 1600; // 100 ms
	private static final long HANGOVER_MS = 600L;

	private static final float[] VAD_THRESHOLDS = {0.10f, 0.15f, 0.20f, 0.25f};
	private static final double[] BOOSTS = {2.0, 3.0, 4.0, 5.0};
	private static final double[] THRESHOLDS = {0.05, 0.08, 0.10, 0.12, 0.15, 0.18, 0.20, 0.25};

	private record Hit(String id, double seconds) {
		@Override
		public String toString() {
			return String.format(Locale.ROOT, "%.2fs:%s", seconds, id);
		}
	}

	private record ComboResult(
			float vad,
			double boost,
			double thresh,
			List<Hit> hits,
			List<String> fpSilence,
			List<String> fpQuietNoise,
			List<String> fpLoudNoise
	) {
		int hitCount() {
			return hits.size();
		}

		int fpCount() {
			return fpSilence.size() + fpQuietNoise.size() + fpLoudNoise.size();
		}
	}

	private static float[] readWav(Path p) throws Exception {
		byte[] b = Files.readAllBytes(p);
		int pos = 12;
		while (pos + 8 <= b.length) {
			String id = new String(b, pos, 4, StandardCharsets.US_ASCII);
			int sz = ByteBuffer.wrap(b, pos + 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
			if ("data".equals(id)) {
				int n = Math.min(sz, b.length - pos - 8) / 2;
				float[] s = new float[n];
				ByteBuffer bb = ByteBuffer.wrap(b, pos + 8, n * 2).order(ByteOrder.LITTLE_ENDIAN);
				for (int i = 0; i < n; i++) {
					s[i] = bb.getShort() / 32768.0f;
				}
				return s;
			}
			pos += 8 + sz + (sz & 1);
		}
		throw new IllegalStateException("no data chunk in " + p);
	}

	private static double[] audioStats(float[] s) {
		double sumSq = 0.0;
		float peak = 0.0f;
		for (float v : s) {
			sumSq += (double) v * v;
			float av = Math.abs(v);
			if (av > peak) {
				peak = av;
			}
		}
		double rms = Math.sqrt(sumSq / Math.max(1, s.length));
		double rmsDb = rms > 1e-9 ? 20.0 * Math.log10(rms) : -180.0;
		double peakDb = peak > 1e-9 ? 20.0 * Math.log10(peak) : -180.0;
		return new double[]{s.length / (double) SAMPLE_RATE, rms, rmsDb, peak, peakDb};
	}

	private static float[] normalizePeak(float[] s, float targetPeak) {
		float peak = 0.0f;
		for (float v : s) {
			float av = Math.abs(v);
			if (av > peak) {
				peak = av;
			}
		}
		if (peak < 1e-5f) {
			return s;
		}
		float gain = Math.min(20.0f, targetPeak / peak);
		float[] out = new float[s.length];
		for (int i = 0; i < s.length; i++) {
			out[i] = Math.max(-1.0f, Math.min(1.0f, s[i] * gain));
		}
		return out;
	}

	private static List<String> detectVadSegments(VoiceModelFiles m, float[] samples, float vadThreshold) {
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
		Vad vad = new Vad(vc);
		List<String> segments = new ArrayList<>();
		try {
			boolean inSpeech = false;
			double startSec = 0.0;
			long now = 0L;
			for (int off = 0; off < samples.length; off += CHUNK) {
				int len = Math.min(CHUNK, samples.length - off);
				float[] chunk = new float[len];
				System.arraycopy(samples, off, chunk, 0, len);
				vad.acceptWaveform(chunk);
				while (!vad.empty()) {
					vad.pop();
				}
				boolean detected = vad.isSpeechDetected();
				double sec = now / 1000.0;
				if (detected && !inSpeech) {
					inSpeech = true;
					startSec = sec;
				} else if (!detected && inSpeech) {
					inSpeech = false;
					segments.add(String.format(Locale.ROOT, "[%.2f-%.2fs]", startSec, sec));
				}
				now += 100L;
			}
			if (inSpeech) {
				segments.add(String.format(Locale.ROOT, "[%.2f-%.2fs]", startSec, now / 1000.0));
			}
		} finally {
			vad.release();
		}
		return segments;
	}

	private static KeywordSpotter createSpotter(VoiceModelFiles m) {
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
		KeywordSpotterConfig kc = KeywordSpotterConfig.builder()
				.setOnlineModelConfig(mc)
				.setKeywordsFile(m.emptyKeywords().toString())
				.build();
		return new KeywordSpotter(kc);
	}

	private static List<Hit> runRawNoVad(KeywordSpotter spotter, String keywords, float[] samples, String targetId) {
		List<Hit> hits = new ArrayList<>();
		OnlineStream stream = spotter.createStream(keywords);
		try {
			long now = 0L;
			for (int off = 0; off < samples.length; off += CHUNK) {
				int len = Math.min(CHUNK, samples.length - off);
				float[] chunk = new float[len];
				System.arraycopy(samples, off, chunk, 0, len);
				stream.acceptWaveform(chunk, SAMPLE_RATE);
				while (spotter.isReady(stream)) {
					spotter.decode(stream);
				}
				String id = spotter.getResult(stream).getKeyword();
				if (id != null && !id.isEmpty()) {
					if (targetId == null || targetId.equals(id)) {
						hits.add(new Hit(id, now / 1000.0));
					}
					spotter.reset(stream);
				}
				now += 100L;
			}
			float[] pad = new float[CHUNK];
			for (int i = 0; i < 15; i++) {
				stream.acceptWaveform(pad, SAMPLE_RATE);
				while (spotter.isReady(stream)) {
					spotter.decode(stream);
				}
				String id = spotter.getResult(stream).getKeyword();
				if (id != null && !id.isEmpty()) {
					if (targetId == null || targetId.equals(id)) {
						hits.add(new Hit(id, now / 1000.0));
					}
					spotter.reset(stream);
				}
				now += 100L;
			}
		} finally {
			stream.close();
		}
		return hits;
	}

	private static List<Hit> runPipeline(VoiceModelFiles m, String keywords, float[] samples, float vadThreshold,
			String targetId) {
		List<Hit> hits = new ArrayList<>();
		try (SpeechPipeline p = SpeechPipeline.create(m, keywords, vadThreshold, HANGOVER_MS)) {
			long now = 0L;
			for (int off = 0; off < samples.length; off += CHUNK) {
				int len = Math.min(CHUNK, samples.length - off);
				float[] chunk = new float[len];
				System.arraycopy(samples, off, chunk, 0, len);
				for (String id : p.accept(chunk, now)) {
					if (targetId == null || targetId.equals(id)) {
						hits.add(new Hit(id, now / 1000.0));
					}
				}
				now += 100L;
			}
			float[] pad = new float[CHUNK];
			for (int i = 0; i < 20; i++) {
				for (String id : p.accept(pad, now)) {
					if (targetId == null || targetId.equals(id)) {
						hits.add(new Hit(id, now / 1000.0));
					}
				}
				now += 100L;
			}
		}
		return hits;
	}

	private static List<String> runNoiseCheck(VoiceModelFiles m, String fullKeywords, float[] audio, float vadThreshold) {
		List<String> out = new ArrayList<>();
		for (Hit h : runPipeline(m, fullKeywords, audio, vadThreshold, null)) {
			out.add(h.id());
		}
		return out;
	}

	private static String formatHits(List<Hit> hits) {
		if (hits.isEmpty()) {
			return "-";
		}
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < hits.size(); i++) {
			if (i > 0) {
				sb.append(", ");
			}
			sb.append(String.format(Locale.ROOT, "%.2fs", hits.get(i).seconds()));
		}
		return sb.toString();
	}

	/** Deduplicates consecutive double-triggers inside 400 ms into one utterance hit count. */
	private static int distinctUtterances(List<Hit> hits) {
		int count = 0;
		double last = -10.0;
		for (Hit h : hits) {
			if (h.seconds() - last >= 0.40) {
				count++;
				last = h.seconds();
			}
		}
		return count;
	}

	public static void main(String[] args) throws Exception {
		if (args.length < 5) {
			System.err.println("Usage: SweepHarness <natives_dir> <models_dir> <keywords.tsv> <wav> <target_id> [expected_count]");
			System.exit(2);
		}
		Path natives = Path.of(args[0]);
		Path models = Path.of(args[1]);
		Path tsv = Path.of(args[2]);
		Path wav = Path.of(args[3]);
		String targetId = args[4];
		int expected = args.length >= 6 ? Integer.parseInt(args[5]) : 5;

		System.load(natives.resolve("libonnxruntime.so").toAbsolutePath().toString());
		System.load(natives.resolve("libsherpa-onnx-jni.so").toAbsolutePath().toString());
		LibraryLoader.setAutoLoadEnabled(false);

		Path emptyKw = models.resolve("empty-keywords.txt");
		if (!Files.exists(emptyKw)) {
			Files.writeString(emptyKw, "", StandardCharsets.UTF_8);
		}
		VoiceModelFiles m = new VoiceModelFiles(
				models.resolve("silero_vad.onnx"),
				models.resolve("encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx"),
				models.resolve("decoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx"),
				models.resolve("joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx"),
				models.resolve("tokens.txt"),
				emptyKw);

		List<String> tsvLines = Files.readAllLines(tsv, StandardCharsets.UTF_8);
		KeywordTable table = KeywordTable.parse(tsvLines);
		List<String> variants = table.allPieces(targetId);
		float[] samples = readWav(wav);
		double[] st = audioStats(samples);

		System.out.println("# Voice Calibration Sweep Report");
		System.out.println();
		System.out.printf(Locale.ROOT, "- **Sample:** `%s` (%.2f s, %d samples @ 16 kHz mono)%n",
				wav.getFileName(), st[0], samples.length);
		System.out.printf(Locale.ROOT, "- **Levels:** RMS %.4f (%.1f dBFS), Peak %.4f (%.1f dBFS)%n",
				st[1], st[2], st[3], st[4]);
		System.out.printf(Locale.ROOT, "- **Target ID:** `%s` (expected %d utterances)%n", targetId, expected);
		System.out.printf(Locale.ROOT, "- **Bundled BPE variants (%d):**%n", variants.size());
		for (int i = 0; i < variants.size(); i++) {
			System.out.printf(Locale.ROOT, "  - Variant %d: `%s`%n", i + 1, variants.get(i));
		}
		System.out.println();

		// 1. Silero VAD segment check.
		System.out.println("## 1. Silero VAD Speech Detection (Original Audio)");
		System.out.println("| VAD Threshold | Segments | Details |");
		System.out.println("|---:|---:|---|");
		for (float vt : VAD_THRESHOLDS) {
			List<String> segs = detectVadSegments(m, samples, vt);
			System.out.printf(Locale.ROOT, "| %.2f | %d | %s |%n", vt, segs.size(),
					segs.isEmpty() ? "-" : String.join(", ", segs));
		}
		System.out.println();

		// 2. Per-variant raw KWS check (no VAD) at boost 3.0 & thresh 0.15 / 0.10.
		KeywordSpotter rawSpotter = createSpotter(m);
		try {
			System.out.println("## 2. Individual Phrase Variant Check (No VAD)");
			System.out.println("| Variant | boost | thresh | Hits | Distinct | Timestamps |");
			System.out.println("|---|---:|---:|---:|---:|---|");
			for (int vi = 0; vi < variants.size(); vi++) {
				String pieces = variants.get(vi);
				for (double thr : new double[]{0.20, 0.15, 0.10, 0.05}) {
					String kw = String.format(Locale.ROOT, "%s :3.00 #%.3f @%s", pieces, thr, targetId);
					List<Hit> hits = runRawNoVad(rawSpotter, kw, samples, targetId);
					System.out.printf(Locale.ROOT, "| `%s` | 3.0 | %.2f | %d | %d | %s |%n",
							pieces, thr, hits.size(), distinctUtterances(hits), formatHits(hits));
				}
			}
			System.out.println();

			// 3. Raw (NO VAD) combined sweep.
			System.out.println("## 3. Combined Raw KWS Sweep (No VAD, Original Audio)");
			System.out.println("| boost | thresh | Hits | Distinct | Timestamps |");
			System.out.println("|---:|---:|---:|---:|---|");
			for (double boost : BOOSTS) {
				for (double thr : THRESHOLDS) {
					String kw = table.keywordString(List.of(targetId), id -> boost, id -> thr);
					List<Hit> hits = runRawNoVad(rawSpotter, kw, samples, targetId);
					System.out.printf(Locale.ROOT, "| %.1f | %.2f | %d | %d | %s |%n",
							boost, thr, hits.size(), distinctUtterances(hits), formatHits(hits));
				}
			}
			System.out.println();

			// 4. Gain-normalized raw check (helps distinguish mic-distance volume vs pronunciation).
			float[] norm = normalizePeak(samples, 0.707f);
			System.out.println("## 4. Gain-Normalized Raw KWS Check (Peak -> -3 dBFS, No VAD)");
			System.out.println("| boost | thresh | Hits | Distinct | Timestamps |");
			System.out.println("|---:|---:|---:|---:|---|");
			for (double boost : new double[]{2.0, 3.0, 4.0}) {
				for (double thr : new double[]{0.20, 0.15, 0.12, 0.10, 0.08, 0.05}) {
					String kw = table.keywordString(List.of(targetId), id -> boost, id -> thr);
					List<Hit> hits = runRawNoVad(rawSpotter, kw, norm, targetId);
					System.out.printf(Locale.ROOT, "| %.1f | %.2f | %d | %d | %s |%n",
							boost, thr, hits.size(), distinctUtterances(hits), formatHits(hits));
				}
			}
			System.out.println();
		} finally {
			rawSpotter.release();
		}

		// 5. Full VAD-gated SpeechPipeline sweep (exact production behavior).
		Random rnd = new Random(42);
		float[] silence = new float[SAMPLE_RATE * 3];
		float[] quietNoise = new float[SAMPLE_RATE * 3];
		float[] loudNoise = new float[SAMPLE_RATE * 3];
		for (int i = 0; i < quietNoise.length; i++) {
			double g = rnd.nextGaussian();
			quietNoise[i] = (float) (g * 0.005);
			loudNoise[i] = (float) (g * 0.05);
		}

		List<ComboResult> all = new ArrayList<>();
		for (float vt : VAD_THRESHOLDS) {
			for (double boost : BOOSTS) {
				for (double thr : THRESHOLDS) {
					String targetKw = table.keywordString(List.of(targetId), id -> boost, id -> thr);
					List<Hit> hits = runPipeline(m, targetKw, samples, vt, targetId);
					all.add(new ComboResult(vt, boost, thr, hits, List.of(), List.of(), List.of()));
				}
			}
		}

		// Print concise matrix of distinct hits for each VAD threshold.
		System.out.println("## 5. Production Pipeline Sweep (VAD-Gated, Distinct Hits out of " + expected + ")");
		for (float vt : VAD_THRESHOLDS) {
			System.out.printf(Locale.ROOT, "%n### vadThreshold = %.2f%n", vt);
			StringBuilder hdr = new StringBuilder("| boost \\ thresh |");
			StringBuilder sep = new StringBuilder("|---:|");
			for (double thr : THRESHOLDS) {
				hdr.append(String.format(Locale.ROOT, " %.2f |", thr));
				sep.append("---:|");
			}
			System.out.println(hdr);
			System.out.println(sep);
			for (double boost : BOOSTS) {
				StringBuilder row = new StringBuilder(String.format(Locale.ROOT, "| **%.1f** |", boost));
				for (double thr : THRESHOLDS) {
					double b = boost;
					double t = thr;
					ComboResult r = all.stream()
							.filter(x -> x.vad == vt && x.boost == b && x.thresh == t)
							.findFirst().orElseThrow();
					int d = distinctUtterances(r.hits);
					row.append(" ").append(d).append("/").append(expected).append(" |");
				}
				System.out.println(row);
			}
		}
		System.out.println();

		// False-positive verification on the best candidates (highest distinct hits, then strictest thresh, lowest boost, highest vad).
		List<ComboResult> ranked = new ArrayList<>(all);
		ranked.sort(Comparator
				.<ComboResult>comparingInt(r -> -Math.min(expected, distinctUtterances(r.hits)))
				.thenComparingDouble(r -> -r.thresh)
				.thenComparingDouble(r -> r.boost)
				.thenComparingDouble(r -> -r.vad));

		System.out.println("## 6. Top Candidates + Full 17-Phrase False-Positive Check");
		System.out.println("| VAD | boost | thresh | Distinct | Timestamps | FP Silence | FP Quiet | FP Loud |");
		System.out.println("|---:|---:|---:|---:|---|---|---|---|");
		ComboResult bestSafe = null;
		int checked = 0;
		for (ComboResult c : ranked) {
			if (checked >= 12) {
				break;
			}
			checked++;
			String fullKw = table.keywordString(table.ids(),
					id -> id.equals(targetId) ? c.boost : 2.0,
					id -> id.equals(targetId) ? c.thresh : 0.25);
			List<String> fpS = runNoiseCheck(m, fullKw, silence, c.vad);
			List<String> fpQ = runNoiseCheck(m, fullKw, quietNoise, c.vad);
			List<String> fpL = runNoiseCheck(m, fullKw, loudNoise, c.vad);
			ComboResult verified = new ComboResult(c.vad, c.boost, c.thresh, c.hits, fpS, fpQ, fpL);
			System.out.printf(Locale.ROOT, "| %.2f | %.1f | %.2f | %d/%d | %s | %s | %s | %s |%n",
					verified.vad, verified.boost, verified.thresh,
					distinctUtterances(verified.hits), expected,
					formatHits(verified.hits),
					fpS.isEmpty() ? "0" : fpS.toString(),
					fpQ.isEmpty() ? "0" : fpQ.toString(),
					fpL.isEmpty() ? "0" : fpL.toString());
			if (bestSafe == null && verified.fpCount() == 0 && distinctUtterances(verified.hits) > 0) {
				bestSafe = verified;
			}
		}
		System.out.println();
		if (bestSafe != null) {
			System.out.printf(Locale.ROOT,
					"**Recommended safe settings:** `vadThreshold = %.2f`, `fire_ball.boost = %.1f`, `fire_ball.threshold = %.2f` (%d/%d distinct hits, 0 false positives on silence/noise).%n",
					bestSafe.vad, bestSafe.boost, bestSafe.thresh,
					distinctUtterances(bestSafe.hits), expected);
		} else {
			System.out.println("**No zero-FP candidate detected any hit** — inspect sections 1–4 above (BPE tokenization, VAD gating, or mic level).");
		}
	}
}
