package dev.pookie.lookat;

import dev.pookie.PookieManager;
import dev.pookie.config.PookieConfig;
import dev.pookie.config.PookieSettings;
import dev.pookie.gui.PookieScreens;
import dev.pookie.keybind.PookieKeybinds;
import dev.pookie.render.GlowManager;
import dev.pookie.util.PookieText;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * Drives the look-at keybind each client tick: locks a target on key-down,
 * optionally waits out a hold-to-confirm window (showing a preview glow), then
 * toggles the target's pookie status with a sound and a commit flash.
 */
public final class LookAtHandler {

	private static boolean wasPressed;
	private static PlayerEntity target;
	private static boolean removing;
	private static int heldTicks;
	private static int requiredTicks;
	private static boolean committed;

	private LookAtHandler() {
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(LookAtHandler::onTick);
	}

	private static void onTick(MinecraftClient client) {
		PookieSettings settings = PookieConfig.settings();

		// Mod-toggle keybind runs unconditionally so it can re-enable the mod.
		while (PookieKeybinds.toggleMod.wasPressed()) {
			settings.modEnabled = !settings.modEnabled;
			PookieConfig.saveSettings();
			if (client.player != null) {
				Text state = settings.modEnabled
						? Text.literal("enabled").formatted(Formatting.GREEN)
						: Text.literal("disabled").formatted(Formatting.RED);
				// Route straight to the chat box — never the action-bar overlay.
				client.inGameHud.getChatHud().addMessage(
						PookieText.message(Text.literal("Mod ").append(state)));
			}
			if (!settings.modEnabled) {
				GlowManager.clearAll();
				reset();
			}
		}

		// The GUI and add/remove keybinds keep working while the mod is disabled;
		// only the gameplay (protection, glows, name prefix) goes silent.
		while (PookieKeybinds.openGui.wasPressed()) {
			client.setScreen(PookieScreens.create(null));
		}

		if (client.player == null || client.world == null || client.currentScreen != null) {
			reset();
			return;
		}

		// Disabled: add/remove still works, but silently — a chat message only,
		// with no preview glow, commit flash, sound, or hold-to-confirm.
		if (!settings.modEnabled) {
			boolean pressed = PookieKeybinds.lookAt.isPressed();
			if (pressed && !wasPressed) {
				PlayerEntity t = LookAtTargeter.findTarget(settings.lookAtToleranceDegrees);
				if (t != null) {
					applyToggle(client, t, PookieManager.isPookie(t.getUuid()));
				}
			}
			wasPressed = pressed;
			return;
		}

		boolean pressed = PookieKeybinds.lookAt.isPressed();
		if (pressed && !wasPressed) {
			beginHold(client, settings);
		} else if (pressed) {
			continueHold(client, settings);
		} else if (wasPressed) {
			onRelease();
		}
		wasPressed = pressed;
	}

	private static void beginHold(MinecraftClient client, PookieSettings settings) {
		committed = false;
		heldTicks = 0;
		target = LookAtTargeter.findTarget(settings.lookAtToleranceDegrees);
		if (target == null) {
			return;
		}
		removing = PookieManager.isPookie(target.getUuid());
		requiredTicks = removing ? settings.holdToRemoveTicks : settings.holdToAddTicks;

		if (requiredTicks <= 0) {
			commit(client, settings);
		} else {
			GlowManager.setPreview(target, previewColor(settings), previewAlpha(settings));
		}
	}

	private static void continueHold(MinecraftClient client, PookieSettings settings) {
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

	private static void commit(MinecraftClient client, PookieSettings settings) {
		committed = true;
		GlowManager.clearPreview();
		if (target == null || client.player == null) {
			return;
		}

		applyToggle(client, target, removing);
		if (removing) {
			client.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 1.0F, 1.0F);
			GlowManager.flash(target, settings.aboutToRemoveColor,
					settings.aboutToRemoveAlpha / 255f, settings.feedbackFlashTicks);
		} else {
			client.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0F, 1.0F);
			GlowManager.flash(target, settings.aboutToAddColor,
					settings.aboutToAddAlpha / 255f, settings.feedbackFlashTicks);
		}
	}

	/**
	 * Applies the add/remove and posts the chat confirmation. Shared by the full
	 * (mod-enabled) commit path and the silent (mod-disabled) path, so add/remove
	 * still works — and still confirms in chat — while the mod is toggled off.
	 */
	private static void applyToggle(MinecraftClient client, PlayerEntity entity, boolean removing) {
		String name = entity.getGameProfile().name();
		if (removing) {
			PookieManager.remove(entity.getUuid());
			client.player.sendMessage(PookieText.message(Text.literal("Removed ")
					.append(Text.literal(name).withColor(PookieText.ACCENT))
					.append(Text.literal(" from your pookies."))), false);
		} else {
			PookieManager.add(entity.getUuid(), name);
			client.player.sendMessage(PookieText.message(Text.literal("Added ")
					.append(Text.literal(name).withColor(PookieText.ACCENT))
					.append(Text.literal(" as a pookie."))), false);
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
