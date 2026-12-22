package com.magearena.client.book;

import com.magearena.MageArena;
import com.magearena.fx.BookVisualMath;
import com.magearena.fx.CastSequence;
import com.magearena.fx.SpellBookPalette;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.book.BookModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * Shared vanilla 3D {@link BookModel} submission helper for both first-person and third-person Spell Book
 * rendering (spec 04, S03). Uses {@code textures/entity/spell_book_page_<spell_id>.png} (128x64 2x vanilla
 * {@link BookModel} UV layout) so every spell renders its own pixel-art rune/magic drawing on the open pages,
 * falling back to {@code textures/entity/spell_book_3d.png} for unknown ids.
 */
public final class SpellBookModelRenderer {
	public static final Identifier BOOK_TEXTURE =
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "textures/entity/spell_book_3d.png");

	private static final Map<String, Identifier> PAGE_TEXTURES = new HashMap<>();

	static {
		for (String id : SpellBookPalette.allIds()) {
			PAGE_TEXTURES.put(id,
					Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "textures/entity/spell_book_page_" + id + ".png"));
		}
	}

	private static BookModel cachedModel;
	private static boolean bakeFailed;

	private SpellBookModelRenderer() {
	}

	/** Returns the 64x32 BookModel texture for the given spell id (resource-pack overridable). */
	public static Identifier textureForSpell(String spellId) {
		if (spellId == null) {
			return BOOK_TEXTURE;
		}
		return PAGE_TEXTURES.getOrDefault(spellId, BOOK_TEXTURE);
	}

	/** Lazily bakes the vanilla enchanting-table {@link BookModel} from the active client model set. */
	public static BookModel getOrBake(EntityModelSet modelSet) {
		if (cachedModel != null) {
			return cachedModel;
		}
		if (bakeFailed || modelSet == null) {
			return null;
		}
		try {
			cachedModel = new BookModel(modelSet.bakeLayer(ModelLayers.BOOK));
			return cachedModel;
		} catch (Throwable t) {
			bakeFailed = true;
			MageArena.LOGGER.warn("Could not bake vanilla BookModel; falling back to flat Spell Book item: {}", t.toString());
			return null;
		}
	}

	/** Clears the cached model on resource reload if needed. */
	public static void resetCache() {
		cachedModel = null;
		bakeFailed = false;
	}

	/** Backward-compatible overload defaulting to full hold-open and active palette texture. */
	public static boolean submit(BookModel model, PoseStack pose, SubmitNodeCollector collector,
			CastSequence.Sample cast, double cooldownDim, SpellBookPalette.Entry palette, boolean keepOpenNow) {
		String id = palette != null ? palette.spellId() : "magic_missile";
		return submit(model, pose, collector, cast, cooldownDim, palette, keepOpenNow, 1.0, id);
	}

	/**
	 * Submits the 3D {@link BookModel} using the supplied {@code model} (or lazily baked default),
	 * smoothly unfolding via {@code holdOpenProgress} and displaying {@code displayedSpellId}'s illustrated page.
	 * Returns {@code true} if submitted, or {@code false} if the caller should fall back to the flat item.
	 */
	public static boolean submit(BookModel model, PoseStack pose, SubmitNodeCollector collector,
			CastSequence.Sample cast, double cooldownDim, SpellBookPalette.Entry palette,
			boolean keepOpenNow, double holdOpenProgress, String displayedSpellId) {
		return submit(model, pose, collector, cast, cooldownDim, palette, keepOpenNow, holdOpenProgress,
				displayedSpellId, 0.0, 0.0, false);
	}

	/**
	 * Submits the 3D {@link BookModel} using the supplied {@code model} (or lazily baked default),
	 * smoothly unfolding via {@code holdOpenProgress}, displaying {@code displayedSpellId}'s illustrated page,
	 * and ruffling the pages naturally when {@code sprintBlend > 0}.
	 * Returns {@code true} if submitted, or {@code false} if the caller should fall back to the flat item.
	 */
	public static boolean submit(BookModel model, PoseStack pose, SubmitNodeCollector collector,
			CastSequence.Sample cast, double cooldownDim, SpellBookPalette.Entry palette,
			boolean keepOpenNow, double holdOpenProgress, String displayedSpellId,
			double seconds, double sprintBlend, boolean reduceMotion) {
		return submit(model, pose, collector, cast, cooldownDim, palette, keepOpenNow, holdOpenProgress,
				displayedSpellId, seconds, sprintBlend, reduceMotion, (4 << 20) | (4 << 4));
	}

	/**
	 * Submits the 3D {@link BookModel} with animated glow fading smoothly from {@code ambientLightCoords}
	 * up to the glowing spell book level as {@code holdOpenProgress} transitions from {@code 0 -> 1}.
	 */
	public static boolean submit(BookModel model, PoseStack pose, SubmitNodeCollector collector,
			CastSequence.Sample cast, double cooldownDim, SpellBookPalette.Entry palette,
			boolean keepOpenNow, double holdOpenProgress, String displayedSpellId,
			double seconds, double sprintBlend, boolean reduceMotion, int ambientLightCoords) {
		BookModel target = model != null ? model : getOrBake(Minecraft.getInstance().getEntityModels());
		if (target == null) {
			return false;
		}
		double idleOpen = BookTuning.get(BookTuning.Param.BOOK_IDLE_OPEN);
		double castOpen = BookTuning.get(BookTuning.Param.BOOK_CAST_OPEN);
		double glowBlend = BookTuning.get(BookTuning.Param.CAST_GLOW_BLEND);
		boolean openOnHold = BookTuning.get(BookTuning.Param.BOOK_STAY_OPEN) >= 0.5;
		float openness = BookVisualMath.modelOpenness(cast, idleOpen, castOpen, keepOpenNow, holdOpenProgress, openOnHold);
		boolean visuallyOpen = openness > 0.25F;
		if (visuallyOpen && sprintBlend > 0.001 && !reduceMotion && cast.phase() != CastSequence.Phase.PAGE_FLIP) {
			float[] flutter = BookVisualMath.sprintPageFlutter(seconds, sprintBlend, false);
			openness = (float) com.magearena.fx.BookMath.clamp(openness + flutter[2], 0.0, BookVisualMath.MAX_OPENNESS);
		}
		float[] flips = BookVisualMath.modelPageFlips(cast, visuallyOpen, seconds, sprintBlend, reduceMotion);
		BookModel.State bookState = new BookModel.State(openness, flips[0], flips[1]);
		int light = BookVisualMath.packedBookLight(ambientLightCoords, cast, cooldownDim, holdOpenProgress);
		int tintArgb = BookVisualMath.bookTintArgb(cast, cooldownDim, palette, glowBlend, holdOpenProgress);
		Identifier texture = textureForSpell(displayedSpellId);
		collector.submitModel(
				target,
				bookState,
				pose,
				RenderTypes.entitySolid(texture),
				light,
				OverlayTexture.NO_OVERLAY,
				tintArgb,
				null,
				0
		);
		return true;
	}
}
