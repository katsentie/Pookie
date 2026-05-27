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

		if (!settings.modEnabled) {
			reset();
			return;
		}

		// GUI keybind (edge-triggered; works even with a screen closing).
		while (PookieKeybinds.openGui.wasPressed()) {
			client.setScreen(PookieScreens.create(null));
		}

		if (client.player == null || client.world == null || client.currentScreen != null) {
			reset();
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
			GlowManager.setPreview(target, previewColor(settings));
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
		GlowManager.setPreview(target, previewColor(settings));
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

		String name = target.getGameProfile().name();
		if (removing) {
			PookieManager.remove(target.getUuid());
			client.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 1.0F, 1.0F);
			GlowManager.flash(target, settings.aboutToRemoveColor, settings.feedbackFlashTicks);
			client.player.sendMessage(PookieText.message(Text.literal("Removed ")
					.append(Text.literal(name).withColor(PookieText.ACCENT))
					.append(Text.literal(" from your pookies."))), false);
		} else {
			PookieManager.add(target.getUuid(), name);
			client.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0F, 1.0F);
			GlowManager.flash(target, settings.aboutToAddColor, settings.feedbackFlashTicks);
			client.player.sendMessage(PookieText.message(Text.literal("Added ")
					.append(Text.literal(name).withColor(PookieText.ACCENT))
					.append(Text.literal(" as a pookie."))), false);
		}
	}

	private static int previewColor(PookieSettings settings) {
		return removing ? settings.aboutToRemoveColor : settings.aboutToAddColor;
	}

	private static void reset() {
		wasPressed = false;
		target = null;
		committed = false;
		heldTicks = 0;
		GlowManager.clearPreview();
	}
}
