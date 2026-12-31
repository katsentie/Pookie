package dev.pookie.keybind;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

/** Registers Pookie's key mappings under a dedicated controls category. */
public final class PookieKeybinds {

	public static final KeyMapping.Category CATEGORY =
			KeyMapping.Category.register(Identifier.fromNamespaceAndPath("pookie", "main"));

	/** Toggle a looked-at player as a pookie. Default: semicolon (O opens the vanilla friends list since 26.2). */
	public static KeyMapping lookAt;

	/** Open the Pookie GUI. No default binding. */
	public static KeyMapping openGui;

	/** Toggle the master mod-enabled switch. No default binding. */
	public static KeyMapping toggleMod;

	private PookieKeybinds() {
	}

	public static void register() {
		lookAt = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.pookie.look_at",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_SEMICOLON,
				CATEGORY));

		openGui = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.pookie.open_gui",
				InputConstants.Type.KEYSYM,
				InputConstants.UNKNOWN.getValue(),
				CATEGORY));

		toggleMod = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.pookie.toggle_mod",
				InputConstants.Type.KEYSYM,
				InputConstants.UNKNOWN.getValue(),
				CATEGORY));
	}
}
