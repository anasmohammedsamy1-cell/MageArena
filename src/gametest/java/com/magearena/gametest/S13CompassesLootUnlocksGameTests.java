package com.magearena.gametest;

import com.magearena.block.MageBlocks;
import com.magearena.config.ConfigManager;
import com.magearena.items.CompassItems;
import com.magearena.items.FlagChestLoot;
import com.magearena.items.SpellOrbItem;
import com.magearena.items.TornPages;
import com.magearena.npc.GnomePeddlerTrades;
import com.magearena.relic.RelicItems;
import com.magearena.relic.RelicType;
import com.magearena.world.flag.FlagChainService;
import com.magearena.world.flag.FlagProgress;
import com.magearena.world.flag.FlagSite;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** S13 compass targeting, flag-chest rewards, unlock data, and real vanilla loot injection. */
public class S13CompassesLootUnlocksGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";

	@SuppressWarnings("removal")
	private static ServerPlayer player(GameTestHelper h) {
		ServerPlayer player = h.makeMockServerPlayerInLevel();
		FlagProgress.resetAll(player);
		return player;
	}

	private static LodestoneTracker tracker(ItemStack stack) {
		LodestoneTracker tracker = stack.get(DataComponents.LODESTONE_TRACKER);
		if (tracker == null) {
			throw new IllegalStateException("Compass has no lodestone tracker component");
		}
		return tracker;
	}

	private static LootTable lootTable(ServerLevel level, String namespace, String path) {
		ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE,
				Identifier.fromNamespaceAndPath(namespace, path));
		LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
		if (table == LootTable.EMPTY) {
			throw new IllegalStateException("Missing loot table " + namespace + ":" + path);
		}
		return table;
	}

	private static LootParams params(ServerLevel level, ServerPlayer player, boolean advancement) {
		return new LootParams.Builder(level)
				.withParameter(LootContextParams.ORIGIN, player.position())
				.withParameter(LootContextParams.THIS_ENTITY, player)
				.create(advancement ? LootContextParamSets.ADVANCEMENT_REWARD : LootContextParamSets.CHEST);
	}

	private static int count(ItemStack stack, net.minecraft.world.item.Item item) {
		return stack.getItem() == item ? stack.getCount() : 0;
	}

	private static void assertUnlockStack(GameTestHelper h, String tableId, ItemStack stack) {
		h.assertTrue(!stack.isEmpty(), tableId + " generated an empty stack");
		var orbSpell = SpellOrbItem.spellIdOf(stack);
		if (orbSpell.isPresent()) {
			h.assertTrue(!TornPages.isPageSpell(orbSpell.get()),
					tableId + " emitted page spell " + orbSpell.get() + " as a Spell Orb");
		}
		if (TornPages.isPage(stack)) {
			h.assertTrue(TornPages.spellIdOf(stack).isPresent(),
					tableId + " emitted a Torn Page without a valid spell id");
		}
	}

	@GameTest(structure = EMPTY, maxTicks = 80)
	public void compassTracksProgressAndNetherDimension(GameTestHelper h) {
		ServerPlayer player = player(h);
		ServerLevel overworld = h.getLevel();
		ItemStack flagCompass = CompassItems.flagCompass();
		CompassItems.refresh(flagCompass, player);
		player.getInventory().setItem(0, flagCompass);
		LodestoneTracker initial = tracker(flagCompass);
		h.assertTrue(initial.target().isPresent() && initial.target().get().dimension() == Level.OVERWORLD,
				"A new Flag Compass must target Flag 1 in the Overworld");
		h.assertTrue(!initial.tracked(), "Flag targets must not be treated as lodestone POIs");

		FlagProgress.grantFlag(player, 1);
		FlagSite second = FlagChainService.ensureInitialized(overworld.getServer()).get(1);
		h.assertTrue(tracker(flagCompass).target().orElseThrow().pos().equals(new BlockPos(second.x(), second.y(), second.z())),
				"Capturing Flag 1 must move the compass to Flag 2");

		FlagProgress.grantFlag(player, 2);
		FlagProgress.grantFlag(player, 3);
		h.assertTrue(tracker(flagCompass).target().orElseThrow().dimension() == Level.NETHER,
				"After Flag 3 the Overworld compass must retain the Flag 4 Nether target and spin");

		ItemStack netherCompass = CompassItems.netherFlagCompass();
		CompassItems.refresh(netherCompass, player);
		h.assertTrue(tracker(netherCompass).target().isEmpty(),
				"The Nether compass must spin with its requirement hint outside the Nether");

		ServerLevel nether = overworld.getServer().getLevel(Level.NETHER);
		h.assertTrue(nether != null, "The test server must provide a Nether level");
		player.teleport(new TeleportTransition(nether, Vec3.atBottomCenterOf(new BlockPos(0, 64, 0)),
				Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.DO_NOTHING));
		CompassItems.refresh(netherCompass, player);
		FlagSite fourth = FlagChainService.ensureInitialized(overworld.getServer()).get(3);
		h.assertTrue(tracker(netherCompass).target().orElseThrow().dimension() == Level.NETHER
				&& tracker(netherCompass).target().orElseThrow().pos().equals(new BlockPos(fourth.x(), fourth.y(), fourth.z())),
				"The Nether compass must target Flag 4 in the Nether");

		FlagProgress.grantFlag(player, 4);
		FlagProgress.grantFlag(player, 5);
		CompassItems.refresh(flagCompass, player);
		CompassItems.refresh(netherCompass, player);
		h.assertTrue(tracker(flagCompass).target().isEmpty(),
				"The Flag Compass must spin with the all-captured hint after Flag 5");
		h.assertTrue(tracker(netherCompass).target().isEmpty(),
				"The Nether compass must spin after Flag 4 is captured");
		h.succeed();
	}

	@GameTest(structure = EMPTY, maxTicks = 80)
	public void flagChestTablesGenerateSpecifiedRewards(GameTestHelper h) {
		ServerPlayer player = player(h);
		String[] relicIds = {"heartwood_acorn", "toad_kings_tongue_stone", "prism_core", "ember_heart", "lichs_phylactery"};
		String[] orbSpells = {"freeze", "sticky_tongue", "worm_hole", "dragons_breath", ""};
		for (int flag = 1; flag <= 5; flag++) {
			List<ItemStack> rewards = FlagChestLoot.generate(player, flag, 9000L + flag);
			RelicType expectedRelic = RelicType.byId(relicIds[flag - 1]).orElseThrow();
			boolean hasRelic = rewards.stream().anyMatch(stack -> stack.getItem() == RelicItems.itemFor(expectedRelic));
			h.assertTrue(hasRelic, "Flag " + flag + " must contain its relic");
			h.assertTrue(rewards.stream().anyMatch(stack -> stack.getItem() == MageBlocks.MAGIC_ORE_ITEM),
					"Flag " + flag + " must contain Magic Ore");
		int manaDust = rewards.stream().mapToInt(stack -> count(stack, com.magearena.items.S11Items.MANA_DUST)).sum();
		int expectedDust = 1 + Math.max(0, ConfigManager.get().items.materials.dungeonChestManaDust);
		h.assertTrue(manaDust == expectedDust,
					"Flag " + flag + " must contain one guaranteed Mana Dust plus the configured bonus; expected "
							+ expectedDust + ", got " + manaDust);
		int flagCompasses = rewards.stream().mapToInt(stack -> count(stack, CompassItems.FLAG_COMPASS)).sum();
			h.assertTrue(flagCompasses == 1,
					"Every flag chest must contain one Flag Compass; Flag " + flag + " got " + flagCompasses);
			int netherCompasses = rewards.stream().mapToInt(stack -> count(stack, CompassItems.NETHER_FLAG_COMPASS)).sum();
			h.assertTrue(netherCompasses == (flag == 3 ? 1 : 0),
					"Only Flag 3 must guarantee the Nether Flag Compass");
			int ordinaryPages = rewards.stream().filter(TornPages::isPage)
					.filter(stack -> TornPages.spellIdOf(stack).orElse("").equals("doom") == false)
					.mapToInt(ItemStack::getCount).sum();
			h.assertTrue(ordinaryPages >= 1 && ordinaryPages <= 2,
					"Flag " + flag + " must contain 1-2 ordinary Torn Pages, got " + ordinaryPages);
			if (flag <= 4) {
				String expectedOrb = orbSpells[flag - 1];
				String actual = rewards.stream().map(SpellOrbItem::spellIdOf).flatMap(java.util.Optional::stream)
						.filter(expectedOrb::equals).findFirst().orElse("");
				h.assertTrue(actual.equals(expectedOrb),
							"Flag " + flag + " must contain its specified Spell Orb");
			}
			for (ItemStack stack : rewards) {
				if (stack.getItem() == CompassItems.FLAG_COMPASS || stack.getItem() == CompassItems.NETHER_FLAG_COMPASS) {
					h.assertTrue(!tracker(stack).tracked(), "Generated compasses must be non-lodestone trackers");
				}
			}
		}
		h.succeed();
	}

	@GameTest(structure = EMPTY, maxTicks = 40)
	public void replacementCompassTradeDataCostsThirtyEmeralds(GameTestHelper h) {
		var offer = GnomePeddlerTrades.replacementFlagCompass(1, 0, 0.0F);
		h.assertTrue(ConfigManager.get().items.compasses.replacementFlagCompassEmeraldCost == 30,
				"The S13 replacement-compass trade default must be 30 emeralds");
		h.assertTrue(offer.getItemCostA().count() == 30 && offer.getBaseCostA().is(Items.EMERALD),
				"The replacement Flag Compass trade must cost exactly 30 emeralds");
		h.assertTrue(offer.getResult().is(CompassItems.FLAG_COMPASS) && offer.getResult().getCount() == 1,
				"The replacement trade must result in one Flag Compass");
		h.succeed();
	}

	@GameTest(structure = EMPTY, maxTicks = 80)
	public void vanillaChestInjectionHasSaneTwoHundredChestRate(GameTestHelper h) {
		ServerPlayer player = player(h);
		ServerLevel level = h.getLevel();
		LootTable mineshaft = lootTable(level, "minecraft", "chests/abandoned_mineshaft");
		LootParams params = params(level, player, false);
		RandomSource random = RandomSource.create(0x4D414745L);
		int flagCompasses = 0;
		for (int chest = 0; chest < 200; chest++) {
			for (ItemStack stack : mineshaft.getRandomItems(params, random)) {
				flagCompasses += count(stack, CompassItems.FLAG_COMPASS);
			}
		}
		double expected = 200.0 * ConfigManager.get().items.compasses.flagCompassChestChance;
		h.assertTrue(flagCompasses >= 5 && flagCompasses <= 35,
				"200 mineshaft chests should produce a sane ~8% Flag Compass sample; expected about "
						+ expected + ", got " + flagCompasses);

		LootTable fortress = lootTable(level, "minecraft", "chests/nether_bridge");
		int netherCompasses = 0;
		for (int chest = 0; chest < 200; chest++) {
			for (ItemStack stack : fortress.getRandomItems(params, random)) {
				netherCompasses += count(stack, CompassItems.NETHER_FLAG_COMPASS);
			}
		}
		h.assertTrue(netherCompasses >= 1 && netherCompasses <= 20,
				"200 Nether-bridge chests should produce a rare but observable Nether Compass sample, got "
						+ netherCompasses);
		h.succeed();
	}

	@GameTest(structure = EMPTY, maxTicks = 60)
	public void everyUnlockTableLoadsAndGeneratesValidRewards(GameTestHelper h) {
		ServerPlayer player = player(h);
		ServerLevel level = h.getLevel();
		LootParams chestParams = params(level, player, false);
		LootParams advancementParams = params(level, player, true);
		LootParams entityParams = new LootParams.Builder(level)
				.withParameter(LootContextParams.THIS_ENTITY, player)
				.withParameter(LootContextParams.ORIGIN, player.position())
				.withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic())
				.create(LootContextParamSets.ENTITY);
		String[] chestTables = {
				"arcane_library", "crystal_cathedral", "flag_1", "flag_2", "flag_3", "flag_4", "flag_5",
				"lava_castle", "obsidian_fortress", "obsidian_fortress_vault", "spore_warren", "storm_citadel"
		};
		for (String tableId : chestTables) {
			LootTable table = lootTable(level, "mage_arena", "unlocks/" + tableId);
			for (int sample = 0; sample < 8; sample++) {
				for (ItemStack stack : table.getRandomItems(chestParams, 7000L + sample)) {
					assertUnlockStack(h, tableId, stack);
				}
			}
		}
		for (String tableId : new String[]{"apprentice", "first_boom"}) {
			LootTable table = lootTable(level, "mage_arena", "unlocks/" + tableId);
			for (ItemStack stack : table.getRandomItems(advancementParams, 7000L)) {
				assertUnlockStack(h, tableId, stack);
			}
		}
		LootTable shadowWizard = lootTable(level, "mage_arena", "unlocks/shadow_wizard");
		for (int sample = 0; sample < 8; sample++) {
			for (ItemStack stack : shadowWizard.getRandomItems(entityParams, 7000L + sample)) {
				assertUnlockStack(h, "shadow_wizard", stack);
				h.assertTrue(TornPages.isPage(stack), "Shadow Wizard must drop Torn Pages, not other reward types");
			}
		}
		h.succeed();
	}

	@GameTest(structure = EMPTY, maxTicks = 40)
	public void unlockRewardTablesAreLoadable(GameTestHelper h) {
		ServerPlayer player = player(h);
		ServerLevel level = h.getLevel();
		LootTable apprentice = lootTable(level, "mage_arena", "unlocks/apprentice");
		List<ItemStack> apprenticeRewards = apprentice.getRandomItems(params(level, player, true), 1234L);
		h.assertTrue(apprenticeRewards.stream().map(SpellOrbItem::spellIdOf).flatMap(java.util.Optional::stream)
				.anyMatch("magic_missile"::equals), "Apprentice must grant the Magic Missile Spell Orb");
		LootTable firstBoom = lootTable(level, "mage_arena", "unlocks/first_boom");
		h.assertTrue(firstBoom.getRandomItems(params(level, player, true), 1234L).stream()
				.anyMatch(stack -> stack.getItem() == com.magearena.items.S11Items.MANA_DUST),
				"First Boom must grant Mana Dust");
		h.succeed();
	}

	@GameTest(structure = EMPTY, maxTicks = 40)
	public void hiddenCounterAdvancementsGrantTheirRewards(GameTestHelper h) {
		ServerPlayer player = player(h);
		ServerLevel level = h.getLevel();
		var apprentice = level.getServer().getAdvancements().get(
				Identifier.fromNamespaceAndPath("mage_arena", "apprentice"));
		var firstBoom = level.getServer().getAdvancements().get(
				Identifier.fromNamespaceAndPath("mage_arena", "first_boom"));
		h.assertTrue(apprentice != null && firstBoom != null, "Both hidden counter advancements must load");
		h.assertTrue(apprentice.value().display().isEmpty() && firstBoom.value().display().isEmpty(),
				"S13 rewards must remain hidden until the S25 visible quest tab");

		player.getAdvancements().revoke(apprentice, "counter");
		player.getAdvancements().revoke(firstBoom, "counter");
		player.getInventory().clearContent();
		var data = player.getAttachedOrCreate(com.magearena.core.MageAttachments.PLAYER_DATA);
		player.setAttached(com.magearena.core.MageAttachments.PLAYER_DATA,
				data.withCounter(com.magearena.core.PlayerMageData.COUNTER_APPRENTICE, 0)
						.withCounter(com.magearena.core.PlayerMageData.COUNTER_FIRST_BOOM, 0));

		player.setAttached(com.magearena.core.MageAttachments.PLAYER_DATA,
				player.getAttachedOrCreate(com.magearena.core.MageAttachments.PLAYER_DATA)
						.withCounter(com.magearena.core.PlayerMageData.COUNTER_APPRENTICE, 9));
		com.magearena.core.MageArenaTriggers.counterChanged(player,
				com.magearena.core.PlayerMageData.COUNTER_APPRENTICE);
		h.assertTrue(!player.getAdvancements().getOrStartProgress(apprentice).isDone(),
				"Apprentice must not complete below ten casts");

		player.setAttached(com.magearena.core.MageAttachments.PLAYER_DATA,
				player.getAttachedOrCreate(com.magearena.core.MageAttachments.PLAYER_DATA)
						.withCounter(com.magearena.core.PlayerMageData.COUNTER_APPRENTICE, 10));
		com.magearena.core.MageArenaTriggers.counterChanged(player,
				com.magearena.core.PlayerMageData.COUNTER_APPRENTICE);
		h.assertTrue(player.getAdvancements().getOrStartProgress(apprentice).isDone(),
				"Apprentice must complete at ten casts");
		h.assertTrue(player.getInventory().countItem(com.magearena.items.S11Items.SPELL_ORB) == 1,
				"Apprentice must grant exactly one Spell Orb");

		player.setAttached(com.magearena.core.MageAttachments.PLAYER_DATA,
				player.getAttachedOrCreate(com.magearena.core.MageAttachments.PLAYER_DATA)
						.withCounter(com.magearena.core.PlayerMageData.COUNTER_FIRST_BOOM, 1));
		com.magearena.core.MageArenaTriggers.counterChanged(player,
				com.magearena.core.PlayerMageData.COUNTER_FIRST_BOOM);
		h.assertTrue(player.getAdvancements().getOrStartProgress(firstBoom).isDone(),
				"First Boom must complete on its first Creeper explosion");
		h.assertTrue(player.getInventory().countItem(com.magearena.items.S11Items.MANA_DUST) == 1,
				"First Boom must grant Mana Dust");
		h.succeed();
	}
}
