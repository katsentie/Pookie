package dev.pookie.lookat;

import dev.pookie.PookieManager;
import dev.pookie.config.PookieConfig;
import dev.pookie.config.PookieSettings;
import dev.pookie.gui.PookieScreens;
import dev.pookie.keybind.PookieKeybinds;
import dev.pookie.render.GlowManager;
import dev.pookie.util.PookieText;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

/**
 * Drives the look-at keybind each client tick: locks a target on key-down,
 * optionally waits out a hold-to-confirm window (showing a preview glow), then
 * toggles the target's pookie status with a sound and a commit flash.
 */
public final class LookAtHandler {

	private static boolean wasPressed;
	private static Player target;
	private static boolean removing;
	private static int heldTicks;
	private static int requiredTicks;
	private static boolean committed;

	private LookAtHandler() {
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(LookAtHandler::onTick);
	}

	private static void onTick(Minecraft client) {
		PookieSettings settings = PookieConfig.settings();

		// Mod-toggle keybind runs unconditionally so it can re-enable the mod.
		while (PookieKeybinds.toggleMod.consumeClick()) {
			settings.modEnabled = !settings.modEnabled;
			PookieConfig.saveSettings();
			if (client.player != null) {
				Component state = settings.modEnabled
						? Component.literal("enabled").withStyle(ChatFormatting.GREEN)
						: Component.literal("disabled").withStyle(ChatFormatting.RED);
				// Route straight to the chat box — never the action-bar overlay.
				PookieText.chat(client, PookieText.message(Component.literal("Mod ").append(state)));
			}
			if (!settings.modEnabled) {
				GlowManager.clearAll();
				reset();
			}
		}

		// The GUI and add/remove keybinds keep working while the mod is disabled;
		// only the gameplay (protection, glows, name prefix) goes silent.
		while (PookieKeybinds.openGui.consumeClick()) {
			client.gui.setScreen(PookieScreens.create(null));
		}

		if (client.player == null || client.level == null || client.gui.screen() != null) {
			reset();
			return;
		}

		// Disabled: add/remove still works, but silently — a chat message only,
		// with no preview glow, commit flash, sound, or hold-to-confirm.
		if (!settings.modEnabled) {
			boolean pressed = PookieKeybinds.lookAt.isDown();
			if (pressed && !wasPressed) {
				Player t = LookAtTargeter.findTarget(settings.lookAtToleranceDegrees);
				if (t != null) {
					applyToggle(client, t, PookieManager.isPookie(t.getUUID()));
				}
			}
			wasPressed = pressed;
			return;
		}

		boolean pressed = PookieKeybinds.lookAt.isDown();
		if (pressed && !wasPressed) {
			beginHold(client, settings);
		} else if (pressed) {
			continueHold(client, settings);
		} else if (wasPressed) {
			onRelease();
		}
		wasPressed = pressed;
	}

	private static void beginHold(Minecraft client, PookieSettings settings) {
		committed = false;
		heldTicks = 0;
		target = LookAtTargeter.findTarget(settings.lookAtToleranceDegrees);
		if (target == null) {
			return;
		}
		removing = PookieManager.isPookie(target.getUUID());
		requiredTicks = removing ? settings.holdToRemoveTicks : settings.holdToAddTicks;

		if (requiredTicks <= 0) {
			commit(client, settings);
		} else {
			GlowManager.setPreview(target, previewColor(settings), previewAlpha(settings));
		}
	}

	private static void continueHold(Minecraft client, PookieSettings settings) {
		if (committed || target == null) {
			return;
		}
		if (target.isRemoved()) {
			onRelease();
			return;
		}
		heldTicks++;
		GlowManager.setPreview(target, previewColor(settings), previewAlpha(settings));
		if (heldTicks >= requiredTicks) {
			commit(client, settings);
		}
	}

	private static void onRelease() {
		// Released before the hold completed: cancel.
		GlowManager.clearPreview();
		target = null;
		committed = false;
		heldTicks = 0;
	}

	private static void commit(Minecraft client, PookieSettings settings) {
		committed = true;
		GlowManager.clearPreview();
		if (target == null || client.player == null) {
			return;
		}

		applyToggle(client, target, removing);
		if (removing) {
			client.player.playSound(SoundEvents.NOTE_BLOCK_BASS.value(), 1.0F, 1.0F);
			GlowManager.flash(target, settings.aboutToRemoveColor,
					settings.aboutToRemoveAlpha / 255f, settings.feedbackFlashTicks);
		} else {
			client.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 1.0F);
			GlowManager.flash(target, settings.aboutToAddColor,
					settings.aboutToAddAlpha / 255f, settings.feedbackFlashTicks);
		}
	}

	/**
	 * Applies the add/remove and posts the chat confirmation. Shared by the full
	 * (mod-enabled) commit path and the silent (mod-disabled) path, so add/remove
	 * still works — and still confirms in chat — while the mod is toggled off.
	 */
	private static void applyToggle(Minecraft client, Player entity, boolean removing) {
		String name = entity.getGameProfile().name();
		if (removing) {
			PookieManager.remove(entity.getUUID());
			PookieText.chat(client, PookieText.message(Component.literal("Removed ")
					.append(Component.literal(name).withColor(PookieText.ACCENT))
					.append(Component.literal(" from your pookies."))));
		} else {
			PookieManager.add(entity.getUUID(), name);
			PookieText.chat(client, PookieText.message(Component.literal("Added ")
					.append(Component.literal(name).withColor(PookieText.ACCENT))
					.append(Component.literal(" as a pookie."))));
		}
	}

	private static int previewColor(PookieSettings settings) {
		return removing ? settings.aboutToRemoveColor : settings.aboutToAddColor;
	}

	private static float previewAlpha(PookieSettings settings) {
		return (removing ? settings.aboutToRemoveAlpha : settings.aboutToAddAlpha) / 255f;
	}

	private static void reset() {
		wasPressed = false;
		target = null;
		committed = false;
		heldTicks = 0;
		GlowManager.clearPreview();
	}
}
