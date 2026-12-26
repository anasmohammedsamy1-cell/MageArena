package com.magearena.voice;

import com.magearena.MageArena;
import com.magearena.net.VoiceCastPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Client glue for voice (spec 03): starts and stops the engine with the world, feeds {@link ListenGate} each tick,
 * sends recognized spells to the server, and reports a failure once per reason in chat. Client only.
 */
public final class VoiceController {
	private static final VoiceController INSTANCE = new VoiceController();
	private final Set<String> reported = new HashSet<>();
	private VoiceEngine engine;
	private volatile boolean windowFocused = true;
	private volatile long heardUntil;
	private volatile long wormArmedUntilMs;
	private volatile String lastKeyword = "";
	private volatile long lastDetectedAtMs;

	private VoiceController() {
	}

	public static VoiceController get() {
		return INSTANCE;
	}

	/** Called on join. Starts the engine only if consent is given and the game is not muted. */
	public void onJoin() {
		VoiceSettings.load();
		if (VoiceSettings.consent() != VoiceSettings.Consent.GRANTED) {
			return;
		}
		if (VoiceSettings.muted()) {
			fail("muted");
			return;
		}
		start();
	}

	public void onDisconnect() {
		stop();
		reported.clear();
	}

	public void start() {
		if (engine != null && engine.state() != VoiceEngine.State.OFF) {
			return;
		}
		VoiceNatives.Result natives = VoiceNatives.load();
		if (!natives.ok()) {
			fail(natives.reason(), natives.args());
			return;
		}
		try {
			KeywordTable table = KeywordTable.loadBundled();
			engine = new VoiceEngine(natives.models(), table, VoiceSettings.device(), this::listenAllowed,
					this::onSpell, this::fail, this::onKeyword, this::onRoute);
			engine.start();
		} catch (java.io.IOException | RuntimeException e) {
			MageArena.LOGGER.error("Voice: could not start", e);
			fail("engine_error", List.of());
		}
	}

	public void stop() {
		wormArmedUntilMs = 0L;
		if (engine != null) {
			engine.stop();
			engine = null;
		}
	}

	/** Restart after a settings change (device, mute). */
	public void restart() {
		stop();
		if (VoiceSettings.consent() == VoiceSettings.Consent.GRANTED && !VoiceSettings.muted()) {
			start();
		}
	}

	public void setWindowFocused(boolean focused) {
		windowFocused = focused;
	}

	/** Mic icon state for {@link VoiceHud}. */
	public VoiceEngine.State state() {
		return engine == null ? VoiceEngine.State.OFF : engine.state();
	}

	public boolean muted() {
		return VoiceSettings.muted();
	}

	/** Engine state after a short flash on a recognized spell (for the HUD). */
	public boolean justHeard() {
		return System.currentTimeMillis() < heardUntil;
	}

	/** Last recognized keyword id (dev diagnostics only). */
	public String lastKeyword() {
		return lastKeyword;
	}

	/** Epoch millis when the last keyword was recognized (dev diagnostics only). */
	public long lastDetectedAtMs() {
		return lastDetectedAtMs;
	}

	/** True while the "worm" -> "hole" follow-up window is active and voice is running. */
	public boolean isWormArmed() {
		return state() != VoiceEngine.State.OFF && System.currentTimeMillis() < wormArmedUntilMs;
	}

	/** Whole seconds remaining to say "hole" after "worm", or 0 when unarmed. */
	public int wormRemainingSeconds() {
		long remaining = wormArmedUntilMs - System.currentTimeMillis();
		if (remaining <= 0L) {
			return 0;
		}
		return (int) Math.ceil(remaining / 1000.0);
	}

	private void onKeyword(String keywordId) {
		lastKeyword = keywordId == null ? "" : keywordId;
		lastDetectedAtMs = System.currentTimeMillis();
	}

	/** Runs on the voice thread. Surfaces Worm Hole arm/expire cues immediately. */
	private void onRoute(VoiceRouter.RouteResult routed) {
		if (routed.wormArmed()) {
			int windowSec = Math.max(1, com.magearena.config.ConfigManager.get().voice.holeWindowSeconds);
			long now = System.currentTimeMillis();
			wormArmedUntilMs = now + windowSec * 1000L;
			heardUntil = now + 700L;
			Minecraft.getInstance().execute(() -> {
				if (Minecraft.getInstance().player != null) {
					Minecraft.getInstance().player.sendSystemMessage(
							Component.translatable("mage_arena.spell.worm_hole.armed", windowSec));
				}
			});
		} else if (routed.wormExpired()) {
			wormArmedUntilMs = 0L;
			Minecraft.getInstance().execute(() -> {
				if (Minecraft.getInstance().player != null) {
					Minecraft.getInstance().player.sendSystemMessage(
							Component.translatable("mage_arena.spell.worm_hole.expired"));
				}
			});
		} else if (routed.spellId().isPresent() && VoiceRouter.WORM.equals(routed.spellId().get())) {
			wormArmedUntilMs = 0L;
		}
	}

	private boolean listenAllowed() {
		Minecraft mc = Minecraft.getInstance();
		boolean inWorld = mc.level != null && mc.player != null;
		// S03: the Spell Book is active when it is held in a hand and no screen is open (replaces the S02 placeholder).
		boolean bookActive = mc.gui.screen() == null && com.magearena.items.SpellBook.held(mc.player);
		return ListenGate.decide(
				VoiceSettings.consent() == VoiceSettings.Consent.GRANTED,
				VoiceSettings.muted(),
				windowFocused,
				inWorld,
				bookActive) == ListenGate.State.LISTENING;
	}

	/** Runs on the voice thread. Hops to the client thread to send the packet. */
	private void onSpell(String spellId) {
		heardUntil = System.currentTimeMillis() + 400;
		Minecraft.getInstance().execute(() -> {
			if (ClientPlayNetworking.canSend(VoiceCastPayload.TYPE)) {
				ClientPlayNetworking.send(new VoiceCastPayload(spellId, System.currentTimeMillis()));
			}
		});
	}

	/** Chat message once per reason; the game keeps running. */
	private void fail(String reason) {
		fail(reason, List.of());
	}

	private void fail(String reason, List<String> args) {
		Minecraft.getInstance().execute(() -> {
			if (!reported.add(reason)) {
				return;
			}
			if (Minecraft.getInstance().player != null) {
				Minecraft.getInstance().player.sendSystemMessage(
						Component.translatable("mage_arena.voice.unavailable." + reason, args.toArray()));
			}
		});
	}
}
