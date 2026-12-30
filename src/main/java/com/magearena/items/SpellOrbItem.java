package com.magearena.items;

import com.magearena.MageArena;
import com.magearena.core.MageAttachments;
import com.magearena.core.PlayerMageData;
import com.magearena.spell.SpellLevel;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;

import java.util.List;
import java.util.Optional;

/**
 * Single consumable Spell Orb item that carries one eligible Book spell id via a typed
 * {@link DataComponentType} (S11, spec 02.5 / 08).
 *
 * <p>Rejects missing/unknown ids, page spells, and already-known spells without consuming the orb.
 */
public final class SpellOrbItem extends Item {
	public static final Identifier COMPONENT_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "spell_orb_spell");
	public static final DataComponentType<String> SPELL_ID_COMPONENT = DataComponentType.<String>builder()
			.persistent(Codec.STRING)
			.networkSynchronized(ByteBufCodecs.STRING_UTF8)
			.build();

	public SpellOrbItem(Properties properties) {
		super(properties);
	}

	public static void registerComponent() {
		Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, COMPONENT_ID, SPELL_ID_COMPONENT);
	}

	/** Creates a Spell Orb bound to {@code spellId} (must be an eligible Book spell). */
	public static ItemStack of(String spellId) {
		if (!SpellOrbRules.isEligibleBookSpell(spellId)) {
			throw new IllegalArgumentException("Not an eligible Book spell for Spell Orb: " + spellId);
		}
		ItemStack stack = new ItemStack(S11Items.SPELL_ORB);
		stack.set(SPELL_ID_COMPONENT, spellId);
		decorate(stack);
		return stack;
	}

	/** Applies the same display text to datapack-created orbs as to command-created orbs. */
	public static void decorate(ItemStack stack) {
		String spellId = spellIdOf(stack).orElse("");
		if (spellId.isBlank()) {
			return;
		}
		Component spellName = Component.translatable("mage_arena.spell." + spellId + ".name");
		stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.mage_arena.spell_orb.named", spellName));
		stack.set(DataComponents.LORE, new ItemLore(List.of(
				Component.translatable("item.mage_arena.spell_orb.lore", spellName))));
	}

	public static Optional<String> spellIdOf(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return Optional.empty();
		}
		String id = stack.get(SPELL_ID_COMPONENT);
		return (id == null || id.isBlank()) ? Optional.empty() : Optional.of(id);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack stack = serverPlayer.getItemInHand(hand);
		String spellId = spellIdOf(stack).orElse("");
		PlayerMageData data = serverPlayer.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		SpellOrbRules.UseOutcome outcome = SpellOrbRules.evaluateUse(spellId, data.learnedSpells());
		switch (outcome) {
			case MISSING_OR_UNKNOWN -> {
				serverPlayer.sendSystemMessage(Component.translatable("mage_arena.spell_orb.invalid"));
				return InteractionResult.FAIL;
			}
			case PAGE_SPELL_NOT_ALLOWED -> {
				serverPlayer.sendSystemMessage(Component.translatable("mage_arena.spell_orb.page_only"));
				return InteractionResult.FAIL;
			}
			case ALREADY_KNOWN -> {
				Component spellName = Component.translatable("mage_arena.spell." + spellId + ".name");
				serverPlayer.sendSystemMessage(Component.translatable("mage_arena.spell_orb.already_known", spellName));
				return InteractionResult.FAIL;
			}
			case TEACH -> {
				serverPlayer.setAttached(MageAttachments.PLAYER_DATA, data.withSpellLevel(spellId, SpellLevel.I.number()));
				if (!serverPlayer.getAbilities().instabuild) {
					stack.shrink(1);
				}
				Component spellName = Component.translatable("mage_arena.spell." + spellId + ".name");
				serverPlayer.sendSystemMessage(Component.translatable("mage_arena.spell_orb.learned", spellName));
				serverLevel.playSound(null, serverPlayer.blockPosition(),
						unwrap(SoundEvents.PLAYER_LEVELUP), SoundSource.PLAYERS, 0.7F, 1.35F);
				return InteractionResult.SUCCESS;
			}
		}
		return InteractionResult.PASS;
	}

	private static SoundEvent unwrap(SoundEvent event) {
		return event;
	}

	private static SoundEvent unwrap(Holder<SoundEvent> holder) {
		return holder.value();
	}
}
