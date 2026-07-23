package dev.pookie.keybind;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/** Registers Pookie's keybindings under a dedicated controls category. */
public final class PookieKeybinds {

	public static final KeyBinding.Category CATEGORY =
			KeyBinding.Category.create(Identifier.of("pookie", "main"));

	/** Toggle a looked-at player as a pookie. Default: {@code O}. */
	public static KeyBinding lookAt;

	/** Open the Pookie GUI. No default binding. */
	public static KeyBinding openGui;

	/** Toggle the master mod-enabled switch. No default binding. */
	public static KeyBinding toggleMod;

	private PookieKeybinds() {
	}

	public static void register() {
		lookAt = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.pookie.look_at",
				InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_O,
				CATEGORY));

		openGui = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.pookie.open_gui",
				InputUtil.Type.KEYSYM,
				InputUtil.UNKNOWN_KEY.getCode(),
				CATEGORY));

		toggleMod = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.pookie.toggle_mod",
				InputUtil.Type.KEYSYM,
				InputUtil.UNKNOWN_KEY.getCode(),
				CATEGORY));
	}
}
