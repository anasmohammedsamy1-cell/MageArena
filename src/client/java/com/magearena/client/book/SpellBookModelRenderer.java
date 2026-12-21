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

/**
 * Shared vanilla 3D {@link BookModel} submission helper for both first-person and third-person Spell Book
 * rendering (spec 04, S03b). Uses the purple/gold 64x32 texture {@code assets/mage_arena/textures/entity/spell_book_3d.png}.
 */
public final class SpellBookModelRenderer {
	public static final Identifier BOOK_TEXTURE =
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "textures/entity/spell_book_3d.png");

	private static BookModel cachedModel;
	private static boolean bakeFailed;

	private SpellBookModelRenderer() {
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

	/**
	 * Submits the 3D {@link BookModel} using the supplied {@code model} (or lazily baked default).
	 * Returns {@code true} if submitted, or {@code false} if the caller should fall back to the flat item.
	 */
	public static boolean submit(BookModel model, PoseStack pose, SubmitNodeCollector collector,
			CastSequence.Sample cast, double cooldownDim, SpellBookPalette.Entry palette, boolean keepOpenNow) {
		BookModel target = model != null ? model : getOrBake(Minecraft.getInstance().getEntityModels());
		if (target == null) {
			return false;
		}
		double idleOpen = BookTuning.get(BookTuning.Param.BOOK_IDLE_OPEN);
		double castOpen = BookTuning.get(BookTuning.Param.BOOK_CAST_OPEN);
		double glowBlend = BookTuning.get(BookTuning.Param.CAST_GLOW_BLEND);
		float openness = BookVisualMath.modelOpenness(cast, idleOpen, castOpen, keepOpenNow);
		float[] flips = BookVisualMath.modelPageFlips(cast);
		BookModel.State bookState = new BookModel.State(openness, flips[0], flips[1]);
		int light = BookVisualMath.packedBookLight(cast, cooldownDim);
		int tintArgb = BookVisualMath.bookTintArgb(cast, cooldownDim, palette, glowBlend);
		collector.submitModel(
				target,
				bookState,
				pose,
				RenderTypes.entitySolid(BOOK_TEXTURE),
				light,
				OverlayTexture.NO_OVERLAY,
				tintArgb,
				null,
				0
		);
		return true;
	}
}
