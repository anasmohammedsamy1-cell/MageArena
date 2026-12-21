package com.magearena.voice;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Which natives a Mage Arena jar carries (CONTEXT decision 18). The build writes
 * {@code assets/mage_arena/voice/variant.properties} with {@code variant=<name>} and {@code platforms=<csv>}.
 * A jar without that file is a development build and carries all six platforms. Pure logic.
 */
public final class VoiceVariant {
	public static final String RESOURCE = "assets/mage_arena/voice/variant.properties";
	public static final List<String> ALL_PLATFORMS = List.of(
			"linux-x64", "linux-aarch64", "osx-x64", "osx-aarch64", "win-x64", "win-arm64");

	private VoiceVariant() {
	}

	/** The variant name and the platform ids whose natives this jar carries. */
	public record Manifest(String name, List<String> platforms) {
		public Manifest {
			platforms = List.copyOf(platforms);
		}
	}

	/** Outcome of checking one platform against a manifest. */
	public record Decision(boolean included, String platform, String suggestedVariant) {
	}

	public static Manifest developmentBuild() {
		return new Manifest("dev", ALL_PLATFORMS);
	}

	/** Parses variant.properties. Throws IllegalArgumentException for an unknown or empty platform list. */
	public static Manifest parse(Properties p) {
		String name = p.getProperty("variant", "").strip();
		if (name.isEmpty()) {
			throw new IllegalArgumentException("variant.properties has no variant name");
		}
		String csv = p.getProperty("platforms", "").strip();
		if (csv.isEmpty()) {
			throw new IllegalArgumentException("variant " + name + " lists no platforms");
		}
		List<String> platforms = new ArrayList<>();
		for (String raw : csv.split(",")) {
			String id = raw.strip();
			if (!ALL_PLATFORMS.contains(id)) {
				throw new IllegalArgumentException("variant " + name + " lists unknown platform " + id);
			}
			if (!platforms.contains(id)) {
				platforms.add(id);
			}
		}
		return new Manifest(name, platforms);
	}

	/** The variant a player should install for this platform. */
	public static String suggestedVariantFor(String platformId) {
		return switch (platformId) {
			case "win-x64" -> "win-x64";
			case "linux-x64" -> "linux-x64";
			case "osx-aarch64" -> "macos-arm64";
			case "osx-x64" -> "macos-x64";
			case "linux-aarch64", "win-arm64" -> "arm-extra";
			default -> throw new IllegalArgumentException("unknown platform " + platformId);
		};
	}

	public static Decision decide(String platformId, Manifest manifest) {
		return new Decision(manifest.platforms().contains(platformId), platformId, suggestedVariantFor(platformId));
	}

	/** Chat and log text when the jar lacks the player's natives (human-specified wording). */
	public static String notIncludedMessage(String platformId, String suggestedVariant) {
		return "This Mage Arena jar does not include natives for " + platformId
				+ "; install the " + suggestedVariant + " jar instead";
	}
}
