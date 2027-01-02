package com.magearena.config;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Typed model of config/mage_arena.json.
 *
 * <p>Every field here is a tunable. Default values are the spec values, or proposals marked
 * "proposal" in CONTEXT.md. Hard caps from spec 13 are enforced by {@link ConfigValidator}.
 * Gson fills missing JSON fields from these field initializers, so partial files keep defaults.
 */
public final class MageArenaConfig {
	public int schemaVersion = 1;
	/** Version of spell balance defaults (1 = full balance overhaul). Older files migrate untouched defaults safely. */
	public int balanceDefaultsVersion = 0;

	public Accessibility accessibility = new Accessibility();
	public Mana mana = new Mana();
	public Combat combat = new Combat();
	public Fx fx = new Fx();
	public Chat chat = new Chat();
	public Voice voice = new Voice();
	public Spells spells = new Spells();
	public Binding binding = new Binding();
	public World world = new World();
	public Fusion fusion = new Fusion();
	public Items items = new Items();
	public Armor armor = new Armor();
	public Relics relics = new Relics();
	public Mobs mobs = new Mobs();
	public Companions companions = new Companions();
	public Bosses bosses = new Bosses();

	/** World generation, flag chain, and dungeon engine tunables (S05, spec 11). */
	public static final class World {
		/** Distance range from world spawn to Flag 1 (spec 11.1: 1500..2500). */
		public double flagFirstMinDistance = 1500.0;
		public double flagFirstMaxDistance = 2500.0;
		/** Target distance between consecutive Overworld flags (spec 11.1: ~2000). */
		public double flagSpacing = 2000.0;
		/** Deterministic seeded jitter applied to flag spacing (blocks). */
		public double flagSpacingVariance = 250.0;
		/** Number of flags placed in the Nether (1 default = Flag 4; config allows up to 2). */
		public int netherFlagCount = 1;
		/** Distance range from Nether origin (0,0) to a Nether flag (spec 11.1: 700..900). */
		public double netherFlagMinDistance = 700.0;
		public double netherFlagMaxDistance = 900.0;
		/** Radius and horizontal step used when searching for a suitable biome near a flag target. */
		public int biomeSearchRadius = 2048;
		public int biomeSearchStep = 32;
		/** Minutes a non-cleared dungeon may remain empty before resetting (spec 11.2: 20). */
		public int dungeonResetMinutes = 20;
		/** Max blocks placed per server tick by the chunk-safe placement scheduler. */
		public int maxBlocksPerPlacementTick = 256;
		/** Elapsed-time budget for placement writes and deferred-operation inspection per server tick. */
		public int placementTimeBudgetMillis = 4;
		/** Maximum terrain-foundation steps examined per natural-plan tick. */
		public int naturalPlanMaxOperationsPerTick = 256;
		/** Elapsed-time budget for natural-plan foundation work per server tick. */
		public int naturalPlanTimeBudgetMillis = 4;
		/** Duration in ticks of the Flag Altar rising animation. */
		public int flagRiseTicks = 60;
		/** Radius (blocks) around a dungeon center where players count as inside for UI/reset rules. */
		public double dungeonDetectRadius = 48.0;
		/** Global multiplier applied to placeholder/dungeon boss max HP. */
		public double bossDefaultHpMultiplier = 1.0;
		/** S17 Hollow Titan Oak dungeon tunables (spec 11.1, 11.2). */
		public HollowTitanOak hollowTitanOak = new HollowTitanOak();
	}

	/** Tunables specific to Flag Dungeon 1: Hollow Titan Oak (S17). */
	public static final class HollowTitanOak {
		/** Detection radius covering the 130x130 footprint and +90 / -40 vertical span. */
		public int detectRadius = 96;
		/** Max concurrent extra mobs alive across all nest rooms in one tree instance. */
		public int nestMaxActiveMobs = 6;
		/** Ticks between nest spawn pulses while a player is near a nest room. */
		public int nestSpawnCooldownTicks = 160;
		/** Horizontal/3D trigger distance from a nest room center to wake spider/cave-spider spawns. */
		public double nestTriggerRange = 14.0;
		/** Interval (ticks) between ambient forest/creak sound cues inside the tree. */
		public int ambientSoundIntervalTicks = 140;
		/** Cap on ambient drifting spore/leaf particles emitted per pulse (respects reduceMotion). */
		public int ambientParticleCap = 12;
		/** Oak logs dropped as Flag 1 dungeon resource flavor inside each hidden room stash. */
		public int hiddenChestLogs = 6;
		/** Flag 1 extra resource flavor bonus oak logs granted upon completing the tree chest claim. */
		public int chestBonusLogs = 8;
	}

	public static final class Accessibility {
		/** Disables screen shake and strong flashes (spec 01). */
		public boolean reduceMotion = false;
	}

	public static final class Mana {
		/** Maximum mana. Hard cap 200 (spec 13). */
		public int cap = 200;
		/** Base max mana before armor bonuses (spec 02 2.1). */
		public int baseMax = 100;
		/** Mana regenerated per second (spec 02 2.1). */
		public int regenPerSecond = 3;
	}

	/** Spell tunables. Base values are spec 05 level I values. */
	public static final class Spells {
		public MagicMissile magicMissile = new MagicMissile();
		public FireBall fireBall = new FireBall();
		public Freeze freeze = new Freeze();
		public WormHole wormHole = new WormHole();
		public StickyTongue stickyTongue = new StickyTongue();
		public DragonsBreath dragonsBreath = new DragonsBreath();
		public PixieDust pixieDust = new PixieDust();
		public Polymorph polymorph = new Polymorph();
		public Thunderbolt thunderbolt = new Thunderbolt();
		public DarkBlast darkBlast = new DarkBlast();
		public Wisp wisp = new Wisp();
		public Rock rock = new Rock();
		public DivineLight divineLight = new DivineLight();
		public Blink blink = new Blink();
		public Doom doom = new Doom();
		public Bubble bubble = new Bubble();
		public Levels levels = new Levels();
		/** Chat throttle is in {@link Chat}. */
	}

	public static final class MagicMissile {
		/** Base mana cost (spec 05: 15). */
		public int manaCost = 15;
		/** Base cooldown in seconds (spec 05: 6). */
		public double cooldownSeconds = 6.0;
		/** Missiles at level I, II, III (spec 05: 3, 5, 7). Level III is one unified helix bolt. */
		public int missilesLevel1 = 3;
		public int missilesLevel2 = 5;
		public int missilesLevel3 = 7;
		/** Direct damage per missile at level I, in HP (spec 05: 2 HP each). */
		public double missileDamage = 2.0;
		/** Optional Level II damage multiplier override (-1 = use global spells.levels.damageLevel2). */
		public double damageMultLevel2 = 1.15;
		/** Optional Level III damage multiplier override (-1 = use global spells.levels.damageLevel3). */
		public double damageMultLevel3 = 1.25;
		/** Auto-target range in blocks (human decision: 24). The player does not aim. */
		public double targetRange = 24.0;
		/** Maximum turn toward the target per tick, in degrees. Proposal. */
		public double turnRate = 25.0;
		/** Ticks between target searches while a missile has no target. Proposal. */
		public int retargetInterval = 5;
		/** Flight speed in blocks per tick. Proposal. */
		public double speedBlocksPerTick = 0.7;
		/** Maximum flight time in ticks. A missile without a hit expires here. Proposal. */
		public int lifetimeTicks = 80;
		/** Safety cap on Magic Missiles alive at once on the server. Proposal. */
		public int maxActive = 128;
		/** Angle between neighbouring level I and II missiles at launch, in degrees. Proposal. */
		public double spreadDegrees = 12.0;
		/** Distance from the target box that still counts as a hit, in blocks. Proposal. */
		public double hitMargin = 0.3;

		/** Target filters. Bosses are always valid. Players only when the pvp rule is on. */
		/** Hostile mobs (monster category). Default on. */
		public boolean targetHostile = true;
		/** Mobs whose current target is the caster. Default on. */
		public boolean targetAggroOnCaster = true;
		/** Passive animals and other non-hostile mobs. Default off (spec: never). */
		public boolean targetPassive = false;
		/** Tamed pets and owned mobs. Default off (spec: never). */
		public boolean targetTamed = false;
		/** Villagers and wandering traders. Default off (spec: never). */
		public boolean targetVillagers = false;

		/** Level III: after the unified bolt has travelled this many blocks, it splits per valid target. Proposal. */
		public double splitDistance = 4.0;
		/** Level III: helix radius around the bolt axis, in blocks. Proposal. */
		public double helixRadius = 0.35;
		/** Level III: helix spin per tick, in degrees. Proposal. */
		public double helixSpinDegreesPerTick = 30.0;
	}

	/** Fire Ball tunables (S04, spec 05 / 06 / 07 / 08). Base values are level I. */
	public static final class FireBall {
		/** Base mana cost (spec 05: 20). */
		public int manaCost = 20;
		/** Optional Level III mana cost override (-1 = use global spells.levels.manaLevel3). */
		public int manaCostLevel3 = 26;
		/** Base cooldown in seconds (spec 05: 5; level III x0.8 = 4.0 s). */
		public double cooldownSeconds = 5.0;
		/** Direct hit damage at level I, in HP (spec 05: 16 HP, x level multiplier). */
		public double directDamage = 16.0;
		/** Burn duration applied to non-immune living targets, in seconds (spec 05: 5 s). */
		public int burnSeconds = 5;
		/** Arcing projectile launch speed in blocks per tick. Proposal. */
		public double speedBlocksPerTick = 0.85;
		/** Upward launch boost added to look direction before scaling (gives a slight arc). Proposal. */
		public double upwardBoost = 0.08;
		/** Gravity subtracted from vertical velocity per tick. Proposal. */
		public double gravityPerTick = 0.035;
		/** Maximum flight time in ticks before expiring. Proposal. */
		public int lifetimeTicks = 100;
		/** Safety cap on Fire Balls alive at once on the server. Proposal. */
		public int maxActive = 64;
		/** Target bounding-box inflation margin for projectile hits, in blocks. Proposal. */
		public double hitMargin = 0.45;
		/** Damage / ignition / melt splash radius at level I/II/III (spec 05 / S04). */
		public double glassRadiusLevel1 = 2.5;
		public double glassRadiusLevel2 = 3.4;
		public double glassRadiusLevel3 = 4.4;
		/** Creeper explosion power per level (spec 07: 8 / 10 / 12, capped at combat.explosionPowerCap = 16). */
		public double creeperPowerLevel1 = 8.0;
		public double creeperPowerLevel2 = 10.0;
		public double creeperPowerLevel3 = 12.0;
		/** Extra Creeper explosion power per Arcane Rank point (spec 08 hook: +0.1 per point, max +2.0). */
		public double creeperPowerPerArcaneRank = 0.1;
		public double creeperMaxArcaneRankBonus = 2.0;
		/** Additional bonus multiplier when hitting a charged Creeper (still capped at combat.explosionPowerCap). Proposal. */
		public double chargedCreeperBonus = 2.0;
		/** Fraction of blast damage negated when the caster hits themselves (spec 05: 0.7 = 70% less). */
		public double selfDamageReduction = 0.7;
		/** Damage multiplier applied against #mage_arena:bosses (spec 06: 0.5 = 50%). */
		public double bossDamageMultiplier = 0.5;
		/** Fraction of direct damage applied as splash at the outer edge of the blast radius. Proposal. */
		public double splashDamageMultiplier = 0.65;
		/** Level III slow, straight, homing speed in blocks per tick (~1/3 of level I). Proposal. */
		public double level3SpeedBlocksPerTick = 0.28;
		/** Level III crosshair lock-on range in blocks. Proposal. */
		public double level3LockRange = 32.0;
		/** Level III maximum steering turn toward the locked target, degrees per tick. Proposal. */
		public double level3TurnRateDegrees = 18.0;
		/** Level III meteor impact breaks non-protected blocks like TNT (still respects mobGriefing & spawn protection). */
		public boolean level3BreakBlocks = true;
		/** Level III TNT-style crater radius in blocks (hard-blocks obsidian/deepslate/bedrock remain protected). */
		public double level3CraterRadius = 3.2;
		/** Whether blocks broken by the Level III crater drop items like a TNT explosion. */
		public boolean level3DropBlocks = true;
	}

	/** Freeze tunables (S06, spec 05 / 06). Base values are level I. */
	public static final class Freeze {
		/** Base mana cost (spec 05: 25). */
		public int manaCost = 25;
		/** Base cooldown in seconds (spec 05: 8). */
		public double cooldownSeconds = 8.0;
		/** Base damage at level I, in HP (balance overhaul: 5.0; spec 05 baseline: 4). */
		public double baseDamage = 5.0;
		/** Maximum raycast range in blocks. Proposal. */
		public double rayRange = 32.0;
		/** Frozen duration in seconds per level (spec 05: 4 / 5 / 6 s). */
		public double durationLevel1 = 4.0;
		public double durationLevel2 = 5.0;
		public double durationLevel3 = 6.0;
		/** Area pulse/nova radius per level (spec 05: single at I, 3 at II, 6 at III). */
		public double radiusLevel2 = 3.0;
		public double radiusLevel3 = 6.0;
		/** Extra seconds before temporary frosted ice / ground frost restores if not thawed. Proposal. */
		public double groundFrostExtraSeconds = 2.0;
		/** Radius around a Worm Hole portal where Freeze closes it. Proposal. */
		public double portalCloseRadius = 2.5;
	}

	/** Worm Hole tunables (S06, spec 05 / 06). Base values are level I. */
	public static final class WormHole {
		/** Base mana cost (spec 05: 35). */
		public int manaCost = 35;
		/** Cooldown in seconds started AFTER expiry or Freeze closure (spec 05: 15). */
		public double cooldownSeconds = 15.0;
		/** Portal active duration in seconds per level (spec 05: 25 / 40 / 60 s). */
		public double durationLevel1 = 25.0;
		public double durationLevel2 = 40.0;
		public double durationLevel3 = 60.0;
		/** Maximum link range in blocks per level (spec 05: 60 / 120 / 250). */
		public double rangeLevel1 = 60.0;
		public double rangeLevel2 = 120.0;
		public double rangeLevel3 = 250.0;
		/** Portal trigger radius in blocks. Proposal. */
		public double portalRadius = 1.25;
		/** Per-entity re-entry cooldown in ticks to prevent ping-pong loops. Proposal. */
		public int entityCooldownTicks = 25;
		/** Level III Speed buff duration for allies exiting the portal (seconds). Proposal. */
		public double allySpeedSeconds = 6.0;
		/** Level III Speed amplifier (0 = Speed I, 1 = Speed II). Proposal. */
		public int allySpeedAmplifier = 1;
	}

	/** Sticky Tongue tunables (S06, spec 05 / 06). Base values are level I. */
	public static final class StickyTongue {
		/** Base mana cost (spec 05: 20). */
		public int manaCost = 20;
		/** Base cooldown in seconds (spec 05: 10). */
		public double cooldownSeconds = 10.0;
		/** Reach range in blocks per level (spec 05: 15 / 22 / 30). */
		public double rangeLevel1 = 15.0;
		public double rangeLevel2 = 22.0;
		public double rangeLevel3 = 30.0;
		/** Hit margin around entities/items along the tongue ray, blocks. Proposal. */
		public double hitMargin = 0.65;
		/** Maximum pull speed applied to targets (blocks/tick). Proposal. */
		public double pullSpeed = 1.45;
		/** Upward lift added when pulling targets or disarming items. Proposal. */
		public double pullLift = 0.32;
		/** Level III block grapple swing speed toward the anchor block. Proposal. */
		public double grappleSpeed = 1.55;
		/** Level III upward lift added to block grapple swings. Proposal. */
		public double grappleLift = 0.36;
		/** Level II item pull corridor radius around the aim ray (blocks). Proposal. */
		public double itemPullRadius = 2.5;
		/** Level III sustained tether/grapple hold duration (seconds). */
		public double level3HoldSeconds = 1.15;
		/** Level III sustained reel velocity applied each pulse (blocks/tick). */
		public double level3ReelSpeed = 0.85;
		/** Level III tether pulse/beam-refresh interval (ticks). */
		public int level3PulseIntervalTicks = 2;
	}

	/** Dragon's Breath tunables (S07, spec 05 / 06). Base values are level I. */
	public static final class DragonsBreath {
		/** Base mana cost (spec 05: 40). */
		public int manaCost = 40;
		/** Base cooldown in seconds (spec 05: 18). */
		public double cooldownSeconds = 18.0;
		/** Total damage distributed across the cone duration at level I (spec 05: ~10 HP). */
		public double totalDamage = 10.0;
		/** Cone duration in seconds per level (spec 05: 2 / 3 / 4 s). */
		public double durationLevel1 = 2.0;
		public double durationLevel2 = 3.0;
		public double durationLevel3 = 4.0;
		/** Forward cone range in blocks per level. Proposal. */
		public double rangeLevel1 = 8.0;
		public double rangeLevel2 = 10.0;
		public double rangeLevel3 = 11.0;
		/** Half-angle of the forward cone in degrees (wider at II / III). Proposal. */
		public double coneHalfAngleLevel1 = 26.0;
		public double coneHalfAngleLevel2 = 40.0;
		public double coneHalfAngleLevel3 = 44.0;
		/** Ticks between cone damage pulses (distributes totalDamage smoothly). Proposal. */
		public int tickInterval = 5;
		/** Lingering purple cloud duration in seconds (spec 05: 4 s). */
		public double cloudDurationSeconds = 4.0;
		/** Lingering cloud radius in blocks per level. Proposal. */
		public double cloudRadiusLevel1 = 2.5;
		public double cloudRadiusLevel2 = 3.5;
		public double cloudRadiusLevel3 = 4.5;
		/** Level III lingering damage pool DPS (HP/s). Proposal. */
		public double poolDamagePerSecond = 3.0;
	}

	/** Pixie Dust tunables (S07, spec 05 / 06). Base values are level I. */
	public static final class PixieDust {
		/** Base mana cost (spec 05: 30). */
		public int manaCost = 30;
		/** Base cooldown in seconds (spec 05: 12). */
		public double cooldownSeconds = 12.0;
		/** Speed I + Slow Falling duration in seconds (spec 05: 6 / 10 / 10 s). */
		public double buffSecondsLevel1 = 6.0;
		public double buffSecondsLevel2 = 10.0;
		public double buffSecondsLevel3 = 10.0;
		/** Radius around caster in which nearby hostile mobs are blinded. Proposal. */
		public double blindRadius = 6.0;
		/** Blindness duration applied to nearby hostile mobs (spec 05: 2 s). */
		public double blindSeconds = 2.0;
		/** Level II+ healing trail radius in blocks. Proposal. */
		public double trailHealRadius = 2.5;
		/** Level II+ HP healed per ally per trail pulse. Proposal. */
		public double trailHealAmount = 1.5;
		/** Level II+ trail pulse interval in ticks. Proposal. */
		public int trailIntervalTicks = 10;
		/** Level II+ trail duration in seconds. Proposal. */
		public double trailDurationSeconds = 10.0;
		/** Version of Pixie Dust Level III defaults (1 = 10 s dual-mode mobility). Older files trigger migration. */
		public int pixieDefaultsVersion = 0;
		/** Level III dual-mode mobility duration in seconds (10 s = 200 ticks). */
		public double mobilityDurationSeconds = 10.0;
		/** Level III airborne directional flight speed relative to normal vanilla walking speed baseline (0.5x). */
		public double flightSpeedMultiplier = 0.5;
		/** Level III grounded walking speed relative to normal vanilla walking speed baseline (3.0x, Speed I compensated). */
		public double groundSpeedMultiplier = 3.0;
		/** @deprecated Legacy hover field kept for old JSON compatibility; no longer governs Level III. */
		@Deprecated
		public double hoverSeconds = 3.0;
		/** @deprecated Legacy hover cap kept for old JSON compatibility; does not clamp mobilityDurationSeconds. */
		@Deprecated
		public double maxHoverSeconds = 4.0;
		/** @deprecated Legacy hover climb speed kept for old JSON compatibility. */
		@Deprecated
		public double hoverUpwardSpeed = 0.06;
		/** @deprecated Legacy hover horizontal clamp kept for old JSON compatibility. */
		@Deprecated
		public double hoverMaxHorizontalSpeed = 0.45;
		/** Safe Slow Falling duration granted whenever Level III mobility ends (seconds). Proposal. */
		public double safeFallSeconds = 4.0;
	}

	/** Polymorph tunables (S07, spec 05 / 06). Base values are level I. */
	public static final class Polymorph {
		/** Base mana cost (spec 05: 45). */
		public int manaCost = 45;
		/** Base cooldown in seconds (spec 05: 25). */
		public double cooldownSeconds = 25.0;
		/** Radius in blocks per level (spec 05: 5 / 8 / 12). */
		public double radiusLevel1 = 5.0;
		public double radiusLevel2 = 8.0;
		public double radiusLevel3 = 12.0;
		/** Duration in seconds per level (spec 05: 8 / 12 / 12 s). */
		public double durationLevel1 = 8.0;
		public double durationLevel2 = 12.0;
		public double durationLevel3 = 12.0;
		/** Level III delay before taking damage ends the sheep form (spec 05: 1 s). */
		public double level3BreakDelaySeconds = 1.0;
	}

	/** Thunderbolt tunables (S08, spec 05.2 / 06). Base values are level I. */
	public static final class Thunderbolt {
		/** Base mana cost when bound (spec 05.2: 60). */
		public int manaCost = 60;
		/** Base cooldown in seconds when bound (spec 05.2: 20). */
		public double cooldownSeconds = 20.0;
		/** Base magic_lightning damage per strike at level I, in HP (spec 05.2: ~20 HP). */
		public double baseDamage = 20.0;
		/** Optional Level II damage multiplier override (-1 = use global spells.levels.damageLevel2). */
		public double damageMultLevel2 = 1.15;
		/** Optional Level III damage multiplier override (-1 = use global spells.levels.damageLevel3). */
		public double damageMultLevel3 = 1.25;
		/** Maximum target raycast range in blocks. Proposal. */
		public double targetRange = 36.0;
		/** Strike damage/conversion radius in blocks (matches vanilla lightning reach ~3). */
		public double strikeRadius = 3.0;
		/** Freeze thaw radius triggered on each strike. Proposal. */
		public double thawRadius = 4.0;
		/** Vertical roof check height above strike position (blocks). Proposal. */
		public int roofCheckHeight = 64;
		/** Number of lightning strikes per level (spec 05.2: I=1, II/III multi-strike). */
		public int strikesLevel1 = 1;
		public int strikesLevel2 = 2;
		public int strikesLevel3 = 3;
		/** Horizontal spread radius for additional strikes at level II/III. Proposal. */
		public double strikeSpreadRadius = 2.4;
		/** Ticks between staggered multi-strikes. Proposal. */
		public int strikeIntervalTicks = 6;
		/** Client FX density multiplier. Proposal. */
		public double fxDensity = 1.0;
		/** Level III fire ignition radius around each strike (blocks). */
		public double level3FireRadius = 2.5;
		/** Level III maximum fire blocks placed per strike. */
		public int level3MaxFires = 12;
	}

	/** Dark Blast tunables (S08, spec 05.2 / 06). Base values are level I. */
	public static final class DarkBlast {
		/** Base mana cost when bound (spec 05.2: 80). */
		public int manaCost = 80;
		/** Optional Level II mana cost override (-1 = use global spells.levels.manaLevel2). */
		public int manaCostLevel2 = 95;
		/** Optional Level III mana cost override (-1 = use global spells.levels.manaLevel3). */
		public int manaCostLevel3 = 105;
		/** Base cooldown in seconds when bound (spec 05.2: 25). */
		public double cooldownSeconds = 25.0;
		/** Base magic_dark damage at level I, in HP (spec 05.2: ~30 HP). */
		public double baseDamage = 30.0;
		/** Beam travel length in blocks. Proposal. */
		public double range = 28.0;
		/** Beam half-width (radius) per level (thicker at II / III). Proposal. */
		public double widthLevel1 = 0.6;
		public double widthLevel2 = 1.15;
		public double widthLevel3 = 1.85;
		/** Caster recoil knockback horizontal speed (blocks/tick). Proposal. */
		public double knockbackHorizontal = 1.15;
		/** Caster recoil upward lift (blocks/tick). Proposal. */
		public double knockbackVertical = 0.35;
		/** Maximum weak blocks pierced/broken by a single cast (also capped by fx.tempBlockCapPerCast). Proposal. */
		public int maxBlocksModified = 64;
		/** Maximum block destroySpeed considered "weak" (obsidian=50, bedrock=-1 are never pierced). Proposal. */
		public double maxBreakableHardness = 10.0;
		/** Client FX density multiplier. Proposal. */
		public double fxDensity = 1.0;
	}

	/** Wisp tunables (S08, spec 05.2 / 06). Base values are level I. */
	public static final class Wisp {
		/** Base mana cost when bound (spec 05.2: 25). */
		public int manaCost = 25;
		/** Base cooldown in seconds when bound (spec 05.2: 25). */
		public double cooldownSeconds = 25.0;
		/** Large target search radius in blocks (spec 05.2). Proposal. */
		public double searchRadius = 36.0;
		/** Slow seeking movement speed in blocks per tick. Proposal. */
		public double speedBlocksPerTick = 0.22;
		/** Maximum flight lifetime in ticks before expiring. Proposal. */
		public int lifetimeTicks = 300;
		/** Ticks between retarget scans while active. Proposal. */
		public int retargetIntervalTicks = 10;
		/** Glowing status duration applied on impact, in seconds (spec 05.2: 30 s). */
		public double glowingSeconds = 30.0;
		/** Number of Wisps launched per level (spec 05.2: higher levels track several). */
		public int wispsLevel1 = 1;
		public int wispsLevel2 = 2;
		public int wispsLevel3 = 3;
		/** Target hit distance margin in blocks. Proposal. */
		public double hitMargin = 0.85;
		/** Server-wide cap on active Wisps. Proposal. */
		public int maxActive = 64;
		/** Level III all-mob sweep radius (blocks). */
		public double level3Radius = 30.0;
		/** Level III maximum distinct mobs targeted per cast. */
		public int level3MaxTargets = 32;
	}

	/** Rock tunables (S08, spec 05.2 / 06). Base values are level I. */
	public static final class Rock {
		/** Base mana cost when bound (spec 05.2: 35). */
		public int manaCost = 35;
		/** Base cooldown in seconds when bound (spec 05.2: 25). */
		public double cooldownSeconds = 25.0;
		/** Maximum target placement range in blocks. Proposal. */
		public double targetRange = 20.0;
		/** Horizontal pillar width/depth (spec 05.2: 3). */
		public int width = 3;
		/** Vertical pillar height (spec 05.2: 6). */
		public int height = 6;
		/** Pillar lifetime in seconds (spec 05.2: 25 s). */
		public double durationSeconds = 25.0;
		/** Seconds trimmed from a pillar's remaining lifetime per hit/attack. Proposal. */
		public double shatterSecondsPerHit = 5.0;
		/** Number of pillars erupted per level (spec 05.2: higher levels several pillars). */
		public int pillarsLevel1 = 1;
		public int pillarsLevel2 = 2;
		public int pillarsLevel3 = 3;
		/** Center-to-center spacing between adjacent multi-level pillars (blocks). Proposal. */
		public double pillarSpacing = 3.8;
	}

	/** Divine Light tunables (S09, spec 05.2 / 06). Base values are level I. */
	public static final class DivineLight {
		/** Base mana cost (spec 05.2: 50). */
		public int manaCost = 50;
		/** Optional Level II mana cost override (-1 = use global spells.levels.manaLevel2). */
		public int manaCostLevel2 = 60;
		/** Optional Level III mana cost override (-1 = use global spells.levels.manaLevel3). */
		public int manaCostLevel3 = 70;
		/** Base cooldown in seconds (spec 05.2: 40). */
		public double cooldownSeconds = 40.0;
		/** Health restored to every non-undead living entity inside the beam (spec 05.2: 12 HP). */
		public double healAmount = 12.0;
		/** Beam radius at level I (spec 05.2: 4). */
		public double radiusLevel1 = 4.0;
		/** Beam radius at level II (wider beam). */
		public double radiusLevel2 = 5.5;
		/** Beam radius at level III (widest beam). */
		public double radiusLevel3 = 7.0;
		/** Blindness duration applied to caster in seconds (spec 05.2: 2 s). */
		public double casterBlindSeconds = 2.0;
		/** Undead damage multiplier relative to healAmount (before level multiplier). */
		public double undeadDamageMultiplier = 1.0;
		/** Maximum target beam placement distance in blocks. */
		public double targetRange = 20.0;
		/** Visual height of the sky beam in blocks. */
		public double skyBeamHeight = 24.0;
	}

	/** Blink tunables (S09, spec 05.2 / 06). Base values are level I. */
	public static final class Blink {
		/** Base mana cost (spec 05.2: 20). */
		public int manaCost = 20;
		/** Base cooldown in seconds (spec 05.2: 10). */
		public double cooldownSeconds = 10.0;
		/** Teleport distance at level I in blocks (spec 05.2: 12). */
		public double distanceLevel1 = 12.0;
		/** Teleport distance at level II in blocks. */
		public double distanceLevel2 = 16.0;
		/** Per-hop teleport distance at level III in blocks. */
		public double distanceLevel3 = 14.0;
		/** Number of hops performed at level III (spec 05.2: two hops). */
		public int hopsLevel3 = 2;
		/** Delay between consecutive hops at level III, in ticks. */
		public int hopDelayTicks = 6;
		/** Vertical search range around destination to find safe standing space. */
		public int safeSearchVertical = 4;
		/** Horizontal search radius around destination if exact spot is blocked. */
		public int safeSearchHorizontal = 1;
		/** Anti-exploit minimum server ticks between blink starts per player. */
		public int minTicksBetweenBlinks = 2;
	}

	/** DOOM tunables (S09, spec 05.2 / 06). Base values are level I. */
	public static final class Doom {
		/** Base mana cost (spec 05.2: 90). */
		public int manaCost = 90;
		/** Optional Level II mana cost override (-1 = use global spells.levels.manaLevel2). */
		public int manaCostLevel2 = 100;
		/** Optional Level III mana cost override (-1 = use global spells.levels.manaLevel3). */
		public int manaCostLevel3 = 115;
		/** Base cooldown in seconds (balance overhaul: 50; spec 05.2 baseline: 60). */
		public double cooldownSeconds = 50.0;
		/** Black-hole duration in seconds (spec 05.2: 5). */
		public double durationSeconds = 5.0;
		/** Pull/damage radius at level I (blocks). */
		public double radiusLevel1 = 6.0;
		/** Pull/damage radius at level II (blocks). */
		public double radiusLevel2 = 8.0;
		/** Pull/damage radius at level III (blocks). */
		public double radiusLevel3 = 10.5;
		/** Base damage per second at level I (friendly fire intentional; balance overhaul: 7.0). */
		public double damagePerSecond = 7.0;
		/** Inward pull velocity impulse per pulse at level I. */
		public double pullStrengthLevel1 = 0.22;
		/** Inward pull velocity impulse per pulse at level II. */
		public double pullStrengthLevel2 = 0.32;
		/** Inward pull velocity impulse per pulse at level III. */
		public double pullStrengthLevel3 = 0.44;
		/** Server ticks between pull/damage pulses. */
		public int pulseIntervalTicks = 4;
		/** Hard cap on entities processed per pulse per DOOM zone. */
		public int maxEntitiesPerPulse = 48;
		/** Fractional resistance granted when near an active Rock pillar (0..1). */
		public double rockResistance = 0.75;
		/** Maximum target placement range in blocks. */
		public double targetRange = 20.0;
		/** Hard floor on DOOM cooldown multiplier (50% max cooldown reduction). */
		public double minCooldownMultiplier = 0.5;
		/** Maximum inward speed added by overlapping DOOM zones per pulse. */
		public double maxPullSpeedPerPulse = 0.65;
		/** Visual-only intensity multiplier for the layered DOOM vortex (does not affect gameplay). */
		public double vfxIntensity = 1.0;
		/** Visual-only base particle request per DOOM vortex pulse before level scaling, budget, and LOD. */
		public int vfxPulseParticles = 84;
		/** Maximum inward pull-trail FX packets emitted per DOOM pulse (no extra world scans). */
		public int maxPullTrailsPerPulse = 8;
	}

	/** Bubble tunables (S09, spec 05.2 / 06). Base values are level I. */
	public static final class Bubble {
		/** Base mana cost (spec 05.2: 55). */
		public int manaCost = 55;
		/** Base cooldown in seconds (spec 05.2: 40). */
		public double cooldownSeconds = 40.0;
		/** Shield duration at level I in seconds (spec 05.2: 8). */
		public double durationLevel1 = 8.0;
		/** Shield duration at level II in seconds. */
		public double durationLevel2 = 11.0;
		/** Shield duration at level III in seconds (longer duration). */
		public double durationLevel3 = 14.0;
		/** Total damage pool absorbed at level I (HP). */
		public double absorbPoolLevel1 = 30.0;
		/** Total damage pool absorbed at level II (HP). */
		public double absorbPoolLevel2 = 45.0;
		/** Total damage pool absorbed at level III (HP). */
		public double absorbPoolLevel3 = 60.0;
		/** Projectile detection radius for Level III reflection (blocks). */
		public double reflectRadius = 2.6;
		/** Minimum ticks before the same projectile can be reflected again. */
		public int reflectCooldownTicks = 10;
		/** Hard cap on total reflections for any single projectile (prevents loops). */
		public int maxReflectionsPerProjectile = 2;
		/** Speed multiplier applied to reflected projectiles. */
		public double reflectSpeedMultiplier = 1.1;
		/** Visual scale multiplier for the 3D flying Bubble shell and Level III halo ring (0.4..2.0). */
		public double visualScale = 1.0;
	}

	/** Binding service cost tunables (S08 API, spec 02.3 & 02.4). Binding Table block arrives in S12. */
	public static final class Binding {
		/** Torn Pages required for initial permanent unlock (spec 02.4: 3). */
		public int initialPages = 3;
		/** Torn Pages required to upgrade I -> II (spec 02.3: 2). */
		public int level2Pages = 2;
		/** Mana Dust required to upgrade I -> II (spec 02.3: 8). */
		public int level2ManaDust = 8;
		/** Torn Pages required to upgrade II -> III (spec 02.3: 4). */
		public int level3Pages = 4;
		/** Mana Dust required to upgrade II -> III (spec 02.3: 24). */
		public int level3ManaDust = 24;
		/** Arcane Cores required to upgrade II -> III (spec 02.3: 1). */
		public int level3ArcaneCores = 1;
	}

	/** Level multipliers from spec 02 2.3. Level I is always x1.0. */
	public static final class Levels {
		public double damageLevel2 = 1.5;
		public double areaLevel2 = 1.35;
		public double manaLevel2 = 1.25;
		public double cooldownLevel2 = 1.0;
		public double damageLevel3 = 2.0;
		public double areaLevel3 = 1.75;
		public double manaLevel3 = 1.5;
		public double cooldownLevel3 = 0.8;
	}

	public static final class Combat {
		/** Hard cap on damage multiplier, x4 (spec 13). */
		public double damageMultiplierCap = 4.0;
		/** Hard cap on explosion power, 16 (spec 13). */
		public int explosionPowerCap = 16;
		/** Floor for the cooldown multiplier, x0.5 (spec 13). */
		public double cooldownMultiplierFloor = 0.5;
	}

	/** Co-op Fusion & Different-Spell Orbiting tunables (S10, spec 07). */
	public static final class Fusion {
		/** Time window (server ticks) for pairing two eligible casts (20 ticks = 1.0 s). */
		public int windowTicks = 20;
		/** Maximum distance (blocks, inclusive) between the two casting players. */
		public double distanceBlocks = 2.0;
		/** Hard ceiling on combined effective fusion level (spec 07: max 6 / VI). */
		public int maxEffectiveLevel = 6;
		/** Extended damage multipliers for effective levels IV / V / VI (capped by global x4). */
		public double damageLevel4 = 2.5;
		public double damageLevel5 = 3.0;
		public double damageLevel6 = 3.5;
		/** Extended area/range multipliers for effective levels IV / V / VI. */
		public double areaLevel4 = 2.5;
		public double areaLevel5 = 3.0;
		public double areaLevel6 = 3.5;
		/** Creeper explosion powers for effective levels IV / V / VI (strictly capped at 16). */
		public int explosionPowerLevel4 = 14;
		public int explosionPowerLevel5 = 16;
		public int explosionPowerLevel6 = 16;
		/** Area radius multiplier applied to each spell during a different-spell orbit (spec 07: x1.5). */
		public double orbitAreaMultiplier = 1.5;
		/** Visual helix separation radius (blocks) for synchronized different-spell orbit FX. */
		public double orbitHelixRadius = 0.65;
		/** Visual helix spin speed (degrees/tick) for synchronized different-spell orbit FX. */
		public double orbitSpinDegreesPerTick = 24.0;
		/** Duration (ticks) to emit synchronized orbit helix trail FX after launch. */
		public int orbitFxDurationTicks = 30;
		/** Safety cap on simultaneously queued pending casts waiting for a co-op partner. */
		public int maxPendingCasts = 64;
		/** Safety cap on active orbit FX pairs tracked simultaneously. */
		public int maxActiveOrbits = 64;
	}

	public static final class Fx {
		/** Per-cast particle budget at spell level I (spec 01). */
		public int particleBudgetLevel1 = 300;
		/** Per-cast particle budget at spell level III (spec 01). */
		public int particleBudgetLevel3 = 600;
		/** Global particle size multiplier applied across all spell particles (rings, glow, sparks, smoke, trails). */
		public double particleSize = 0.5;
		/** Scale multiplier for the visible Fire Ball core orb (scaled per level). */
		public double fireballScale = 1.0;
		/** Visual-only scale multiplier applied strictly to the Level III Fire Ball core orb (leaves rings/VFX/hitboxes unchanged). */
		public double fireballLevel3CoreScale = 0.82;
		/** Dynamic MC light block level emitted by flying Fire Ball projectiles (air only). */
		public int projectileLightLevel = 12;
		/** Separate cap on active projectile dynamic light blocks (independent of tempBlockCapPerCast). */
		public int projectileLightCap = 64;
		/** Maximum distance (blocks) at which Creeper/TNT explosions triggered by Fire Ball shake the camera. */
		public double explosionShakeMaxDistance = 48.0;
		/** Hard cap on temporary blocks placed by one cast. Proposal: spec 01 requires a cap but gives no number. */
		public int tempBlockCapPerCast = 2000;
		/** Spell Book placement and motion in first person (spec 04). Blocks unless noted. Proposals, tune in game. */
		public Book book = new Book();
	}

	public static final class Book {
		/** Version of the book defaults (S04 fix pass exact defaults = 7). Older files trigger a migration on load. */
		public int bookDefaultsVersion = 0;
		/** Distance in front of the eye. */
		public double forward = 1.0;
		/** Offset to the right of the eye (negative = left). */
		public double right = 0.3;
		/** Offset below the eye (about chest height). */
		public double down = 0.4;
		/** Extra height above the base position. */
		public double hoverHeight = 0.05;
		/** Tilt toward the player, degrees (spec 04: about 15). */
		public double tiltDegrees = -70.0;
		/** Bob amplitude. 0 = no book bob (removed at the user's request; the hand animates instead). */
		public double bobAmplitude = 0.005;
		/** Seconds for one full bob cycle. */
		public double bobPeriodSeconds = 6.5;
		/** Model scale. */
		public double scale = 1.0;
		/** Seconds for the turn spring to settle (critically damped). Dev tunable, 0.02..0.6. */
		public double swaySmoothSeconds = 0.12;
		/** Largest turn-with-camera angle, degrees. Dev tunable, 0..45. */
		public double swayMaxDegrees = 12.0;
		/** How much the book turns when the camera turns (0 = none). Dev tunable. */
		public double swayFactor = 1.0;
		/** First-person hand scale (0.5 = 50% smaller). Dev tunable. */
		public double handScale = 0.5;
		/** Hand offset from the book's position, blocks. Dev tunable. */
		public double handX = 0.16;
		public double handY = 0.38;
		public double handZ = 0.4;
		/** Vanilla first-person hold point in arm coordinates (estimate, calibrate with the marker). */
		public double handHoldX = 0.64;
		public double handHoldY = -0.1;
		public double handHoldZ = -0.73;
		/** Camera follow: 1 = the book and hand turn with the camera's left/right (yaw); 0 = world-fixed yaw. */
		public double yawFollow = 1.0;
		/** Camera follow: 1 = the book and hand follow the camera's up/down (pitch); 0 = pitch not followed. */
		public double pitchFollow = 1.0;
		/** Hand rotation about the hold point, degrees, applied X then Y then Z in the arm's axes. */
		public double handRotX = 58.0;
		public double handRotY = 29.0;
		public double handRotZ = 0.0;
		/** Hand spin (round 11, proposal). 1 = on. Rotation only, about the hold point, on top of the hand rotation. */
		public double handSpinOn = 1.0;
		/** 0 = oscillate back and forth (HAND_SPIN_DEGREES), 1 = continuous full turn. Proposal. */
		public double handSpinMode = 0.0;
		/** Oscillation amplitude, degrees (mode 0). Proposal. */
		public double handSpinDegrees = 4.0;
		/** Seconds per cycle. Proposal (the old wave period). */
		public double handSpinPeriodSeconds = 4.5;
		/** Spin axis in the book's local space: 0 = X, 1 = Y (perpendicular to the cover, default), 2 = Z. Proposal. */
		public double handSpinAxis = 1.0;
		/** Ease: 0 = sine, 1 = smoothstep. Proposal. */
		public double handSpinEase = 0.0;

		/** Additional first-person book rotation (degrees) applied after tiltDegrees (X). */
		public double bookRotY = -90.0;
		public double bookRotZ = 0.0;
		/** 1 = keep the 3D book open after finishing a cast/attack; 0 = close back to idleOpenness. */
		public double bookStayOpen = 1.0;
		/** 3D book openness (0..1) before the first cast or when bookStayOpen is 0. */
		public double bookIdleOpen = 0.08;
		/** 3D book openness (0..1) during charge/release and when kept open after a cast. */
		public double bookCastOpen = 1.0;

		/** Cast animation timing & curves (S03b, spec 04). */
		public double castSpeed = 1.0;
		public double castFlashSeconds = 0.15;
		public double castFlipSeconds = 0.35;
		public double castChargeSeconds = 0.20;
		public double castReleaseSeconds = 0.10;
		public double castRecoilSeconds = 0.10;
		public double castFizzleSeconds = 0.45;
		public double castFlipPages = 4.5;
		public double castSpinMultiplier = 4.0;
		public double castKickDegrees = 9.0;
		public double castRecoilDegrees = 14.0;
		public double castCooldownDim = 0.65;
		public double castGlowBlend = 0.35;

		/** Third-person floating book position (avatar-local), 3-axis rotation (deg), scale, and bob multiplier. */
		public double tpX = 0.2;
		public double tpY = 0.33;
		public double tpZ = -0.5;
		public double tpRotX = -80.0;
		public double tpRotY = -90.0;
		public double tpRotZ = 0.0;
		public double tpScale = 1.0;
		public double tpBobMultiplier = 1.0;
	}

	public static final class Chat {
		/** Minimum time between two identical localized chat messages to one player (spec 03). */
		public int throttleMillis = 1000;
	}

	public static final class Voice {
		/** Seconds after "worm" in which "hole" must be said to cast Worm Hole (spec 03). */
		public int holeWindowSeconds = 5;
		/** Same keyword is accepted once per this many milliseconds on the client (proposal). */
		public int debounceMillis = 1000;
		/** Silero VAD speech probability that opens the keyword spotter (proposal; the CI smoke test uses 0.25). */
		public double vadThreshold = 0.25;
		/** Keep listening this many milliseconds after the last speech frame (600 ms lets trailing blanks flush for polymorph/worm_hole). */
		public int vadHangoverMillis = 600;
		/** Audio from before speech was detected that the keyword spotter also gets, in ms (tuned on the user's recording). */
		public int vadPreRollMillis = 500;
		/** Server: minimum time between two voice packets from one player (proposal, anti-spam). */
		public int serverMinIntervalMillis = 250;
		/** Base microphone input gain multiplier applied before soft-clipping (0.25..4.0). */
		public double inputGain = 1.0;
		/** Enables noise-floor-gated automatic gain normalization for weak microphones. */
		public boolean autoNormalize = true;
		/** Hard upper bound on automatic gain boost so room noise is never over-amplified (1.0..8.0). */
		public double maxAutoGain = 4.0;
		/** Minimum chunk RMS required before auto-normalization boosts signal (below = silence/noise floor). */
		public double noiseFloorRms = 0.012;
		/** Target peak amplitude during auto-normalization (leaves headroom below the 0.98 clip guard). */
		public double normalizeTargetPeak = 0.65;
		/** Target speech RMS during auto-normalization (0.08 boosts weak mics without distorting normal speech). */
		public double normalizeTargetRms = 0.08;
		/** Removes per-chunk DC offset before VAD and keyword spotting. */
		public boolean removeDcOffset = true;
		/** Per-spell keyword settings, keyed by spell id. "worm_hole_exit" is the "hole" word. Boost and threshold are proposals. */
		public Map<String, SpellKeyword> spells = defaultSpells();
		/** Set when the file is written. Files without it get {@link ConfigValidator#migrateVoice}. */
		public int voiceDefaultsVersion = 0;
	}

	public static final class SpellKeyword {
		public String phrase;
		public boolean enabled = true;
		/** Keyword boost passed to sherpa-onnx (":boost"). Proposal, calibrate in Training Grounds. */
		public double boost = 2.0;
		/** Detection threshold passed to sherpa-onnx ("#threshold"). Proposal. */
		public double threshold = 0.25;

		public SpellKeyword() {
		}

		public SpellKeyword(String phrase, double threshold) {
			this.phrase = phrase;
			this.threshold = threshold;
		}

		public SpellKeyword(String phrase, double threshold, double boost) {
			this.phrase = phrase;
			this.threshold = threshold;
			this.boost = boost;
		}
	}

	/** Spell ids and phrases from spec 03. Short words get a stricter threshold (spec 03). */
	public static Map<String, SpellKeyword> defaultSpells() {
		Map<String, SpellKeyword> m = new LinkedHashMap<>();
		double normal = 0.25;
		double shortWord = 0.35;
		// Tuned on the user's recording at normal mic distance (CONTEXT.md, "S04 voice tuning"). A higher boost detects less.
		m.put("fire_ball", new SpellKeyword("fire ball", 0.15, 1.0));
		m.put("freeze", new SpellKeyword("freeze", normal));
		// Tuned for weak microphones (v9, calibrated against the user's 5x recordings in VoiceFourSpellsRecordingTest
		// with maxActivePaths=16, vadHangoverMillis=600, normalizeTargetRms=0.08, and ASR-verified phrase aliases in tools/voice/phrases.tsv).
		m.put("worm_hole", new SpellKeyword("worm", 0.09, 1.0));
		m.put("worm_hole_exit", new SpellKeyword("hole", 0.09, 1.0));
		m.put("magic_missile", new SpellKeyword("magic missile", normal));
		m.put("pixie_dust", new SpellKeyword("pixie dust", 0.17, 1.2));
		m.put("polymorph", new SpellKeyword("polymorph", 0.10, 1.0));
		m.put("sticky_tongue", new SpellKeyword("sticky tongue", normal));
		m.put("dragons_breath", new SpellKeyword("dragon's breath", normal));
		m.put("thunderbolt", new SpellKeyword("thunderbolt", normal));
		m.put("dark_blast", new SpellKeyword("dark blast", normal));
		m.put("wisp", new SpellKeyword("wisp", shortWord));
		m.put("rock", new SpellKeyword("rock", 0.08, 1.0));
		m.put("divine_light", new SpellKeyword("divine light", normal));
		m.put("blink", new SpellKeyword("blink", shortWord));
		m.put("doom", new SpellKeyword("doom", 0.16, 0.6));
		m.put("bubble", new SpellKeyword("bubble", shortWord));
		// Non-spell prop phrase; VoiceNetworking validates a nearby Talking Mirror before responding.
		m.put("mirror_mirror", new SpellKeyword("mirror mirror", normal, 1.0));
		return m;
	}

	/** S11 materials, Spell Essence Fruits, soups, and crafted tools tunables (spec 02.3, 08, 10). */
	public static final class Items {
		public Materials materials = new Materials();
		public Fruits fruits = new Fruits();
		public Soups soups = new Soups();
		public Tools tools = new Tools();
		public Compasses compasses = new Compasses();
		public Npcs npcs = new Npcs();
	}

	/** S14 villager and Gnome Peddler economy, persistence, and spawning tunables. */
	public static final class Npcs {
		public int manaDustEmeralds = 12;
		public int manaDustDailyStock = 3;
		public int bookEmeralds = 4;
		public int paperEmeralds = 1;
		public int emptySoupBowlEmeralds = 2;
		public int logSoupEmeralds = 8;
		public int rockSoupEmeralds = 8;
		public int crystalSoupEmeralds = 12;
		public int mushroomSoupEmeralds = 8;
		public int frogSoupEmeralds = 10;
		public int flagCompassEmeralds = 30;
		public int gnomeCooldownSeconds = 35;
		public int gnomePityTrades = 6;
		public double gnomePageChance = 0.65;
		public int gnomeNaturalSpawnWeight = 12;
		public int gnomeNaturalSpawnMinGroup = 1;
		public int gnomeNaturalSpawnMaxGroup = 1;
		public int gnomeNaturalSpawnAttemptsPerChunk = 1;
	}

	/** S13 chest injection rates; probabilities are fractions in the range 0..1. */
	public static final class Compasses {
		public double flagCompassChestChance = 0.08;
		public double netherFlagCompassChestChance = 0.02;
	}

	public static final class Materials {
		/** Base Mana Dust dropped by Magic Ore (Fortune adds bonus via loot table). */
		public int magicOreMinDust = 1;
		public int magicOreMaxDust = 3;
		/** Additional Mana Dust added to Dungeon Chest claims, on top of the flag table's guaranteed dust. */
		public int dungeonChestManaDust = 8;
		/** Chance (0..1) a vanilla frog drops a Toad (spec 08/10). */
		public double frogToadDropChance = 0.5;
		/** Deepslate ore worldgen vein size and attempts per chunk (~50% of vanilla coal peak density; see CONTEXT.md). */
		public int magicOreVeinSize = 5;
		public int magicOreVeinsPerChunk = 14;
		/** Biome-specific bonus ore attempts per chunk in magical/dark/mountain/swamp biomes. */
		public int magicOreBiomeBonusVeins = 2;
		/** Vertical generation range for deepslate Magic Ore. */
		public int magicOreMinY = -64;
		public int magicOreMaxY = 0;
	}

	public static final class Fruits {
		/** Matching Spell Essence Fruit required to upgrade Level I -> II (spec 02.3: 3). */
		public int costLevel2 = 3;
		/** Matching Spell Essence Fruit required to upgrade Level II -> III (spec 02.3: 6). */
		public int costLevel3 = 6;
		/** Slow crop growth chance (0..1) per random tick when unfertilized. */
		public double cropGrowthChance = 0.08;
		/** Extra growth stages gained when applying Mana Dust fertilizer (1..3). */
		public int manaDustGrowthSteps = 2;
		/** Mana Dust consumed per crop fertilization action. */
		public int manaDustPerFertilize = 1;
		/** Cooldown ticks after eating a fruit to prevent double-consumption. */
		public int eatCooldownTicks = 10;
		/** Seconds the eat animation runs before a fruit upgrade applies (vanilla food = 1.6). */
		public float eatConsumeSeconds = 1.6F;
	}

	public static final class Soups {
		/** Default soup buff duration in seconds (spec 08: 10-15 min = 600-900 s). */
		public int durationSeconds = 720;
		/** Hard stack cap per soup type (spec 08: max 3). */
		public int maxStacks = 3;
		/** Log Soup extra max HP per stack (spec 08: +2 hearts = +4 HP). */
		public double logSoupHealthPerStack = 4.0;
		/** Rock Soup bonus multiplier added per stack to Fire Ball and Dark Blast (spec 08: +10%). */
		public double rockSoupDamageBonusPerStack = 0.10;
		/** Crystal Soup mana regen bonus multiplier per stack (spec 08: +20%). */
		public double crystalSoupRegenBonusPerStack = 0.20;
		/** Crystal Soup Speed effect amplifier (0 = Speed I). */
		public int crystalSoupSpeedAmplifier = 0;
		/** Mushroom Soup Jump Boost amplifier (0 = Jump Boost I, 1 = Jump Boost II). */
		public int mushroomSoupJumpAmplifier = 0;
		/** Frog Soup empty-hand tongue strike range in blocks (spec 08: 8). */
		public double frogSoupRange = 8.0;
		/** Frog Soup empty-hand tongue strike cooldown in seconds (spec 08: 15). */
		public double frogSoupCooldownSeconds = 15.0;
	}

	public static final class Tools {
		/** Excalibur stats (strictly below diamond sword 7 dmg / 1561 durability). */
		public double excaliburAttackDamage = 6.0;
		public int excaliburDurability = 750;
		public double excaliburUndeadBonus = 2.0;

		/** Walking Stick movement & melee bonus. */
		public int walkingStickDurability = 220;
		public double walkingStickSpeedBonus = 0.08;
		public double walkingStickAttackDamage = 3.0;

		/** Fungal Walking Stick variant (speed + mild spore knockback/slow). */
		public int fungalStickDurability = 260;
		public double fungalStickSpeedBonus = 0.10;
		public double fungalStickAttackDamage = 3.5;
		public int fungalStickSlowTicks = 50;

		/** Boinger bounce/knockback tool. */
		public int boingerDurability = 180;
		public double boingerKnockback = 1.65;
		public double boingerUpwardBoost = 0.55;
		public double boingerCooldownSeconds = 1.5;

		/** Ray of Shrink (reversible Attributes.SCALE effect). */
		public int rayOfShrinkDurability = 120;
		public double rayOfShrinkRange = 14.0;
		public double rayOfShrinkScale = 0.5;
		public int rayOfShrinkDurationSeconds = 12;
		public double rayOfShrinkCooldownSeconds = 8.0;

		/** Levitator (range-capped temporary levitation beam). */
		public int levitatorDurability = 120;
		public double levitatorRange = 14.0;
		public int levitatorDurationSeconds = 5;
		public int levitatorAmplifier = 0;
		public double levitatorCooldownSeconds = 7.0;

		/** Throwing Stone (projectile intercept / shield blocking eligible Magic Missiles). */
		public double throwingStoneRange = 16.0;
		public double throwingStoneSpeed = 1.4;
		public double throwingStoneInterceptRadius = 1.75;
		public double throwingStoneDamage = 3.0;
		public int throwingStoneLifetimeTicks = 40;
		public double throwingStoneCooldownSeconds = 1.0;

		/** Bramble Spikes deployable hazard (~2 min = 120 s). */
		public int brambleSpikesDurationSeconds = 120;
		public double brambleSpikesRadius = 2.0;
		public double brambleSpikesDamage = 2.0;
		public int brambleSpikesDamageIntervalTicks = 20;
		public int brambleSpikesSlowTicks = 30;
		public int maxActiveBrambles = 24;

		/** Spore Frog smoke bomb. */
		public double sporeFrogRadius = 4.5;
		public int sporeFrogDurationSeconds = 6;
		public int sporeFrogBlindSeconds = 4;
		public int sporeFrogNauseaSeconds = 5;
		public int sporeFrogParticleBudget = 40;

		/** Frog Balloon (safe capped upward float / glide; no infinite flight). */
		public int frogBalloonDurability = 100;
		public double frogBalloonUpwardVelocity = 0.65;
		public int frogBalloonSlowFallSeconds = 10;
		public double frogBalloonCooldownSeconds = 6.0;
	}

	/** S12 Arcane Armor & Arcane Altar tunables (spec 08). */
	public static final class Armor {
		/** Max mana bonus per Arcane Rank point (spec 08: +5, capped at mana.cap = 200). */
		public int manaPerRank = 5;
		/** Hard cap on total max mana bonus from armor (20 * 5 = 100). */
		public int maxManaBonus = 100;
		/** Spell damage bonus fraction per Arcane Rank point (spec 08: +3% = 0.03). */
		public double damageBonusPerRank = 0.03;
		/** Maximum spell damage bonus fraction from armor (spec 08: +60% = 0.60). */
		public double maxDamageBonus = 0.60;
		/** Spell area bonus fraction per Arcane Rank point (spec 08: +2% = 0.02). */
		public double areaBonusPerRank = 0.02;
		/** Maximum spell area bonus fraction from armor (spec 08: +40% = 0.40). */
		public double maxAreaBonus = 0.40;
		/** Tick interval between armor glow aura particle bursts. */
		public int auraIntervalTicks = 12;
		/** Arcane Core station recipe costs at the Arcane Altar (spec 08). */
		public int arcaneCoreMagicOre = 4;
		public int arcaneCoreManaDust = 8;
		public int arcaneCoreDiamonds = 1;
	}

	/** S12 Spell Book Relic Sockets & 8 Relic effect tunables (spec 08). */
	public static final class Relics {
		/** Heartwood Acorn mana regeneration bonus fraction (spec 08: +25%). */
		public double heartwoodRegenBonus = 0.25;
		/** Toad King's Tongue-Stone Sticky Tongue cooldown reduction fraction (spec 08: -30%). */
		public double tongueStoneCooldownReduction = 0.30;
		/** Toad King's Tongue-Stone swim speed bonus (WATER_MOVEMENT_EFFICIENCY, spec 08: +20%). */
		public double tongueStoneSwimSpeedBonus = 0.20;
		/** Prism Core max ricochet count for Magic Missile & Dark Blast (spec 08: 1). */
		public int prismCoreRicochetCount = 1;
		/** Prism Core ricochet search radius (blocks). */
		public double prismCoreRicochetRange = 14.0;
		/** Ember Heart Fire Ball damage bonus fraction (spec 08: +15%). */
		public double emberHeartFireBallBonus = 0.15;
		/** Ember Heart fire/lava immunity duration in seconds (spec 08: 8 s). */
		public double emberHeartImmunitySeconds = 8.0;
		/** Ember Heart fire/lava immunity cooldown in seconds (spec 08: 90 s). */
		public double emberHeartCooldownSeconds = 90.0;
		/** Lich's Phylactery cooldown in seconds (spec 08: 20 min = 1200 s). */
		public double phylacteryCooldownSeconds = 1200.0;
		/** Sporecap Pendant cooldown in seconds (spec 08: 60 s). */
		public double sporecapCooldownSeconds = 60.0;
		/** Sporecap Pendant blindness duration in seconds (spec 08: 3 s). */
		public double sporecapBlindSeconds = 3.0;
		/** Sporecap Pendant spore cloud radius in blocks. */
		public double sporecapRadius = 5.0;
		/** Storm Feather Blink cooldown reduction fraction (spec 08: -30%). */
		public double stormFeatherBlinkCooldownReduction = 0.30;
		/** Ghast Heart second Fire Ball power multiplier (spec 08: 50% = 0.50). */
		public double ghastHeartSecondPower = 0.50;
		/** Ghast Heart horizontal launch angle offset for the second Fire Ball (degrees). */
		public double ghastHeartSpreadDegrees = 6.0;
	}

	/** S15 regular mobs, swamp frog hazard, and natural spawning tunables (spec 10, rebalanced S15 feedback pass). */
	public static final class Mobs {
		// Threat-tier rebalanced HP values (vanilla Creeper/Zombie=20, Iron Golem=100)
		public double shadowWizardHp = 52.0;
		public double emberWizardHp = 72.0;
		public double skeletonArmyHp = 24.0;
		public double boneDogHp = 32.0;
		public double boggartHp = 38.0;
		public double frogWarriorHp = 44.0;
		public double thornTreantHp = 95.0;
		public double sporelingHp = 16.0;
		public double crystalGolemHp = 130.0;
		public double stormHawkHp = 42.0;

		// Innate armor & toughness values for fair Minecraft 26.4.1 combat progression
		public double shadowWizardArmor = 4.0;
		public double emberWizardArmor = 6.0;
		public double skeletonArmyArmor = 4.0;
		public double boneDogArmor = 2.0;
		public double boggartArmor = 4.0;
		public double frogWarriorArmor = 4.0;
		public double thornTreantArmor = 6.0;
		public double crystalGolemToughness = 4.0;
		public double stormHawkArmor = 4.0;

		// Natural biome spawn weights scaled relative to vanilla Creeper=100 (0 disables spawning)
		// Common: 35-45 | Intermediate: 24-28 | Dangerous: 10-14 | Rare Elite: 5-6
		public int shadowWizardSpawnWeight = 12;
		public int shadowWizardMinGroup = 1;
		public int shadowWizardMaxGroup = 1;
		public int emberWizardSpawnWeight = 14;
		public int emberWizardMinGroup = 1;
		public int emberWizardMaxGroup = 2;
		public int skeletonArmySpawnWeight = 42;
		public int skeletonArmyMinGroup = 2;
		public int skeletonArmyMaxGroup = 4;
		public int boneDogSpawnWeight = 35;
		public int boneDogMinGroup = 1;
		public int boneDogMaxGroup = 2;
		public int boggartSpawnWeight = 24;
		public int boggartMinGroup = 1;
		public int boggartMaxGroup = 2;
		public int frogWarriorSpawnWeight = 28;
		public int frogWarriorMinGroup = 1;
		public int frogWarriorMaxGroup = 2;
		public int thornTreantSpawnWeight = 10;
		public int thornTreantMinGroup = 1;
		public int thornTreantMaxGroup = 1;
		public int sporelingSpawnWeight = 45;
		public int sporelingMinGroup = 2;
		public int sporelingMaxGroup = 3;
		public int crystalGolemSpawnWeight = 5;
		public int crystalGolemMinGroup = 1;
		public int crystalGolemMaxGroup = 1;
		public int stormHawkSpawnWeight = 6;
		public int stormHawkMinGroup = 1;
		public int stormHawkMaxGroup = 2;

		// Shadow Wizard & Ember Wizard spellcasting / Blink retreat
		public double wizardCastRange = 20.0;
		public int wizardSpellCooldownTicks = 55;
		public double wizardBlinkTriggerRange = 5.0;
		public double wizardBlinkDistance = 8.5;
		public int wizardBlinkCooldownTicks = 105;

		// Skeleton Army pack/surround AI
		public double skeletonPackRallyRange = 14.0;
		public int skeletonPackMaxAllies = 4;
		public double skeletonPackAttackDamage = 5.0;

		// Bone Dog circling & ballistic leap AI
		public double boneDogSpeed = 0.38;
		public double boneDogAttackDamage = 6.5;
		public int boneDogAttackCooldownTicks = 18;
		public double boneDogCircleRange = 5.5;
		public double boneDogLeapRange = 8.5;
		public double boneDogLeapVelocity = 1.05;
		public double boneDogLeapMinLift = 0.42;
		public double boneDogLeapMaxLift = 0.72;
		public int boneDogLeapCooldownTicks = 48;

		// Boggart explicit multi-phase mud ambush & burrow AI
		public double boggartAttackDamage = 6.5;
		public int boggartAttackCooldownTicks = 20;
		public double boggartAmbushRange = 9.0;
		public int boggartTelegraphTicks = 12;
		public int boggartSinkTicks = 14;
		public int boggartBurrowTicks = 42;
		public int boggartEmergeTicks = 12;
		public int boggartSurfaceTicks = 70;
		public int boggartBurrowCooldownTicks = 75;

		// Frog Warrior visible tongue-lash AI
		public double frogWarriorAttackDamage = 7.0;
		public int frogWarriorAttackCooldownTicks = 20;
		public double frogWarriorTongueRange = 10.5;
		public double frogWarriorTongueDamage = 4.0;
		public double frogWarriorPullStrength = 0.78;
		public int frogWarriorTongueDurationTicks = 14;
		public int frogWarriorTongueCooldownTicks = 55;

		// Thorn Treant root entangle & fire weakness
		public double thornTreantAttackDamage = 11.0;
		public int thornTreantAttackCooldownTicks = 28;
		public double thornTreantSpeed = 0.20;
		public double thornTreantRootRange = 9.5;
		public int thornTreantRootSlowTicks = 80;
		public int thornTreantRootCooldownTicks = 75;
		public double thornTreantFireWeaknessMultiplier = 2.2;

		// Sporeling rush & single spore burst
		public double sporelingSpeed = 0.35;
		public double sporelingBurstRange = 2.6;
		public double sporelingBurstRadius = 4.2;
		public double sporelingBurstDamage = 5.0;
		public int sporelingNauseaTicks = 110;
		public int sporelingBlindTicks = 65;

		// Crystal Golem enormous brute armor & low-HP single shatter
		public double crystalGolemAttackDamage = 14.0;
		public int crystalGolemAttackCooldownTicks = 32;
		public double crystalGolemAttackReach = 3.6;
		public double crystalGolemArmor = 14.0;
		public double crystalGolemShatterHpFraction = 0.35;
		public double crystalGolemShatterRadius = 5.5;
		public double crystalGolemShatterDamage = 10.0;
		public int crystalGolemShatterShards = 6;

		// Storm Hawk genuine 3D flight, swoop dive & stronger bounded wind push
		public double stormHawkAttackDamage = 8.5;
		public int stormHawkAttackCooldownTicks = 22;
		public double stormHawkFlyingSpeed = 0.42;
		public double stormHawkCruiseAltitude = 5.5;
		public double stormHawkOrbitRadius = 7.0;
		public double stormHawkDiveSpeed = 0.85;
		public double stormHawkDiveTriggerRange = 16.0;
		public int stormHawkDiveCooldownTicks = 65;
		public double stormHawkWindPushStrength = 1.15;
		public double stormHawkWindVerticalLift = 0.52;
		public double stormHawkMaxLaunchVelocity = 1.35;

		// Swamp Frog hazard (vanilla minecraft:frog in swamp biomes only)
		public boolean swampFrogHazardEnabled = true;
		public double swampFrogDamage = 2.0;
		public double swampFrogAggroRange = 3.5;
		public int swampFrogCooldownTicks = 40;
		public int swampFrogMaxTracked = 64;
	}

	/** S16 player-owned companions (Golem & Mushroom Man, spec 08, 09, 10). Never spawned naturally. */
	public static final class Companions {
		// Progression (Novice = 1, Adept = 2, Master = 3)
		public int adeptXpThreshold = 50;
		public int masterXpThreshold = 150;
		public int maxXp = 500;
		public int xpPerHostileKill = 25;

		// Following, teleportation & FX caps
		public double followStartDistance = 4.0;
		public double followStopDistance = 2.5;
		public double teleportDistance = 20.0;
		public int levelUpParticleCount = 24;

		// Golem companion (crafted from Rock + Crystal)
		public double golemHpLevel1 = 45.0;
		public double golemHpLevel2 = 70.0;
		public double golemHpLevel3 = 100.0;
		public double golemDamageLevel1 = 6.0;
		public double golemDamageLevel2 = 9.0;
		public double golemDamageLevel3 = 13.0;
		public double golemArmorLevel1 = 6.0;
		public double golemArmorLevel2 = 9.0;
		public double golemArmorLevel3 = 12.0;
		public double golemMoveSpeed = 0.28;
		public double golemAttackReach = 2.4;
		public int golemAttackCooldownTicks = 22;
		public double golemAggroRange = 16.0;
		public int golemScanIntervalTicks = 10;

		// Mushroom Man companion (crafted from Mushroom + Mushroom; non-attacking distraction buddy)
		public double mushroomHpLevel1 = 24.0;
		public double mushroomHpLevel2 = 38.0;
		public double mushroomHpLevel3 = 56.0;
		public double mushroomMoveSpeed = 0.30;
		public double mushroomBounceVelocity = 0.34;
		public int mushroomBounceIntervalTicks = 32;
		public double mushroomDistractionRadiusLevel1 = 6.0;
		public double mushroomDistractionRadiusLevel2 = 8.0;
		public double mushroomDistractionRadiusLevel3 = 10.0;
		public int mushroomDistractionIntervalLevel1 = 50;
		public int mushroomDistractionIntervalLevel2 = 40;
		public int mushroomDistractionIntervalLevel3 = 30;
		public int mushroomDistractionParticleCount = 8;
	}

	/** S17+ Flag Dungeon boss tunables (spec 10, 11.2). */
	public static final class Bosses {
		public AncientTreant ancientTreant = new AncientTreant();
	}

	/** Ancient Treant (Flag 1 boss, 200 HP default, spec 10). Never spawned naturally. */
	public static final class AncientTreant {
		public double hp = 200.0;
		public double armor = 8.0;
		public double attackDamage = 12.0;
		public double meleeReach = 4.2;
		public int meleeCooldownTicks = 34;
		public double moveSpeed = 0.22;
		public double knockbackResistance = 0.95;
		public double rootSlamRadius = 6.5;
		public double rootSlamDamage = 10.0;
		public int rootSlamTelegraphTicks = 22;
		public int rootSlamCooldownTicks = 110;
		public int rootSlowTicks = 80;
		public int rootSlowAmplifier = 2;
		public int summonCooldownTicks = 240;
		public int summonMaxActive = 4;
		public int summonCount = 2;
		public double phase2HpFraction = 0.5;
		public double phase2SpeedMultiplier = 1.25;
		public double phase2CooldownMultiplier = 0.75;
		public double bossBarRange = 48.0;
	}
}
