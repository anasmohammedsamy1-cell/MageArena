package com.magearena.voice;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** SHA-256 helper for the bundled voice assets. Pure logic. */
public final class VoiceHashes {
	private VoiceHashes() {
	}

	/** Lower-case hex SHA-256 of a stream, read to the end and not closed. */
	public static String sha256Hex(InputStream in) throws IOException {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			byte[] buf = new byte[65536];
			int n;
			while ((n = in.read(buf)) > 0) {
				md.update(buf, 0, n);
			}
			StringBuilder hex = new StringBuilder(64);
			for (byte b : md.digest()) {
				hex.append(String.format("%02x", b));
			}
			return hex.toString();
		} catch (NoSuchAlgorithmException e) {
			throw new IOException("SHA-256 not available", e);
		}
	}

	/** True when the stream's SHA-256 equals {@code expectedHex} (case-insensitive). */
	public static boolean matches(InputStream in, String expectedHex) throws IOException {
		return expectedHex != null && sha256Hex(in).equalsIgnoreCase(expectedHex);
	}
}
