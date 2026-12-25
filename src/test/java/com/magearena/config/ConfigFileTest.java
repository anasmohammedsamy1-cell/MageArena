package com.magearena.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Loads a real config file, as an update of the mod does on an existing install. */
class ConfigFileTest {
	@TempDir
	Path dir;

	@AfterEach
	void backToDefaults() {
		ConfigManager.load(dir.resolve("defaults.json"));
	}

	@Test
	void updateReplacesTheOldFireBallVoiceValuesInTheFileAndKeepsTheRest() throws IOException {
		Path file = dir.resolve("mage_arena.json");
		Files.writeString(file, """
				{
				  "schemaVersion": 1,
				  "mana": {"regenPerSecond": 7},
				  "fx": {"book": {"bookDefaultsVersion": 7, "tpX": 0.4}},
				  "voice": {
				    "vadHangoverMillis": 700,
				    "spells": {
				      "fire_ball": {"phrase": "fire ball", "enabled": true, "boost": 3.0, "threshold": 0.18},
				      "freeze": {"phrase": "freeze", "enabled": false, "boost": 2.5, "threshold": 0.3}
				    }
				  }
				}
				""");

		ConfigManager.load(file);

		MageArenaConfig c = ConfigManager.get();
		assertEquals(1.0, c.voice.spells.get("fire_ball").boost, 1e-6);
		assertEquals(0.15, c.voice.spells.get("fire_ball").threshold, 1e-6);
		assertEquals(500, c.voice.vadPreRollMillis, "a setting that the old file does not have gets its default");
		assertEquals(700, c.voice.vadHangoverMillis);
		assertEquals(7, c.mana.regenPerSecond);
		assertEquals(0.4, c.fx.book.tpX, 1e-6, "book settings of the same version are not touched");
		assertEquals(2.5, c.voice.spells.get("freeze").boost, 1e-6);
		assertFalse(c.voice.spells.get("freeze").enabled);

		JsonObject voice = JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonObject("voice");
		JsonObject fireBall = voice.getAsJsonObject("spells").getAsJsonObject("fire_ball");
		assertEquals(1.0, fireBall.get("boost").getAsDouble(), 1e-6, "the file must show the value in use");
		assertEquals(0.15, fireBall.get("threshold").getAsDouble(), 1e-6, "the file must show the value in use");
		assertEquals(ConfigValidator.VOICE_DEFAULTS_VERSION, voice.get("voiceDefaultsVersion").getAsInt());
	}

	@Test
	void legacyPixieDustHoverConfigMigratesToTenSecondMobilityWithoutClampingOrOverwritingCustomValues() throws IOException {
		Path file = dir.resolve("legacy_pixie.json");
		Files.writeString(file, """
				{
				  "schemaVersion": 1,
				  "mana": {"regenPerSecond": 9},
				  "spells": {
				    "dragonsBreath": {"totalDamage": 14.0},
				    "pixieDust": {
				      "buffSecondsLevel1": 8.0,
				      "hoverSeconds": 3.0,
				      "maxHoverSeconds": 4.0
				    }
				  }
				}
				""");

		ConfigManager.load(file);

		MageArenaConfig c = ConfigManager.get();
		assertEquals(10.0, c.spells.pixieDust.mobilityDurationSeconds, 1e-6);
		assertEquals(0.5, c.spells.pixieDust.flightSpeedMultiplier, 1e-6);
		assertEquals(3.0, c.spells.pixieDust.groundSpeedMultiplier, 1e-6);
		assertEquals(ConfigValidator.PIXIE_DEFAULTS_VERSION, c.spells.pixieDust.pixieDefaultsVersion);

		// Unrelated custom settings must remain untouched.
		assertEquals(9, c.mana.regenPerSecond);
		assertEquals(14.0, c.spells.dragonsBreath.totalDamage, 1e-6);
		assertEquals(8.0, c.spells.pixieDust.buffSecondsLevel1, 1e-6);

		// Saved file must now record the new mobility tunables so subsequent loads use them directly.
		JsonObject pixie = JsonParser.parseString(Files.readString(file))
				.getAsJsonObject().getAsJsonObject("spells").getAsJsonObject("pixieDust");
		assertEquals(10.0, pixie.get("mobilityDurationSeconds").getAsDouble(), 1e-6);
		assertEquals(0.5, pixie.get("flightSpeedMultiplier").getAsDouble(), 1e-6);
		assertEquals(3.0, pixie.get("groundSpeedMultiplier").getAsDouble(), 1e-6);
		assertEquals(ConfigValidator.PIXIE_DEFAULTS_VERSION, pixie.get("pixieDefaultsVersion").getAsInt());
	}
}
