package com.magearena.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.magearena.MageArena;
import com.magearena.block.FruitCropBlock;
import com.magearena.block.MageBlocks;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.items.FruitItem;
import com.magearena.items.FruitSchool;
import com.magearena.items.MageCreativeTab;
import com.magearena.items.S11Items;
import com.magearena.items.SoupRules;
import com.magearena.items.SoupService;
import com.magearena.items.SpellOrbItem;
import com.magearena.items.ToolManager;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * S11 GameTests verifying Spell Orb, Fruit upgrades & crops, Soups stacking & effects,
 * Arcane Core non-crafting-table recipe separation, and crafted tools.
 */
public class S11ItemsToolsGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";

	@SuppressWarnings("removal")
	private static ServerPlayer playerWith(GameTestHelper h, Map<String, Integer> spells) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		// Mock players default to creative (instabuild), which suppresses item consumption;
		// these tests assert survival consumption semantics.
		p.getAbilities().instabuild = false;
		p.setAttached(MageAttachments.PLAYER_DATA,
				new PlayerMageData(0, spells, 0, Map.of(), 0, List.of(), Map.of(), ""));
		p.setPos(h.absoluteVec(new Vec3(3.5, 2.0, 3.5)));
		return p;
	}

	@GameTest(structure = EMPTY)
	public void spellOrbTeachesBookSpellAndRejectsDuplicate(GameTestHelper h) {
		ServerPlayer p = playerWith(h, Map.of());
		ItemStack orb = SpellOrbItem.of("freeze");
		p.setItemInHand(InteractionHand.MAIN_HAND, orb);
		InteractionResult first = S11Items.SPELL_ORB.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
		h.assertTrue(first == InteractionResult.SUCCESS, "Valid Spell Orb must teach freeze");
		h.assertTrue(p.getAttachedOrCreate(MageAttachments.PLAYER_DATA).learnedSpells().getOrDefault("freeze", 0) == 1,
				"freeze must be learned at Level I");
		h.assertTrue(p.getMainHandItem().isEmpty(), "Spell Orb must be consumed after teaching");

		ItemStack dupOrb = SpellOrbItem.of("freeze");
		p.setItemInHand(InteractionHand.MAIN_HAND, dupOrb);
		InteractionResult dup = S11Items.SPELL_ORB.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
		h.assertTrue(dup == InteractionResult.FAIL, "Duplicate Spell Orb must be rejected");
		h.assertTrue(!p.getMainHandItem().isEmpty(), "Rejected Spell Orb must not be consumed");
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void fruitUpgradesWithExactCostAndLeavesExcess(GameTestHelper h) {
		ServerPlayer p = playerWith(h, Map.of("fire_ball", 1));
		ServerLevel level = h.getLevel();
		p.getInventory().add(new ItemStack(S11Items.EMBER_BERRY, 5));
		h.assertTrue(FruitItem.tryConsumeUpgrade(level, p, S11Items.EMBER_BERRY), "3 of 5 Ember Berries must upgrade I->II");
		h.assertTrue(p.getAttachedOrCreate(MageAttachments.PLAYER_DATA).learnedSpells().getOrDefault("fire_ball", 0) == 2,
				"fire_ball must become Level II");
		int remaining = p.getInventory().countItem(S11Items.EMBER_BERRY);
		h.assertTrue(remaining == 2, "Expected 2 excess Ember Berries remaining, got " + remaining);
		h.assertTrue(!FruitItem.tryConsumeUpgrade(level, p, S11Items.EMBER_BERRY), "2 berries must fail II->III");
		h.assertTrue(p.getInventory().countItem(S11Items.EMBER_BERRY) == 2, "Failed upgrade must consume 0 fruit");
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void soupStacksUpToThreeAndAppliesEffects(GameTestHelper h) {
		ServerPlayer p = playerWith(h, Map.of());
		ServerLevel level = h.getLevel();
		double baseHp = p.getMaxHealth();
		for (int i = 0; i < 4; i++) {
			SoupService.drink(level, p, SoupRules.SoupType.LOG);
		}
		h.assertTrue(SoupService.stacks(p, SoupRules.LOG_SOUP) == 3, "Log Soup must cap at 3 stacks");
		h.assertTrue(Math.abs(p.getMaxHealth() - (baseHp + 12.0)) < 0.01, "3 Log Soup stacks must add +12 HP (+6 hearts)");

		SoupService.drink(level, p, SoupRules.SoupType.MUSHROOM);
		h.assertTrue(!SoupService.onAllowDamage(p, level.damageSources().fall(), 10.0F),
				"Mushroom Soup must cancel fall damage");
		SoupService.clearPlayerState(p, true);
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void arcaneCoreRecipeIsStationOnlyAndToolsWork(GameTestHelper h) {
		try (var crafting = S11ItemsToolsGameTests.class.getClassLoader()
				.getResourceAsStream("data/mage_arena/recipe/arcane_core.json");
			 var altar = S11ItemsToolsGameTests.class.getClassLoader()
					 .getResourceAsStream("data/mage_arena/arcane_altar_recipe/arcane_core.json")) {
			h.assertTrue(crafting == null, "Arcane Core must NOT be a crafting-table recipe before S12");
			h.assertTrue(altar != null, "Arcane Core station recipe must exist under arcane_altar_recipe/");
		} catch (java.io.IOException e) {
			h.fail("Failed checking Arcane Core recipe: " + e.getMessage());
		}

		ServerLevel level = h.getLevel();
		Zombie z = new Zombie(EntityTypes.ZOMBIE, level);
		z.setPos(h.absoluteVec(new Vec3(4.5, 2.0, 4.5)));
		level.addFreshEntity(z);
		h.assertTrue(ToolManager.applyShrink(level, z, 0.5, 5), "Ray of Shrink must apply to non-boss mob");
		h.assertTrue(ToolManager.isShrunk(z.getUUID()), "Target must be tracked as shrunk");
		var scaleAttr = z.getAttribute(Attributes.SCALE);
		h.assertTrue(scaleAttr != null && scaleAttr.getValue() < 0.9, "Target scale attribute must shrink");
		ToolManager.restoreShrink(z);
		h.assertTrue(!ToolManager.isShrunk(z.getUUID()), "Restore must clear shrink tracking");

		BlockPos cropPos = h.absolutePos(new BlockPos(2, 2, 2));
		level.setBlock(cropPos.below(), Blocks.FARMLAND.defaultBlockState(), 3);
		level.setBlock(cropPos, MageBlocks.fruitCropFor(FruitSchool.EMBER_BERRY).defaultBlockState()
				.setValue(FruitCropBlock.AGE, 0), 3);
		h.assertTrue(level.getBlockState(cropPos).is(MageBlocks.EMBER_BERRY_CROP), "Ember Berry crop must exist");

		ToolManager.clearAll(level.getServer());
		h.succeed();
	}

	private static JsonObject readJsonResource(String path) {
		try (var in = S11ItemsToolsGameTests.class.getClassLoader().getResourceAsStream(path)) {
			if (in == null) {
				return null;
			}
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (Exception e) {
			return null;
		}
	}

	@GameTest(structure = EMPTY)
	public void fruitEatCompletesAtomicallyAndCancelConsumesNothing(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		// --- Completed eat: start consumes nothing; finish consumes exactly 3 across stacks.
		ServerPlayer p = playerWith(h, Map.of("fire_ball", 1));
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(S11Items.EMBER_BERRY, 2));
		p.getInventory().setItem(10, new ItemStack(S11Items.EMBER_BERRY, 3));
		InteractionResult started = S11Items.EMBER_BERRY.use(level, p, InteractionHand.MAIN_HAND);
		h.assertTrue(started != InteractionResult.FAIL && started != InteractionResult.PASS && p.isUsingItem(),
				"Valid fruit eat must start the eat animation");
		h.assertTrue(p.getInventory().countItem(S11Items.EMBER_BERRY) == 5,
				"Starting the eat must not consume fruit yet");
		h.assertTrue(p.getAttachedOrCreate(MageAttachments.PLAYER_DATA).learnedSpells()
				.getOrDefault("fire_ball", 0) == 1, "Upgrade must not apply before completion");
		S11Items.EMBER_BERRY.finishUsingItem(p.getMainHandItem(), level, p);
		h.assertTrue(p.getAttachedOrCreate(MageAttachments.PLAYER_DATA).learnedSpells()
				.getOrDefault("fire_ball", 0) == 2, "Completed eat must upgrade fire_ball to II");
		h.assertTrue(p.getInventory().countItem(S11Items.EMBER_BERRY) == 2,
				"Completed eat must consume exactly 3 fruit across stacks, leaving 2");
		// Duplicate completion callback in the same tick must be a no-op.
		S11Items.EMBER_BERRY.finishUsingItem(p.getMainHandItem(), level, p);
		h.assertTrue(p.getInventory().countItem(S11Items.EMBER_BERRY) == 2
				&& p.getAttachedOrCreate(MageAttachments.PLAYER_DATA).learnedSpells()
				.getOrDefault("fire_ball", 0) == 2, "Duplicate finishUsingItem must not double-consume");

		// --- Insufficient fruit: pre-validation fails before animation, nothing consumed.
		InteractionResult blocked = S11Items.EMBER_BERRY.use(level, p, InteractionHand.MAIN_HAND);
		h.assertTrue(blocked == InteractionResult.FAIL, "2 fruit must fail II->III (needs 6) before eating starts");
		h.assertTrue(p.getInventory().countItem(S11Items.EMBER_BERRY) == 2, "Blocked eat must consume 0 fruit");

		// --- Cancelled eat: start then release consumes nothing and upgrades nothing.
		ServerPlayer p2 = playerWith(h, Map.of("fire_ball", 1));
		p2.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(S11Items.EMBER_BERRY, 4));
		InteractionResult started2 = S11Items.EMBER_BERRY.use(level, p2, InteractionHand.MAIN_HAND);
		h.assertTrue(started2 != InteractionResult.FAIL && started2 != InteractionResult.PASS && p2.isUsingItem(),
				"Valid eat must start");
		p2.stopUsingItem();
		h.assertTrue(p2.getInventory().countItem(S11Items.EMBER_BERRY) == 4,
				"Cancelled eat must consume 0 fruit");
		h.assertTrue(p2.getAttachedOrCreate(MageAttachments.PLAYER_DATA).learnedSpells()
				.getOrDefault("fire_ball", 0) == 1, "Cancelled eat must not upgrade");

		// --- No eligible spell: fails before animation.
		ServerPlayer p3 = playerWith(h, Map.of());
		p3.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(S11Items.EMBER_BERRY, 6));
		InteractionResult noSpell = S11Items.EMBER_BERRY.use(level, p3, InteractionHand.MAIN_HAND);
		h.assertTrue(noSpell == InteractionResult.FAIL, "Fruit with no learned spell must fail before eating");
		h.assertTrue(p3.getInventory().countItem(S11Items.EMBER_BERRY) == 6, "Failed eat must consume 0 fruit");

		// --- Creative: upgrade applies with no item loss.
		ServerPlayer pc = playerWith(h, Map.of("fire_ball", 1));
		pc.getAbilities().instabuild = true;
		pc.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(S11Items.EMBER_BERRY, 3));
		InteractionResult creativeStart = S11Items.EMBER_BERRY.use(level, pc, InteractionHand.MAIN_HAND);
		h.assertTrue(creativeStart != InteractionResult.FAIL && creativeStart != InteractionResult.PASS && pc.isUsingItem(),
				"Creative eat must start");
		S11Items.EMBER_BERRY.finishUsingItem(pc.getMainHandItem(), level, pc);
		h.assertTrue(pc.getAttachedOrCreate(MageAttachments.PLAYER_DATA).learnedSpells()
				.getOrDefault("fire_ball", 0) == 2, "Creative eat must still upgrade");
		h.assertTrue(pc.getInventory().countItem(S11Items.EMBER_BERRY) == 3,
				"Creative eat must not consume fruit");

		// --- Shift+right-click planting still works and never starts eating.
		ServerPlayer pp = playerWith(h, Map.of("fire_ball", 1));
		pp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(S11Items.EMBER_BERRY, 2));
		BlockPos soil = h.absolutePos(new BlockPos(2, 1, 2));
		BlockPos cropPos = soil.above();
		level.setBlock(soil, Blocks.FARMLAND.defaultBlockState(), 3);
		level.setBlock(cropPos, Blocks.AIR.defaultBlockState(), 3);
		pp.setShiftKeyDown(true);
		InteractionResult plantResult = S11Items.EMBER_BERRY.useOn(new UseOnContext(level, pp,
				InteractionHand.MAIN_HAND, pp.getMainHandItem(),
				new BlockHitResult(Vec3.atCenterOf(soil), Direction.UP, soil, false)));
		h.assertTrue(plantResult == InteractionResult.SUCCESS, "Shift+right-click must plant the crop");
		h.assertTrue(level.getBlockState(cropPos).is(MageBlocks.EMBER_BERRY_CROP), "Crop must be planted");
		h.assertTrue(pp.getInventory().countItem(S11Items.EMBER_BERRY) == 1,
				"Planting must consume exactly 1 fruit");
		InteractionResult shiftUse = S11Items.EMBER_BERRY.use(level, pp, InteractionHand.MAIN_HAND);
		h.assertTrue(shiftUse == InteractionResult.PASS, "Shift+right-click (air) must never start eating");
		h.assertTrue(pp.getInventory().countItem(S11Items.EMBER_BERRY) == 1,
				"Shift+right-click must not consume fruit via eating");
		pp.setShiftKeyDown(false);
		h.succeed();
	}

	@GameTest(structure = EMPTY)
	public void everyRegisteredItemHasTooltipAndRecipesAreDiscoverable(GameTestHelper h) {
		// --- Universal tooltips: every registered mage_arena item has a tooltip key.
		JsonObject lang = readJsonResource("assets/mage_arena/lang/en_us.json");
		h.assertTrue(lang != null, "en_us.json must be readable");
		List<String> missingTooltips = new ArrayList<>();
		int itemCount = 0;
		for (Item item : BuiltInRegistries.ITEM) {
			Identifier id = BuiltInRegistries.ITEM.getKey(item);
			if (id != null && MageArena.MOD_ID.equals(id.getNamespace())) {
				itemCount++;
				if (!lang.has("tooltip.mage_arena." + id.getPath())) {
					missingTooltips.add(id.getPath());
				}
			}
		}
		h.assertTrue(itemCount >= 40, "Expected the full Mage Arena item registry, saw " + itemCount);
		h.assertTrue(missingTooltips.isEmpty(), "Missing tooltip keys for items: " + missingTooltips);

		// --- Recipe-book unlocks: each craftable S11 recipe has a matching advancement.
		String[] unlocks = {
				"boinger", "boinger_brown", "bramble_spikes", "crystal_soup", "empty_soup_bowl",
				"frog_balloon", "frog_soup", "fungal_walking_stick", "fungal_walking_stick_brown",
				"levitator", "log_soup", "mushroom_soup", "mushroom_soup_brown", "ray_of_shrink",
				"ray_of_shrink_brown", "rock_soup", "spell_book", "spore_frog", "spore_frog_brown",
				"throwing_stone", "walking_stick"};
		for (String rid : unlocks) {
			JsonObject adv = readJsonResource("data/mage_arena/advancement/recipes/misc/" + rid + ".json");
			h.assertTrue(adv != null, "Missing unlock advancement for recipe " + rid);
			h.assertTrue(adv.has("rewards")
					&& adv.getAsJsonObject("rewards").getAsJsonArray("recipes").size() == 1
					&& ("mage_arena:" + rid).equals(adv.getAsJsonObject("rewards")
					.getAsJsonArray("recipes").get(0).getAsString()),
					"Advancement for " + rid + " must reward exactly mage_arena:" + rid);
			h.assertTrue(readJsonResource("data/mage_arena/recipe/" + rid + ".json") != null,
					"Recipe file missing for " + rid);
		}
		// Excalibur stays provisional this pass: recipe exists, deliberately no unlock (S21).
		h.assertTrue(readJsonResource("data/mage_arena/recipe/excalibur.json") != null,
				"Provisional Excalibur recipe must remain unchanged");
		h.assertTrue(readJsonResource("data/mage_arena/advancement/recipes/misc/excalibur.json") == null,
				"Excalibur must NOT get a recipe-book unlock in this pass (deferred to S21)");
		// Spell Orb and loot-only components must never become table recipes.
		h.assertTrue(readJsonResource("data/mage_arena/recipe/spell_orb.json") == null,
				"Spell Orb must remain non-craftable");
		h.assertTrue(readJsonResource("data/mage_arena/recipe/mana_dust.json") == null,
				"Mana Dust must remain loot-only (no table recipe)");

		// --- Dedicated creative tab is registered.
		h.assertTrue(BuiltInRegistries.CREATIVE_MODE_TAB.getOptional(MageCreativeTab.TAB_ID).isPresent(),
				"Mage Arena creative tab must be registered");
		h.succeed();
	}
}
