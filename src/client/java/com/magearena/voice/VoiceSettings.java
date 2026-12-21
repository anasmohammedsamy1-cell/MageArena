package com.magearena.voice;

import com.magearena.MageArena;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Client-side voice choices, kept in {@code config/mage_arena_voice.properties} (spec 03: consent is asked once,
 * mute and device are per player). Not synced to the server.
 */
public final class VoiceSettings {
	public enum Consent { UNSET, GRANTED, DECLINED }

	private static final String FILE = "mage_arena_voice.properties";
	private static Consent consent = Consent.UNSET;
	private static boolean muted;
	private static String device = "";
	private static boolean loaded;

	private VoiceSettings() {
	}

	public static synchronized void load() {
		if (loaded) {
			return;
		}
		loaded = true;
		Path path = path();
		if (!Files.exists(path)) {
			return;
		}
		Properties p = new Properties();
		try (InputStream in = Files.newInputStream(path)) {
			p.load(in);
			consent = parseConsent(p.getProperty("consent", "UNSET"));
			muted = Boolean.parseBoolean(p.getProperty("muted", "false"));
			device = p.getProperty("device", "");
		} catch (IOException | IllegalArgumentException e) {
			MageArena.LOGGER.warn("Voice settings unreadable, using defaults", e);
		}
	}

	private static Consent parseConsent(String s) {
		try {
			return Consent.valueOf(s);
		} catch (IllegalArgumentException e) {
			return Consent.UNSET;
		}
	}

	private static synchronized void save() {
		Properties p = new Properties();
		p.setProperty("consent", consent.name());
		p.setProperty("muted", Boolean.toString(muted));
		p.setProperty("device", device);
		try {
			Path path = path();
			Files.createDirectories(path.getParent());
			try (OutputStream out = Files.newOutputStream(path)) {
				p.store(out, "Mage Arena voice settings (client only)");
			}
		} catch (IOException e) {
			MageArena.LOGGER.warn("Could not save voice settings", e);
		}
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE);
	}

	public static synchronized Consent consent() {
		load();
		return consent;
	}

	public static synchronized void setConsent(Consent c) {
		load();
		consent = c;
		save();
	}

	public static synchronized boolean muted() {
		load();
		return muted;
	}

	public static synchronized void setMuted(boolean m) {
		load();
		muted = m;
		save();
	}

	/** Empty string means the system default microphone. */
	public static synchronized String device() {
		load();
		return device;
	}

	public static synchronized void setDevice(String d) {
		load();
		device = d == null ? "" : d;
		save();
	}
}
