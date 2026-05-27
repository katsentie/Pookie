package dev.pookie.gui;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/**
 * Factory for the Pookie GUI. The full tabbed screen is built in a later phase;
 * this entry point keeps a stable seam for the {@code /pookie gui} command, the
 * keybind and Mod Menu.
 */
public final class PookieScreens {

	private PookieScreens() {
	}

	/** Creates the main Pookie screen. {@code parent} is restored on close. */
	public static Screen create(Screen parent) {
		return new PlaceholderScreen(parent);
	}

	// Temporary placeholder, replaced by the real tabbed screen in the GUI phase.
	private static final class PlaceholderScreen extends Screen {
		private final Screen parent;

		PlaceholderScreen(Screen parent) {
			super(Text.literal("Pookie"));
			this.parent = parent;
		}

		@Override
		protected void init() {
			addDrawableChild(ButtonWidget.builder(Text.literal("Close"), b -> close())
					.dimensions(this.width / 2 - 100, this.height / 2, 200, 20)
					.build());
		}

		@Override
		public void close() {
			this.client.setScreen(parent);
		}
	}
}
