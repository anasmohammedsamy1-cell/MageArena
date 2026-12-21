package com.magearena.voice;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VoiceHashesTest {
	private static final String ABC_SHA256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

	private static ByteArrayInputStream bytes(String s) {
		return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));
	}

	@Test
	void matchesKnownSha256Vector() throws IOException {
		assertEquals(ABC_SHA256, VoiceHashes.sha256Hex(bytes("abc")));
	}

	@Test
	void verifyAcceptsRightHashCaseInsensitively() throws IOException {
		assertTrue(VoiceHashes.matches(bytes("abc"), ABC_SHA256.toUpperCase()));
	}

	@Test
	void verifyRejectsOneByteChangeAndMissingPin() throws IOException {
		assertFalse(VoiceHashes.matches(bytes("abd"), ABC_SHA256));
		assertFalse(VoiceHashes.matches(bytes("abc"), null));
	}
}
