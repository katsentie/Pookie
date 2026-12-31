package dev.pookie.gui;

import dev.pookie.util.PookieText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix3x2fStack;

import java.util.UUID;

/**
 * Draws a player head in the GUI by scaling up the vanilla player-sprite text
 * component (an 8px sprite) to the requested pixel size. This reuses the game's
 * own skin resolution, so it works for offline players too.
 */
public final class HeadRenderer {

	private static final int SPRITE_PX = 8;

	private HeadRenderer() {
	}

	public static void draw(GuiGraphicsExtractor context, UUID uuid, int x, int y, int size) {
		if (!PookieText.hasAccount(uuid)) {
			return; // Accountless pookie (no Mojang account) — no head to draw.
		}
		Minecraft client = Minecraft.getInstance();
		Matrix3x2fStack pose = context.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		float scale = (float) size / SPRITE_PX;
		pose.scale(scale, scale);
		context.text(client.font, PookieText.head(uuid), 0, 0, 0xFFFFFFFF, false);
		pose.popMatrix();
	}
}
