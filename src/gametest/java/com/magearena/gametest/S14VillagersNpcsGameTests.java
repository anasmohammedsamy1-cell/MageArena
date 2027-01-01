package com.magearena.gametest;

import com.magearena.block.MageBlocks;
import com.magearena.block.TalkingMirrorBlock;
import com.magearena.config.ConfigManager;
import com.magearena.core.MageAttachments;
import com.magearena.core.NpcPlayerData;
import com.magearena.core.PlayerMageData;
import com.magearena.core.VillagerTradeData;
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
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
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

	private static MerchantOffer manaDustOffer(Villager villager) {
		for (MerchantOffer offer : villager.getOffers()) {
			if (offer.getResult().is(S11Items.MANA_DUST)) {
				return offer;
			}
		}
		return null;
	}

	private static GameTestInfo testInfo(GameTestHelper h) {
		try {
			var field = GameTestHelper.class.getDeclaredField("testInfo");
			field.setAccessible(true);
			return (GameTestInfo) field.get(h);
		} catch (ReflectiveOperationException | RuntimeException e) {
			throw new IllegalStateException("Cannot access GameTestInfo for S14 cleanup", e);
		}
	}

	private static void assertVillagerAcquiresProfession(GameTestHelper h,
			net.minecraft.world.level.block.Block jobBlock, ResourceKey<VillagerProfession> professionKey,
			boolean arcaneWizard) {
		ServerLevel level = h.getLevel();
		Villager[] spawned = new Villager[1];
		// The shared empty structure is entirely air. Give the villager a real floor so
		// vanilla gravity and brain/pathfinding run instead of dropping it out of the world.
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
			}
		}
		BlockPos jobPos = h.absolutePos(new BlockPos(6, 2, 4));
		BlockPos villagerPos = h.absolutePos(new BlockPos(4, 2, 4));
		h.setBlock(new BlockPos(6, 2, 4), jobBlock.defaultBlockState());

		// Loading a far-away GameTest chunk does not tick its entities. Acquire a
		// test-owned entity-ticking ticket and wait for readiness before spawning.
		ChunkPos chunk = new ChunkPos(villagerPos.getX() >> 4, villagerPos.getZ() >> 4);
		ChunkPos jobChunk = new ChunkPos(jobPos.getX() >> 4, jobPos.getZ() >> 4);
		long chunkKey = ChunkPos.pack(chunk.x(), chunk.z());
		long jobChunkKey = ChunkPos.pack(jobChunk.x(), jobChunk.z());
		boolean forced = level.setChunkForced(chunk.x(), chunk.z(), true);
		boolean[] ticketActive = {false};
		boolean[] cleaned = {false};
		Runnable cleanup = () -> {
			if (cleaned[0]) {
				return;
			}
			cleaned[0] = true;
			try {
				if (spawned[0] != null && !spawned[0].isRemoved()) {
					spawned[0].discard();
				}
				// Remove the job-site POI so the other acquisition test's villager cannot claim it.
				level.setBlockAndUpdate(jobPos, Blocks.AIR.defaultBlockState());
			} finally {
				try {
					if (ticketActive[0]) {
						level.getChunkSource().removeTicketWithRadius(TicketType.PORTAL, chunk, 2);
						ticketActive[0] = false;
					}
				} finally {
					if (forced) {
						level.setChunkForced(chunk.x(), chunk.z(), false);
					}
				}
			}
		};
		testInfo(h).addListener(new GameTestListener() {
			@Override public void testStructureLoaded(GameTestInfo info) {}
			@Override public void testPassed(GameTestInfo info, GameTestRunner runner) { cleanup.run(); }
			@Override public void testFailed(GameTestInfo info, GameTestRunner runner) { cleanup.run(); }
			@Override public void testAddedForRerun(GameTestInfo info, GameTestInfo retry, GameTestRunner runner) { cleanup.run(); }
		});
		level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, chunk, 2);
		ticketActive[0] = true;

		var unemployed = BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(VillagerProfession.NONE);
		h.succeedWhen(() -> {
			Villager villager = spawned[0];
			if (villager == null) {
				boolean villagerReady = level.getChunkSource().isPositionTicking(chunkKey)
						&& level.areEntitiesLoaded(chunkKey);
				boolean jobReady = chunk.equals(jobChunk) || (level.getChunkSource().isPositionTicking(jobChunkKey)
						&& level.areEntitiesLoaded(jobChunkKey));
				h.assertTrue(villagerReady && jobReady, "waiting for entity-ticking job-site chunks");
				villager = h.spawn(EntityTypes.VILLAGER, new BlockPos(4, 2, 4));
				spawned[0] = villager;
				villager.setVillagerData(new VillagerData(villager.getVillagerData().type(), unemployed, 1));
				villager.setPersistenceRequired();
			}
			h.assertTrue(villager.tickCount > 0, "waiting for villager entity ticking; position="
					+ villager.position() + ", ticketedChunk=" + chunk + ", chunkTicking="
					+ level.getChunkSource().isPositionTicking(chunkKey) + ", entitiesLoaded="
					+ level.areEntitiesLoaded(chunkKey) + ", helperTick=" + h.getTick());
			if (!villager.getVillagerData().profession().is(professionKey)) {
				var targetProfession = level.registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION)
						.getOrThrow(professionKey).value();
				var jobPoi = level.getPoiManager().getType(jobPos).orElse(null);
				var foundPoi = level.getPoiManager().findClosest(
						holder -> targetProfession.acquirableJobSite().test(holder),
						villager.blockPosition(), 48,
						net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY);
				h.assertTrue(false, "waiting for vanilla job-site profession acquisition; alive="
						+ villager.isAlive() + ", position=" + villager.position() + ", job=" + jobPos
						+ ", jobState=" + level.getBlockState(jobPos) + ", poi="
						+ level.getPoiManager().getType(jobPos) + ", noAi=" + villager.isNoAi()
						+ ", acceptsPoi=" + (jobPoi != null && targetProfession.acquirableJobSite().test(jobPoi))
						+ ", activities=" + villager.getBrain().getActiveActivities()
						+ ", potential=" + villager.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.POTENTIAL_JOB_SITE)
						+ ", jobSite=" + villager.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE)
						+ ", walk=" + villager.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET)
						+ ", cantReachSince=" + villager.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE)
						+ ", onGround=" + villager.onGround()
						+ ", foundPoi=" + foundPoi + ", ticks=" + villager.tickCount
						+ ", baby=" + villager.isBaby() + ", age=" + villager.getAge()
						+ ", profession=" + BuiltInRegistries.VILLAGER_PROFESSION.getKey(villager.getVillagerData().profession().value()));
				return;
			}
			// The entity-load event normally initializes the shop. Invoke the same server
			// entry point after real vanilla acquisition to verify the resulting offers.
			NpcVillagerService.onEntityLoad(villager, level);
			if (arcaneWizard) {
				h.assertTrue(manaDustOffer(villager) != null,
						"An Arcane Wizard acquired by vanilla must receive its Mana Dust shop");
			} else {
				h.assertTrue(villager.getOffers().size() == 6,
						"A Soup Sweetie acquired by vanilla must receive five soups and Empty Bowls");
			}
		});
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
		TagKey<PoiType> acquirable = TagKey.create(Registries.POINT_OF_INTEREST_TYPE,
				Identifier.fromNamespaceAndPath("minecraft", "acquirable_job_site"));
		var poiLookup = level.registryAccess().lookupOrThrow(Registries.POINT_OF_INTEREST_TYPE);
		var tag = poiLookup.get(acquirable);
		boolean altarTagged = false;
		boolean potTagged = false;
		if (tag.isPresent()) {
			for (Holder<PoiType> holder : tag.get()) {
				altarTagged |= holder.is(NpcRegistrations.ARCANE_ALTAR_POI);
				potTagged |= holder.is(NpcRegistrations.SOUP_POT_POI);
			}
		}
		h.assertTrue(altarTagged && potTagged,
				"Both custom POIs must be in minecraft:acquirable_job_site for unemployed villagers");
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

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s14_arcane_wizard_profession_acquisition", maxTicks = 600)
	public void arcaneWizardAcquiresProfessionFromRealAltarAndInitializesShop(GameTestHelper h) {
		assertVillagerAcquiresProfession(h, MageBlocks.ARCANE_ALTAR, NpcRegistrations.ARCANE_WIZARD, true);
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s14_soup_sweetie_profession_acquisition", maxTicks = 600)
	public void soupSweetieAcquiresProfessionFromRealPotAndInitializesShop(GameTestHelper h) {
		assertVillagerAcquiresProfession(h, MageBlocks.SOUP_POT, NpcRegistrations.SOUP_SWEETIE, false);
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s14_daily_mana_dust_restock_and_next_day", maxTicks = 80)
	public void dailyManaDustRestockDoesNotRefillAndNextDayResets(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		Villager villager = h.spawn(EntityTypes.VILLAGER, new Vec3(4.5, 2.0, 4.5));
		var arcane = BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(NpcRegistrations.ARCANE_WIZARD);
		villager.setVillagerData(new VillagerData(villager.getVillagerData().type(), arcane, 1));
		NpcVillagerService.onEntityLoad(villager, level);

		MerchantOffer dust = manaDustOffer(villager);
		h.assertTrue(dust != null, "Arcane Wizard must have a real Mana Dust offer");
		int stock = ConfigManager.get().items.npcs.manaDustDailyStock;
		for (int i = 0; i < stock; i++) {
			dust.increaseUses();
		}
		h.assertTrue(dust.getUses() == stock, "Mana Dust must reach exactly its daily stock");
		VillagerTradeData saved = villager.getAttachedOrCreate(MageAttachments.VILLAGER_TRADE_DATA);
		h.assertTrue(saved.manaDustUses() == stock, "Each completed use must be persisted once");

		dust.resetUses();
		h.assertTrue(dust.getUses() == stock, "Same-day villager restock must not refill Mana Dust");
		dust.increaseUses();
		h.assertTrue(dust.getUses() == stock, "A stock-capped offer must not accept another use");

		long today = Math.floorDiv(level.getServer().overworld().getGameTime(), 24_000L);
		villager.setAttached(MageAttachments.VILLAGER_TRADE_DATA, new VillagerTradeData(today - 1, stock));
		NpcVillagerService.onEntityLoad(villager, level);
		MerchantOffer renewed = manaDustOffer(villager);
		h.assertTrue(renewed != null && renewed.getUses() == 0, "A new in-game day must reset daily stock");
		VillagerTradeData rolled = villager.getAttachedOrCreate(MageAttachments.VILLAGER_TRADE_DATA);
		h.assertTrue(rolled.day() == today && rolled.manaDustUses() == 0,
				"The next-day attachment must be reset with the offer");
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

	private static Villager villagerWithProfession(GameTestHelper h, ResourceKey<VillagerProfession> professionKey,
			Vec3 relativePos) {
		ServerLevel level = h.getLevel();
		Villager villager = h.spawn(EntityTypes.VILLAGER, relativePos);
		var profession = BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(professionKey);
		villager.setVillagerData(new VillagerData(villager.getVillagerData().type(), profession, 1));
		NpcVillagerService.onEntityLoad(villager, level);
		return villager;
	}

	/**
	 * S14 feedback fix: one right-click opens the merchant screen exactly once and it
	 * stays open. Repeated interactions (held right-click / duplicate packets) and
	 * entity-load shop checks must never replace the offers list or swap the menu
	 * while a player is trading, for both custom professions.
	 */
	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s14_merchant_screen_stays_open", maxTicks = 80)
	public void merchantScreenOpensOnceAndOffersSurviveRepeatedInteractions(GameTestHelper h) {
		ServerLevel level = h.getLevel();

		// Soup Sweetie.
		ServerPlayer soupPlayer = survivalPlayer(h);
		soupPlayer.setPos(h.absoluteVec(new Vec3(4.5, 2.0, 3.0)));
		Villager soup = villagerWithProfession(h, NpcRegistrations.SOUP_SWEETIE, new Vec3(4.5, 2.0, 4.5));
		h.assertTrue(soup.getOffers().size() == 6,
				"Soup Sweetie must start with five soups plus Empty Soup Bowls");
		soup.getOffers().get(0).increaseUses();
		int soupUsesBefore = soup.getOffers().get(0).getUses();
		MerchantOffers soupOffersBefore = soup.getOffers();

		InteractionResult first = NpcVillagerService.onUseEntity(soupPlayer, level, InteractionHand.MAIN_HAND, soup, null);
		h.assertTrue(first == InteractionResult.SUCCESS, "Right-clicking the Soup Sweetie must consume the interaction");
		h.assertTrue(soup.getTradingPlayer() == soupPlayer,
				"The first right-click must make the player the Soup Sweetie's trading player");
		h.assertTrue(soupPlayer.containerMenu instanceof MerchantMenu,
				"The first right-click must open a MerchantMenu for the Soup Sweetie");
		var soupMenu = soupPlayer.containerMenu;
		h.assertTrue(((MerchantMenu) soupMenu).stillValid(soupPlayer),
				"The Soup Sweetie merchant menu must be valid right after opening");

		for (int i = 0; i < 3; i++) {
			NpcVillagerService.onUseEntity(soupPlayer, level, InteractionHand.MAIN_HAND, soup, null);
		}
		h.assertTrue(soup.getTradingPlayer() == soupPlayer,
				"Repeated right-clicks must not lose the trading player");
		h.assertTrue(soupPlayer.containerMenu == soupMenu,
				"Repeated right-clicks must not replace the open merchant menu");
		h.assertTrue(soup.getOffers() == soupOffersBefore,
				"Repeated right-clicks must not replace the Soup Sweetie offers list");
		h.assertTrue(soup.getOffers().get(0).getUses() == soupUsesBefore,
				"Repeated right-clicks must not reset Soup Sweetie offer use counters");

		NpcVillagerService.onEntityLoad(soup, level);
		h.assertTrue(soup.getOffers() == soupOffersBefore,
				"Entity-load shop checks must not replace offers while a merchant menu is open");
		h.assertTrue(((MerchantMenu) soupPlayer.containerMenu).stillValid(soupPlayer),
				"The Soup Sweetie merchant menu must stay valid while trading");
		soup.setTradingPlayer(null);

		// Arcane Wizard.
		ServerPlayer arcanePlayer = survivalPlayer(h);
		arcanePlayer.setPos(h.absoluteVec(new Vec3(6.5, 2.0, 3.0)));
		Villager arcane = villagerWithProfession(h, NpcRegistrations.ARCANE_WIZARD, new Vec3(6.5, 2.0, 4.5));
		MerchantOffer dust = manaDustOffer(arcane);
		h.assertTrue(dust != null, "Arcane Wizard must start with a Mana Dust offer");
		dust.increaseUses();
		int dustUsesBefore = dust.getUses();
		MerchantOffers arcaneOffersBefore = arcane.getOffers();

		InteractionResult arcaneFirst = NpcVillagerService.onUseEntity(arcanePlayer, level, InteractionHand.MAIN_HAND, arcane, null);
		h.assertTrue(arcaneFirst == InteractionResult.SUCCESS, "Right-clicking the Arcane Wizard must consume the interaction");
		h.assertTrue(arcane.getTradingPlayer() == arcanePlayer,
				"The first right-click must make the player the Arcane Wizard's trading player");
		h.assertTrue(arcanePlayer.containerMenu instanceof MerchantMenu,
				"The first right-click must open a MerchantMenu for the Arcane Wizard");
		var arcaneMenu = arcanePlayer.containerMenu;

		for (int i = 0; i < 3; i++) {
			NpcVillagerService.onUseEntity(arcanePlayer, level, InteractionHand.MAIN_HAND, arcane, null);
		}
		NpcVillagerService.onEntityLoad(arcane, level);
		h.assertTrue(arcanePlayer.containerMenu == arcaneMenu,
				"Repeated right-clicks must not replace the Arcane Wizard merchant menu");
		h.assertTrue(arcane.getOffers() == arcaneOffersBefore,
				"Repeated right-clicks must not replace the Arcane Wizard offers list");
		MerchantOffer dustAfter = manaDustOffer(arcane);
		h.assertTrue(dustAfter != null && dustAfter.getUses() == dustUsesBefore,
				"The daily Mana Dust use count must survive repeated interactions while trading");
		h.assertTrue(((MerchantMenu) arcanePlayer.containerMenu).stillValid(arcanePlayer),
				"The Arcane Wizard merchant menu must stay valid while trading");
		arcane.setTradingPlayer(null);
		h.succeed();
	}

	/** S14 feedback fix: vanilla villagers must keep vanilla interaction behaviour. */
	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s14_merchant_screen_stays_open", maxTicks = 80)
	public void vanillaVillagerInteractionIsUnchanged(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		ServerPlayer player = survivalPlayer(h);
		player.setPos(h.absoluteVec(new Vec3(4.5, 2.0, 3.0)));
		Villager librarian = h.spawn(EntityTypes.VILLAGER, new Vec3(4.5, 2.0, 4.5));
		var profession = BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(VillagerProfession.LIBRARIAN);
		librarian.setVillagerData(new VillagerData(librarian.getVillagerData().type(), profession, 1));

		InteractionResult result = NpcVillagerService.onUseEntity(player, level, InteractionHand.MAIN_HAND, librarian, null);
		h.assertTrue(result == InteractionResult.PASS,
				"The S14 service must pass vanilla villagers through to vanilla behaviour");
		h.assertTrue(librarian.getTradingPlayer() == null,
				"The S14 service must not start trading for vanilla villagers");
		h.succeed();
	}

	/**
	 * S14 feedback fix: the Arcane Altar and Soup Pot shaped recipes load in the
	 * recipe manager, and both recipe-unlock advancements exist with the recipe
	 * reward wired so the recipes appear in the player's recipe book.
	 */
	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s14_station_recipes_and_unlock_advancements", maxTicks = 80)
	public void stationRecipesLoadAndUnlockAdvancementsGrantThem(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		ServerPlayer player = survivalPlayer(h);

		assertStationRecipeUnlocked(h, level, player, "arcane_altar",
				List.of("has_magic_ore", "has_mana_dust", "has_deepslate"));
		assertStationRecipeUnlocked(h, level, player, "soup_pot",
				List.of("has_cauldron", "has_amethyst_shard", "has_planks"));
		h.succeed();
	}

	private static void assertStationRecipeUnlocked(GameTestHelper h, ServerLevel level, ServerPlayer player,
			String stationId, List<String> inventoryCriteria) {
		var recipeKey = ResourceKey.create(Registries.RECIPE,
				Identifier.fromNamespaceAndPath("mage_arena", stationId));
		h.assertTrue(level.getServer().getRecipeManager().byKey(recipeKey).isPresent(),
				"mage_arena:" + stationId + " must load in the recipe manager");

		var advancementId = Identifier.fromNamespaceAndPath("mage_arena", "recipes/misc/" + stationId);
		var advancement = level.getServer().getAdvancements().get(advancementId);
		h.assertTrue(advancement != null,
				"mage_arena:recipes/misc/" + stationId + " advancement must load");
		h.assertTrue(advancement.value().rewards().recipes().stream()
						.anyMatch(recipe -> recipe.toString().contains("mage_arena:" + stationId)),
				"The " + stationId + " advancement must reward the mage_arena:" + stationId + " recipe");
		for (String criterion : inventoryCriteria) {
			h.assertTrue(advancement.value().criteria().containsKey(criterion),
					"The " + stationId + " advancement must use the " + criterion + " inventory criterion");
		}
		h.assertTrue(advancement.value().criteria().containsKey("has_the_recipe"),
				"The " + stationId + " advancement must include the recipe_unlocked criterion");

		player.getAdvancements().revoke(advancement, "has_the_recipe");
		player.getAdvancements().award(advancement, "has_the_recipe");
		h.assertTrue(player.getAdvancements().getOrStartProgress(advancement).isDone(),
				"Granting the recipe criterion must complete the " + stationId + " unlock advancement");
	}
}
