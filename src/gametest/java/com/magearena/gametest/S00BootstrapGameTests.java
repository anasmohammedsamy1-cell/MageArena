package com.magearena.gametest;

import com.magearena.config.ConfigManager;
import com.magearena.config.TunableRegistry;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Gameplay-independent checks for the S00 bootstrap. Each test succeeds or fails on its own. */
public class S00BootstrapGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";

	@GameTest(structure = EMPTY)
	public void tagsLoad(GameTestHelper helper) {
		var lookup = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENTITY_TYPE);
		for (String name : List.of("nether_mobs", "bosses")) {
			TagKey<EntityType<?>> key = TagKey.create(Registries.ENTITY_TYPE,
					Identifier.fromNamespaceAndPath("mage_arena", name));
			helper.assertTrue(lookup.get(key).isPresent(), "tag #mage_arena:" + name + " did not load");
		}
		helper.succeed();
	}

	/** Spec 06: #mage_arena:nether_mobs must contain exactly these entries (no overworld mobs). */
	@GameTest(structure = EMPTY)
	public void netherMobsTagHasExactSpecEntries(GameTestHelper helper) {
		assertTagExactly(helper, "nether_mobs", List.of("piglin", "piglin_brute", "hoglin", "zoglin",
				"zombified_piglin", "blaze", "ghast", "magma_cube", "strider", "wither_skeleton"));
		helper.succeed();
	}

	/** Spec 06: #mage_arena:bosses must contain exactly these entries. Mod bosses are added by their dungeon sessions (S17 adds Ancient Treant). */
	@GameTest(structure = EMPTY)
	public void bossesTagHasExactSpecEntries(GameTestHelper helper) {
		assertTagExactly(helper, "bosses", List.of(
				"minecraft:ender_dragon",
				"minecraft:wither",
				"minecraft:warden",
				"minecraft:elder_guardian",
				"mage_arena:ancient_treant"));
		helper.succeed();
	}

	private static void assertTagExactly(GameTestHelper helper, String name, List<String> expectedEntries) {
		var lookup = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENTITY_TYPE);
		TagKey<EntityType<?>> key = TagKey.create(Registries.ENTITY_TYPE,
				Identifier.fromNamespaceAndPath("mage_arena", name));
		var set = lookup.get(key);
		if (set.isEmpty()) {
			helper.fail("tag #mage_arena:" + name + " did not load");
			return;
		}
		Set<String> actual = new TreeSet<>();
		for (Holder<EntityType<?>> holder : set.get()) {
			actual.add(holder.getRegisteredName());
		}
		Set<String> expected = new TreeSet<>();
		for (String entry : expectedEntries) {
			expected.add(entry.contains(":") ? entry : "minecraft:" + entry);
		}
		helper.assertTrue(actual.equals(expected),
				"tag #mage_arena:" + name + " is " + actual + ", expected " + expected);
	}

	@GameTest(structure = EMPTY)
	public void tunablesRegistryReflectsConfig(GameTestHelper helper) {
		TunableRegistry registry = ConfigManager.tunables();
		helper.assertTrue(registry.size() >= 20, "tunables registry too small: " + registry.size());
		helper.assertTrue(registry.find("mana.cap").isPresent(), "mana.cap not registered");
		helper.assertTrue(registry.find("voice.spells.wisp.threshold").isPresent(), "per-spell threshold not registered");
		TunableRegistry.Tunable cap = registry.find("mana.cap").orElseThrow();
		helper.assertTrue(cap.defaultValue().equals(200), "registry default for mana.cap is " + cap.defaultValue());
		helper.assertTrue(cap.currentValue().equals(ConfigManager.get().mana.cap), "registry does not read the live config");
		helper.succeed();
	}

	@GameTest(structure = EMPTY)
	public void playerDataAttachmentPersistsOnPlayer(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		helper.assertTrue(player.getAttachedOrCreate(MageAttachments.PLAYER_DATA).equals(PlayerMageData.EMPTY),
				"new player must start with empty mage data");
		PlayerMageData data = new PlayerMageData(7, Map.of("freeze", 1), 0, Map.of(), 1, List.of());
		player.setAttached(MageAttachments.PLAYER_DATA, data);
		helper.assertTrue(player.getAttachedOrCreate(MageAttachments.PLAYER_DATA).equals(data),
				"attachment value not stored on the player");
		helper.succeed();
	}
}
