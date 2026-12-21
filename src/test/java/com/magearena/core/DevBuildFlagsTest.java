package com.magearena.core;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DevBuildFlagsTest {
	/** This test runs in the default (dev) build, where the chat cast command is compiled in (spec 03). */
	@Test
	void devBuildEnablesChatCast() {
		assertTrue(DevBuildFlags.CHAT_CAST, "dev builds must have CHAT_CAST = true (release sets it false)");
	}
}
