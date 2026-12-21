package com.magearena.voice;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VoicePlatformTest {

	@Test
	void linuxAmd64MapsToLinuxX64() {
		assertEquals(Optional.of(VoicePlatform.LINUX_X64), VoicePlatform.detect("Linux", "amd64"));
	}

	@Test
	void windowsAndMacArchitecturesMap() {
		assertEquals(Optional.of(VoicePlatform.WIN_X64), VoicePlatform.detect("Windows 11", "amd64"));
		assertEquals(Optional.of(VoicePlatform.WIN_ARM64), VoicePlatform.detect("Windows 11", "aarch64"));
		assertEquals(Optional.of(VoicePlatform.OSX_AARCH64), VoicePlatform.detect("Mac OS X", "aarch64"));
		assertEquals(Optional.of(VoicePlatform.OSX_X64), VoicePlatform.detect("Mac OS X", "x86_64"));
		assertEquals(Optional.of(VoicePlatform.LINUX_AARCH64), VoicePlatform.detect("Linux", "aarch64"));
	}

	@Test
	void unknownOsOrArchIsEmpty() {
		assertEquals(Optional.empty(), VoicePlatform.detect("FreeBSD", "amd64"));
		assertEquals(Optional.empty(), VoicePlatform.detect("Linux", "x86"));
		assertEquals(Optional.empty(), VoicePlatform.detect(null, "amd64"));
	}

	@Test
	void everyPlatformHasAPinnedNativeJarHash() {
		for (VoicePlatform p : VoicePlatform.values()) {
			String pin = VoiceAssetPins.nativeJarSha256(p.id());
			assertTrue(pin != null && pin.matches("[0-9a-f]{64}"), "pin for " + p.id());
		}
	}
}
