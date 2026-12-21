package com.magearena.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

/**
 * Saved list of temporary block changes (spec 06: restorable, no silent edits). Stored on the overworld so it
 * survives chunk unload and server restart. Expiry uses the placing dimension's game time, which persists with the world.
 */
public final class TempBlockData extends SavedData {
	/** One temporary change. Restored to {@code original} when game time reaches {@code expiresGameTime}. */
	public record Entry(Identifier dimension, BlockPos pos, BlockState placed, BlockState original, long expiresGameTime) {
		public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
				Identifier.CODEC.fieldOf("dimension").forGetter(Entry::dimension),
				BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
				BlockState.CODEC.fieldOf("placed").forGetter(Entry::placed),
				BlockState.CODEC.fieldOf("original").forGetter(Entry::original),
				Codec.LONG.fieldOf("expires_game_time").forGetter(Entry::expiresGameTime)
		).apply(i, Entry::new));
	}

	public static final Codec<TempBlockData> CODEC = Entry.CODEC.listOf()
			.xmap(list -> new TempBlockData(new ArrayList<>(list)), data -> List.copyOf(data.entries));

	final List<Entry> entries;

	public TempBlockData() {
		this(new ArrayList<>());
	}

	private TempBlockData(List<Entry> entries) {
		this.entries = entries;
	}

	public List<Entry> entries() {
		return List.copyOf(entries);
	}

	void add(Entry entry) {
		entries.add(entry);
		setDirty();
	}

	void remove(Entry entry) {
		entries.remove(entry);
		setDirty();
	}
}
