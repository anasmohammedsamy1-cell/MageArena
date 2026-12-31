package com.magearena.gametest;

import com.magearena.block.MageBlocks;
import com.magearena.block.TalkingMirrorBlock;
import com.magearena.core.MageAttachments;
import com.magearena.core.NpcPlayerData;
import com.magearena.core.PlayerMageData;
import com.magearena.items.S11Items;
import com.magearena.items.TornPages;
import com.magearena.npc.GnomePeddler;
import com.magearena.npc.GnomeTradeService;
import com.magearena.npc.NpcInventory;
import com.magearena.npc.NpcRegistrations;
import com.magearena.npc.NpcVillagerService;
import com.magearena.npc.SoupCraftingService;
import com.magearena.world.flag.FlagProgress;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** S14 survival transactions, profession/job-site registration, and Mirror validation. */
public class S14VillagersNpcsGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";

	private static ServerPlayer survivalPlayer(GameTestHelper h) {
		ServerPlayer player = h.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.getAbilities().instabuild = false;
		player.getInventory().clearContent();
		player.setAttached(MageAttachments.PLAYER_DATA, PlayerMageData.EMPTY);
		player.setAttached(MageAttachments.NPC_DATA, NpcPlayerData.EMPTY);
		player.setShiftKeyDown(false);
		return player;
	}

	private static int pageCount(ServerPlayer player, String spellId) {
		int count = 0;
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (TornPages.spellIdOf(stack).filter(spellId::equals).isPresent()) {
				count += stack.getCount();
			}
		}
		return count;
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s14_custom_job_sites_and_professions_are_registered", maxTicks = 80)
	public void customJobSitesAndProfessionsAreRegistered(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		Optional<VillagerProfession> arcane = level.registryAccess()
				.lookupOrThrow(Registries.VILLAGER_PROFESSION).getOptional(NpcRegistrations.ARCANE_WIZARD);
		Optional<VillagerProfession> soup = level.registryAccess()
				.lookupOrThrow(Registries.VILLAGER_PROFESSION).getOptional(NpcRegistrations.SOUP_SWEETIE);
		h.assertTrue(arcane.isPresent() && soup.isPresent(), "Both S14 professions must be registered");

		Optional<Holder<PoiType>> altar = PoiTypes.forState(MageBlocks.ARCANE_ALTAR.defaultBlockState());
		Optional<Holder<PoiType>> pot = PoiTypes.forState(MageBlocks.SOUP_POT.defaultBlockState());
		h.assertTrue(altar.isPresent() && altar.get().is(NpcRegistrations.ARCANE_ALTAR_POI),
				"Arcane Altar must resolve to its custom job-site POI");
		h.assertTrue(pot.isPresent() && pot.get().is(NpcRegistrations.SOUP_POT_POI),
				"Soup Pot must resolve to its custom job-site POI");
		h.assertTrue(BuiltInRegistries.POINT_OF_INTEREST_TYPE.getOptional(NpcRegistrations.ARCANE_ALTAR_POI.identifier()).isPresent(),
				"Arcane Altar POI registry entry must exist");
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s14_soup_crafting_consumes_exactly_one_bowl_and_ingredient_in_survival", maxTicks = 80)
	public void soupCraftingConsumesExactlyOneBowlAndIngredientInSurvival(GameTestHelper h) {
		ServerPlayer player = survivalPlayer(h);
		ServerLevel level = h.getLevel();
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_LOG, 1));
		player.getInventory().add(new ItemStack(S11Items.EMPTY_SOUP_BOWL, 1));
		player.getInventory().add(new ItemStack(Items.OAK_LOG, 1));
		int logsBefore = NpcInventory.countMatching(player, stack -> stack.is(ItemTags.LOGS));
		int bowlsBefore = NpcInventory.count(player, S11Items.EMPTY_SOUP_BOWL);

		boolean crafted = SoupCraftingService.tryCraft(level, player, player.blockPosition(),
				player.getMainHandItem());
		h.assertTrue(crafted, "A survival player with a log and bowl must brew Log Soup");
		h.assertTrue(NpcInventory.countMatching(player, stack -> stack.is(ItemTags.LOGS)) == logsBefore - 1,
				"Soup crafting must consume exactly one log");
		h.assertTrue(NpcInventory.count(player, S11Items.EMPTY_SOUP_BOWL) == bowlsBefore - 1,
				"Soup crafting must consume exactly one Empty Soup Bowl");
		h.assertTrue(NpcInventory.count(player, S11Items.LOG_SOUP) == 1,
				"Soup crafting must return one Log Soup");

		player.getInventory().clearContent();
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COBBLESTONE, 1));
		boolean missingBowl = SoupCraftingService.tryCraft(level, player, player.blockPosition(),
				player.getMainHandItem());
		h.assertTrue(!missingBowl, "Crafting without a bowl must fail");
		h.assertTrue(NpcInventory.count(player, Items.COBBLESTONE) == 1,
				"A failed craft must not consume the ingredient");
		h.assertTrue(NpcInventory.count(player, S11Items.ROCK_SOUP) == 0,
				"A failed craft must not create soup");
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s14_gnome_pity_reward_and_cooldown_are_server_authoritative_in_survival", maxTicks = 100)
	public void gnomePityRewardAndCooldownAreServerAuthoritativeInSurvival(GameTestHelper h) {
		ServerPlayer player = survivalPlayer(h);
		ServerLevel level = h.getLevel();
		GnomePeddler gnome = h.spawn(GnomePeddler.TYPE, new Vec3(4.5, 2.0, 4.5));
		Set<String> known = new LinkedHashSet<>(TornPages.registeredSpellIds());
		known.remove("doom");
		known.remove("blink");
		player.setAttached(MageAttachments.NPC_DATA, new NpcPlayerData(0L, 5, List.copyOf(known)));
		// Keep the offered item in the offhand so the page reward cannot share/alias the hand slot.
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(S11Items.EMPTY_SOUP_BOWL, 1));
		long now = level.getServer().overworld().getGameTime();

		GnomeTradeService.interact(level, player, gnome, InteractionHand.OFF_HAND);
		NpcPlayerData after = player.getAttachedOrCreate(MageAttachments.NPC_DATA);
		h.assertTrue(after.knownPageIds().contains("blink"),
				"The sixth unsuccessful trade must guarantee the only missing ordinary page");
		h.assertTrue(after.gnomeUnsuccessfulTrades() == 0, "A new page or pity award must reset pity progress");
		h.assertTrue(after.gnomeCooldownUntilGameTick() > now, "A completed trade must start the per-player cooldown");
		h.assertTrue(NpcInventory.count(player, S11Items.EMPTY_SOUP_BOWL) == 0,
				"The eligible bowl must be consumed by the completed trade");
		h.assertTrue(pageCount(player, "blink") == 1, "The pity reward must be a Blink Torn Page");

		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(S11Items.EMPTY_SOUP_BOWL, 1));
		GnomeTradeService.interact(level, player, gnome, InteractionHand.OFF_HAND);
		NpcPlayerData rejected = player.getAttachedOrCreate(MageAttachments.NPC_DATA);
		h.assertTrue(rejected.equals(after), "A cooldown rejection must not advance pity or cooldown state");
		h.assertTrue(NpcInventory.count(player, S11Items.EMPTY_SOUP_BOWL) == 1,
				"A cooldown rejection must not consume the offered item");
		h.assertTrue(pageCount(player, "blink") == 1, "A cooldown rejection must not duplicate the page");
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s14_mirror_voice_requires_nearby_prop_and_does_not_grant_progress", maxTicks = 80)
	public void mirrorVoiceRequiresNearbyPropAndDoesNotGrantProgress(GameTestHelper h) {
		ServerPlayer player = survivalPlayer(h);
		ServerLevel level = h.getLevel();
		FlagProgress.resetAll(player);
		player.setPos(h.absoluteVec(new Vec3(3.5, 2.0, 3.5)));
		h.assertTrue(!TalkingMirrorBlock.handleVoice(player, level),
				"The voice phrase must not respond without a nearby Mirror");

		BlockPos mirrorPos = h.absolutePos(new BlockPos(4, 2, 4));
		level.setBlock(mirrorPos, MageBlocks.TALKING_MIRROR.defaultBlockState(), 3);
		h.assertTrue(TalkingMirrorBlock.findNearbyMirror(player, level).isPresent(),
				"A real Mirror within six blocks must be found");
		h.assertTrue(TalkingMirrorBlock.handleVoice(player, level),
				"The voice phrase must respond at a nearby Mirror");
		h.assertTrue(!FlagProgress.hasFlag(player, 1), "Mirror lore/voice must not grant dungeon progress");
		h.succeed();
	}
}
