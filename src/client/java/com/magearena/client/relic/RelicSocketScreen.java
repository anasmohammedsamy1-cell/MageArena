package com.magearena.client.relic;

import com.magearena.net.RelicSocketActionPayload;
import com.magearena.net.RelicSocketSyncPayload;
import com.magearena.relic.RelicItems;
import com.magearena.relic.RelicType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Native Minecraft-styled Spell Book Relic Sockets screen (S12, spec 08).
 *
 * <p>Shows Socket 1 (unlocked) and Socket 2 (locked until Flag 3).
 * All equip/unequip actions are sent to the server and validated authoritatively.
 */
public final class RelicSocketScreen extends Screen {
	private static final int BACKDROP_DIM = 0xC0101010;
	private static final int OUTER_BORDER = 0xFF000000;
	private static final int PANEL_FACE = 0xFFC6C6C6;
	private static final int BEVEL_LIGHT = 0xFFFFFFFF;
	private static final int BEVEL_SHADOW = 0xFF555555;
	private static final int SLOT_BG = 0xFF8B8B8B;
	private static final int SLOT_SHADOW = 0xFF373737;
	private static final int SLOT_LIGHT = 0xFFFFFFFF;
	private static final int CARD_BG = 0xFFAFAFAF;
	private static final int TEXT_DARK = 0xFF404040;
	private static final int TEXT_MUTED = 0xFF5E5E5E;
	private static final int TEXT_LOCKED = 0xFF8A2C2C;

	private static final int PANEL_W = 286;
	private static final int PANEL_H = 188;

	private final Screen parent;
	private String slot0;
	private String slot1;
	private boolean flag3Unlocked;

	private Button equip0Button;
	private Button unequip0Button;
	private Button equip1Button;
	private Button unequip1Button;

	private int panelX;
	private int panelY;

	public RelicSocketScreen(Screen parent, RelicSocketSyncPayload state) {
		super(Component.translatable("mage_arena.socket_ui.title"));
		this.parent = parent;
		this.slot0 = state.slot0() == null ? "" : state.slot0();
		this.slot1 = state.slot1() == null ? "" : state.slot1();
		this.flag3Unlocked = state.flag3Unlocked();
	}

	public void updateState(RelicSocketSyncPayload state) {
		this.slot0 = state.slot0() == null ? "" : state.slot0();
		this.slot1 = state.slot1() == null ? "" : state.slot1();
		this.flag3Unlocked = state.flag3Unlocked();
		refreshButtonStates();
	}

	@Override
	protected void init() {
		panelX = Math.max(4, (width - PANEL_W) / 2);
		panelY = Math.max(4, (height - PANEL_H) / 2);

		int cardX = panelX + 12;
		int btnX = panelX + PANEL_W - 12 - 124;

		equip0Button = Button.builder(Component.translatable("mage_arena.socket_ui.equip_held"),
				b -> sendAction(RelicSocketActionPayload.ACTION_EQUIP_HELD, 0))
				.bounds(btnX, panelY + 56, 68, 18)
				.build();
		unequip0Button = Button.builder(Component.translatable("mage_arena.socket_ui.unequip"),
				b -> sendAction(RelicSocketActionPayload.ACTION_UNEQUIP, 0))
				.bounds(btnX + 72, panelY + 56, 52, 18)
				.build();

		equip1Button = Button.builder(Component.translatable("mage_arena.socket_ui.equip_held"),
				b -> sendAction(RelicSocketActionPayload.ACTION_EQUIP_HELD, 1))
				.bounds(btnX, panelY + 114, 68, 18)
				.build();
		unequip1Button = Button.builder(Component.translatable("mage_arena.socket_ui.unequip"),
				b -> sendAction(RelicSocketActionPayload.ACTION_UNEQUIP, 1))
				.bounds(btnX + 72, panelY + 114, 52, 18)
				.build();

		addRenderableWidget(equip0Button);
		addRenderableWidget(unequip0Button);
		addRenderableWidget(equip1Button);
		addRenderableWidget(unequip1Button);

		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(panelX + (PANEL_W - 84) / 2, panelY + PANEL_H - 26, 84, 18)
				.build());

		refreshButtonStates();
	}

	private void refreshButtonStates() {
		if (equip0Button != null) {
			equip0Button.active = true;
		}
		if (unequip0Button != null) {
			unequip0Button.active = !slot0.isEmpty();
		}
		if (equip1Button != null) {
			equip1Button.active = flag3Unlocked;
		}
		if (unequip1Button != null) {
			unequip1Button.active = flag3Unlocked && !slot1.isEmpty();
		}
	}

	private void sendAction(int action, int slot) {
		ClientPlayNetworking.send(new RelicSocketActionPayload(action, slot, ""));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		graphics.fill(0, 0, width, height, BACKDROP_DIM);
		drawBeveledPanel(graphics, panelX, panelY, PANEL_W, PANEL_H);
		drawRecessedBox(graphics, panelX + 10, panelY + 34, PANEL_W - 20, 50, CARD_BG);
		drawRecessedBox(graphics, panelX + 10, panelY + 92, PANEL_W - 20, 50, CARD_BG);
		drawSlot(graphics, panelX + 16, panelY + 49);
		drawSlot(graphics, panelX + 16, panelY + 107);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		graphics.text(font, title, panelX + 10, panelY + 9, TEXT_DARK, false);
		Component hint = Component.translatable("mage_arena.socket_ui.hint");
		graphics.text(font, hint, panelX + 10, panelY + 21, TEXT_MUTED, false);

		drawSocketCard(graphics, 0, slot0, true, panelY + 38, panelY + 49);
		drawSocketCard(graphics, 1, slot1, flag3Unlocked, panelY + 96, panelY + 107);

		Component note = Component.translatable("mage_arena.socket_ui.note");
		graphics.text(font, note, panelX + 10, panelY + 148, TEXT_MUTED, false);
	}

	private void drawSocketCard(GuiGraphicsExtractor graphics, int index, String relicId,
			boolean unlocked, int topY, int slotY) {
		Component label = Component.translatable("mage_arena.socket_ui.slot", index + 1);
		graphics.text(font, label, panelX + 16, topY, TEXT_DARK, false);

		if (!unlocked) {
			Component locked = Component.translatable("mage_arena.socket_ui.locked_flag3");
			graphics.text(font, locked, panelX + 40, slotY + 5, TEXT_LOCKED, false);
			return;
		}
		RelicType type = RelicType.byId(relicId).orElse(null);
		if (type == null) {
			Component empty = Component.translatable("mage_arena.socket_ui.empty");
			graphics.text(font, empty, panelX + 40, slotY + 5, TEXT_MUTED, false);
			return;
		}
		Item item = RelicItems.itemFor(type);
		if (item != null) {
			graphics.item(new ItemStack(item), panelX + 17, slotY + 1);
		}
		graphics.text(font, Component.translatable(type.translationKey()), panelX + 40, slotY - 1, TEXT_DARK, false);
		Component eff = Component.translatable(type.effectKey());
		String clipped = font.plainSubstrByWidth(eff.getString(), 110);
		graphics.text(font, Component.literal(clipped), panelX + 40, slotY + 10, TEXT_MUTED, false);
	}

	@Override
	public void onClose() {
		if (minecraft != null) {
			minecraft.setScreenAndShow(parent);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static void drawBeveledPanel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, OUTER_BORDER);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, PANEL_FACE);
		g.fill(x + 1, y + 1, x + w - 2, y + 2, BEVEL_LIGHT);
		g.fill(x + 1, y + 1, x + 2, y + h - 2, BEVEL_LIGHT);
		g.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, BEVEL_SHADOW);
		g.fill(x + w - 2, y + 2, x + w - 1, y + h - 1, BEVEL_SHADOW);
	}

	private static void drawRecessedBox(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill) {
		g.fill(x, y, x + w, y + h, fill);
		g.fill(x, y, x + w - 1, y + 1, SLOT_SHADOW);
		g.fill(x, y, x + 1, y + h - 1, SLOT_SHADOW);
		g.fill(x + 1, y + h - 1, x + w, y + h, SLOT_LIGHT);
		g.fill(x + w - 1, y + 1, x + w, y + h, SLOT_LIGHT);
	}

	private static void drawSlot(GuiGraphicsExtractor g, int x, int y) {
		drawRecessedBox(g, x, y, 18, 18, SLOT_BG);
	}
}
