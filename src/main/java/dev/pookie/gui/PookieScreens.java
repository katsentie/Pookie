package dev.pookie.gui;

import net.minecraft.client.gui.screens.Screen;

/**
 * Factory for the Pookie GUI. Single entry point used by the {@code /pookie gui}
 * command, the keybind and Mod Menu.
 */
public final class PookieScreens {

	private PookieScreens() {
	}

	/** Creates the main Pookie screen. {@code parent} is restored on close. */
	public static Screen create(Screen parent) {
		return new PookieScreen(parent);
	}
}
