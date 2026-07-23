package dev.pookie.gui;

import dev.pookie.util.PookieText;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;

import java.util.UUID;

/**
 * Draws a player head in the GUI by scaling up the vanilla 1.21.9+ player-sprite
 * text component (an 8px sprite) to the requested pixel size. This reuses the
 * game's own skin resolution, so it works for offline players too.
 */
public final class HeadRenderer {

	private static final int SPRITE_PX = 8;

	private HeadRenderer() {
	}

	public static void draw(DrawContext context, UUID uuid, int x, int y, int size) {
		if (!PookieText.hasAccount(uuid)) {
			return; // Accountless pookie (no Mojang account) — no head to draw.
		}
		MinecraftClient client = MinecraftClient.getInstance();
		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate(x, y);
		float scale = (float) size / SPRITE_PX;
		matrices.scale(scale, scale);
		context.drawText(client.textRenderer, PookieText.head(uuid), 0, 0, 0xFFFFFFFF, false);
		matrices.popMatrix();
	}
}
