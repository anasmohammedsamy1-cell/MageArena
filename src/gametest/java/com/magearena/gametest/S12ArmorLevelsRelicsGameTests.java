package com.magearena.gametest;

import com.magearena.armor.ArcaneArmorData;
import com.magearena.armor.ArcaneArmorRules;
import com.magearena.armor.ArcaneRankService;
import com.magearena.binding.BindingResult;
import com.magearena.block.ArcaneAltarBlock;
import com.magearena.block.BindingTableBlock;
import com.magearena.block.MageBlocks;
import com.magearena.config.ConfigManager;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.core.PlayerMana;
import com.magearena.items.S11Items;
import com.magearena.items.TornPages;
import com.magearena.relic.RelicItems;
import com.magearena.relic.RelicRules;
import com.magearena.relic.RelicService;
import com.magearena.relic.RelicType;
import com.magearena.spell.CastResult;
import com.magearena.spell.CastService;
import com.magearena.spell.CastSource;
import com.magearena.spell.blink.BlinkSpell;
import com.magearena.spell.darkblast.DarkBlastManager;
import com.magearena.spell.fireball.FireBallManager;
import com.magearena.spell.fireball.FireBallSpell;
import com.magearena.spell.missile.MagicMissileSpell;
import com.magearena.spell.missile.MissileManager;
import com.magearena.spell.tongue.StickyTongueSpell;
import com.magearena.world.flag.FlagProgress;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;

/**
 * S12 GameTests covering Arcane Altar (Tiers I-V, Flag/base gates, Arcane Core crafting, rollback),
 * Arcane Rank bonuses & caps, Binding Table (3 / 2+8 / 4+24+1), Relic sockets (Flag 3 gate & duplicates),
 * all 8 Relics individually, and clean removal / global caps (x4, 200, x0.5, 16).
 */
public class S12ArmorLevelsRelicsGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";

	private static void clearState(GameTestHelper h) {
		FireBallManager.clear(h.getLevel().getServer());
		MissileManager.clear();
		DarkBlastManager.clear();
		RelicService.clearAll();
	}

	@SuppressWarnings("removal")
	private static ServerPlayer survivalPlayer(GameTestHelper h, double x, double z) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setAttached(MageAttachments.PLAYER_DATA,
				new PlayerMageData(100, Map.of(), 0, Map.of(), 0, List.of(), Map.of(), ""));
		p.setPos(h.absoluteVec(new Vec3(x, 2.0, z)));
		p.getAbilities().instabuild = false;
		p.setHealth(p.getMaxHealth());
		PlayerMana.setMana(p, 100);
		return p;
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s12_altar_tiers")
	public void arcaneAltarUpgradesTiersOneToFiveAndEnforcesGates(GameTestHelper h) {
		clearState(h);
		ServerLevel level = h.getLevel();
		BlockPos pos = h.absolutePos(new BlockPos(2, 2, 2));
		ServerPlayer p = survivalPlayer(h, 2.5, 3.5);

		// Reject non-armor
		h.assertTrue(ArcaneAltarBlock.tryUpgradeArmor(level, p, pos, new ItemStack(Items.STICK))
				== ArcaneArmorRules.UpgradeResult.INVALID_ITEM, "non-armor must be rejected");

		// Tier I on leather boots without mats fails
		ItemStack leather = new ItemStack(Items.LEATHER_BOOTS);
		h.assertTrue(ArcaneAltarBlock.tryUpgradeArmor(level, p, pos, leather)
				== ArcaneArmorRules.UpgradeResult.INSUFFICIENT_MANA_DUST, "missing dust must fail Tier I");

		// Tier I succeeds with 8 dust + 1 ore
		p.getInventory().add(new ItemStack(S11Items.MANA_DUST, 8));
		p.getInventory().add(new ItemStack(MageBlocks.MAGIC_ORE_ITEM, 1));
		h.assertTrue(ArcaneAltarBlock.tryUpgradeArmor(level, p, pos, leather)
				== ArcaneArmorRules.UpgradeResult.SUCCESS, "Tier I leather upgrade must succeed");
		h.assertTrue(ArcaneArmorData.tierOf(leather) == 1, "leather must now be Tier I");

		// Tier II requires Flag 1
		p.getInventory().add(new ItemStack(S11Items.MANA_DUST, 16));
		p.getInventory().add(new ItemStack(MageBlocks.MAGIC_ORE_ITEM, 2));
		h.assertTrue(ArcaneAltarBlock.tryUpgradeArmor(level, p, pos, leather)
				== ArcaneArmorRules.UpgradeResult.FLAG_LOCKED, "Tier II must require Flag 1");

		// With Flag 1, leather is still rejected (Iron min)
		FlagProgress.grantFlag(p, 1);
		h.assertTrue(ArcaneAltarBlock.tryUpgradeArmor(level, p, pos, leather)
				== ArcaneArmorRules.UpgradeResult.BASE_ARMOR_TOO_LOW, "Tier II must require Iron+ base armor");

		// Full I->V on Netherite chestplate with Flags 1..5 and exact costs
		ItemStack neth = new ItemStack(Items.NETHERITE_CHESTPLATE);
		for (int f = 1; f <= 5; f++) {
			FlagProgress.grantFlag(p, f);
		}
		p.getInventory().add(new ItemStack(S11Items.MANA_DUST, 8 + 16 + 24 + 32 + 48));
		p.getInventory().add(new ItemStack(MageBlocks.MAGIC_ORE_ITEM, 1 + 2 + 4 + 6 + 10));
		p.getInventory().add(new ItemStack(S11Items.ARCANE_CORE, 2));
		p.getInventory().add(new ItemStack(Items.NETHERITE_SCRAP, 1));
		for (int tier = 1; tier <= 5; tier++) {
			h.assertTrue(ArcaneAltarBlock.tryUpgradeArmor(level, p, pos, neth)
					== ArcaneArmorRules.UpgradeResult.SUCCESS, "Tier " + tier + " must succeed");
			h.assertTrue(ArcaneArmorData.tierOf(neth) == tier, "expected tier " + tier);
		}
		h.assertTrue(ArcaneAltarBlock.tryUpgradeArmor(level, p, pos, neth)
				== ArcaneArmorRules.UpgradeResult.ALREADY_MAX_TIER, "Tier V must reject further upgrades");
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s12_altar_core")
	public void arcaneAltarCraftsArcaneCoreAndArcaneRankCapsManaAt200(GameTestHelper h) {
		clearState(h);
		ServerLevel level = h.getLevel();
		BlockPos pos = h.absolutePos(new BlockPos(2, 2, 2));
		ServerPlayer p = survivalPlayer(h, 2.5, 3.5);

		h.assertTrue(!ArcaneAltarBlock.tryCraftArcaneCore(level, p, pos), "missing ingredients must fail");
		p.getInventory().add(new ItemStack(MageBlocks.MAGIC_ORE_ITEM, 4));
		p.getInventory().add(new ItemStack(S11Items.MANA_DUST, 8));
		p.getInventory().add(new ItemStack(Items.DIAMOND, 1));
		h.assertTrue(ArcaneAltarBlock.tryCraftArcaneCore(level, p, pos), "Arcane Core craft must succeed");
		h.assertTrue(p.getInventory().countItem(S11Items.ARCANE_CORE) == 1, "must grant 1 Arcane Core");

		// Equip 4x Tier V -> Rank 20 -> max mana capped at 200
		for (EquipmentSlot slot : ArcaneRankService.armorSlots()) {
			ItemStack piece = new ItemStack(switch (slot) {
				case HEAD -> Items.NETHERITE_HELMET;
				case CHEST -> Items.NETHERITE_CHESTPLATE;
				case LEGS -> Items.NETHERITE_LEGGINGS;
				default -> Items.NETHERITE_BOOTS;
			});
			ArcaneArmorData.setTier(piece, 5);
			p.setItemSlot(slot, piece);
		}
		h.assertTrue(ArcaneRankService.refresh(p) == 20, "4x Tier V must yield rank 20");
		h.assertTrue(PlayerMana.maxMana(p) == 200, "max mana must cap at 200, got " + PlayerMana.maxMana(p));
		h.assertTrue(ArcaneRankService.auraTier(p) == 4, "rank 20 aura tier must be 4");
		h.assertTrue(Math.abs(ArcaneRankService.applyDamageMultiplier(p, 3.5) - 4.0) < 1e-6,
				"Arcane Rank damage must hard-cap at x4.0");
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s12_binding_table")
	public void bindingTableBindsAndUpgradesThunderboltThroughLevelThree(GameTestHelper h) {
		clearState(h);
		ServerLevel level = h.getLevel();
		BlockPos pos = h.absolutePos(new BlockPos(2, 2, 2));
		ServerPlayer p = survivalPlayer(h, 2.5, 3.5);

		p.getInventory().add(new ItemStack(TornPages.forSpell("thunderbolt").orElseThrow(), 9));
		p.getInventory().add(new ItemStack(S11Items.MANA_DUST, 32));
		p.getInventory().add(new ItemStack(S11Items.ARCANE_CORE, 1));

		h.assertTrue(BindingTableBlock.bindWithFeedback(level, p, pos, "thunderbolt") == BindingResult.SUCCESS,
				"bind 0 -> I (3 pages) must succeed");
		h.assertTrue(BindingTableBlock.bindWithFeedback(level, p, pos, "thunderbolt") == BindingResult.SUCCESS,
				"upgrade I -> II (2 pages + 8 dust) must succeed");
		h.assertTrue(BindingTableBlock.bindWithFeedback(level, p, pos, "thunderbolt") == BindingResult.SUCCESS,
				"upgrade II -> III (4 pages + 24 dust + 1 core) must succeed");
		h.assertTrue(BindingTableBlock.bindWithFeedback(level, p, pos, "thunderbolt") == BindingResult.ALREADY_MAX_LEVEL,
				"upgrade III -> IV must be rejected");
		int lvl = p.getAttachedOrCreate(MageAttachments.PLAYER_DATA).learnedSpells().getOrDefault("thunderbolt", 0);
		h.assertTrue(lvl == 3, "Thunderbolt must be Level III, got " + lvl);
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s12_relic_sockets")
	public void relicSocketsEnforceFlag3AndRejectDuplicates(GameTestHelper h) {
		clearState(h);
		ServerPlayer p = survivalPlayer(h, 2.5, 2.5);

		p.getInventory().add(new ItemStack(RelicItems.HEARTWOOD_ACORN, 2));
		p.getInventory().add(new ItemStack(RelicItems.STORM_FEATHER, 1));

		h.assertTrue(RelicService.equip(p, 0, RelicType.HEARTWOOD_ACORN.id(), true) == RelicRules.SocketResult.SUCCESS,
				"Socket 1 equip must succeed");
		h.assertTrue(RelicService.equip(p, 1, RelicType.STORM_FEATHER.id(), true) == RelicRules.SocketResult.SOCKET_LOCKED,
				"Socket 2 must be locked before Flag 3");

		FlagProgress.grantFlag(p, 3);
		h.assertTrue(RelicService.equip(p, 1, RelicType.HEARTWOOD_ACORN.id(), true) == RelicRules.SocketResult.DUPLICATE_RELIC,
				"duplicate identical relic must be rejected");
		h.assertTrue(RelicService.equip(p, 1, RelicType.STORM_FEATHER.id(), true) == RelicRules.SocketResult.SUCCESS,
				"Socket 2 equip with distinct relic after Flag 3 must succeed");

		// Clean unequip removes persistent effects
		h.assertTrue(p.hasEffect(MobEffects.SLOW_FALLING), "Storm Feather must apply Slow Falling");
		h.assertTrue(RelicService.unequip(p, 1, true), "unequip must succeed");
		h.assertTrue(!p.hasEffect(MobEffects.SLOW_FALLING), "unequip must cleanly remove Slow Falling");
		h.assertTrue(p.getInventory().countItem(RelicItems.STORM_FEATHER) == 1, "unequip must refund Storm Feather");
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s12_relics_regen_cd")
	public void heartwoodTongueStoneAndStormFeatherEffectsApplyAndRemove(GameTestHelper h) {
		clearState(h);
		ServerPlayer p = survivalPlayer(h, 2.5, 2.5);
		int baseRegen = ConfigManager.get().mana.regenPerSecond;

		// Heartwood Acorn (+25% regen)
		RelicService.equip(p, 0, RelicType.HEARTWOOD_ACORN.id(), false);
		h.assertTrue(RelicService.adjustManaRegen(p, baseRegen) > baseRegen, "Heartwood Acorn must boost mana regen");
		RelicService.unequip(p, 0, false);
		h.assertTrue(RelicService.adjustManaRegen(p, baseRegen) == baseRegen, "unequip must restore base regen");

		// Toad King's Tongue-Stone (Sticky Tongue CD -30%, swim speed +20%)
		RelicService.equip(p, 0, RelicType.TOAD_KINGS_TONGUE_STONE.id(), false);
		long tongueCd = RelicService.adjustCooldownTicks(p, StickyTongueSpell.ID, 6.0, 120L);
		h.assertTrue(tongueCd == 84L, "Tongue-Stone must reduce 120t to 84t, got " + tongueCd);
		var swimAttr = p.getAttribute(Attributes.WATER_MOVEMENT_EFFICIENCY);
		h.assertTrue(swimAttr != null && swimAttr.getModifier(RelicService.TONGUE_STONE_SWIM_MODIFIER) != null,
				"Tongue-Stone must add swim speed modifier");
		RelicService.unequip(p, 0, false);
		h.assertTrue(swimAttr.getModifier(RelicService.TONGUE_STONE_SWIM_MODIFIER) == null,
				"unequip must remove swim speed modifier");

		// Storm Feather (Blink CD -30%, Slow Falling)
		RelicService.equip(p, 0, RelicType.STORM_FEATHER.id(), false);
		long blinkCd = RelicService.adjustCooldownTicks(p, BlinkSpell.ID, 8.0, 160L);
		h.assertTrue(blinkCd == 112L, "Storm Feather must reduce 160t to 112t, got " + blinkCd);
		h.assertTrue(p.hasEffect(MobEffects.SLOW_FALLING), "Storm Feather must grant Slow Falling");
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s12_relics_combat")
	public void emberHeartPhylacterySporecapAndGhastHeartWork(GameTestHelper h) {
		clearState(h);
		ServerLevel level = h.getLevel();
		ServerPlayer p = survivalPlayer(h, 4.0, 4.0);
		FlagProgress.grantFlag(p, 3);

		// Ember Heart: +15% Fire Ball damage & 8s fire immunity (CD 90s)
		RelicService.equip(p, 0, RelicType.EMBER_HEART.id(), false);
		double boosted = RelicService.adjustFireBallDamageMultiplier(p, 1.0);
		h.assertTrue(Math.abs(boosted - 1.15) < 1e-6, "Ember Heart must boost Fire Ball multiplier to 1.15");
		DamageSource fire = level.damageSources().onFire();
		h.assertTrue(!RelicService.onAllowDamage(p, fire, 4.0F), "Ember Heart must cancel first fire hit");
		h.assertTrue(p.hasEffect(MobEffects.FIRE_RESISTANCE), "Ember Heart must grant Fire Resistance");
		h.assertTrue(RelicService.remainingCooldownTicks(p, RelicType.EMBER_HEART) > 0L, "Ember Heart must enter CD");

		// Lich's Phylactery: lethal save at 1.0F HP + full mana refill (CD 20m)
		RelicService.equip(p, 1, RelicType.LICHS_PHYLACTERY.id(), false);
		PlayerMana.setMana(p, 5);
		DamageSource generic = level.damageSources().generic();
		h.assertTrue(!RelicService.onAllowDamage(p, generic, p.getHealth() + 10.0F),
				"Phylactery must prevent lethal hit");
		h.assertTrue(Math.abs(p.getHealth() - 1.0F) < 1e-4F, "Phylactery must leave player at half a heart");
		h.assertTrue(PlayerMana.mana(p) == PlayerMana.maxMana(p), "Phylactery must refill mana");
		h.assertTrue(RelicService.remainingCooldownTicks(p, RelicType.LICHS_PHYLACTERY) > 0L, "Phylactery must enter 20m CD");

		// Sporecap Pendant: blinds attacker/hostiles within radius on first hit per 60s
		RelicService.unequip(p, 0, false);
		RelicService.equip(p, 0, RelicType.SPORECAP_PENDANT.id(), false);
		Zombie z = new Zombie(EntityTypes.ZOMBIE, level);
		z.setPos(h.absoluteVec(new Vec3(5.0, 2.0, 4.0)));
		level.addFreshEntity(z);
		DamageSource mobSrc = level.damageSources().mobAttack(z);
		RelicService.onAfterDamage(p, mobSrc, 2.0F, 2.0F, false);
		h.assertTrue(z.hasEffect(MobEffects.BLINDNESS), "Sporecap Pendant must blind nearby attacker");
		h.assertTrue(RelicService.remainingCooldownTicks(p, RelicType.SPORECAP_PENDANT) > 0L, "Sporecap must enter 60s CD");

		// Ghast Heart: Fire Ball cast launches 2 projectiles
		RelicService.unequip(p, 0, false);
		RelicService.equip(p, 0, RelicType.GHAST_HEART.id(), false);
		p.setAttached(MageAttachments.PLAYER_DATA,
				p.getAttachedOrCreate(MageAttachments.PLAYER_DATA).withSpellLevel(FireBallSpell.ID, 1));
		PlayerMana.setMana(p, 100);
		h.assertTrue(CastService.tryCast(p, FireBallSpell.ID, CastSource.DEV_CHAT) == CastResult.SUCCESS,
				"Fire Ball cast with Ghast Heart must succeed");
		h.assertTrue(FireBallManager.activeCountFor(p.getUUID()) == 2,
				"Ghast Heart must launch 2 Fire Balls, got " + FireBallManager.activeCountFor(p.getUUID()));
		clearState(h);
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s12_prism_ricochet")
	public void prismCoreRicochetsDarkBlastOnce(GameTestHelper h) {
		clearState(h);
		ServerLevel level = h.getLevel();
		ServerPlayer p = survivalPlayer(h, 2.0, 2.0);
		RelicService.equip(p, 0, RelicType.PRISM_CORE.id(), false);

		Zombie z1 = new Zombie(EntityTypes.ZOMBIE, level);
		z1.setPos(h.absoluteVec(new Vec3(6.0, 2.0, 2.0)));
		level.addFreshEntity(z1);
		Zombie z2 = new Zombie(EntityTypes.ZOMBIE, level);
		z2.setPos(h.absoluteVec(new Vec3(6.0, 2.0, 7.0)));
		level.addFreshEntity(z2);

		var result = DarkBlastManager.fireBeam(level, p,
				h.absoluteVec(new Vec3(2.5, 3.0, 2.0)),
				new Vec3(1.0, 0.0, 0.0),
				com.magearena.spell.SpellLevel.I,
				null);
		h.assertTrue(result.entitiesHit() == 2,
				"Prism Core Dark Blast must hit primary + 1 ricochet target, hit " + result.entitiesHit());
		h.assertTrue(z2.getHealth() < z2.getMaxHealth(), "ricochet target must take damage");

		// Sanity: verify Fire Ball explosion cap stays <= 16 even at max rank + charged Creeper + fused L6
		double maxPower = FireBallManager.computeCreeperExplosionPower(6, 20, true, ConfigManager.get());
		h.assertTrue(maxPower <= 16.0, "explosion power must cap at 16, got " + maxPower);
		clearState(h);
		h.succeed();
	}
}
