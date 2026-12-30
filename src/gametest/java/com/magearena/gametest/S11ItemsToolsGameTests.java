package com.magearena.gametest;

import com.magearena.block.FruitCropBlock;
import com.magearena.block.MageBlocks;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.items.FruitItem;
import com.magearena.items.FruitSchool;
import com.magearena.items.S11Items;
import com.magearena.items.SoupRules;
import com.magearena.items.SoupService;
import com.magearena.items.SpellOrbItem;
import com.magearena.items.ToolManager;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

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
		p.setAttached(MageAttachments.PLAYER_DATA,
				new PlayerMageData(0, spells, 0, Map.of(), 0, List.of(), Map.of(), ""));
		p.setPos(h.absoluteVec(new Vec3(3.5, 2.0, 3.5)));
		// makeMockServerPlayerInLevel() starts in creative mode. These tests exercise
		// survival consumption rules, so explicitly use survival without changing the
		// creative gameplay behavior of Spell Orb or Fruit Item.
		p.setGameMode(GameType.SURVIVAL);
		p.getAbilities().instabuild = false;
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

	@GameTest(structure = EMPTY)
	public void creativeTabRegisteredWithUniqueOrderedEntries(GameTestHelper h) {
		var tabOpt = net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB
				.getOptional(com.magearena.items.MageCreativeTab.TAB_ID);
		h.assertTrue(tabOpt.isPresent(), "Creative tab mage_arena:main must be registered");
		var tab = tabOpt.get();
		h.assertTrue(tab.getIconItem().is(com.magearena.items.SpellBook.ITEM),
				"Creative tab icon must be the Spell Book");

		List<ItemStack> stacks = com.magearena.items.MageCreativeTab.buildOrderedStacks();
		List<com.magearena.items.MageCatalogueModel.CatalogueEntry> entries =
				com.magearena.items.MageCatalogueModel.allEntries();
		h.assertTrue(stacks.size() == entries.size(),
				"Expected " + entries.size() + " Creative Tab entries, got " + stacks.size());

		java.util.Set<String> seenKeys = new java.util.LinkedHashSet<>();
		for (ItemStack stack : stacks) {
			h.assertTrue(!stack.isEmpty(), "Creative Tab must not contain empty stacks");
			var itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
			h.assertTrue(!com.magearena.items.MageCatalogueModel.isExcludedVisualItem(itemId.getPath()),
					"Visual-only item leaked into Creative Tab: " + itemId);
			String spellTag = SpellOrbItem.spellIdOf(stack).orElse("");
			String uniqueKey = itemId + "#" + spellTag;
			h.assertTrue(seenKeys.add(uniqueKey), "Duplicate entry in Creative Tab: " + uniqueKey);
		}
		h.succeed();
	}
}
