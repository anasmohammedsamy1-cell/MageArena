package com.magearena.voice;

import com.magearena.MageArena;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Line;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Microphone capture with {@code javax.sound} (spec 03 and S02): 16 kHz, 16-bit, mono, signed, little-endian.
 * Client only. Device names come from the JVM mixers, so the list depends on the OS audio stack.
 */
public final class MicCapture implements AutoCloseable {
	public static final AudioFormat FORMAT = new AudioFormat(16_000f, 16, 1, true, false);
	/** Read size: 100 ms of audio. */
	public static final int CHUNK_BYTES = 3_200;
	private static final int LINE_BUFFER_BYTES = 16_000;

	/**
	 * Thrown when no usable microphone exists or the chosen one cannot be opened. {@code reason} is one of
	 * no_microphone, device_busy, permission_denied, device_format (the suffix of the chat key).
	 */
	public static final class NoMicrophoneException extends Exception {
		private static final long serialVersionUID = 1L;
		private final String reason;

		NoMicrophoneException(String reason, String message, Throwable cause) {
			super(message, cause);
			this.reason = reason;
		}

		public String reason() {
			return reason;
		}
	}

	private final TargetDataLine line;

	private MicCapture(TargetDataLine line) {
		this.line = line;
	}

	/**
	 * Opens the named device, or the system default when {@code preferredName} is blank or not found.
	 *
	 * @throws NoMicrophoneException when no capture line can be opened at all
	 */
	public static MicCapture open(String preferredName) throws NoMicrophoneException {
		List<String> capture = captureMixerNames();
		if (capture.isEmpty()) {
			String all = allMixerNames().toString();
			String msg = "no usable capture mixer: Java Sound lists " + allMixerNames().size()
					+ " mixers, none with a capture line: " + all;
			MageArena.LOGGER.warn("Voice: {}", msg);
			throw new NoMicrophoneException("no_microphone", msg, null);
		}
		MageArena.LOGGER.info("Voice: capture mixers seen by Java: {}", capture);
		try {
			TargetDataLine line = null;
			if (preferredName != null && !preferredName.isBlank()) {
				line = lineFrom(preferredName);
			}
			if (line == null) {
				line = AudioSystem.getTargetDataLine(FORMAT);
			}
			line.open(FORMAT, LINE_BUFFER_BYTES);
			line.start();
			return new MicCapture(line);
		} catch (SecurityException e) {
			throw new NoMicrophoneException("permission_denied", String.valueOf(e.getMessage()), e);
		} catch (IllegalArgumentException e) {
			throw new NoMicrophoneException("device_format", String.valueOf(e.getMessage()), e);
		} catch (LineUnavailableException e) {
			String msg = String.valueOf(e.getMessage());
			String lower = msg.toLowerCase(Locale.ROOT);
			String reason = lower.contains("permission") || lower.contains("denied") ? "permission_denied" : "device_busy";
			throw new NoMicrophoneException(reason, msg, e);
		}
	}

	/** Every mixer name Java reports, whatever it can do. Logged when no capture mixer is usable. */
	public static List<String> allMixerNames() {
		List<String> names = new ArrayList<>();
		for (Mixer.Info info : AudioSystem.getMixerInfo()) {
			names.add(info.getName());
		}
		return names;
	}

	/** Mixers with a capture line (any format). Logged on every open so the list can be checked in the log. */
	public static List<String> captureMixerNames() {
		List<String> names = new ArrayList<>();
		for (Mixer.Info info : AudioSystem.getMixerInfo()) {
			try {
				for (Line.Info li : AudioSystem.getMixer(info).getTargetLineInfo()) {
					if (TargetDataLine.class.isAssignableFrom(li.getLineClass())) {
						names.add(info.getName());
						break;
					}
				}
			} catch (RuntimeException e) {
				// A broken mixer entry is skipped.
			}
		}
		return names;
	}

	private static TargetDataLine lineFrom(String name) {
		DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
		for (Mixer.Info mixerInfo : AudioSystem.getMixerInfo()) {
			if (!mixerInfo.getName().equals(name)) {
				continue;
			}
			try {
				Mixer mixer = AudioSystem.getMixer(mixerInfo);
				if (mixer.isLineSupported(info)) {
					return (TargetDataLine) mixer.getLine(info);
				}
			} catch (LineUnavailableException | RuntimeException e) {
				return null;
			}
		}
		return null;
	}

	/** Blocking read of up to {@code buffer.length} bytes. Returns the number of bytes read, 0 or more. */
	public int read(byte[] buffer) {
		return line.read(buffer, 0, buffer.length);
	}

	@Override
	public void close() {
		line.stop();
		line.close();
	}
}
