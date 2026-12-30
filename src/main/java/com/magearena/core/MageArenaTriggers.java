package com.magearena.core;

import com.magearena.MageArena;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.Optional;

/**
 * Narrow S13 bridge from the persistent quest counters to hidden reward advancements.
 * The visible Mage Arena advancement tab and the remaining quests belong to S25.
 */
public final class MageArenaTriggers {
	public static final Identifier COUNTER_TRIGGER_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "counter");
	public static final CounterTrigger COUNTER_TRIGGER = new CounterTrigger();

	private MageArenaTriggers() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.TRIGGER_TYPES, COUNTER_TRIGGER_ID, COUNTER_TRIGGER);
	}

	/** Reconciles counters saved by an older world without granting duplicate advancement rewards. */
	public static void reconcile(ServerPlayer player) {
		counterChanged(player, PlayerMageData.COUNTER_APPRENTICE);
		counterChanged(player, PlayerMageData.COUNTER_FIRST_BOOM);
	}

	public static void counterChanged(ServerPlayer player, String counter) {
		if (player != null && counter != null) {
			COUNTER_TRIGGER.counterChanged(player, counter);
		}
	}

	public static final class CounterTrigger extends SimpleCriterionTrigger<CounterTrigger.TriggerInstance> {
		@Override
		public Codec<TriggerInstance> codec() {
			return TriggerInstance.CODEC;
		}

		public void counterChanged(ServerPlayer player, String counter) {
			this.trigger(player, instance -> instance.counter().equals(counter)
					&& player.getAttachedOrCreate(MageAttachments.PLAYER_DATA).counter(counter) >= instance.threshold());
		}

		public record TriggerInstance(
				Optional<Holder<LootItemCondition>> player,
				String counter,
				int threshold) implements SimpleCriterionTrigger.SimpleInstance {
			public static final Codec<TriggerInstance> CODEC = RecordCodecBuilder.create(i -> i.group(
					LootItemCondition.CODEC.optionalFieldOf("player").forGetter(TriggerInstance::player),
					Codec.STRING.fieldOf("counter").forGetter(TriggerInstance::counter),
					Codec.INT.fieldOf("threshold").forGetter(TriggerInstance::threshold)
			).apply(i, TriggerInstance::new));

			public TriggerInstance {
				if (counter == null || counter.isBlank()) {
					throw new IllegalArgumentException("Advancement counter must be non-blank");
				}
				if (threshold < 1) {
					throw new IllegalArgumentException("Advancement counter threshold must be positive");
				}
			}
		}
	}
}
