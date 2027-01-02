package com.magearena.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonIOException;
import com.google.gson.JsonParseException;
import com.magearena.MageArena;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Loads, saves and hot-reloads config/mage_arena.json and owns the tunables registry.
 * A failed reload keeps the previous config active.
 */
public final class ConfigManager {
	public static final String FILE_NAME = "mage_arena.json";

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final TunableRegistry TUNABLES = new TunableRegistry();
	private static volatile MageArenaConfig current = new MageArenaConfig();
	private static volatile boolean registered = false;

	private ConfigManager() {
	}

	/** The config in effect right now. Read this on every use; do not cache the instance. */
	public static MageArenaConfig get() {
		return current;
	}

	public static TunableRegistry tunables() {
		return TUNABLES;
	}

	public static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	/** Writes the current config (including values saved from the dev panel) to config/mage_arena.json. */
	public static void save() {
		save(path());
	}

	private static void save(Path path) {
		try {
			write(path, get());
		} catch (IOException | JsonIOException e) {
			MageArena.LOGGER.error("Could not save config/{}", FILE_NAME, e);
		}
	}

	/** Loads the config at startup. Writes the file if none exists or if older defaults in it were replaced. */
	public static void load() {
		load(path());
	}

	static void load(Path path) {
		registerTunablesOnce();
		try {
			if (!Files.exists(path)) {
				MageArenaConfig defaults = new MageArenaConfig();
				write(path, defaults);
				current = defaults;
				MageArena.LOGGER.info("Wrote default config to {}", path);
				return;
			}
			Loaded loaded = read(path);
			current = loaded.config();
			MageArena.LOGGER.info("Loaded config from {}", path);
			if (loaded.migrated()) {
				save(path); // so the file shows the values in use
			}
		} catch (IOException | JsonParseException e) {
			MageArena.LOGGER.error("Could not load {}; using defaults for this session", path, e);
			current = new MageArenaConfig();
		}
	}

	/** Re-reads the file. On failure the previous config stays active. */
	public static ReloadResult reload() {
		registerTunablesOnce();
		Path path = path();
		try {
			Loaded loaded = read(path);
			current = loaded.config();
			MageArena.LOGGER.info("Reloaded config from {}", path);
			return ReloadResult.ok(loaded.warnings().size());
		} catch (IOException | JsonParseException | IllegalArgumentException e) {
			MageArena.LOGGER.error("Config reload failed; keeping previous values", e);
			return ReloadResult.failed(String.valueOf(e.getMessage()));
		}
	}

	/** {@code migrated}: defaults of an earlier build were replaced. */
	private record Loaded(MageArenaConfig config, List<String> warnings, boolean migrated) {
	}

	private static Loaded read(Path path) throws IOException {
		try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			MageArenaConfig parsed = GSON.fromJson(r, MageArenaConfig.class);
			if (parsed == null) {
				throw new JsonParseException("file is empty");
			}
			List<String> warnings = new java.util.ArrayList<>(ConfigValidator.migrateBook(parsed));
			warnings.addAll(ConfigValidator.migrateVoice(parsed));
			warnings.addAll(ConfigValidator.migratePixieDust(parsed));
			warnings.addAll(ConfigValidator.migrateBalance(parsed));
			boolean migrated = !warnings.isEmpty();
			warnings.addAll(ConfigValidator.sanitize(parsed));
			warnings.forEach(w -> MageArena.LOGGER.warn("Config: {}", w));
			return new Loaded(parsed, warnings, migrated);
		}
	}

	private static void write(Path path, MageArenaConfig config) throws IOException {
		config.fx.book.bookDefaultsVersion = ConfigValidator.BOOK_DEFAULTS_VERSION;
		config.voice.voiceDefaultsVersion = ConfigValidator.VOICE_DEFAULTS_VERSION;
		config.spells.pixieDust.pixieDefaultsVersion = ConfigValidator.PIXIE_DEFAULTS_VERSION;
		config.balanceDefaultsVersion = ConfigValidator.BALANCE_DEFAULTS_VERSION;
		Files.createDirectories(path.getParent());
		try (Writer w = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
			GSON.toJson(config, w);
		}
	}

	private static synchronized void registerTunablesOnce() {
		if (registered) {
			return;
		}
		registered = true;
		MageArenaConfig defaults = new MageArenaConfig();
		TUNABLES.register("accessibility.reduceMotion", "Disable screen shake and strong flashes",
				defaults.accessibility.reduceMotion, () -> get().accessibility.reduceMotion);
		TUNABLES.register("mana.cap", "Maximum mana (hard cap 200)",
				defaults.mana.cap, () -> get().mana.cap);
		TUNABLES.register("mana.baseMax", "Base max mana before armor bonuses",
				defaults.mana.baseMax, () -> get().mana.baseMax);
		TUNABLES.register("mana.regenPerSecond", "Mana regenerated per second",
				defaults.mana.regenPerSecond, () -> get().mana.regenPerSecond);
		TUNABLES.register("spells.magicMissile.manaCost", "Magic Missile base mana cost",
				defaults.spells.magicMissile.manaCost, () -> get().spells.magicMissile.manaCost);
		TUNABLES.register("spells.magicMissile.cooldownSeconds", "Magic Missile base cooldown (s)",
				defaults.spells.magicMissile.cooldownSeconds, () -> get().spells.magicMissile.cooldownSeconds);
		TUNABLES.register("spells.magicMissile.missilesLevel1", "Magic Missile missiles at level I",
				defaults.spells.magicMissile.missilesLevel1, () -> get().spells.magicMissile.missilesLevel1);
		TUNABLES.register("spells.magicMissile.missilesLevel2", "Magic Missile missiles at level II",
				defaults.spells.magicMissile.missilesLevel2, () -> get().spells.magicMissile.missilesLevel2);
		TUNABLES.register("spells.magicMissile.missilesLevel3", "Magic Missile missiles at level III",
				defaults.spells.magicMissile.missilesLevel3, () -> get().spells.magicMissile.missilesLevel3);
		TUNABLES.register("spells.magicMissile.missileDamage", "Magic Missile damage per missile at level I (HP)",
				defaults.spells.magicMissile.missileDamage, () -> get().spells.magicMissile.missileDamage);
		TUNABLES.register("spells.magicMissile.damageMultLevel2", "Magic Missile Level II damage multiplier override (-1 = global)",
				defaults.spells.magicMissile.damageMultLevel2, () -> get().spells.magicMissile.damageMultLevel2);
		TUNABLES.register("spells.magicMissile.damageMultLevel3", "Magic Missile Level III damage multiplier override (-1 = global)",
				defaults.spells.magicMissile.damageMultLevel3, () -> get().spells.magicMissile.damageMultLevel3);
		TUNABLES.register("spells.magicMissile.targetRange", "Magic Missile auto-target range (blocks)",
				defaults.spells.magicMissile.targetRange, () -> get().spells.magicMissile.targetRange);
		TUNABLES.register("spells.magicMissile.turnRate", "Magic Missile turn rate toward target (degrees per tick)",
				defaults.spells.magicMissile.turnRate, () -> get().spells.magicMissile.turnRate);
		TUNABLES.register("spells.magicMissile.retargetInterval", "Magic Missile ticks between target searches",
				defaults.spells.magicMissile.retargetInterval, () -> get().spells.magicMissile.retargetInterval);
		TUNABLES.register("spells.magicMissile.maxActive", "Max Magic Missiles alive at once",
				defaults.spells.magicMissile.maxActive, () -> get().spells.magicMissile.maxActive);
		TUNABLES.register("spells.magicMissile.speedBlocksPerTick", "Magic Missile speed (blocks per tick)",
				defaults.spells.magicMissile.speedBlocksPerTick, () -> get().spells.magicMissile.speedBlocksPerTick);
		TUNABLES.register("spells.magicMissile.lifetimeTicks", "Magic Missile max flight time (ticks)",
				defaults.spells.magicMissile.lifetimeTicks, () -> get().spells.magicMissile.lifetimeTicks);
		TUNABLES.register("spells.magicMissile.spreadDegrees", "Angle between level I and II missiles at launch (degrees)",
				defaults.spells.magicMissile.spreadDegrees, () -> get().spells.magicMissile.spreadDegrees);
		TUNABLES.register("spells.magicMissile.hitMargin", "Magic Missile hit distance from target box (blocks)",
				defaults.spells.magicMissile.hitMargin, () -> get().spells.magicMissile.hitMargin);
		TUNABLES.register("spells.magicMissile.targetHostile", "Magic Missile may target hostile mobs",
				defaults.spells.magicMissile.targetHostile, () -> get().spells.magicMissile.targetHostile);
		TUNABLES.register("spells.magicMissile.targetAggroOnCaster", "Magic Missile may target mobs aggroed on the caster",
				defaults.spells.magicMissile.targetAggroOnCaster, () -> get().spells.magicMissile.targetAggroOnCaster);
		TUNABLES.register("spells.magicMissile.targetPassive", "Magic Missile may target passive mobs (default off)",
				defaults.spells.magicMissile.targetPassive, () -> get().spells.magicMissile.targetPassive);
		TUNABLES.register("spells.magicMissile.targetTamed", "Magic Missile may target tamed pets (default off)",
				defaults.spells.magicMissile.targetTamed, () -> get().spells.magicMissile.targetTamed);
		TUNABLES.register("spells.magicMissile.targetVillagers", "Magic Missile may target villagers (default off)",
				defaults.spells.magicMissile.targetVillagers, () -> get().spells.magicMissile.targetVillagers);
		TUNABLES.register("spells.magicMissile.splitDistance", "Level III bolt split distance (blocks travelled)",
				defaults.spells.magicMissile.splitDistance, () -> get().spells.magicMissile.splitDistance);
		TUNABLES.register("spells.magicMissile.helixRadius", "Level III helix radius (blocks)",
				defaults.spells.magicMissile.helixRadius, () -> get().spells.magicMissile.helixRadius);
		TUNABLES.register("spells.magicMissile.helixSpinDegreesPerTick", "Level III helix spin (degrees per tick)",
				defaults.spells.magicMissile.helixSpinDegreesPerTick, () -> get().spells.magicMissile.helixSpinDegreesPerTick);
		TUNABLES.register("spells.fireBall.manaCost", "Fire Ball base mana cost",
				defaults.spells.fireBall.manaCost, () -> get().spells.fireBall.manaCost);
		TUNABLES.register("spells.fireBall.cooldownSeconds", "Fire Ball base cooldown (s)",
				defaults.spells.fireBall.cooldownSeconds, () -> get().spells.fireBall.cooldownSeconds);
		TUNABLES.register("spells.fireBall.directDamage", "Fire Ball direct damage at level I (HP)",
				defaults.spells.fireBall.directDamage, () -> get().spells.fireBall.directDamage);
		TUNABLES.register("spells.fireBall.burnSeconds", "Fire Ball burn duration (s)",
				defaults.spells.fireBall.burnSeconds, () -> get().spells.fireBall.burnSeconds);
		TUNABLES.register("spells.fireBall.speedBlocksPerTick", "Fire Ball launch speed (blocks per tick)",
				defaults.spells.fireBall.speedBlocksPerTick, () -> get().spells.fireBall.speedBlocksPerTick);
		TUNABLES.register("spells.fireBall.upwardBoost", "Fire Ball upward arc launch boost",
				defaults.spells.fireBall.upwardBoost, () -> get().spells.fireBall.upwardBoost);
		TUNABLES.register("spells.fireBall.gravityPerTick", "Fire Ball gravity per tick",
				defaults.spells.fireBall.gravityPerTick, () -> get().spells.fireBall.gravityPerTick);
		TUNABLES.register("spells.fireBall.lifetimeTicks", "Fire Ball max flight time (ticks)",
				defaults.spells.fireBall.lifetimeTicks, () -> get().spells.fireBall.lifetimeTicks);
		TUNABLES.register("spells.fireBall.maxActive", "Max Fire Balls alive at once",
				defaults.spells.fireBall.maxActive, () -> get().spells.fireBall.maxActive);
		TUNABLES.register("spells.fireBall.hitMargin", "Fire Ball hit distance from target box (blocks)",
				defaults.spells.fireBall.hitMargin, () -> get().spells.fireBall.hitMargin);
		TUNABLES.register("spells.fireBall.glassRadiusLevel1", "Fire Ball blast/glass radius at level I",
				defaults.spells.fireBall.glassRadiusLevel1, () -> get().spells.fireBall.glassRadiusLevel1);
		TUNABLES.register("spells.fireBall.glassRadiusLevel2", "Fire Ball blast/glass radius at level II",
				defaults.spells.fireBall.glassRadiusLevel2, () -> get().spells.fireBall.glassRadiusLevel2);
		TUNABLES.register("spells.fireBall.glassRadiusLevel3", "Fire Ball blast/glass radius at level III",
				defaults.spells.fireBall.glassRadiusLevel3, () -> get().spells.fireBall.glassRadiusLevel3);
		TUNABLES.register("spells.fireBall.creeperPowerLevel1", "Fire Ball Creeper explosion power at level I",
				defaults.spells.fireBall.creeperPowerLevel1, () -> get().spells.fireBall.creeperPowerLevel1);
		TUNABLES.register("spells.fireBall.creeperPowerLevel2", "Fire Ball Creeper explosion power at level II",
				defaults.spells.fireBall.creeperPowerLevel2, () -> get().spells.fireBall.creeperPowerLevel2);
		TUNABLES.register("spells.fireBall.creeperPowerLevel3", "Fire Ball Creeper explosion power at level III",
				defaults.spells.fireBall.creeperPowerLevel3, () -> get().spells.fireBall.creeperPowerLevel3);
		TUNABLES.register("spells.fireBall.creeperPowerPerArcaneRank", "Creeper power bonus per Arcane Rank point",
				defaults.spells.fireBall.creeperPowerPerArcaneRank, () -> get().spells.fireBall.creeperPowerPerArcaneRank);
		TUNABLES.register("spells.fireBall.creeperMaxArcaneRankBonus", "Max Creeper power bonus from Arcane Rank",
				defaults.spells.fireBall.creeperMaxArcaneRankBonus, () -> get().spells.fireBall.creeperMaxArcaneRankBonus);
		TUNABLES.register("spells.fireBall.chargedCreeperBonus", "Extra explosion power bonus for a charged Creeper",
				defaults.spells.fireBall.chargedCreeperBonus, () -> get().spells.fireBall.chargedCreeperBonus);
		TUNABLES.register("spells.fireBall.selfDamageReduction", "Caster self-damage reduction fraction",
				defaults.spells.fireBall.selfDamageReduction, () -> get().spells.fireBall.selfDamageReduction);
		TUNABLES.register("spells.fireBall.bossDamageMultiplier", "Damage multiplier against bosses",
				defaults.spells.fireBall.bossDamageMultiplier, () -> get().spells.fireBall.bossDamageMultiplier);
		TUNABLES.register("spells.fireBall.splashDamageMultiplier", "Splash damage fraction relative to direct damage",
				defaults.spells.fireBall.splashDamageMultiplier, () -> get().spells.fireBall.splashDamageMultiplier);
		TUNABLES.register("spells.fireBall.level3SpeedBlocksPerTick", "Fire Ball level III slow straight speed (blocks/tick)",
				defaults.spells.fireBall.level3SpeedBlocksPerTick, () -> get().spells.fireBall.level3SpeedBlocksPerTick);
		TUNABLES.register("spells.fireBall.level3LockRange", "Fire Ball level III crosshair lock-on range (blocks)",
				defaults.spells.fireBall.level3LockRange, () -> get().spells.fireBall.level3LockRange);
		TUNABLES.register("spells.fireBall.level3TurnRateDegrees", "Fire Ball level III max turn rate (deg/tick)",
				defaults.spells.fireBall.level3TurnRateDegrees, () -> get().spells.fireBall.level3TurnRateDegrees);
		TUNABLES.register("spells.fireBall.level3BreakBlocks", "Fire Ball level III breaks blocks like TNT",
				defaults.spells.fireBall.level3BreakBlocks, () -> get().spells.fireBall.level3BreakBlocks);
		TUNABLES.register("spells.fireBall.level3CraterRadius", "Fire Ball level III TNT-style crater radius (blocks)",
				defaults.spells.fireBall.level3CraterRadius, () -> get().spells.fireBall.level3CraterRadius);
		TUNABLES.register("spells.fireBall.level3DropBlocks", "Fire Ball level III broken blocks drop items",
				defaults.spells.fireBall.level3DropBlocks, () -> get().spells.fireBall.level3DropBlocks);
		TUNABLES.register("spells.freeze.manaCost", "Freeze base mana cost",
				defaults.spells.freeze.manaCost, () -> get().spells.freeze.manaCost);
		TUNABLES.register("spells.freeze.cooldownSeconds", "Freeze base cooldown (s)",
				defaults.spells.freeze.cooldownSeconds, () -> get().spells.freeze.cooldownSeconds);
		TUNABLES.register("spells.freeze.baseDamage", "Freeze base damage at level I (HP)",
				defaults.spells.freeze.baseDamage, () -> get().spells.freeze.baseDamage);
		TUNABLES.register("spells.freeze.rayRange", "Freeze raycast range (blocks)",
				defaults.spells.freeze.rayRange, () -> get().spells.freeze.rayRange);
		TUNABLES.register("spells.freeze.durationLevel1", "Freeze duration at level I (s)",
				defaults.spells.freeze.durationLevel1, () -> get().spells.freeze.durationLevel1);
		TUNABLES.register("spells.freeze.durationLevel2", "Freeze duration at level II (s)",
				defaults.spells.freeze.durationLevel2, () -> get().spells.freeze.durationLevel2);
		TUNABLES.register("spells.freeze.durationLevel3", "Freeze duration at level III (s)",
				defaults.spells.freeze.durationLevel3, () -> get().spells.freeze.durationLevel3);
		TUNABLES.register("spells.freeze.radiusLevel2", "Freeze pulse radius at level II (blocks)",
				defaults.spells.freeze.radiusLevel2, () -> get().spells.freeze.radiusLevel2);
		TUNABLES.register("spells.freeze.radiusLevel3", "Freeze frost nova radius at level III (blocks)",
				defaults.spells.freeze.radiusLevel3, () -> get().spells.freeze.radiusLevel3);
		TUNABLES.register("spells.freeze.groundFrostExtraSeconds", "Extra lifetime for temporary ground frost (s)",
				defaults.spells.freeze.groundFrostExtraSeconds, () -> get().spells.freeze.groundFrostExtraSeconds);
		TUNABLES.register("spells.freeze.portalCloseRadius", "Radius around a Worm Hole closed by Freeze (blocks)",
				defaults.spells.freeze.portalCloseRadius, () -> get().spells.freeze.portalCloseRadius);
		TUNABLES.register("spells.wormHole.manaCost", "Worm Hole base mana cost",
				defaults.spells.wormHole.manaCost, () -> get().spells.wormHole.manaCost);
		TUNABLES.register("spells.wormHole.cooldownSeconds", "Worm Hole cooldown started after expiry (s)",
				defaults.spells.wormHole.cooldownSeconds, () -> get().spells.wormHole.cooldownSeconds);
		TUNABLES.register("spells.wormHole.durationLevel1", "Worm Hole duration at level I (s)",
				defaults.spells.wormHole.durationLevel1, () -> get().spells.wormHole.durationLevel1);
		TUNABLES.register("spells.wormHole.durationLevel2", "Worm Hole duration at level II (s)",
				defaults.spells.wormHole.durationLevel2, () -> get().spells.wormHole.durationLevel2);
		TUNABLES.register("spells.wormHole.durationLevel3", "Worm Hole duration at level III (s)",
				defaults.spells.wormHole.durationLevel3, () -> get().spells.wormHole.durationLevel3);
		TUNABLES.register("spells.wormHole.rangeLevel1", "Worm Hole max range at level I (blocks)",
				defaults.spells.wormHole.rangeLevel1, () -> get().spells.wormHole.rangeLevel1);
		TUNABLES.register("spells.wormHole.rangeLevel2", "Worm Hole max range at level II (blocks)",
				defaults.spells.wormHole.rangeLevel2, () -> get().spells.wormHole.rangeLevel2);
		TUNABLES.register("spells.wormHole.rangeLevel3", "Worm Hole max range at level III (blocks)",
				defaults.spells.wormHole.rangeLevel3, () -> get().spells.wormHole.rangeLevel3);
		TUNABLES.register("spells.wormHole.portalRadius", "Worm Hole portal trigger radius (blocks)",
				defaults.spells.wormHole.portalRadius, () -> get().spells.wormHole.portalRadius);
		TUNABLES.register("spells.wormHole.entityCooldownTicks", "Per-entity portal re-entry cooldown (ticks)",
				defaults.spells.wormHole.entityCooldownTicks, () -> get().spells.wormHole.entityCooldownTicks);
		TUNABLES.register("spells.wormHole.allySpeedSeconds", "Worm Hole level III ally Speed duration (s)",
				defaults.spells.wormHole.allySpeedSeconds, () -> get().spells.wormHole.allySpeedSeconds);
		TUNABLES.register("spells.wormHole.allySpeedAmplifier", "Worm Hole level III ally Speed amplifier",
				defaults.spells.wormHole.allySpeedAmplifier, () -> get().spells.wormHole.allySpeedAmplifier);
		TUNABLES.register("spells.stickyTongue.manaCost", "Sticky Tongue base mana cost",
				defaults.spells.stickyTongue.manaCost, () -> get().spells.stickyTongue.manaCost);
		TUNABLES.register("spells.stickyTongue.cooldownSeconds", "Sticky Tongue base cooldown (s)",
				defaults.spells.stickyTongue.cooldownSeconds, () -> get().spells.stickyTongue.cooldownSeconds);
		TUNABLES.register("spells.stickyTongue.rangeLevel1", "Sticky Tongue range at level I (blocks)",
				defaults.spells.stickyTongue.rangeLevel1, () -> get().spells.stickyTongue.rangeLevel1);
		TUNABLES.register("spells.stickyTongue.rangeLevel2", "Sticky Tongue range at level II (blocks)",
				defaults.spells.stickyTongue.rangeLevel2, () -> get().spells.stickyTongue.rangeLevel2);
		TUNABLES.register("spells.stickyTongue.rangeLevel3", "Sticky Tongue range at level III (blocks)",
				defaults.spells.stickyTongue.rangeLevel3, () -> get().spells.stickyTongue.rangeLevel3);
		TUNABLES.register("spells.stickyTongue.hitMargin", "Sticky Tongue ray hit margin (blocks)",
				defaults.spells.stickyTongue.hitMargin, () -> get().spells.stickyTongue.hitMargin);
		TUNABLES.register("spells.stickyTongue.pullSpeed", "Sticky Tongue target pull speed (blocks/tick)",
				defaults.spells.stickyTongue.pullSpeed, () -> get().spells.stickyTongue.pullSpeed);
		TUNABLES.register("spells.stickyTongue.pullLift", "Sticky Tongue target upward lift",
				defaults.spells.stickyTongue.pullLift, () -> get().spells.stickyTongue.pullLift);
		TUNABLES.register("spells.stickyTongue.grappleSpeed", "Sticky Tongue level III block grapple speed",
				defaults.spells.stickyTongue.grappleSpeed, () -> get().spells.stickyTongue.grappleSpeed);
		TUNABLES.register("spells.stickyTongue.grappleLift", "Sticky Tongue level III block grapple lift",
				defaults.spells.stickyTongue.grappleLift, () -> get().spells.stickyTongue.grappleLift);
		TUNABLES.register("spells.stickyTongue.itemPullRadius", "Sticky Tongue level II item pull radius (blocks)",
				defaults.spells.stickyTongue.itemPullRadius, () -> get().spells.stickyTongue.itemPullRadius);
		TUNABLES.register("spells.stickyTongue.level3HoldSeconds", "Sticky Tongue level III sustained tether/grapple hold duration (s)",
				defaults.spells.stickyTongue.level3HoldSeconds, () -> get().spells.stickyTongue.level3HoldSeconds);
		TUNABLES.register("spells.stickyTongue.level3ReelSpeed", "Sticky Tongue level III sustained reel velocity (blocks/tick)",
				defaults.spells.stickyTongue.level3ReelSpeed, () -> get().spells.stickyTongue.level3ReelSpeed);
		TUNABLES.register("spells.stickyTongue.level3PulseIntervalTicks", "Sticky Tongue level III tether pulse interval (ticks)",
				defaults.spells.stickyTongue.level3PulseIntervalTicks, () -> get().spells.stickyTongue.level3PulseIntervalTicks);
		TUNABLES.register("spells.dragonsBreath.manaCost", "Dragon's Breath base mana cost",
				defaults.spells.dragonsBreath.manaCost, () -> get().spells.dragonsBreath.manaCost);
		TUNABLES.register("spells.dragonsBreath.cooldownSeconds", "Dragon's Breath base cooldown (s)",
				defaults.spells.dragonsBreath.cooldownSeconds, () -> get().spells.dragonsBreath.cooldownSeconds);
		TUNABLES.register("spells.dragonsBreath.totalDamage", "Dragon's Breath total distributed cone damage at level I (HP)",
				defaults.spells.dragonsBreath.totalDamage, () -> get().spells.dragonsBreath.totalDamage);
		TUNABLES.register("spells.dragonsBreath.durationLevel1", "Dragon's Breath cone duration at level I (s)",
				defaults.spells.dragonsBreath.durationLevel1, () -> get().spells.dragonsBreath.durationLevel1);
		TUNABLES.register("spells.dragonsBreath.durationLevel2", "Dragon's Breath cone duration at level II (s)",
				defaults.spells.dragonsBreath.durationLevel2, () -> get().spells.dragonsBreath.durationLevel2);
		TUNABLES.register("spells.dragonsBreath.durationLevel3", "Dragon's Breath cone duration at level III (s)",
				defaults.spells.dragonsBreath.durationLevel3, () -> get().spells.dragonsBreath.durationLevel3);
		TUNABLES.register("spells.dragonsBreath.rangeLevel1", "Dragon's Breath cone range at level I (blocks)",
				defaults.spells.dragonsBreath.rangeLevel1, () -> get().spells.dragonsBreath.rangeLevel1);
		TUNABLES.register("spells.dragonsBreath.rangeLevel2", "Dragon's Breath cone range at level II (blocks)",
				defaults.spells.dragonsBreath.rangeLevel2, () -> get().spells.dragonsBreath.rangeLevel2);
		TUNABLES.register("spells.dragonsBreath.rangeLevel3", "Dragon's Breath cone range at level III (blocks)",
				defaults.spells.dragonsBreath.rangeLevel3, () -> get().spells.dragonsBreath.rangeLevel3);
		TUNABLES.register("spells.dragonsBreath.coneHalfAngleLevel1", "Dragon's Breath cone half-angle at level I (deg)",
				defaults.spells.dragonsBreath.coneHalfAngleLevel1, () -> get().spells.dragonsBreath.coneHalfAngleLevel1);
		TUNABLES.register("spells.dragonsBreath.coneHalfAngleLevel2", "Dragon's Breath cone half-angle at level II (deg)",
				defaults.spells.dragonsBreath.coneHalfAngleLevel2, () -> get().spells.dragonsBreath.coneHalfAngleLevel2);
		TUNABLES.register("spells.dragonsBreath.coneHalfAngleLevel3", "Dragon's Breath cone half-angle at level III (deg)",
				defaults.spells.dragonsBreath.coneHalfAngleLevel3, () -> get().spells.dragonsBreath.coneHalfAngleLevel3);
		TUNABLES.register("spells.dragonsBreath.tickInterval", "Dragon's Breath damage pulse interval (ticks)",
				defaults.spells.dragonsBreath.tickInterval, () -> get().spells.dragonsBreath.tickInterval);
		TUNABLES.register("spells.dragonsBreath.cloudDurationSeconds", "Dragon's Breath lingering cloud duration (s)",
				defaults.spells.dragonsBreath.cloudDurationSeconds, () -> get().spells.dragonsBreath.cloudDurationSeconds);
		TUNABLES.register("spells.dragonsBreath.cloudRadiusLevel1", "Dragon's Breath lingering cloud radius at level I (blocks)",
				defaults.spells.dragonsBreath.cloudRadiusLevel1, () -> get().spells.dragonsBreath.cloudRadiusLevel1);
		TUNABLES.register("spells.dragonsBreath.cloudRadiusLevel2", "Dragon's Breath lingering cloud radius at level II (blocks)",
				defaults.spells.dragonsBreath.cloudRadiusLevel2, () -> get().spells.dragonsBreath.cloudRadiusLevel2);
		TUNABLES.register("spells.dragonsBreath.cloudRadiusLevel3", "Dragon's Breath lingering cloud radius at level III (blocks)",
				defaults.spells.dragonsBreath.cloudRadiusLevel3, () -> get().spells.dragonsBreath.cloudRadiusLevel3);
		TUNABLES.register("spells.dragonsBreath.poolDamagePerSecond", "Dragon's Breath level III lingering pool damage per second (HP)",
				defaults.spells.dragonsBreath.poolDamagePerSecond, () -> get().spells.dragonsBreath.poolDamagePerSecond);
		TUNABLES.register("spells.pixieDust.manaCost", "Pixie Dust base mana cost",
				defaults.spells.pixieDust.manaCost, () -> get().spells.pixieDust.manaCost);
		TUNABLES.register("spells.pixieDust.cooldownSeconds", "Pixie Dust base cooldown (s)",
				defaults.spells.pixieDust.cooldownSeconds, () -> get().spells.pixieDust.cooldownSeconds);
		TUNABLES.register("spells.pixieDust.buffSecondsLevel1", "Pixie Dust Speed/Slow Falling duration at level I (s)",
				defaults.spells.pixieDust.buffSecondsLevel1, () -> get().spells.pixieDust.buffSecondsLevel1);
		TUNABLES.register("spells.pixieDust.buffSecondsLevel2", "Pixie Dust Speed/Slow Falling duration at level II (s)",
				defaults.spells.pixieDust.buffSecondsLevel2, () -> get().spells.pixieDust.buffSecondsLevel2);
		TUNABLES.register("spells.pixieDust.buffSecondsLevel3", "Pixie Dust Speed/Slow Falling duration at level III (s)",
				defaults.spells.pixieDust.buffSecondsLevel3, () -> get().spells.pixieDust.buffSecondsLevel3);
		TUNABLES.register("spells.pixieDust.blindRadius", "Pixie Dust hostile blind radius (blocks)",
				defaults.spells.pixieDust.blindRadius, () -> get().spells.pixieDust.blindRadius);
		TUNABLES.register("spells.pixieDust.blindSeconds", "Pixie Dust hostile blind duration (s)",
				defaults.spells.pixieDust.blindSeconds, () -> get().spells.pixieDust.blindSeconds);
		TUNABLES.register("spells.pixieDust.trailHealRadius", "Pixie Dust level II+ healing trail radius (blocks)",
				defaults.spells.pixieDust.trailHealRadius, () -> get().spells.pixieDust.trailHealRadius);
		TUNABLES.register("spells.pixieDust.trailHealAmount", "Pixie Dust level II+ healing per pulse (HP)",
				defaults.spells.pixieDust.trailHealAmount, () -> get().spells.pixieDust.trailHealAmount);
		TUNABLES.register("spells.pixieDust.trailIntervalTicks", "Pixie Dust level II+ healing trail pulse interval (ticks)",
				defaults.spells.pixieDust.trailIntervalTicks, () -> get().spells.pixieDust.trailIntervalTicks);
		TUNABLES.register("spells.pixieDust.trailDurationSeconds", "Pixie Dust level II+ healing trail duration (s)",
				defaults.spells.pixieDust.trailDurationSeconds, () -> get().spells.pixieDust.trailDurationSeconds);
		TUNABLES.register("spells.pixieDust.mobilityDurationSeconds", "Pixie Dust level III dual-mode mobility duration (s)",
				defaults.spells.pixieDust.mobilityDurationSeconds, () -> get().spells.pixieDust.mobilityDurationSeconds);
		TUNABLES.register("spells.pixieDust.flightSpeedMultiplier", "Pixie Dust level III airborne flight speed multiplier vs vanilla walk baseline",
				defaults.spells.pixieDust.flightSpeedMultiplier, () -> get().spells.pixieDust.flightSpeedMultiplier);
		TUNABLES.register("spells.pixieDust.groundSpeedMultiplier", "Pixie Dust level III grounded walking speed multiplier vs vanilla walk baseline",
				defaults.spells.pixieDust.groundSpeedMultiplier, () -> get().spells.pixieDust.groundSpeedMultiplier);
		TUNABLES.register("spells.pixieDust.hoverSeconds", "Legacy Pixie Dust hover duration (s, unused by Level III)",
				defaults.spells.pixieDust.hoverSeconds, () -> get().spells.pixieDust.hoverSeconds);
		TUNABLES.register("spells.pixieDust.maxHoverSeconds", "Legacy hard cap on Pixie Dust hover duration (s, unused by Level III)",
				defaults.spells.pixieDust.maxHoverSeconds, () -> get().spells.pixieDust.maxHoverSeconds);
		TUNABLES.register("spells.pixieDust.hoverUpwardSpeed", "Legacy Pixie Dust upward hover speed (blocks/tick, unused by Level III)",
				defaults.spells.pixieDust.hoverUpwardSpeed, () -> get().spells.pixieDust.hoverUpwardSpeed);
		TUNABLES.register("spells.pixieDust.hoverMaxHorizontalSpeed", "Legacy Pixie Dust max horizontal hover speed (blocks/tick, unused by Level III)",
				defaults.spells.pixieDust.hoverMaxHorizontalSpeed, () -> get().spells.pixieDust.hoverMaxHorizontalSpeed);
		TUNABLES.register("spells.pixieDust.safeFallSeconds", "Safe Slow Falling applied after Level III mobility ends (s)",
				defaults.spells.pixieDust.safeFallSeconds, () -> get().spells.pixieDust.safeFallSeconds);
		TUNABLES.register("spells.polymorph.manaCost", "Polymorph base mana cost",
				defaults.spells.polymorph.manaCost, () -> get().spells.polymorph.manaCost);
		TUNABLES.register("spells.polymorph.cooldownSeconds", "Polymorph base cooldown (s)",
				defaults.spells.polymorph.cooldownSeconds, () -> get().spells.polymorph.cooldownSeconds);
		TUNABLES.register("spells.polymorph.radiusLevel1", "Polymorph radius at level I (blocks)",
				defaults.spells.polymorph.radiusLevel1, () -> get().spells.polymorph.radiusLevel1);
		TUNABLES.register("spells.polymorph.radiusLevel2", "Polymorph radius at level II (blocks)",
				defaults.spells.polymorph.radiusLevel2, () -> get().spells.polymorph.radiusLevel2);
		TUNABLES.register("spells.polymorph.radiusLevel3", "Polymorph radius at level III (blocks)",
				defaults.spells.polymorph.radiusLevel3, () -> get().spells.polymorph.radiusLevel3);
		TUNABLES.register("spells.polymorph.durationLevel1", "Polymorph duration at level I (s)",
				defaults.spells.polymorph.durationLevel1, () -> get().spells.polymorph.durationLevel1);
		TUNABLES.register("spells.polymorph.durationLevel2", "Polymorph duration at level II (s)",
				defaults.spells.polymorph.durationLevel2, () -> get().spells.polymorph.durationLevel2);
		TUNABLES.register("spells.polymorph.durationLevel3", "Polymorph duration at level III (s)",
				defaults.spells.polymorph.durationLevel3, () -> get().spells.polymorph.durationLevel3);
		TUNABLES.register("spells.polymorph.level3BreakDelaySeconds", "Polymorph level III delay before damage breaks sheep form (s)",
				defaults.spells.polymorph.level3BreakDelaySeconds, () -> get().spells.polymorph.level3BreakDelaySeconds);
		TUNABLES.register("spells.thunderbolt.manaCost", "Thunderbolt base mana cost",
				defaults.spells.thunderbolt.manaCost, () -> get().spells.thunderbolt.manaCost);
		TUNABLES.register("spells.thunderbolt.cooldownSeconds", "Thunderbolt base cooldown (s)",
				defaults.spells.thunderbolt.cooldownSeconds, () -> get().spells.thunderbolt.cooldownSeconds);
		TUNABLES.register("spells.thunderbolt.baseDamage", "Thunderbolt base lightning damage per strike (HP)",
				defaults.spells.thunderbolt.baseDamage, () -> get().spells.thunderbolt.baseDamage);
		TUNABLES.register("spells.thunderbolt.targetRange", "Thunderbolt target range (blocks)",
				defaults.spells.thunderbolt.targetRange, () -> get().spells.thunderbolt.targetRange);
		TUNABLES.register("spells.thunderbolt.strikeRadius", "Thunderbolt strike radius (blocks)",
				defaults.spells.thunderbolt.strikeRadius, () -> get().spells.thunderbolt.strikeRadius);
		TUNABLES.register("spells.thunderbolt.thawRadius", "Thunderbolt Freeze thaw radius (blocks)",
				defaults.spells.thunderbolt.thawRadius, () -> get().spells.thunderbolt.thawRadius);
		TUNABLES.register("spells.thunderbolt.roofCheckHeight", "Thunderbolt vertical roof blocking check height (blocks)",
				defaults.spells.thunderbolt.roofCheckHeight, () -> get().spells.thunderbolt.roofCheckHeight);
		TUNABLES.register("spells.thunderbolt.strikesLevel1", "Thunderbolt strikes at level I",
				defaults.spells.thunderbolt.strikesLevel1, () -> get().spells.thunderbolt.strikesLevel1);
		TUNABLES.register("spells.thunderbolt.strikesLevel2", "Thunderbolt strikes at level II",
				defaults.spells.thunderbolt.strikesLevel2, () -> get().spells.thunderbolt.strikesLevel2);
		TUNABLES.register("spells.thunderbolt.strikesLevel3", "Thunderbolt strikes at level III",
				defaults.spells.thunderbolt.strikesLevel3, () -> get().spells.thunderbolt.strikesLevel3);
		TUNABLES.register("spells.thunderbolt.strikeSpreadRadius", "Thunderbolt multi-strike spread radius (blocks)",
				defaults.spells.thunderbolt.strikeSpreadRadius, () -> get().spells.thunderbolt.strikeSpreadRadius);
		TUNABLES.register("spells.thunderbolt.strikeIntervalTicks", "Thunderbolt ticks between multi-strikes",
				defaults.spells.thunderbolt.strikeIntervalTicks, () -> get().spells.thunderbolt.strikeIntervalTicks);
		TUNABLES.register("spells.thunderbolt.fxDensity", "Thunderbolt FX density multiplier",
				defaults.spells.thunderbolt.fxDensity, () -> get().spells.thunderbolt.fxDensity);
		TUNABLES.register("spells.thunderbolt.level3FireRadius", "Thunderbolt level III fire ignition radius (blocks)",
				defaults.spells.thunderbolt.level3FireRadius, () -> get().spells.thunderbolt.level3FireRadius);
		TUNABLES.register("spells.thunderbolt.level3MaxFires", "Thunderbolt level III max fire blocks placed per strike",
				defaults.spells.thunderbolt.level3MaxFires, () -> get().spells.thunderbolt.level3MaxFires);
		TUNABLES.register("spells.darkBlast.manaCost", "Dark Blast base mana cost",
				defaults.spells.darkBlast.manaCost, () -> get().spells.darkBlast.manaCost);
		TUNABLES.register("spells.darkBlast.cooldownSeconds", "Dark Blast base cooldown (s)",
				defaults.spells.darkBlast.cooldownSeconds, () -> get().spells.darkBlast.cooldownSeconds);
		TUNABLES.register("spells.darkBlast.baseDamage", "Dark Blast base dark damage (HP)",
				defaults.spells.darkBlast.baseDamage, () -> get().spells.darkBlast.baseDamage);
		TUNABLES.register("spells.darkBlast.range", "Dark Blast beam range (blocks)",
				defaults.spells.darkBlast.range, () -> get().spells.darkBlast.range);
		TUNABLES.register("spells.darkBlast.widthLevel1", "Dark Blast beam radius at level I (blocks)",
				defaults.spells.darkBlast.widthLevel1, () -> get().spells.darkBlast.widthLevel1);
		TUNABLES.register("spells.darkBlast.widthLevel2", "Dark Blast beam radius at level II (blocks)",
				defaults.spells.darkBlast.widthLevel2, () -> get().spells.darkBlast.widthLevel2);
		TUNABLES.register("spells.darkBlast.widthLevel3", "Dark Blast beam radius at level III (blocks)",
				defaults.spells.darkBlast.widthLevel3, () -> get().spells.darkBlast.widthLevel3);
		TUNABLES.register("spells.darkBlast.knockbackHorizontal", "Dark Blast caster horizontal recoil",
				defaults.spells.darkBlast.knockbackHorizontal, () -> get().spells.darkBlast.knockbackHorizontal);
		TUNABLES.register("spells.darkBlast.knockbackVertical", "Dark Blast caster vertical recoil",
				defaults.spells.darkBlast.knockbackVertical, () -> get().spells.darkBlast.knockbackVertical);
		TUNABLES.register("spells.darkBlast.maxBlocksModified", "Dark Blast max weak blocks pierced per cast",
				defaults.spells.darkBlast.maxBlocksModified, () -> get().spells.darkBlast.maxBlocksModified);
		TUNABLES.register("spells.darkBlast.maxBreakableHardness", "Dark Blast max block hardness pierced",
				defaults.spells.darkBlast.maxBreakableHardness, () -> get().spells.darkBlast.maxBreakableHardness);
		TUNABLES.register("spells.darkBlast.fxDensity", "Dark Blast FX density multiplier",
				defaults.spells.darkBlast.fxDensity, () -> get().spells.darkBlast.fxDensity);
		TUNABLES.register("spells.wisp.manaCost", "Wisp base mana cost",
				defaults.spells.wisp.manaCost, () -> get().spells.wisp.manaCost);
		TUNABLES.register("spells.wisp.cooldownSeconds", "Wisp base cooldown (s)",
				defaults.spells.wisp.cooldownSeconds, () -> get().spells.wisp.cooldownSeconds);
		TUNABLES.register("spells.wisp.searchRadius", "Wisp target search radius (blocks)",
				defaults.spells.wisp.searchRadius, () -> get().spells.wisp.searchRadius);
		TUNABLES.register("spells.wisp.speedBlocksPerTick", "Wisp movement speed (blocks/tick)",
				defaults.spells.wisp.speedBlocksPerTick, () -> get().spells.wisp.speedBlocksPerTick);
		TUNABLES.register("spells.wisp.lifetimeTicks", "Wisp max lifetime (ticks)",
				defaults.spells.wisp.lifetimeTicks, () -> get().spells.wisp.lifetimeTicks);
		TUNABLES.register("spells.wisp.retargetIntervalTicks", "Wisp retarget scan interval (ticks)",
				defaults.spells.wisp.retargetIntervalTicks, () -> get().spells.wisp.retargetIntervalTicks);
		TUNABLES.register("spells.wisp.glowingSeconds", "Wisp Glowing mark duration (s)",
				defaults.spells.wisp.glowingSeconds, () -> get().spells.wisp.glowingSeconds);
		TUNABLES.register("spells.wisp.wispsLevel1", "Wisps spawned at level I",
				defaults.spells.wisp.wispsLevel1, () -> get().spells.wisp.wispsLevel1);
		TUNABLES.register("spells.wisp.wispsLevel2", "Wisps spawned at level II",
				defaults.spells.wisp.wispsLevel2, () -> get().spells.wisp.wispsLevel2);
		TUNABLES.register("spells.wisp.wispsLevel3", "Wisps spawned at level III",
				defaults.spells.wisp.wispsLevel3, () -> get().spells.wisp.wispsLevel3);
		TUNABLES.register("spells.wisp.hitMargin", "Wisp hit margin (blocks)",
				defaults.spells.wisp.hitMargin, () -> get().spells.wisp.hitMargin);
		TUNABLES.register("spells.wisp.maxActive", "Max active Wisps server-wide",
				defaults.spells.wisp.maxActive, () -> get().spells.wisp.maxActive);
		TUNABLES.register("spells.wisp.level3Radius", "Wisp level III all-mob sweep radius (blocks)",
				defaults.spells.wisp.level3Radius, () -> get().spells.wisp.level3Radius);
		TUNABLES.register("spells.wisp.level3MaxTargets", "Wisp level III max distinct mobs targeted per cast",
				defaults.spells.wisp.level3MaxTargets, () -> get().spells.wisp.level3MaxTargets);
		TUNABLES.register("spells.rock.manaCost", "Rock base mana cost",
				defaults.spells.rock.manaCost, () -> get().spells.rock.manaCost);
		TUNABLES.register("spells.rock.cooldownSeconds", "Rock base cooldown (s)",
				defaults.spells.rock.cooldownSeconds, () -> get().spells.rock.cooldownSeconds);
		TUNABLES.register("spells.rock.targetRange", "Rock placement range (blocks)",
				defaults.spells.rock.targetRange, () -> get().spells.rock.targetRange);
		TUNABLES.register("spells.rock.width", "Rock pillar width (blocks)",
				defaults.spells.rock.width, () -> get().spells.rock.width);
		TUNABLES.register("spells.rock.height", "Rock pillar height (blocks)",
				defaults.spells.rock.height, () -> get().spells.rock.height);
		TUNABLES.register("spells.rock.durationSeconds", "Rock pillar lifetime (s)",
				defaults.spells.rock.durationSeconds, () -> get().spells.rock.durationSeconds);
		TUNABLES.register("spells.rock.shatterSecondsPerHit", "Rock seconds shaved off lifetime per hit",
				defaults.spells.rock.shatterSecondsPerHit, () -> get().spells.rock.shatterSecondsPerHit);
		TUNABLES.register("spells.rock.pillarsLevel1", "Rock pillars at level I",
				defaults.spells.rock.pillarsLevel1, () -> get().spells.rock.pillarsLevel1);
		TUNABLES.register("spells.rock.pillarsLevel2", "Rock pillars at level II",
				defaults.spells.rock.pillarsLevel2, () -> get().spells.rock.pillarsLevel2);
		TUNABLES.register("spells.rock.pillarsLevel3", "Rock pillars at level III",
				defaults.spells.rock.pillarsLevel3, () -> get().spells.rock.pillarsLevel3);
		TUNABLES.register("spells.rock.pillarSpacing", "Rock multi-pillar spacing (blocks)",
				defaults.spells.rock.pillarSpacing, () -> get().spells.rock.pillarSpacing);
		TUNABLES.register("spells.divineLight.manaCost", "Divine Light base mana cost",
				defaults.spells.divineLight.manaCost, () -> get().spells.divineLight.manaCost);
		TUNABLES.register("spells.divineLight.cooldownSeconds", "Divine Light base cooldown (s)",
				defaults.spells.divineLight.cooldownSeconds, () -> get().spells.divineLight.cooldownSeconds);
		TUNABLES.register("spells.divineLight.healAmount", "Divine Light heal per living entity (HP)",
				defaults.spells.divineLight.healAmount, () -> get().spells.divineLight.healAmount);
		TUNABLES.register("spells.divineLight.radiusLevel1", "Divine Light beam radius at level I (blocks)",
				defaults.spells.divineLight.radiusLevel1, () -> get().spells.divineLight.radiusLevel1);
		TUNABLES.register("spells.divineLight.radiusLevel2", "Divine Light beam radius at level II (blocks)",
				defaults.spells.divineLight.radiusLevel2, () -> get().spells.divineLight.radiusLevel2);
		TUNABLES.register("spells.divineLight.radiusLevel3", "Divine Light beam radius at level III (blocks)",
				defaults.spells.divineLight.radiusLevel3, () -> get().spells.divineLight.radiusLevel3);
		TUNABLES.register("spells.divineLight.casterBlindSeconds", "Divine Light caster blindness duration (s)",
				defaults.spells.divineLight.casterBlindSeconds, () -> get().spells.divineLight.casterBlindSeconds);
		TUNABLES.register("spells.divineLight.undeadDamageMultiplier", "Divine Light undead damage multiplier",
				defaults.spells.divineLight.undeadDamageMultiplier, () -> get().spells.divineLight.undeadDamageMultiplier);
		TUNABLES.register("spells.divineLight.targetRange", "Divine Light max target range (blocks)",
				defaults.spells.divineLight.targetRange, () -> get().spells.divineLight.targetRange);
		TUNABLES.register("spells.divineLight.skyBeamHeight", "Divine Light sky beam height (blocks)",
				defaults.spells.divineLight.skyBeamHeight, () -> get().spells.divineLight.skyBeamHeight);
		TUNABLES.register("spells.blink.manaCost", "Blink base mana cost",
				defaults.spells.blink.manaCost, () -> get().spells.blink.manaCost);
		TUNABLES.register("spells.blink.cooldownSeconds", "Blink base cooldown (s)",
				defaults.spells.blink.cooldownSeconds, () -> get().spells.blink.cooldownSeconds);
		TUNABLES.register("spells.blink.distanceLevel1", "Blink distance at level I (blocks)",
				defaults.spells.blink.distanceLevel1, () -> get().spells.blink.distanceLevel1);
		TUNABLES.register("spells.blink.distanceLevel2", "Blink distance at level II (blocks)",
				defaults.spells.blink.distanceLevel2, () -> get().spells.blink.distanceLevel2);
		TUNABLES.register("spells.blink.distanceLevel3", "Blink per-hop distance at level III (blocks)",
				defaults.spells.blink.distanceLevel3, () -> get().spells.blink.distanceLevel3);
		TUNABLES.register("spells.blink.hopsLevel3", "Blink hop count at level III",
				defaults.spells.blink.hopsLevel3, () -> get().spells.blink.hopsLevel3);
		TUNABLES.register("spells.blink.hopDelayTicks", "Blink delay between level III hops (ticks)",
				defaults.spells.blink.hopDelayTicks, () -> get().spells.blink.hopDelayTicks);
		TUNABLES.register("spells.blink.safeSearchVertical", "Blink vertical safe-landing search radius (blocks)",
				defaults.spells.blink.safeSearchVertical, () -> get().spells.blink.safeSearchVertical);
		TUNABLES.register("spells.blink.safeSearchHorizontal", "Blink horizontal safe-landing search radius (blocks)",
				defaults.spells.blink.safeSearchHorizontal, () -> get().spells.blink.safeSearchHorizontal);
		TUNABLES.register("spells.blink.minTicksBetweenBlinks", "Blink anti-exploit minimum ticks between casts",
				defaults.spells.blink.minTicksBetweenBlinks, () -> get().spells.blink.minTicksBetweenBlinks);
		TUNABLES.register("spells.doom.manaCost", "DOOM base mana cost",
				defaults.spells.doom.manaCost, () -> get().spells.doom.manaCost);
		TUNABLES.register("spells.doom.cooldownSeconds", "DOOM base cooldown (s)",
				defaults.spells.doom.cooldownSeconds, () -> get().spells.doom.cooldownSeconds);
		TUNABLES.register("spells.doom.durationSeconds", "DOOM black-hole duration (s)",
				defaults.spells.doom.durationSeconds, () -> get().spells.doom.durationSeconds);
		TUNABLES.register("spells.doom.radiusLevel1", "DOOM radius at level I (blocks)",
				defaults.spells.doom.radiusLevel1, () -> get().spells.doom.radiusLevel1);
		TUNABLES.register("spells.doom.radiusLevel2", "DOOM radius at level II (blocks)",
				defaults.spells.doom.radiusLevel2, () -> get().spells.doom.radiusLevel2);
		TUNABLES.register("spells.doom.radiusLevel3", "DOOM radius at level III (blocks)",
				defaults.spells.doom.radiusLevel3, () -> get().spells.doom.radiusLevel3);
		TUNABLES.register("spells.doom.damagePerSecond", "DOOM base damage per second",
				defaults.spells.doom.damagePerSecond, () -> get().spells.doom.damagePerSecond);
		TUNABLES.register("spells.doom.pullStrengthLevel1", "DOOM pull strength at level I",
				defaults.spells.doom.pullStrengthLevel1, () -> get().spells.doom.pullStrengthLevel1);
		TUNABLES.register("spells.doom.pullStrengthLevel2", "DOOM pull strength at level II",
				defaults.spells.doom.pullStrengthLevel2, () -> get().spells.doom.pullStrengthLevel2);
		TUNABLES.register("spells.doom.pullStrengthLevel3", "DOOM pull strength at level III",
				defaults.spells.doom.pullStrengthLevel3, () -> get().spells.doom.pullStrengthLevel3);
		TUNABLES.register("spells.doom.pulseIntervalTicks", "DOOM pull/damage interval (ticks)",
				defaults.spells.doom.pulseIntervalTicks, () -> get().spells.doom.pulseIntervalTicks);
		TUNABLES.register("spells.doom.maxEntitiesPerPulse", "DOOM entity cap per pulse",
				defaults.spells.doom.maxEntitiesPerPulse, () -> get().spells.doom.maxEntitiesPerPulse);
		TUNABLES.register("spells.doom.rockResistance", "DOOM resistance near active Rock pillar (0..1)",
				defaults.spells.doom.rockResistance, () -> get().spells.doom.rockResistance);
		TUNABLES.register("spells.doom.targetRange", "DOOM max placement range (blocks)",
				defaults.spells.doom.targetRange, () -> get().spells.doom.targetRange);
		TUNABLES.register("spells.doom.minCooldownMultiplier", "DOOM minimum cooldown multiplier (50% cap)",
				defaults.spells.doom.minCooldownMultiplier, () -> get().spells.doom.minCooldownMultiplier);
		TUNABLES.register("spells.doom.maxPullSpeedPerPulse", "DOOM max pull speed added per pulse",
				defaults.spells.doom.maxPullSpeedPerPulse, () -> get().spells.doom.maxPullSpeedPerPulse);
		TUNABLES.register("spells.doom.vfxIntensity", "DOOM vortex visual density multiplier (visual only)",
				defaults.spells.doom.vfxIntensity, () -> get().spells.doom.vfxIntensity);
		TUNABLES.register("spells.doom.vfxPulseParticles", "DOOM base vortex particles per pulse (visual only)",
				defaults.spells.doom.vfxPulseParticles, () -> get().spells.doom.vfxPulseParticles);
		TUNABLES.register("spells.doom.maxPullTrailsPerPulse", "Max entity pull-trail FX packets per DOOM pulse",
				defaults.spells.doom.maxPullTrailsPerPulse, () -> get().spells.doom.maxPullTrailsPerPulse);
		TUNABLES.register("spells.bubble.manaCost", "Bubble base mana cost",
				defaults.spells.bubble.manaCost, () -> get().spells.bubble.manaCost);
		TUNABLES.register("spells.bubble.cooldownSeconds", "Bubble base cooldown (s)",
				defaults.spells.bubble.cooldownSeconds, () -> get().spells.bubble.cooldownSeconds);
		TUNABLES.register("spells.bubble.durationLevel1", "Bubble duration at level I (s)",
				defaults.spells.bubble.durationLevel1, () -> get().spells.bubble.durationLevel1);
		TUNABLES.register("spells.bubble.durationLevel2", "Bubble duration at level II (s)",
				defaults.spells.bubble.durationLevel2, () -> get().spells.bubble.durationLevel2);
		TUNABLES.register("spells.bubble.durationLevel3", "Bubble duration at level III (s)",
				defaults.spells.bubble.durationLevel3, () -> get().spells.bubble.durationLevel3);
		TUNABLES.register("spells.bubble.absorbPoolLevel1", "Bubble absorb HP pool at level I",
				defaults.spells.bubble.absorbPoolLevel1, () -> get().spells.bubble.absorbPoolLevel1);
		TUNABLES.register("spells.bubble.absorbPoolLevel2", "Bubble absorb HP pool at level II",
				defaults.spells.bubble.absorbPoolLevel2, () -> get().spells.bubble.absorbPoolLevel2);
		TUNABLES.register("spells.bubble.absorbPoolLevel3", "Bubble absorb HP pool at level III",
				defaults.spells.bubble.absorbPoolLevel3, () -> get().spells.bubble.absorbPoolLevel3);
		TUNABLES.register("spells.bubble.reflectRadius", "Bubble Level III projectile reflect radius (blocks)",
				defaults.spells.bubble.reflectRadius, () -> get().spells.bubble.reflectRadius);
		TUNABLES.register("spells.bubble.reflectCooldownTicks", "Bubble Level III per-projectile reflect cooldown (ticks)",
				defaults.spells.bubble.reflectCooldownTicks, () -> get().spells.bubble.reflectCooldownTicks);
		TUNABLES.register("spells.bubble.maxReflectionsPerProjectile", "Bubble Level III max reflections per projectile",
				defaults.spells.bubble.maxReflectionsPerProjectile, () -> get().spells.bubble.maxReflectionsPerProjectile);
		TUNABLES.register("spells.bubble.reflectSpeedMultiplier", "Bubble Level III reflected projectile speed multiplier",
				defaults.spells.bubble.reflectSpeedMultiplier, () -> get().spells.bubble.reflectSpeedMultiplier);
		TUNABLES.register("spells.bubble.visualScale", "3D flying Bubble shell visual scale multiplier",
				defaults.spells.bubble.visualScale, () -> get().spells.bubble.visualScale);
		TUNABLES.register("binding.initialPages", "Torn Pages required to bind a new page spell",
				defaults.binding.initialPages, () -> get().binding.initialPages);
		TUNABLES.register("binding.level2Pages", "Torn Pages required to upgrade a page spell to level II",
				defaults.binding.level2Pages, () -> get().binding.level2Pages);
		TUNABLES.register("binding.level2ManaDust", "Mana Dust required to upgrade a page spell to level II",
				defaults.binding.level2ManaDust, () -> get().binding.level2ManaDust);
		TUNABLES.register("binding.level3Pages", "Torn Pages required to upgrade a page spell to level III",
				defaults.binding.level3Pages, () -> get().binding.level3Pages);
		TUNABLES.register("binding.level3ManaDust", "Mana Dust required to upgrade a page spell to level III",
				defaults.binding.level3ManaDust, () -> get().binding.level3ManaDust);
		TUNABLES.register("binding.level3ArcaneCores", "Arcane Cores required to upgrade a page spell to level III",
				defaults.binding.level3ArcaneCores, () -> get().binding.level3ArcaneCores);
		TUNABLES.register("spells.levels.damageLevel2", "Level II damage multiplier",
				defaults.spells.levels.damageLevel2, () -> get().spells.levels.damageLevel2);
		TUNABLES.register("spells.levels.areaLevel2", "Level II area multiplier",
				defaults.spells.levels.areaLevel2, () -> get().spells.levels.areaLevel2);
		TUNABLES.register("spells.levels.manaLevel2", "Level II mana multiplier",
				defaults.spells.levels.manaLevel2, () -> get().spells.levels.manaLevel2);
		TUNABLES.register("spells.levels.cooldownLevel2", "Level II cooldown multiplier",
				defaults.spells.levels.cooldownLevel2, () -> get().spells.levels.cooldownLevel2);
		TUNABLES.register("spells.levels.damageLevel3", "Level III damage multiplier",
				defaults.spells.levels.damageLevel3, () -> get().spells.levels.damageLevel3);
		TUNABLES.register("spells.levels.areaLevel3", "Level III area multiplier",
				defaults.spells.levels.areaLevel3, () -> get().spells.levels.areaLevel3);
		TUNABLES.register("spells.levels.manaLevel3", "Level III mana multiplier",
				defaults.spells.levels.manaLevel3, () -> get().spells.levels.manaLevel3);
		TUNABLES.register("spells.levels.cooldownLevel3", "Level III cooldown multiplier",
				defaults.spells.levels.cooldownLevel3, () -> get().spells.levels.cooldownLevel3);
		TUNABLES.register("combat.damageMultiplierCap", "Hard cap on damage multiplier (x4)",
				defaults.combat.damageMultiplierCap, () -> get().combat.damageMultiplierCap);
		TUNABLES.register("combat.explosionPowerCap", "Hard cap on explosion power",
				defaults.combat.explosionPowerCap, () -> get().combat.explosionPowerCap);
		TUNABLES.register("combat.cooldownMultiplierFloor", "Lowest allowed cooldown multiplier (x0.5)",
				defaults.combat.cooldownMultiplierFloor, () -> get().combat.cooldownMultiplierFloor);
		TUNABLES.register("fusion.windowTicks", "Co-op fusion pairing window (server ticks; 20 = 1.0 s)",
				defaults.fusion.windowTicks, () -> get().fusion.windowTicks);
		TUNABLES.register("fusion.distanceBlocks", "Co-op fusion max distance between casters (blocks)",
				defaults.fusion.distanceBlocks, () -> get().fusion.distanceBlocks);
		TUNABLES.register("fusion.maxEffectiveLevel", "Co-op fusion maximum effective spell level (max VI)",
				defaults.fusion.maxEffectiveLevel, () -> get().fusion.maxEffectiveLevel);
		TUNABLES.register("fusion.damageLevel4", "Co-op fusion Level IV damage multiplier (capped at x4)",
				defaults.fusion.damageLevel4, () -> get().fusion.damageLevel4);
		TUNABLES.register("fusion.damageLevel5", "Co-op fusion Level V damage multiplier (capped at x4)",
				defaults.fusion.damageLevel5, () -> get().fusion.damageLevel5);
		TUNABLES.register("fusion.damageLevel6", "Co-op fusion Level VI damage multiplier (capped at x4)",
				defaults.fusion.damageLevel6, () -> get().fusion.damageLevel6);
		TUNABLES.register("fusion.areaLevel4", "Co-op fusion Level IV area/range multiplier",
				defaults.fusion.areaLevel4, () -> get().fusion.areaLevel4);
		TUNABLES.register("fusion.areaLevel5", "Co-op fusion Level V area/range multiplier",
				defaults.fusion.areaLevel5, () -> get().fusion.areaLevel5);
		TUNABLES.register("fusion.areaLevel6", "Co-op fusion Level VI area/range multiplier",
				defaults.fusion.areaLevel6, () -> get().fusion.areaLevel6);
		TUNABLES.register("fusion.explosionPowerLevel4", "Co-op fusion Level IV Creeper explosion power (cap 16)",
				defaults.fusion.explosionPowerLevel4, () -> get().fusion.explosionPowerLevel4);
		TUNABLES.register("fusion.explosionPowerLevel5", "Co-op fusion Level V Creeper explosion power (cap 16)",
				defaults.fusion.explosionPowerLevel5, () -> get().fusion.explosionPowerLevel5);
		TUNABLES.register("fusion.explosionPowerLevel6", "Co-op fusion Level VI Creeper explosion power (cap 16)",
				defaults.fusion.explosionPowerLevel6, () -> get().fusion.explosionPowerLevel6);
		TUNABLES.register("fusion.orbitAreaMultiplier", "Different-spell orbit area radius multiplier",
				defaults.fusion.orbitAreaMultiplier, () -> get().fusion.orbitAreaMultiplier);
		TUNABLES.register("fusion.orbitHelixRadius", "Different-spell orbit visual helix radius (blocks)",
				defaults.fusion.orbitHelixRadius, () -> get().fusion.orbitHelixRadius);
		TUNABLES.register("fusion.orbitSpinDegreesPerTick", "Different-spell orbit visual spin speed (deg/tick)",
				defaults.fusion.orbitSpinDegreesPerTick, () -> get().fusion.orbitSpinDegreesPerTick);
		TUNABLES.register("fusion.orbitFxDurationTicks", "Different-spell orbit helix trail duration (ticks)",
				defaults.fusion.orbitFxDurationTicks, () -> get().fusion.orbitFxDurationTicks);
		TUNABLES.register("fusion.maxPendingCasts", "Safety cap on pending co-op fusion casts",
				defaults.fusion.maxPendingCasts, () -> get().fusion.maxPendingCasts);
		TUNABLES.register("fusion.maxActiveOrbits", "Safety cap on active different-spell orbit FX pairs",
				defaults.fusion.maxActiveOrbits, () -> get().fusion.maxActiveOrbits);
		TUNABLES.register("fx.particleBudgetLevel1", "Particle budget per cast at spell level I",
				defaults.fx.particleBudgetLevel1, () -> get().fx.particleBudgetLevel1);
		TUNABLES.register("fx.particleBudgetLevel3", "Particle budget per cast at spell level III",
				defaults.fx.particleBudgetLevel3, () -> get().fx.particleBudgetLevel3);
		TUNABLES.register("fx.particleSize", "Global spell particle size multiplier",
				defaults.fx.particleSize, () -> get().fx.particleSize);
		TUNABLES.register("fx.fireballScale", "Visible Fire Ball core orb scale multiplier",
				defaults.fx.fireballScale, () -> get().fx.fireballScale);
		TUNABLES.register("fx.fireballLevel3CoreScale", "Visual-only scale multiplier for Level III Fire Ball core orb",
				defaults.fx.fireballLevel3CoreScale, () -> get().fx.fireballLevel3CoreScale);
		TUNABLES.register("spells.fireBall.manaCostLevel3", "Fire Ball Level III mana cost override (-1 = global)",
				defaults.spells.fireBall.manaCostLevel3, () -> get().spells.fireBall.manaCostLevel3);
		TUNABLES.register("spells.thunderbolt.damageMultLevel2", "Thunderbolt Level II damage multiplier override (-1 = global)",
				defaults.spells.thunderbolt.damageMultLevel2, () -> get().spells.thunderbolt.damageMultLevel2);
		TUNABLES.register("spells.thunderbolt.damageMultLevel3", "Thunderbolt Level III damage multiplier override (-1 = global)",
				defaults.spells.thunderbolt.damageMultLevel3, () -> get().spells.thunderbolt.damageMultLevel3);
		TUNABLES.register("spells.darkBlast.manaCostLevel2", "Dark Blast Level II mana cost override (-1 = global)",
				defaults.spells.darkBlast.manaCostLevel2, () -> get().spells.darkBlast.manaCostLevel2);
		TUNABLES.register("spells.darkBlast.manaCostLevel3", "Dark Blast Level III mana cost override (-1 = global)",
				defaults.spells.darkBlast.manaCostLevel3, () -> get().spells.darkBlast.manaCostLevel3);
		TUNABLES.register("spells.divineLight.manaCostLevel2", "Divine Light Level II mana cost override (-1 = global)",
				defaults.spells.divineLight.manaCostLevel2, () -> get().spells.divineLight.manaCostLevel2);
		TUNABLES.register("spells.divineLight.manaCostLevel3", "Divine Light Level III mana cost override (-1 = global)",
				defaults.spells.divineLight.manaCostLevel3, () -> get().spells.divineLight.manaCostLevel3);
		TUNABLES.register("spells.doom.manaCostLevel2", "DOOM Level II mana cost override (-1 = global)",
				defaults.spells.doom.manaCostLevel2, () -> get().spells.doom.manaCostLevel2);
		TUNABLES.register("spells.doom.manaCostLevel3", "DOOM Level III mana cost override (-1 = global)",
				defaults.spells.doom.manaCostLevel3, () -> get().spells.doom.manaCostLevel3);
		TUNABLES.register("fx.projectileLightLevel", "Flying Fire Ball dynamic light level (0..15, air only)",
				defaults.fx.projectileLightLevel, () -> get().fx.projectileLightLevel);
		TUNABLES.register("fx.projectileLightCap", "Max active projectile dynamic light blocks",
				defaults.fx.projectileLightCap, () -> get().fx.projectileLightCap);
		TUNABLES.register("fx.explosionShakeMaxDistance", "Max distance (blocks) for explosion screen shake",
				defaults.fx.explosionShakeMaxDistance, () -> get().fx.explosionShakeMaxDistance);
		TUNABLES.register("fx.book.forward", "Spell Book distance in front of the eye (blocks)",
				defaults.fx.book.forward, () -> get().fx.book.forward);
		TUNABLES.register("fx.book.right", "Spell Book offset to the right (blocks)",
				defaults.fx.book.right, () -> get().fx.book.right);
		TUNABLES.register("fx.book.down", "Spell Book offset below the eye (blocks)",
				defaults.fx.book.down, () -> get().fx.book.down);
		TUNABLES.register("fx.book.hoverHeight", "Spell Book extra hover height (blocks)",
				defaults.fx.book.hoverHeight, () -> get().fx.book.hoverHeight);
		TUNABLES.register("fx.book.tiltDegrees", "Spell Book tilt toward the player (degrees)",
				defaults.fx.book.tiltDegrees, () -> get().fx.book.tiltDegrees);
		TUNABLES.register("fx.book.bobAmplitude", "Spell Book bob amplitude (blocks)",
				defaults.fx.book.bobAmplitude, () -> get().fx.book.bobAmplitude);
		TUNABLES.register("fx.book.bobPeriodSeconds", "Spell Book bob period (seconds)",
				defaults.fx.book.bobPeriodSeconds, () -> get().fx.book.bobPeriodSeconds);
		TUNABLES.register("fx.book.scale", "Spell Book model scale",
				defaults.fx.book.scale, () -> get().fx.book.scale);
		TUNABLES.register("fx.book.swayFactor", "Spell Book turn with camera (0 = none)",
				defaults.fx.book.swayFactor, () -> get().fx.book.swayFactor);
		TUNABLES.register("fx.book.handScale", "First-person hand scale",
				defaults.fx.book.handScale, () -> get().fx.book.handScale);
		TUNABLES.register("fx.book.handX", "Hand offset right (blocks)",
				defaults.fx.book.handX, () -> get().fx.book.handX);
		TUNABLES.register("fx.book.handY", "Hand offset up (blocks)",
				defaults.fx.book.handY, () -> get().fx.book.handY);
		TUNABLES.register("fx.book.handZ", "Hand offset forward (blocks)",
				defaults.fx.book.handZ, () -> get().fx.book.handZ);
		TUNABLES.register("fx.book.handHoldX", "Hand hold point X (arm coords)",
				defaults.fx.book.handHoldX, () -> get().fx.book.handHoldX);
		TUNABLES.register("fx.book.handHoldY", "Hand hold point Y (arm coords)",
				defaults.fx.book.handHoldY, () -> get().fx.book.handHoldY);
		TUNABLES.register("fx.book.handHoldZ", "Hand hold point Z (arm coords)",
				defaults.fx.book.handHoldZ, () -> get().fx.book.handHoldZ);
		TUNABLES.register("fx.book.yawFollow", "Book and hand follow camera yaw (0..1)",
				defaults.fx.book.yawFollow, () -> get().fx.book.yawFollow);
		TUNABLES.register("fx.book.pitchFollow", "Book and hand follow camera pitch (0..1)",
				defaults.fx.book.pitchFollow, () -> get().fx.book.pitchFollow);
		TUNABLES.register("fx.book.handRotX", "Hand rotation X (degrees)",
				defaults.fx.book.handRotX, () -> get().fx.book.handRotX);
		TUNABLES.register("fx.book.handRotY", "Hand rotation Y (degrees)",
				defaults.fx.book.handRotY, () -> get().fx.book.handRotY);
		TUNABLES.register("fx.book.handRotZ", "Hand rotation Z (degrees)",
				defaults.fx.book.handRotZ, () -> get().fx.book.handRotZ);
		TUNABLES.register("fx.book.swaySmoothSeconds", "Book turn spring time (seconds)",
				defaults.fx.book.swaySmoothSeconds, () -> get().fx.book.swaySmoothSeconds);
		TUNABLES.register("fx.book.handSpinOn", "Hand spin on (1) or off (0)",
				defaults.fx.book.handSpinOn, () -> get().fx.book.handSpinOn);
		TUNABLES.register("fx.book.handSpinMode", "Hand spin mode (0 oscillate, 1 continuous)",
				defaults.fx.book.handSpinMode, () -> get().fx.book.handSpinMode);
		TUNABLES.register("fx.book.handSpinDegrees", "Hand spin amplitude (degrees, mode 0)",
				defaults.fx.book.handSpinDegrees, () -> get().fx.book.handSpinDegrees);
		TUNABLES.register("fx.book.handSpinPeriodSeconds", "Hand spin period (seconds)",
				defaults.fx.book.handSpinPeriodSeconds, () -> get().fx.book.handSpinPeriodSeconds);
		TUNABLES.register("fx.book.handSpinAxis", "Hand spin axis (0 X, 1 Y, 2 Z; book local)",
				defaults.fx.book.handSpinAxis, () -> get().fx.book.handSpinAxis);
		TUNABLES.register("fx.book.handSpinEase", "Hand spin ease (0 sine, 1 smoothstep)",
				defaults.fx.book.handSpinEase, () -> get().fx.book.handSpinEase);
		TUNABLES.register("fx.book.swayMaxDegrees", "Book turn maximum (degrees)",
				defaults.fx.book.swayMaxDegrees, () -> get().fx.book.swayMaxDegrees);
		TUNABLES.register("fx.tempBlockCapPerCast", "Max temporary blocks placed by one cast (spec 06 🔧 2000)",
				defaults.fx.tempBlockCapPerCast, () -> get().fx.tempBlockCapPerCast);
		TUNABLES.register("chat.throttleMillis", "Min time between identical chat messages per player",
				defaults.chat.throttleMillis, () -> get().chat.throttleMillis);
		TUNABLES.register("voice.debounceMillis", "Same keyword accepted once per this many ms (proposal)",
				defaults.voice.debounceMillis, () -> get().voice.debounceMillis);
		TUNABLES.register("voice.vadThreshold", "Silero VAD speech threshold (proposal)",
				defaults.voice.vadThreshold, () -> get().voice.vadThreshold);
		TUNABLES.register("voice.vadHangoverMillis", "Listen this long after the last speech frame, ms (proposal)",
				defaults.voice.vadHangoverMillis, () -> get().voice.vadHangoverMillis);
		TUNABLES.register("voice.vadPreRollMillis", "Audio kept from before speech was detected, ms",
				defaults.voice.vadPreRollMillis, () -> get().voice.vadPreRollMillis);
		TUNABLES.register("voice.serverMinIntervalMillis", "Server: min ms between voice packets per player (proposal)",
				defaults.voice.serverMinIntervalMillis, () -> get().voice.serverMinIntervalMillis);
		TUNABLES.register("voice.inputGain", "Microphone base input gain before soft-clipping (0.25..4.0)",
				defaults.voice.inputGain, () -> get().voice.inputGain);
		TUNABLES.register("voice.autoNormalize", "Enable noise-floor-gated auto-normalization for weak microphones",
				defaults.voice.autoNormalize, () -> get().voice.autoNormalize);
		TUNABLES.register("voice.maxAutoGain", "Hard upper bound on automatic mic gain boost (1.0..8.0)",
				defaults.voice.maxAutoGain, () -> get().voice.maxAutoGain);
		TUNABLES.register("voice.noiseFloorRms", "Minimum RMS before auto-normalization boosts signal",
				defaults.voice.noiseFloorRms, () -> get().voice.noiseFloorRms);
		TUNABLES.register("voice.normalizeTargetPeak", "Target peak amplitude during mic auto-normalization",
				defaults.voice.normalizeTargetPeak, () -> get().voice.normalizeTargetPeak);
		TUNABLES.register("voice.normalizeTargetRms", "Target speech RMS during mic auto-normalization",
				defaults.voice.normalizeTargetRms, () -> get().voice.normalizeTargetRms);
		TUNABLES.register("voice.removeDcOffset", "Remove per-chunk DC offset before VAD and keyword spotting",
				defaults.voice.removeDcOffset, () -> get().voice.removeDcOffset);
		TUNABLES.register("voice.holeWindowSeconds", "Seconds after 'worm' in which 'hole' must follow",
				defaults.voice.holeWindowSeconds, () -> get().voice.holeWindowSeconds);
		for (String spellId : defaults.voice.spells.keySet()) {
			MageArenaConfig.SpellKeyword d = defaults.voice.spells.get(spellId);
			TUNABLES.register("voice.spells." + spellId + ".boost", "Keyword boost for " + spellId + " (proposal)",
					d.boost, () -> spellOr(spellId, d).boost);
			TUNABLES.register("voice.spells." + spellId + ".threshold", "Keyword threshold for " + spellId + " (proposal)",
					d.threshold, () -> spellOr(spellId, d).threshold);
		}
		TUNABLES.register("world.flagFirstMinDistance", "Min distance from spawn to Flag 1 (blocks)",
				defaults.world.flagFirstMinDistance, () -> get().world.flagFirstMinDistance);
		TUNABLES.register("world.flagFirstMaxDistance", "Max distance from spawn to Flag 1 (blocks)",
				defaults.world.flagFirstMaxDistance, () -> get().world.flagFirstMaxDistance);
		TUNABLES.register("world.flagSpacing", "Target spacing between consecutive flags (blocks)",
				defaults.world.flagSpacing, () -> get().world.flagSpacing);
		TUNABLES.register("world.flagSpacingVariance", "Seeded jitter on flag spacing (blocks)",
				defaults.world.flagSpacingVariance, () -> get().world.flagSpacingVariance);
		TUNABLES.register("world.netherFlagCount", "Number of flags placed in the Nether (1 or 2)",
				defaults.world.netherFlagCount, () -> get().world.netherFlagCount);
		TUNABLES.register("world.netherFlagMinDistance", "Min distance from Nether origin to a Nether flag (blocks)",
				defaults.world.netherFlagMinDistance, () -> get().world.netherFlagMinDistance);
		TUNABLES.register("world.netherFlagMaxDistance", "Max distance from Nether origin to a Nether flag (blocks)",
				defaults.world.netherFlagMaxDistance, () -> get().world.netherFlagMaxDistance);
		TUNABLES.register("world.biomeSearchRadius", "Biome suitability search radius around target (blocks)",
				defaults.world.biomeSearchRadius, () -> get().world.biomeSearchRadius);
		TUNABLES.register("world.biomeSearchStep", "Biome suitability horizontal search step (blocks)",
				defaults.world.biomeSearchStep, () -> get().world.biomeSearchStep);
		TUNABLES.register("world.dungeonResetMinutes", "Minutes an empty non-cleared dungeon waits before resetting",
				defaults.world.dungeonResetMinutes, () -> get().world.dungeonResetMinutes);
		TUNABLES.register("world.maxBlocksPerPlacementTick", "Max blocks placed per tick by the placement scheduler",
				defaults.world.maxBlocksPerPlacementTick, () -> get().world.maxBlocksPerPlacementTick);
		TUNABLES.register("world.placementTimeBudgetMillis", "Elapsed-time budget for placement work per tick (ms)",
				defaults.world.placementTimeBudgetMillis, () -> get().world.placementTimeBudgetMillis);
		TUNABLES.register("world.naturalPlanMaxOperationsPerTick", "Max foundation steps per natural-plan tick",
				defaults.world.naturalPlanMaxOperationsPerTick, () -> get().world.naturalPlanMaxOperationsPerTick);
		TUNABLES.register("world.naturalPlanTimeBudgetMillis", "Elapsed-time budget for natural-plan foundation work (ms)",
				defaults.world.naturalPlanTimeBudgetMillis, () -> get().world.naturalPlanTimeBudgetMillis);
		TUNABLES.register("world.flagRiseTicks", "Duration of Flag Altar rising animation (ticks)",
				defaults.world.flagRiseTicks, () -> get().world.flagRiseTicks);
		TUNABLES.register("world.dungeonDetectRadius", "Radius around dungeon center for player presence checks (blocks)",
				defaults.world.dungeonDetectRadius, () -> get().world.dungeonDetectRadius);
		TUNABLES.register("world.bossDefaultHpMultiplier", "Global multiplier for dungeon boss max HP",
				defaults.world.bossDefaultHpMultiplier, () -> get().world.bossDefaultHpMultiplier);

		TUNABLES.register("items.materials.magicOreMinDust", "Minimum Mana Dust dropped per Magic Ore",
				defaults.items.materials.magicOreMinDust, () -> get().items.materials.magicOreMinDust);
		TUNABLES.register("items.materials.magicOreMaxDust", "Maximum Mana Dust dropped per Magic Ore",
				defaults.items.materials.magicOreMaxDust, () -> get().items.materials.magicOreMaxDust);
		TUNABLES.register("items.materials.dungeonChestManaDust", "Additional Mana Dust in Dungeon Chest claims (on top of the guaranteed dust)",
				defaults.items.materials.dungeonChestManaDust, () -> get().items.materials.dungeonChestManaDust);
		TUNABLES.register("items.materials.frogToadDropChance", "Chance a vanilla frog drops a Toad (0..1)",
				defaults.items.materials.frogToadDropChance, () -> get().items.materials.frogToadDropChance);
		TUNABLES.register("items.materials.magicOreVeinSize", "Deepslate Magic Ore vein size",
				defaults.items.materials.magicOreVeinSize, () -> get().items.materials.magicOreVeinSize);
		TUNABLES.register("items.materials.magicOreVeinsPerChunk", "Deepslate Magic Ore attempts per chunk",
				defaults.items.materials.magicOreVeinsPerChunk, () -> get().items.materials.magicOreVeinsPerChunk);
		TUNABLES.register("items.materials.magicOreBiomeBonusVeins", "Biome-specific bonus Magic Ore attempts per chunk",
				defaults.items.materials.magicOreBiomeBonusVeins, () -> get().items.materials.magicOreBiomeBonusVeins);
		TUNABLES.register("items.materials.magicOreMinY", "Magic Ore minimum worldgen Y",
				defaults.items.materials.magicOreMinY, () -> get().items.materials.magicOreMinY);
		TUNABLES.register("items.materials.magicOreMaxY", "Magic Ore maximum worldgen Y",
				defaults.items.materials.magicOreMaxY, () -> get().items.materials.magicOreMaxY);
		TUNABLES.register("items.compasses.flagCompassChestChance", "Chance of a Flag Compass in eligible vanilla chests",
				defaults.items.compasses.flagCompassChestChance, () -> get().items.compasses.flagCompassChestChance);
		TUNABLES.register("items.compasses.netherFlagCompassChestChance", "Rare chance of a Nether Flag Compass in Nether chests",
				defaults.items.compasses.netherFlagCompassChestChance, () -> get().items.compasses.netherFlagCompassChestChance);

		TUNABLES.register("items.npcs.manaDustEmeralds", "Arcane Wizard Mana Dust price in emeralds",
				defaults.items.npcs.manaDustEmeralds, () -> get().items.npcs.manaDustEmeralds);
		TUNABLES.register("items.npcs.manaDustDailyStock", "Mana Dust uses per Arcane Wizard per in-game day",
				defaults.items.npcs.manaDustDailyStock, () -> get().items.npcs.manaDustDailyStock);
		TUNABLES.register("items.npcs.bookEmeralds", "Arcane Wizard Book price in emeralds",
				defaults.items.npcs.bookEmeralds, () -> get().items.npcs.bookEmeralds);
		TUNABLES.register("items.npcs.paperEmeralds", "Arcane Wizard Paper price in emeralds",
				defaults.items.npcs.paperEmeralds, () -> get().items.npcs.paperEmeralds);
		TUNABLES.register("items.npcs.emptySoupBowlEmeralds", "Soup Sweetie Empty Soup Bowl price in emeralds",
				defaults.items.npcs.emptySoupBowlEmeralds, () -> get().items.npcs.emptySoupBowlEmeralds);
		TUNABLES.register("items.npcs.logSoupEmeralds", "Soup Sweetie Log Soup price in emeralds",
				defaults.items.npcs.logSoupEmeralds, () -> get().items.npcs.logSoupEmeralds);
		TUNABLES.register("items.npcs.rockSoupEmeralds", "Soup Sweetie Rock Soup price in emeralds",
				defaults.items.npcs.rockSoupEmeralds, () -> get().items.npcs.rockSoupEmeralds);
		TUNABLES.register("items.npcs.crystalSoupEmeralds", "Soup Sweetie Crystal Soup price in emeralds",
				defaults.items.npcs.crystalSoupEmeralds, () -> get().items.npcs.crystalSoupEmeralds);
		TUNABLES.register("items.npcs.mushroomSoupEmeralds", "Soup Sweetie Mushroom Soup price in emeralds",
				defaults.items.npcs.mushroomSoupEmeralds, () -> get().items.npcs.mushroomSoupEmeralds);
		TUNABLES.register("items.npcs.frogSoupEmeralds", "Soup Sweetie Frog Soup price in emeralds",
				defaults.items.npcs.frogSoupEmeralds, () -> get().items.npcs.frogSoupEmeralds);
		TUNABLES.register("items.npcs.flagCompassEmeralds", "Gnome replacement Flag Compass price in emeralds",
				defaults.items.npcs.flagCompassEmeralds, () -> get().items.npcs.flagCompassEmeralds);
		TUNABLES.register("items.npcs.gnomeCooldownSeconds", "Per-player Gnome random-trade cooldown in seconds",
				defaults.items.npcs.gnomeCooldownSeconds, () -> get().items.npcs.gnomeCooldownSeconds);
		TUNABLES.register("items.npcs.gnomePityTrades", "Completed trades before guaranteed missing-page pity",
				defaults.items.npcs.gnomePityTrades, () -> get().items.npcs.gnomePityTrades);
		TUNABLES.register("items.npcs.gnomePageChance", "Chance a Gnome random trade awards a Torn Page instead of a resource",
				defaults.items.npcs.gnomePageChance, () -> get().items.npcs.gnomePageChance);
		TUNABLES.register("items.npcs.gnomeNaturalSpawnWeight", "Gnome Peddler natural spawn weight (0 disables spawning)",
				defaults.items.npcs.gnomeNaturalSpawnWeight, () -> get().items.npcs.gnomeNaturalSpawnWeight);
		TUNABLES.register("items.npcs.gnomeNaturalSpawnMinGroup", "Minimum natural Gnome Peddler group size",
				defaults.items.npcs.gnomeNaturalSpawnMinGroup, () -> get().items.npcs.gnomeNaturalSpawnMinGroup);
		TUNABLES.register("items.npcs.gnomeNaturalSpawnMaxGroup", "Maximum natural Gnome Peddler group size",
				defaults.items.npcs.gnomeNaturalSpawnMaxGroup, () -> get().items.npcs.gnomeNaturalSpawnMaxGroup);
		TUNABLES.register("items.npcs.gnomeNaturalSpawnAttemptsPerChunk", "Gnome Peddler spawn attempts per chunk",
				defaults.items.npcs.gnomeNaturalSpawnAttemptsPerChunk, () -> get().items.npcs.gnomeNaturalSpawnAttemptsPerChunk);

		TUNABLES.register("items.fruits.costLevel2", "Matching Spell Essence Fruit for Level I->II",
				defaults.items.fruits.costLevel2, () -> get().items.fruits.costLevel2);
		TUNABLES.register("items.fruits.costLevel3", "Matching Spell Essence Fruit for Level II->III",
				defaults.items.fruits.costLevel3, () -> get().items.fruits.costLevel3);
		TUNABLES.register("items.fruits.cropGrowthChance", "Unfertilized fruit crop growth chance per random tick",
				defaults.items.fruits.cropGrowthChance, () -> get().items.fruits.cropGrowthChance);
		TUNABLES.register("items.fruits.manaDustGrowthSteps", "Growth stages gained per Mana Dust fertilization",
				defaults.items.fruits.manaDustGrowthSteps, () -> get().items.fruits.manaDustGrowthSteps);
		TUNABLES.register("items.fruits.manaDustPerFertilize", "Mana Dust consumed per crop fertilization",
				defaults.items.fruits.manaDustPerFertilize, () -> get().items.fruits.manaDustPerFertilize);
		TUNABLES.register("items.fruits.eatCooldownTicks", "Fruit eating cooldown ticks",
				defaults.items.fruits.eatCooldownTicks, () -> get().items.fruits.eatCooldownTicks);
		TUNABLES.register("items.fruits.eatConsumeSeconds", "Fruit eat animation seconds before upgrade applies",
				defaults.items.fruits.eatConsumeSeconds, () -> get().items.fruits.eatConsumeSeconds);

		TUNABLES.register("items.soups.durationSeconds", "Soup buff duration in seconds (600..900)",
				defaults.items.soups.durationSeconds, () -> get().items.soups.durationSeconds);
		TUNABLES.register("items.soups.maxStacks", "Max stacks per soup type (cap 3)",
				defaults.items.soups.maxStacks, () -> get().items.soups.maxStacks);
		TUNABLES.register("items.soups.logSoupHealthPerStack", "Log Soup extra max HP per stack",
				defaults.items.soups.logSoupHealthPerStack, () -> get().items.soups.logSoupHealthPerStack);
		TUNABLES.register("items.soups.rockSoupDamageBonusPerStack", "Rock Soup Fire Ball & Dark Blast bonus per stack",
				defaults.items.soups.rockSoupDamageBonusPerStack, () -> get().items.soups.rockSoupDamageBonusPerStack);
		TUNABLES.register("items.soups.crystalSoupRegenBonusPerStack", "Crystal Soup mana regen bonus per stack",
				defaults.items.soups.crystalSoupRegenBonusPerStack, () -> get().items.soups.crystalSoupRegenBonusPerStack);
		TUNABLES.register("items.soups.crystalSoupSpeedAmplifier", "Crystal Soup Speed effect amplifier",
				defaults.items.soups.crystalSoupSpeedAmplifier, () -> get().items.soups.crystalSoupSpeedAmplifier);
		TUNABLES.register("items.soups.mushroomSoupJumpAmplifier", "Mushroom Soup Jump Boost amplifier",
				defaults.items.soups.mushroomSoupJumpAmplifier, () -> get().items.soups.mushroomSoupJumpAmplifier);
		TUNABLES.register("items.soups.frogSoupRange", "Frog Soup empty-hand tongue strike range (blocks)",
				defaults.items.soups.frogSoupRange, () -> get().items.soups.frogSoupRange);
		TUNABLES.register("items.soups.frogSoupCooldownSeconds", "Frog Soup empty-hand tongue strike cooldown (s)",
				defaults.items.soups.frogSoupCooldownSeconds, () -> get().items.soups.frogSoupCooldownSeconds);

		TUNABLES.register("items.tools.excaliburAttackDamage", "Excalibur melee bonus damage (below diamond)",
				defaults.items.tools.excaliburAttackDamage, () -> get().items.tools.excaliburAttackDamage);
		TUNABLES.register("items.tools.excaliburDurability", "Excalibur durability (below diamond)",
				defaults.items.tools.excaliburDurability, () -> get().items.tools.excaliburDurability);
		TUNABLES.register("items.tools.excaliburUndeadBonus", "Excalibur bonus damage against undead",
				defaults.items.tools.excaliburUndeadBonus, () -> get().items.tools.excaliburUndeadBonus);
		TUNABLES.register("items.tools.walkingStickDurability", "Walking Stick durability",
				defaults.items.tools.walkingStickDurability, () -> get().items.tools.walkingStickDurability);
		TUNABLES.register("items.tools.walkingStickSpeedBonus", "Walking Stick movement speed bonus",
				defaults.items.tools.walkingStickSpeedBonus, () -> get().items.tools.walkingStickSpeedBonus);
		TUNABLES.register("items.tools.walkingStickAttackDamage", "Walking Stick melee bonus damage",
				defaults.items.tools.walkingStickAttackDamage, () -> get().items.tools.walkingStickAttackDamage);
		TUNABLES.register("items.tools.fungalStickDurability", "Fungal Walking Stick durability",
				defaults.items.tools.fungalStickDurability, () -> get().items.tools.fungalStickDurability);
		TUNABLES.register("items.tools.fungalStickSpeedBonus", "Fungal Walking Stick movement speed bonus",
				defaults.items.tools.fungalStickSpeedBonus, () -> get().items.tools.fungalStickSpeedBonus);
		TUNABLES.register("items.tools.fungalStickAttackDamage", "Fungal Walking Stick melee bonus damage",
				defaults.items.tools.fungalStickAttackDamage, () -> get().items.tools.fungalStickAttackDamage);
		TUNABLES.register("items.tools.fungalStickSlowTicks", "Fungal Walking Stick spore slow duration (ticks)",
				defaults.items.tools.fungalStickSlowTicks, () -> get().items.tools.fungalStickSlowTicks);
		TUNABLES.register("items.tools.boingerDurability", "Boinger durability",
				defaults.items.tools.boingerDurability, () -> get().items.tools.boingerDurability);
		TUNABLES.register("items.tools.boingerKnockback", "Boinger horizontal knockback strength",
				defaults.items.tools.boingerKnockback, () -> get().items.tools.boingerKnockback);
		TUNABLES.register("items.tools.boingerUpwardBoost", "Boinger vertical launch velocity",
				defaults.items.tools.boingerUpwardBoost, () -> get().items.tools.boingerUpwardBoost);
		TUNABLES.register("items.tools.boingerCooldownSeconds", "Boinger cooldown (s)",
				defaults.items.tools.boingerCooldownSeconds, () -> get().items.tools.boingerCooldownSeconds);
		TUNABLES.register("items.tools.rayOfShrinkDurability", "Ray of Shrink durability",
				defaults.items.tools.rayOfShrinkDurability, () -> get().items.tools.rayOfShrinkDurability);
		TUNABLES.register("items.tools.rayOfShrinkRange", "Ray of Shrink range (blocks)",
				defaults.items.tools.rayOfShrinkRange, () -> get().items.tools.rayOfShrinkRange);
		TUNABLES.register("items.tools.rayOfShrinkScale", "Ray of Shrink target scale multiplier",
				defaults.items.tools.rayOfShrinkScale, () -> get().items.tools.rayOfShrinkScale);
		TUNABLES.register("items.tools.rayOfShrinkDurationSeconds", "Ray of Shrink duration (s)",
				defaults.items.tools.rayOfShrinkDurationSeconds, () -> get().items.tools.rayOfShrinkDurationSeconds);
		TUNABLES.register("items.tools.rayOfShrinkCooldownSeconds", "Ray of Shrink cooldown (s)",
				defaults.items.tools.rayOfShrinkCooldownSeconds, () -> get().items.tools.rayOfShrinkCooldownSeconds);
		TUNABLES.register("items.tools.levitatorDurability", "Levitator durability",
				defaults.items.tools.levitatorDurability, () -> get().items.tools.levitatorDurability);
		TUNABLES.register("items.tools.levitatorRange", "Levitator range cap (blocks)",
				defaults.items.tools.levitatorRange, () -> get().items.tools.levitatorRange);
		TUNABLES.register("items.tools.levitatorDurationSeconds", "Levitator duration (s)",
				defaults.items.tools.levitatorDurationSeconds, () -> get().items.tools.levitatorDurationSeconds);
		TUNABLES.register("items.tools.levitatorAmplifier", "Levitator effect amplifier",
				defaults.items.tools.levitatorAmplifier, () -> get().items.tools.levitatorAmplifier);
		TUNABLES.register("items.tools.levitatorCooldownSeconds", "Levitator cooldown (s)",
				defaults.items.tools.levitatorCooldownSeconds, () -> get().items.tools.levitatorCooldownSeconds);
		TUNABLES.register("items.tools.throwingStoneRange", "Throwing Stone max range (blocks)",
				defaults.items.tools.throwingStoneRange, () -> get().items.tools.throwingStoneRange);
		TUNABLES.register("items.tools.throwingStoneSpeed", "Throwing Stone speed (blocks/tick)",
				defaults.items.tools.throwingStoneSpeed, () -> get().items.tools.throwingStoneSpeed);
		TUNABLES.register("items.tools.throwingStoneInterceptRadius", "Throwing Stone Magic Missile intercept radius",
				defaults.items.tools.throwingStoneInterceptRadius, () -> get().items.tools.throwingStoneInterceptRadius);
		TUNABLES.register("items.tools.throwingStoneDamage", "Throwing Stone impact damage",
				defaults.items.tools.throwingStoneDamage, () -> get().items.tools.throwingStoneDamage);
		TUNABLES.register("items.tools.throwingStoneLifetimeTicks", "Throwing Stone max lifetime (ticks)",
				defaults.items.tools.throwingStoneLifetimeTicks, () -> get().items.tools.throwingStoneLifetimeTicks);
		TUNABLES.register("items.tools.throwingStoneCooldownSeconds", "Throwing Stone cooldown (s)",
				defaults.items.tools.throwingStoneCooldownSeconds, () -> get().items.tools.throwingStoneCooldownSeconds);
		TUNABLES.register("items.tools.brambleSpikesDurationSeconds", "Bramble Spikes duration (s)",
				defaults.items.tools.brambleSpikesDurationSeconds, () -> get().items.tools.brambleSpikesDurationSeconds);
		TUNABLES.register("items.tools.brambleSpikesRadius", "Bramble Spikes hazard radius (blocks)",
				defaults.items.tools.brambleSpikesRadius, () -> get().items.tools.brambleSpikesRadius);
		TUNABLES.register("items.tools.brambleSpikesDamage", "Bramble Spikes damage per pulse",
				defaults.items.tools.brambleSpikesDamage, () -> get().items.tools.brambleSpikesDamage);
		TUNABLES.register("items.tools.brambleSpikesDamageIntervalTicks", "Bramble Spikes pulse interval (ticks)",
				defaults.items.tools.brambleSpikesDamageIntervalTicks, () -> get().items.tools.brambleSpikesDamageIntervalTicks);
		TUNABLES.register("items.tools.brambleSpikesSlowTicks", "Bramble Spikes slowness ticks",
				defaults.items.tools.brambleSpikesSlowTicks, () -> get().items.tools.brambleSpikesSlowTicks);
		TUNABLES.register("items.tools.maxActiveBrambles", "Max active Bramble Spikes hazards server-wide",
				defaults.items.tools.maxActiveBrambles, () -> get().items.tools.maxActiveBrambles);
		TUNABLES.register("items.tools.sporeFrogRadius", "Spore Frog smoke cloud radius (blocks)",
				defaults.items.tools.sporeFrogRadius, () -> get().items.tools.sporeFrogRadius);
		TUNABLES.register("items.tools.sporeFrogDurationSeconds", "Spore Frog smoke cloud duration (s)",
				defaults.items.tools.sporeFrogDurationSeconds, () -> get().items.tools.sporeFrogDurationSeconds);
		TUNABLES.register("items.tools.sporeFrogBlindSeconds", "Spore Frog Blindness duration (s)",
				defaults.items.tools.sporeFrogBlindSeconds, () -> get().items.tools.sporeFrogBlindSeconds);
		TUNABLES.register("items.tools.sporeFrogNauseaSeconds", "Spore Frog Nausea duration (s)",
				defaults.items.tools.sporeFrogNauseaSeconds, () -> get().items.tools.sporeFrogNauseaSeconds);
		TUNABLES.register("items.tools.sporeFrogParticleBudget", "Spore Frog max particles per burst",
				defaults.items.tools.sporeFrogParticleBudget, () -> get().items.tools.sporeFrogParticleBudget);
		TUNABLES.register("items.tools.frogBalloonDurability", "Frog Balloon durability",
				defaults.items.tools.frogBalloonDurability, () -> get().items.tools.frogBalloonDurability);
		TUNABLES.register("items.tools.frogBalloonUpwardVelocity", "Frog Balloon capped upward launch velocity",
				defaults.items.tools.frogBalloonUpwardVelocity, () -> get().items.tools.frogBalloonUpwardVelocity);
		TUNABLES.register("items.tools.frogBalloonSlowFallSeconds", "Frog Balloon Slow Falling glide duration (s)",
				defaults.items.tools.frogBalloonSlowFallSeconds, () -> get().items.tools.frogBalloonSlowFallSeconds);
		TUNABLES.register("items.tools.frogBalloonCooldownSeconds", "Frog Balloon cooldown (s)",
				defaults.items.tools.frogBalloonCooldownSeconds, () -> get().items.tools.frogBalloonCooldownSeconds);

		TUNABLES.register("armor.manaPerRank", "Max mana bonus per Arcane Rank point",
				defaults.armor.manaPerRank, () -> get().armor.manaPerRank);
		TUNABLES.register("armor.maxManaBonus", "Maximum total max mana bonus from Arcane Armor",
				defaults.armor.maxManaBonus, () -> get().armor.maxManaBonus);
		TUNABLES.register("armor.damageBonusPerRank", "Spell damage bonus fraction per Arcane Rank point",
				defaults.armor.damageBonusPerRank, () -> get().armor.damageBonusPerRank);
		TUNABLES.register("armor.maxDamageBonus", "Maximum spell damage bonus fraction from Arcane Armor",
				defaults.armor.maxDamageBonus, () -> get().armor.maxDamageBonus);
		TUNABLES.register("armor.areaBonusPerRank", "Spell area bonus fraction per Arcane Rank point",
				defaults.armor.areaBonusPerRank, () -> get().armor.areaBonusPerRank);
		TUNABLES.register("armor.maxAreaBonus", "Maximum spell area bonus fraction from Arcane Armor",
				defaults.armor.maxAreaBonus, () -> get().armor.maxAreaBonus);
		TUNABLES.register("armor.auraIntervalTicks", "Ticks between Arcane Armor glow aura particle bursts",
				defaults.armor.auraIntervalTicks, () -> get().armor.auraIntervalTicks);
		TUNABLES.register("armor.arcaneCoreMagicOre", "Magic Ore required to craft an Arcane Core at the Arcane Altar",
				defaults.armor.arcaneCoreMagicOre, () -> get().armor.arcaneCoreMagicOre);
		TUNABLES.register("armor.arcaneCoreManaDust", "Mana Dust required to craft an Arcane Core at the Arcane Altar",
				defaults.armor.arcaneCoreManaDust, () -> get().armor.arcaneCoreManaDust);
		TUNABLES.register("armor.arcaneCoreDiamonds", "Diamonds required to craft an Arcane Core at the Arcane Altar",
				defaults.armor.arcaneCoreDiamonds, () -> get().armor.arcaneCoreDiamonds);

		TUNABLES.register("relics.heartwoodRegenBonus", "Heartwood Acorn mana regen bonus fraction",
				defaults.relics.heartwoodRegenBonus, () -> get().relics.heartwoodRegenBonus);
		TUNABLES.register("relics.tongueStoneCooldownReduction", "Toad King's Tongue-Stone Sticky Tongue CD reduction",
				defaults.relics.tongueStoneCooldownReduction, () -> get().relics.tongueStoneCooldownReduction);
		TUNABLES.register("relics.tongueStoneSwimSpeedBonus", "Toad King's Tongue-Stone swim speed bonus",
				defaults.relics.tongueStoneSwimSpeedBonus, () -> get().relics.tongueStoneSwimSpeedBonus);
		TUNABLES.register("relics.prismCoreRicochetCount", "Prism Core max ricochet count (Magic Missile/Dark Blast)",
				defaults.relics.prismCoreRicochetCount, () -> get().relics.prismCoreRicochetCount);
		TUNABLES.register("relics.prismCoreRicochetRange", "Prism Core ricochet search radius (blocks)",
				defaults.relics.prismCoreRicochetRange, () -> get().relics.prismCoreRicochetRange);
		TUNABLES.register("relics.emberHeartFireBallBonus", "Ember Heart Fire Ball damage bonus fraction",
				defaults.relics.emberHeartFireBallBonus, () -> get().relics.emberHeartFireBallBonus);
		TUNABLES.register("relics.emberHeartImmunitySeconds", "Ember Heart fire/lava immunity duration (s)",
				defaults.relics.emberHeartImmunitySeconds, () -> get().relics.emberHeartImmunitySeconds);
		TUNABLES.register("relics.emberHeartCooldownSeconds", "Ember Heart fire/lava immunity cooldown (s)",
				defaults.relics.emberHeartCooldownSeconds, () -> get().relics.emberHeartCooldownSeconds);
		TUNABLES.register("relics.phylacteryCooldownSeconds", "Lich's Phylactery lethal save cooldown (s)",
				defaults.relics.phylacteryCooldownSeconds, () -> get().relics.phylacteryCooldownSeconds);
		TUNABLES.register("relics.sporecapCooldownSeconds", "Sporecap Pendant blinding spores cooldown (s)",
				defaults.relics.sporecapCooldownSeconds, () -> get().relics.sporecapCooldownSeconds);
		TUNABLES.register("relics.sporecapBlindSeconds", "Sporecap Pendant blindness duration (s)",
				defaults.relics.sporecapBlindSeconds, () -> get().relics.sporecapBlindSeconds);
		TUNABLES.register("relics.sporecapRadius", "Sporecap Pendant spore cloud radius (blocks)",
				defaults.relics.sporecapRadius, () -> get().relics.sporecapRadius);
		TUNABLES.register("relics.stormFeatherBlinkCooldownReduction", "Storm Feather Blink CD reduction",
				defaults.relics.stormFeatherBlinkCooldownReduction, () -> get().relics.stormFeatherBlinkCooldownReduction);
		TUNABLES.register("relics.ghastHeartSecondPower", "Ghast Heart second Fire Ball power multiplier",
				defaults.relics.ghastHeartSecondPower, () -> get().relics.ghastHeartSecondPower);
		TUNABLES.register("relics.ghastHeartSpreadDegrees", "Ghast Heart second Fire Ball launch angle offset (deg)",
				defaults.relics.ghastHeartSpreadDegrees, () -> get().relics.ghastHeartSpreadDegrees);

		TUNABLES.register("mobs.shadowWizardHp", "Shadow Wizard max HP (spec 10)",
				defaults.mobs.shadowWizardHp, () -> get().mobs.shadowWizardHp);
		TUNABLES.register("mobs.emberWizardHp", "Ember Wizard max HP (spec 10)",
				defaults.mobs.emberWizardHp, () -> get().mobs.emberWizardHp);
		TUNABLES.register("mobs.skeletonArmyHp", "Skeleton Army max HP (spec 10)",
				defaults.mobs.skeletonArmyHp, () -> get().mobs.skeletonArmyHp);
		TUNABLES.register("mobs.boneDogHp", "Bone Dog max HP (spec 10)",
				defaults.mobs.boneDogHp, () -> get().mobs.boneDogHp);
		TUNABLES.register("mobs.boggartHp", "Boggart max HP (spec 10)",
				defaults.mobs.boggartHp, () -> get().mobs.boggartHp);
		TUNABLES.register("mobs.frogWarriorHp", "Frog Warrior max HP (spec 10)",
				defaults.mobs.frogWarriorHp, () -> get().mobs.frogWarriorHp);
		TUNABLES.register("mobs.thornTreantHp", "Thorn Treant max HP (spec 10)",
				defaults.mobs.thornTreantHp, () -> get().mobs.thornTreantHp);
		TUNABLES.register("mobs.sporelingHp", "Sporeling max HP (spec 10)",
				defaults.mobs.sporelingHp, () -> get().mobs.sporelingHp);
		TUNABLES.register("mobs.crystalGolemHp", "Crystal Golem max HP (spec 10)",
				defaults.mobs.crystalGolemHp, () -> get().mobs.crystalGolemHp);
		TUNABLES.register("mobs.stormHawkHp", "Storm Hawk max HP (spec 10)",
				defaults.mobs.stormHawkHp, () -> get().mobs.stormHawkHp);

		TUNABLES.register("mobs.shadowWizardArmor", "Shadow Wizard innate armor",
				defaults.mobs.shadowWizardArmor, () -> get().mobs.shadowWizardArmor);
		TUNABLES.register("mobs.emberWizardArmor", "Ember Wizard innate armor",
				defaults.mobs.emberWizardArmor, () -> get().mobs.emberWizardArmor);
		TUNABLES.register("mobs.skeletonArmyArmor", "Skeleton Army innate armor",
				defaults.mobs.skeletonArmyArmor, () -> get().mobs.skeletonArmyArmor);
		TUNABLES.register("mobs.boneDogArmor", "Bone Dog innate armor",
				defaults.mobs.boneDogArmor, () -> get().mobs.boneDogArmor);
		TUNABLES.register("mobs.boggartArmor", "Boggart innate armor",
				defaults.mobs.boggartArmor, () -> get().mobs.boggartArmor);
		TUNABLES.register("mobs.frogWarriorArmor", "Frog Warrior innate armor",
				defaults.mobs.frogWarriorArmor, () -> get().mobs.frogWarriorArmor);
		TUNABLES.register("mobs.thornTreantArmor", "Thorn Treant innate armor",
				defaults.mobs.thornTreantArmor, () -> get().mobs.thornTreantArmor);
		TUNABLES.register("mobs.crystalGolemToughness", "Crystal Golem innate armor toughness",
				defaults.mobs.crystalGolemToughness, () -> get().mobs.crystalGolemToughness);
		TUNABLES.register("mobs.stormHawkArmor", "Storm Hawk innate armor",
				defaults.mobs.stormHawkArmor, () -> get().mobs.stormHawkArmor);

		TUNABLES.register("mobs.shadowWizardSpawnWeight", "Shadow Wizard natural spawn weight",
				defaults.mobs.shadowWizardSpawnWeight, () -> get().mobs.shadowWizardSpawnWeight);
		TUNABLES.register("mobs.shadowWizardMinGroup", "Shadow Wizard min spawn group",
				defaults.mobs.shadowWizardMinGroup, () -> get().mobs.shadowWizardMinGroup);
		TUNABLES.register("mobs.shadowWizardMaxGroup", "Shadow Wizard max spawn group",
				defaults.mobs.shadowWizardMaxGroup, () -> get().mobs.shadowWizardMaxGroup);
		TUNABLES.register("mobs.emberWizardSpawnWeight", "Ember Wizard natural spawn weight",
				defaults.mobs.emberWizardSpawnWeight, () -> get().mobs.emberWizardSpawnWeight);
		TUNABLES.register("mobs.emberWizardMinGroup", "Ember Wizard min spawn group",
				defaults.mobs.emberWizardMinGroup, () -> get().mobs.emberWizardMinGroup);
		TUNABLES.register("mobs.emberWizardMaxGroup", "Ember Wizard max spawn group",
				defaults.mobs.emberWizardMaxGroup, () -> get().mobs.emberWizardMaxGroup);
		TUNABLES.register("mobs.skeletonArmySpawnWeight", "Skeleton Army natural spawn weight",
				defaults.mobs.skeletonArmySpawnWeight, () -> get().mobs.skeletonArmySpawnWeight);
		TUNABLES.register("mobs.skeletonArmyMinGroup", "Skeleton Army min spawn group",
				defaults.mobs.skeletonArmyMinGroup, () -> get().mobs.skeletonArmyMinGroup);
		TUNABLES.register("mobs.skeletonArmyMaxGroup", "Skeleton Army max spawn group",
				defaults.mobs.skeletonArmyMaxGroup, () -> get().mobs.skeletonArmyMaxGroup);
		TUNABLES.register("mobs.boneDogSpawnWeight", "Bone Dog natural spawn weight",
				defaults.mobs.boneDogSpawnWeight, () -> get().mobs.boneDogSpawnWeight);
		TUNABLES.register("mobs.boneDogMinGroup", "Bone Dog min spawn group",
				defaults.mobs.boneDogMinGroup, () -> get().mobs.boneDogMinGroup);
		TUNABLES.register("mobs.boneDogMaxGroup", "Bone Dog max spawn group",
				defaults.mobs.boneDogMaxGroup, () -> get().mobs.boneDogMaxGroup);
		TUNABLES.register("mobs.boggartSpawnWeight", "Boggart natural spawn weight",
				defaults.mobs.boggartSpawnWeight, () -> get().mobs.boggartSpawnWeight);
		TUNABLES.register("mobs.boggartMinGroup", "Boggart min spawn group",
				defaults.mobs.boggartMinGroup, () -> get().mobs.boggartMinGroup);
		TUNABLES.register("mobs.boggartMaxGroup", "Boggart max spawn group",
				defaults.mobs.boggartMaxGroup, () -> get().mobs.boggartMaxGroup);
		TUNABLES.register("mobs.frogWarriorSpawnWeight", "Frog Warrior natural spawn weight",
				defaults.mobs.frogWarriorSpawnWeight, () -> get().mobs.frogWarriorSpawnWeight);
		TUNABLES.register("mobs.frogWarriorMinGroup", "Frog Warrior min spawn group",
				defaults.mobs.frogWarriorMinGroup, () -> get().mobs.frogWarriorMinGroup);
		TUNABLES.register("mobs.frogWarriorMaxGroup", "Frog Warrior max spawn group",
				defaults.mobs.frogWarriorMaxGroup, () -> get().mobs.frogWarriorMaxGroup);
		TUNABLES.register("mobs.thornTreantSpawnWeight", "Thorn Treant natural spawn weight",
				defaults.mobs.thornTreantSpawnWeight, () -> get().mobs.thornTreantSpawnWeight);
		TUNABLES.register("mobs.thornTreantMinGroup", "Thorn Treant min spawn group",
				defaults.mobs.thornTreantMinGroup, () -> get().mobs.thornTreantMinGroup);
		TUNABLES.register("mobs.thornTreantMaxGroup", "Thorn Treant max spawn group",
				defaults.mobs.thornTreantMaxGroup, () -> get().mobs.thornTreantMaxGroup);
		TUNABLES.register("mobs.sporelingSpawnWeight", "Sporeling natural spawn weight",
				defaults.mobs.sporelingSpawnWeight, () -> get().mobs.sporelingSpawnWeight);
		TUNABLES.register("mobs.sporelingMinGroup", "Sporeling min spawn group",
				defaults.mobs.sporelingMinGroup, () -> get().mobs.sporelingMinGroup);
		TUNABLES.register("mobs.sporelingMaxGroup", "Sporeling max spawn group",
				defaults.mobs.sporelingMaxGroup, () -> get().mobs.sporelingMaxGroup);
		TUNABLES.register("mobs.crystalGolemSpawnWeight", "Crystal Golem natural spawn weight",
				defaults.mobs.crystalGolemSpawnWeight, () -> get().mobs.crystalGolemSpawnWeight);
		TUNABLES.register("mobs.crystalGolemMinGroup", "Crystal Golem min spawn group",
				defaults.mobs.crystalGolemMinGroup, () -> get().mobs.crystalGolemMinGroup);
		TUNABLES.register("mobs.crystalGolemMaxGroup", "Crystal Golem max spawn group",
				defaults.mobs.crystalGolemMaxGroup, () -> get().mobs.crystalGolemMaxGroup);
		TUNABLES.register("mobs.stormHawkSpawnWeight", "Storm Hawk natural spawn weight",
				defaults.mobs.stormHawkSpawnWeight, () -> get().mobs.stormHawkSpawnWeight);
		TUNABLES.register("mobs.stormHawkMinGroup", "Storm Hawk min spawn group",
				defaults.mobs.stormHawkMinGroup, () -> get().mobs.stormHawkMinGroup);
		TUNABLES.register("mobs.stormHawkMaxGroup", "Storm Hawk max spawn group",
				defaults.mobs.stormHawkMaxGroup, () -> get().mobs.stormHawkMaxGroup);

		TUNABLES.register("mobs.wizardCastRange", "Shadow/Ember Wizard spellcast range",
				defaults.mobs.wizardCastRange, () -> get().mobs.wizardCastRange);
		TUNABLES.register("mobs.wizardSpellCooldownTicks", "Shadow/Ember Wizard spell cooldown (ticks)",
				defaults.mobs.wizardSpellCooldownTicks, () -> get().mobs.wizardSpellCooldownTicks);
		TUNABLES.register("mobs.wizardBlinkTriggerRange", "Shadow/Ember Wizard Blink retreat trigger distance",
				defaults.mobs.wizardBlinkTriggerRange, () -> get().mobs.wizardBlinkTriggerRange);
		TUNABLES.register("mobs.wizardBlinkDistance", "Shadow/Ember Wizard Blink retreat distance",
				defaults.mobs.wizardBlinkDistance, () -> get().mobs.wizardBlinkDistance);
		TUNABLES.register("mobs.wizardBlinkCooldownTicks", "Shadow/Ember Wizard Blink cooldown (ticks)",
				defaults.mobs.wizardBlinkCooldownTicks, () -> get().mobs.wizardBlinkCooldownTicks);
		TUNABLES.register("mobs.skeletonPackRallyRange", "Skeleton Army ally rally radius",
				defaults.mobs.skeletonPackRallyRange, () -> get().mobs.skeletonPackRallyRange);
		TUNABLES.register("mobs.skeletonPackMaxAllies", "Skeleton Army max rallied allies per pulse",
				defaults.mobs.skeletonPackMaxAllies, () -> get().mobs.skeletonPackMaxAllies);
		TUNABLES.register("mobs.skeletonPackAttackDamage", "Skeleton Army melee damage",
				defaults.mobs.skeletonPackAttackDamage, () -> get().mobs.skeletonPackAttackDamage);
		TUNABLES.register("mobs.boneDogSpeed", "Bone Dog movement speed",
				defaults.mobs.boneDogSpeed, () -> get().mobs.boneDogSpeed);
		TUNABLES.register("mobs.boneDogAttackDamage", "Bone Dog attack damage",
				defaults.mobs.boneDogAttackDamage, () -> get().mobs.boneDogAttackDamage);
		TUNABLES.register("mobs.boneDogAttackCooldownTicks", "Bone Dog melee cooldown (ticks)",
				defaults.mobs.boneDogAttackCooldownTicks, () -> get().mobs.boneDogAttackCooldownTicks);
		TUNABLES.register("mobs.boneDogCircleRange", "Bone Dog circling preferred distance",
				defaults.mobs.boneDogCircleRange, () -> get().mobs.boneDogCircleRange);
		TUNABLES.register("mobs.boneDogLeapRange", "Bone Dog leap trigger range",
				defaults.mobs.boneDogLeapRange, () -> get().mobs.boneDogLeapRange);
		TUNABLES.register("mobs.boneDogLeapVelocity", "Bone Dog ballistic leap max speed",
				defaults.mobs.boneDogLeapVelocity, () -> get().mobs.boneDogLeapVelocity);
		TUNABLES.register("mobs.boneDogLeapMinLift", "Bone Dog ballistic leap min vertical lift",
				defaults.mobs.boneDogLeapMinLift, () -> get().mobs.boneDogLeapMinLift);
		TUNABLES.register("mobs.boneDogLeapMaxLift", "Bone Dog ballistic leap max vertical lift",
				defaults.mobs.boneDogLeapMaxLift, () -> get().mobs.boneDogLeapMaxLift);
		TUNABLES.register("mobs.boneDogLeapCooldownTicks", "Bone Dog leap cooldown (ticks)",
				defaults.mobs.boneDogLeapCooldownTicks, () -> get().mobs.boneDogLeapCooldownTicks);
		TUNABLES.register("mobs.boggartAttackDamage", "Boggart attack damage",
				defaults.mobs.boggartAttackDamage, () -> get().mobs.boggartAttackDamage);
		TUNABLES.register("mobs.boggartAttackCooldownTicks", "Boggart melee cooldown (ticks)",
				defaults.mobs.boggartAttackCooldownTicks, () -> get().mobs.boggartAttackCooldownTicks);
		TUNABLES.register("mobs.boggartAmbushRange", "Boggart emergence trigger distance",
				defaults.mobs.boggartAmbushRange, () -> get().mobs.boggartAmbushRange);
		TUNABLES.register("mobs.boggartTelegraphTicks", "Boggart burrow telegraph duration (ticks)",
				defaults.mobs.boggartTelegraphTicks, () -> get().mobs.boggartTelegraphTicks);
		TUNABLES.register("mobs.boggartSinkTicks", "Boggart sink-into-mud animation duration (ticks)",
				defaults.mobs.boggartSinkTicks, () -> get().mobs.boggartSinkTicks);
		TUNABLES.register("mobs.boggartBurrowTicks", "Boggart burrowed duration (ticks)",
				defaults.mobs.boggartBurrowTicks, () -> get().mobs.boggartBurrowTicks);
		TUNABLES.register("mobs.boggartEmergeTicks", "Boggart emerge animation duration (ticks)",
				defaults.mobs.boggartEmergeTicks, () -> get().mobs.boggartEmergeTicks);
		TUNABLES.register("mobs.boggartSurfaceTicks", "Boggart surfaced combat duration (ticks)",
				defaults.mobs.boggartSurfaceTicks, () -> get().mobs.boggartSurfaceTicks);
		TUNABLES.register("mobs.boggartBurrowCooldownTicks", "Boggart burrow cooldown (ticks)",
				defaults.mobs.boggartBurrowCooldownTicks, () -> get().mobs.boggartBurrowCooldownTicks);
		TUNABLES.register("mobs.frogWarriorAttackDamage", "Frog Warrior melee damage",
				defaults.mobs.frogWarriorAttackDamage, () -> get().mobs.frogWarriorAttackDamage);
		TUNABLES.register("mobs.frogWarriorAttackCooldownTicks", "Frog Warrior melee cooldown (ticks)",
				defaults.mobs.frogWarriorAttackCooldownTicks, () -> get().mobs.frogWarriorAttackCooldownTicks);
		TUNABLES.register("mobs.frogWarriorTongueRange", "Frog Warrior tongue-lash range",
				defaults.mobs.frogWarriorTongueRange, () -> get().mobs.frogWarriorTongueRange);
		TUNABLES.register("mobs.frogWarriorTongueDamage", "Frog Warrior tongue-lash damage",
				defaults.mobs.frogWarriorTongueDamage, () -> get().mobs.frogWarriorTongueDamage);
		TUNABLES.register("mobs.frogWarriorPullStrength", "Frog Warrior tongue-lash pull velocity",
				defaults.mobs.frogWarriorPullStrength, () -> get().mobs.frogWarriorPullStrength);
		TUNABLES.register("mobs.frogWarriorTongueDurationTicks", "Frog Warrior tongue animation duration (ticks)",
				defaults.mobs.frogWarriorTongueDurationTicks, () -> get().mobs.frogWarriorTongueDurationTicks);
		TUNABLES.register("mobs.frogWarriorTongueCooldownTicks", "Frog Warrior tongue-lash cooldown (ticks)",
				defaults.mobs.frogWarriorTongueCooldownTicks, () -> get().mobs.frogWarriorTongueCooldownTicks);
		TUNABLES.register("mobs.thornTreantAttackDamage", "Thorn Treant melee damage",
				defaults.mobs.thornTreantAttackDamage, () -> get().mobs.thornTreantAttackDamage);
		TUNABLES.register("mobs.thornTreantAttackCooldownTicks", "Thorn Treant melee cooldown (ticks)",
				defaults.mobs.thornTreantAttackCooldownTicks, () -> get().mobs.thornTreantAttackCooldownTicks);
		TUNABLES.register("mobs.thornTreantSpeed", "Thorn Treant movement speed",
				defaults.mobs.thornTreantSpeed, () -> get().mobs.thornTreantSpeed);
		TUNABLES.register("mobs.thornTreantRootRange", "Thorn Treant root-entangle range",
				defaults.mobs.thornTreantRootRange, () -> get().mobs.thornTreantRootRange);
		TUNABLES.register("mobs.thornTreantRootSlowTicks", "Thorn Treant Slowness duration (ticks)",
				defaults.mobs.thornTreantRootSlowTicks, () -> get().mobs.thornTreantRootSlowTicks);
		TUNABLES.register("mobs.thornTreantRootCooldownTicks", "Thorn Treant root cooldown (ticks)",
				defaults.mobs.thornTreantRootCooldownTicks, () -> get().mobs.thornTreantRootCooldownTicks);
		TUNABLES.register("mobs.thornTreantFireWeaknessMultiplier", "Thorn Treant incoming fire damage multiplier",
				defaults.mobs.thornTreantFireWeaknessMultiplier, () -> get().mobs.thornTreantFireWeaknessMultiplier);
		TUNABLES.register("mobs.sporelingSpeed", "Sporeling movement speed",
				defaults.mobs.sporelingSpeed, () -> get().mobs.sporelingSpeed);
		TUNABLES.register("mobs.sporelingBurstRange", "Sporeling burst trigger distance",
				defaults.mobs.sporelingBurstRange, () -> get().mobs.sporelingBurstRange);
		TUNABLES.register("mobs.sporelingBurstRadius", "Sporeling spore burst radius",
				defaults.mobs.sporelingBurstRadius, () -> get().mobs.sporelingBurstRadius);
		TUNABLES.register("mobs.sporelingBurstDamage", "Sporeling spore burst damage",
				defaults.mobs.sporelingBurstDamage, () -> get().mobs.sporelingBurstDamage);
		TUNABLES.register("mobs.sporelingNauseaTicks", "Sporeling Nausea duration (ticks)",
				defaults.mobs.sporelingNauseaTicks, () -> get().mobs.sporelingNauseaTicks);
		TUNABLES.register("mobs.sporelingBlindTicks", "Sporeling Blindness duration (ticks)",
				defaults.mobs.sporelingBlindTicks, () -> get().mobs.sporelingBlindTicks);
		TUNABLES.register("mobs.crystalGolemAttackDamage", "Crystal Golem melee damage",
				defaults.mobs.crystalGolemAttackDamage, () -> get().mobs.crystalGolemAttackDamage);
		TUNABLES.register("mobs.crystalGolemAttackCooldownTicks", "Crystal Golem melee cooldown (ticks)",
				defaults.mobs.crystalGolemAttackCooldownTicks, () -> get().mobs.crystalGolemAttackCooldownTicks);
		TUNABLES.register("mobs.crystalGolemAttackReach", "Crystal Golem melee reach",
				defaults.mobs.crystalGolemAttackReach, () -> get().mobs.crystalGolemAttackReach);
		TUNABLES.register("mobs.crystalGolemArmor", "Crystal Golem innate armor",
				defaults.mobs.crystalGolemArmor, () -> get().mobs.crystalGolemArmor);
		TUNABLES.register("mobs.crystalGolemShatterHpFraction", "Crystal Golem low-HP shatter threshold fraction",
				defaults.mobs.crystalGolemShatterHpFraction, () -> get().mobs.crystalGolemShatterHpFraction);
		TUNABLES.register("mobs.crystalGolemShatterRadius", "Crystal Golem shatter AoE radius",
				defaults.mobs.crystalGolemShatterRadius, () -> get().mobs.crystalGolemShatterRadius);
		TUNABLES.register("mobs.crystalGolemShatterDamage", "Crystal Golem shatter AoE damage",
				defaults.mobs.crystalGolemShatterDamage, () -> get().mobs.crystalGolemShatterDamage);
		TUNABLES.register("mobs.crystalGolemShatterShards", "Crystal Golem amethyst shard burst drop count",
				defaults.mobs.crystalGolemShatterShards, () -> get().mobs.crystalGolemShatterShards);
		TUNABLES.register("mobs.stormHawkAttackDamage", "Storm Hawk dive/melee damage",
				defaults.mobs.stormHawkAttackDamage, () -> get().mobs.stormHawkAttackDamage);
		TUNABLES.register("mobs.stormHawkAttackCooldownTicks", "Storm Hawk dive attack cooldown (ticks)",
				defaults.mobs.stormHawkAttackCooldownTicks, () -> get().mobs.stormHawkAttackCooldownTicks);
		TUNABLES.register("mobs.stormHawkFlyingSpeed", "Storm Hawk flying cruising speed",
				defaults.mobs.stormHawkFlyingSpeed, () -> get().mobs.stormHawkFlyingSpeed);
		TUNABLES.register("mobs.stormHawkCruiseAltitude", "Storm Hawk preferred flying altitude above ground",
				defaults.mobs.stormHawkCruiseAltitude, () -> get().mobs.stormHawkCruiseAltitude);
		TUNABLES.register("mobs.stormHawkOrbitRadius", "Storm Hawk aerial circling radius",
				defaults.mobs.stormHawkOrbitRadius, () -> get().mobs.stormHawkOrbitRadius);
		TUNABLES.register("mobs.stormHawkDiveSpeed", "Storm Hawk dive speed",
				defaults.mobs.stormHawkDiveSpeed, () -> get().mobs.stormHawkDiveSpeed);
		TUNABLES.register("mobs.stormHawkDiveTriggerRange", "Storm Hawk dive trigger distance",
				defaults.mobs.stormHawkDiveTriggerRange, () -> get().mobs.stormHawkDiveTriggerRange);
		TUNABLES.register("mobs.stormHawkDiveCooldownTicks", "Storm Hawk dive cooldown (ticks)",
				defaults.mobs.stormHawkDiveCooldownTicks, () -> get().mobs.stormHawkDiveCooldownTicks);
		TUNABLES.register("mobs.stormHawkWindPushStrength", "Storm Hawk wind push horizontal strength",
				defaults.mobs.stormHawkWindPushStrength, () -> get().mobs.stormHawkWindPushStrength);
		TUNABLES.register("mobs.stormHawkWindVerticalLift", "Storm Hawk wind push vertical lift",
				defaults.mobs.stormHawkWindVerticalLift, () -> get().mobs.stormHawkWindVerticalLift);
		TUNABLES.register("mobs.stormHawkMaxLaunchVelocity", "Storm Hawk max entity push velocity cap",
				defaults.mobs.stormHawkMaxLaunchVelocity, () -> get().mobs.stormHawkMaxLaunchVelocity);
		TUNABLES.register("mobs.swampFrogHazardEnabled", "Enable swamp-only vanilla Frog hazard behavior",
				defaults.mobs.swampFrogHazardEnabled, () -> get().mobs.swampFrogHazardEnabled);
		TUNABLES.register("mobs.swampFrogDamage", "Swamp Frog hazard nerfed contact damage",
				defaults.mobs.swampFrogDamage, () -> get().mobs.swampFrogDamage);
		TUNABLES.register("mobs.swampFrogAggroRange", "Swamp Frog hazard aggro distance",
				defaults.mobs.swampFrogAggroRange, () -> get().mobs.swampFrogAggroRange);
		TUNABLES.register("mobs.swampFrogCooldownTicks", "Swamp Frog hazard attack cooldown (ticks)",
				defaults.mobs.swampFrogCooldownTicks, () -> get().mobs.swampFrogCooldownTicks);
		TUNABLES.register("mobs.swampFrogMaxTracked", "Swamp Frog hazard max tracked active frogs",
				defaults.mobs.swampFrogMaxTracked, () -> get().mobs.swampFrogMaxTracked);

		TUNABLES.register("companions.adeptXpThreshold", "Companion XP required for Adept (Level II)",
				defaults.companions.adeptXpThreshold, () -> get().companions.adeptXpThreshold);
		TUNABLES.register("companions.masterXpThreshold", "Companion XP required for Master (Level III)",
				defaults.companions.masterXpThreshold, () -> get().companions.masterXpThreshold);
		TUNABLES.register("companions.maxXp", "Companion maximum stored XP",
				defaults.companions.maxXp, () -> get().companions.maxXp);
		TUNABLES.register("companions.xpPerHostileKill", "Companion XP awarded per eligible hostile kill",
				defaults.companions.xpPerHostileKill, () -> get().companions.xpPerHostileKill);
		TUNABLES.register("companions.followStartDistance", "Companion follow start distance from owner",
				defaults.companions.followStartDistance, () -> get().companions.followStartDistance);
		TUNABLES.register("companions.followStopDistance", "Companion follow stop distance from owner",
				defaults.companions.followStopDistance, () -> get().companions.followStopDistance);
		TUNABLES.register("companions.teleportDistance", "Companion teleport distance to owner",
				defaults.companions.teleportDistance, () -> get().companions.teleportDistance);
		TUNABLES.register("companions.levelUpParticleCount", "Companion level-up particle burst cap",
				defaults.companions.levelUpParticleCount, () -> get().companions.levelUpParticleCount);
		TUNABLES.register("companions.golemHpLevel1", "Golem companion max HP (Novice / I)",
				defaults.companions.golemHpLevel1, () -> get().companions.golemHpLevel1);
		TUNABLES.register("companions.golemHpLevel2", "Golem companion max HP (Adept / II)",
				defaults.companions.golemHpLevel2, () -> get().companions.golemHpLevel2);
		TUNABLES.register("companions.golemHpLevel3", "Golem companion max HP (Master / III)",
				defaults.companions.golemHpLevel3, () -> get().companions.golemHpLevel3);
		TUNABLES.register("companions.golemDamageLevel1", "Golem companion melee damage (Novice / I)",
				defaults.companions.golemDamageLevel1, () -> get().companions.golemDamageLevel1);
		TUNABLES.register("companions.golemDamageLevel2", "Golem companion melee damage (Adept / II)",
				defaults.companions.golemDamageLevel2, () -> get().companions.golemDamageLevel2);
		TUNABLES.register("companions.golemDamageLevel3", "Golem companion melee damage (Master / III)",
				defaults.companions.golemDamageLevel3, () -> get().companions.golemDamageLevel3);
		TUNABLES.register("companions.golemArmorLevel1", "Golem companion armor (Novice / I)",
				defaults.companions.golemArmorLevel1, () -> get().companions.golemArmorLevel1);
		TUNABLES.register("companions.golemArmorLevel2", "Golem companion armor (Adept / II)",
				defaults.companions.golemArmorLevel2, () -> get().companions.golemArmorLevel2);
		TUNABLES.register("companions.golemArmorLevel3", "Golem companion armor (Master / III)",
				defaults.companions.golemArmorLevel3, () -> get().companions.golemArmorLevel3);
		TUNABLES.register("companions.golemMoveSpeed", "Golem companion movement speed",
				defaults.companions.golemMoveSpeed, () -> get().companions.golemMoveSpeed);
		TUNABLES.register("companions.golemAttackReach", "Golem companion melee reach",
				defaults.companions.golemAttackReach, () -> get().companions.golemAttackReach);
		TUNABLES.register("companions.golemAttackCooldownTicks", "Golem companion melee cooldown (ticks)",
				defaults.companions.golemAttackCooldownTicks, () -> get().companions.golemAttackCooldownTicks);
		TUNABLES.register("companions.golemAggroRange", "Golem companion hostile search range",
				defaults.companions.golemAggroRange, () -> get().companions.golemAggroRange);
		TUNABLES.register("companions.golemScanIntervalTicks", "Golem companion target scan interval (ticks)",
				defaults.companions.golemScanIntervalTicks, () -> get().companions.golemScanIntervalTicks);
		TUNABLES.register("companions.mushroomHpLevel1", "Mushroom Man companion max HP (Novice / I)",
				defaults.companions.mushroomHpLevel1, () -> get().companions.mushroomHpLevel1);
		TUNABLES.register("companions.mushroomHpLevel2", "Mushroom Man companion max HP (Adept / II)",
				defaults.companions.mushroomHpLevel2, () -> get().companions.mushroomHpLevel2);
		TUNABLES.register("companions.mushroomHpLevel3", "Mushroom Man companion max HP (Master / III)",
				defaults.companions.mushroomHpLevel3, () -> get().companions.mushroomHpLevel3);
		TUNABLES.register("companions.mushroomMoveSpeed", "Mushroom Man companion movement speed",
				defaults.companions.mushroomMoveSpeed, () -> get().companions.mushroomMoveSpeed);
		TUNABLES.register("companions.mushroomBounceVelocity", "Mushroom Man companion hop velocity",
				defaults.companions.mushroomBounceVelocity, () -> get().companions.mushroomBounceVelocity);
		TUNABLES.register("companions.mushroomBounceIntervalTicks", "Mushroom Man companion hop interval (ticks)",
				defaults.companions.mushroomBounceIntervalTicks, () -> get().companions.mushroomBounceIntervalTicks);
		TUNABLES.register("companions.mushroomDistractionRadiusLevel1", "Mushroom Man distraction radius (Novice / I)",
				defaults.companions.mushroomDistractionRadiusLevel1, () -> get().companions.mushroomDistractionRadiusLevel1);
		TUNABLES.register("companions.mushroomDistractionRadiusLevel2", "Mushroom Man distraction radius (Adept / II)",
				defaults.companions.mushroomDistractionRadiusLevel2, () -> get().companions.mushroomDistractionRadiusLevel2);
		TUNABLES.register("companions.mushroomDistractionRadiusLevel3", "Mushroom Man distraction radius (Master / III)",
				defaults.companions.mushroomDistractionRadiusLevel3, () -> get().companions.mushroomDistractionRadiusLevel3);
		TUNABLES.register("companions.mushroomDistractionIntervalLevel1", "Mushroom Man distraction pulse ticks (Novice / I)",
				defaults.companions.mushroomDistractionIntervalLevel1, () -> get().companions.mushroomDistractionIntervalLevel1);
		TUNABLES.register("companions.mushroomDistractionIntervalLevel2", "Mushroom Man distraction pulse ticks (Adept / II)",
				defaults.companions.mushroomDistractionIntervalLevel2, () -> get().companions.mushroomDistractionIntervalLevel2);
		TUNABLES.register("companions.mushroomDistractionIntervalLevel3", "Mushroom Man distraction pulse ticks (Master / III)",
				defaults.companions.mushroomDistractionIntervalLevel3, () -> get().companions.mushroomDistractionIntervalLevel3);
		TUNABLES.register("companions.mushroomDistractionParticleCount", "Mushroom Man distraction particle burst cap",
				defaults.companions.mushroomDistractionParticleCount, () -> get().companions.mushroomDistractionParticleCount);

		TUNABLES.register("world.hollowTitanOak.detectRadius", "Hollow Titan Oak player detection radius",
				defaults.world.hollowTitanOak.detectRadius, () -> get().world.hollowTitanOak.detectRadius);
		TUNABLES.register("world.hollowTitanOak.nestMaxActiveMobs", "Hollow Titan Oak max active nest mobs per tree",
				defaults.world.hollowTitanOak.nestMaxActiveMobs, () -> get().world.hollowTitanOak.nestMaxActiveMobs);
		TUNABLES.register("world.hollowTitanOak.nestSpawnCooldownTicks", "Hollow Titan Oak nest spawn interval (ticks)",
				defaults.world.hollowTitanOak.nestSpawnCooldownTicks, () -> get().world.hollowTitanOak.nestSpawnCooldownTicks);
		TUNABLES.register("world.hollowTitanOak.nestTriggerRange", "Hollow Titan Oak nest activation distance",
				defaults.world.hollowTitanOak.nestTriggerRange, () -> get().world.hollowTitanOak.nestTriggerRange);
		TUNABLES.register("world.hollowTitanOak.ambientSoundIntervalTicks", "Hollow Titan Oak ambient sound interval (ticks)",
				defaults.world.hollowTitanOak.ambientSoundIntervalTicks, () -> get().world.hollowTitanOak.ambientSoundIntervalTicks);
		TUNABLES.register("world.hollowTitanOak.ambientParticleCap", "Hollow Titan Oak ambient particle burst cap",
				defaults.world.hollowTitanOak.ambientParticleCap, () -> get().world.hollowTitanOak.ambientParticleCap);
		TUNABLES.register("world.hollowTitanOak.hiddenChestLogs", "Hollow Titan Oak hidden room oak log count",
				defaults.world.hollowTitanOak.hiddenChestLogs, () -> get().world.hollowTitanOak.hiddenChestLogs);
		TUNABLES.register("world.hollowTitanOak.chestBonusLogs", "Hollow Titan Oak completion chest oak log bonus",
				defaults.world.hollowTitanOak.chestBonusLogs, () -> get().world.hollowTitanOak.chestBonusLogs);

		TUNABLES.register("bosses.ancientTreant.hp", "Ancient Treant max HP (Flag 1 boss, spec 10)",
				defaults.bosses.ancientTreant.hp, () -> get().bosses.ancientTreant.hp);
		TUNABLES.register("bosses.ancientTreant.armor", "Ancient Treant innate armor",
				defaults.bosses.ancientTreant.armor, () -> get().bosses.ancientTreant.armor);
		TUNABLES.register("bosses.ancientTreant.attackDamage", "Ancient Treant branch melee damage",
				defaults.bosses.ancientTreant.attackDamage, () -> get().bosses.ancientTreant.attackDamage);
		TUNABLES.register("bosses.ancientTreant.meleeReach", "Ancient Treant melee reach",
				defaults.bosses.ancientTreant.meleeReach, () -> get().bosses.ancientTreant.meleeReach);
		TUNABLES.register("bosses.ancientTreant.meleeCooldownTicks", "Ancient Treant melee cooldown (ticks)",
				defaults.bosses.ancientTreant.meleeCooldownTicks, () -> get().bosses.ancientTreant.meleeCooldownTicks);
		TUNABLES.register("bosses.ancientTreant.moveSpeed", "Ancient Treant base movement speed",
				defaults.bosses.ancientTreant.moveSpeed, () -> get().bosses.ancientTreant.moveSpeed);
		TUNABLES.register("bosses.ancientTreant.knockbackResistance", "Ancient Treant knockback resistance",
				defaults.bosses.ancientTreant.knockbackResistance, () -> get().bosses.ancientTreant.knockbackResistance);
		TUNABLES.register("bosses.ancientTreant.rootSlamRadius", "Ancient Treant Root Slam AoE radius",
				defaults.bosses.ancientTreant.rootSlamRadius, () -> get().bosses.ancientTreant.rootSlamRadius);
		TUNABLES.register("bosses.ancientTreant.rootSlamDamage", "Ancient Treant Root Slam peak damage",
				defaults.bosses.ancientTreant.rootSlamDamage, () -> get().bosses.ancientTreant.rootSlamDamage);
		TUNABLES.register("bosses.ancientTreant.rootSlamTelegraphTicks", "Ancient Treant Root Slam telegraph ticks",
				defaults.bosses.ancientTreant.rootSlamTelegraphTicks, () -> get().bosses.ancientTreant.rootSlamTelegraphTicks);
		TUNABLES.register("bosses.ancientTreant.rootSlamCooldownTicks", "Ancient Treant Root Slam cooldown (ticks)",
				defaults.bosses.ancientTreant.rootSlamCooldownTicks, () -> get().bosses.ancientTreant.rootSlamCooldownTicks);
		TUNABLES.register("bosses.ancientTreant.rootSlowTicks", "Ancient Treant Root Slam Slowness duration (ticks)",
				defaults.bosses.ancientTreant.rootSlowTicks, () -> get().bosses.ancientTreant.rootSlowTicks);
		TUNABLES.register("bosses.ancientTreant.rootSlowAmplifier", "Ancient Treant Root Slam Slowness amplifier",
				defaults.bosses.ancientTreant.rootSlowAmplifier, () -> get().bosses.ancientTreant.rootSlowAmplifier);
		TUNABLES.register("bosses.ancientTreant.summonCooldownTicks", "Ancient Treant Phase 2 summon cooldown (ticks)",
				defaults.bosses.ancientTreant.summonCooldownTicks, () -> get().bosses.ancientTreant.summonCooldownTicks);
		TUNABLES.register("bosses.ancientTreant.summonMaxActive", "Ancient Treant max active summoned adds",
				defaults.bosses.ancientTreant.summonMaxActive, () -> get().bosses.ancientTreant.summonMaxActive);
		TUNABLES.register("bosses.ancientTreant.summonCount", "Ancient Treant adds summoned per pulse",
				defaults.bosses.ancientTreant.summonCount, () -> get().bosses.ancientTreant.summonCount);
		TUNABLES.register("bosses.ancientTreant.phase2HpFraction", "Ancient Treant Phase 2 HP threshold fraction",
				defaults.bosses.ancientTreant.phase2HpFraction, () -> get().bosses.ancientTreant.phase2HpFraction);
		TUNABLES.register("bosses.ancientTreant.phase2SpeedMultiplier", "Ancient Treant Phase 2 speed multiplier",
				defaults.bosses.ancientTreant.phase2SpeedMultiplier, () -> get().bosses.ancientTreant.phase2SpeedMultiplier);
		TUNABLES.register("bosses.ancientTreant.phase2CooldownMultiplier", "Ancient Treant Phase 2 cooldown multiplier",
				defaults.bosses.ancientTreant.phase2CooldownMultiplier, () -> get().bosses.ancientTreant.phase2CooldownMultiplier);
		TUNABLES.register("bosses.ancientTreant.bossBarRange", "Ancient Treant boss health bar range",
				defaults.bosses.ancientTreant.bossBarRange, () -> get().bosses.ancientTreant.bossBarRange);
	}

	private static MageArenaConfig.SpellKeyword spellOr(String spellId, MageArenaConfig.SpellKeyword fallback) {
		MageArenaConfig.SpellKeyword k = get().voice.spells.get(spellId);
		return k != null ? k : fallback;
	}

	public record ReloadResult(boolean ok, int warningCount, String error) {
		static ReloadResult ok(int warningCount) {
			return new ReloadResult(true, warningCount, null);
		}

		static ReloadResult failed(String error) {
			return new ReloadResult(false, 0, error);
		}
	}
}
