package com.magearena.voice;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VoiceVariantTest {

	private static Properties props(String variant, String platforms) {
		Properties p = new Properties();
		p.setProperty("variant", variant);
		p.setProperty("platforms", platforms);
		return p;
	}

	@Test
	void parsesVariantFile() {
		VoiceVariant.Manifest m = VoiceVariant.parse(props("universal", "win-x64,linux-x64,osx-aarch64,osx-x64"));
		assertEquals("universal", m.name());
		assertEquals(List.of("win-x64", "linux-x64", "osx-aarch64", "osx-x64"), m.platforms());
	}

	@Test
	void rejectsMissingOrUnknownPlatforms() {
		assertThrows(IllegalArgumentException.class, () -> VoiceVariant.parse(props("linux-x64", "")));
		assertThrows(IllegalArgumentException.class, () -> VoiceVariant.parse(props("x", "linux-x64,sparc")));
		assertThrows(IllegalArgumentException.class, () -> VoiceVariant.parse(new Properties()));
	}

	@Test
	void developmentBuildHasEverySixPlatform() {
		assertEquals(6, VoiceVariant.developmentBuild().platforms().size());
	}

	@Test
	void includedPlatformIsDecidedWithoutSuggestion() {
		VoiceVariant.Manifest linux = VoiceVariant.parse(props("linux-x64", "linux-x64"));
		VoiceVariant.Decision d = VoiceVariant.decide("linux-x64", linux);
		assertTrue(d.included());
	}

	@Test
	void notIncludedPlatformSuggestsTheRightJar() {
		VoiceVariant.Manifest linux = VoiceVariant.parse(props("linux-x64", "linux-x64"));
		VoiceVariant.Decision d = VoiceVariant.decide("osx-aarch64", linux);
		assertFalse(d.included());
		assertEquals("macos-arm64", d.suggestedVariant());
		assertEquals("This Mage Arena jar does not include natives for osx-aarch64; install the macos-arm64 jar instead",
				VoiceVariant.notIncludedMessage("osx-aarch64", d.suggestedVariant()));
	}

	@Test
	void suggestedVariantMatchesTheSixJarNames() {
		assertEquals("win-x64", VoiceVariant.suggestedVariantFor("win-x64"));
		assertEquals("linux-x64", VoiceVariant.suggestedVariantFor("linux-x64"));
		assertEquals("macos-arm64", VoiceVariant.suggestedVariantFor("osx-aarch64"));
		assertEquals("macos-x64", VoiceVariant.suggestedVariantFor("osx-x64"));
		assertEquals("arm-extra", VoiceVariant.suggestedVariantFor("linux-aarch64"));
		assertEquals("arm-extra", VoiceVariant.suggestedVariantFor("win-arm64"));
	}
}
