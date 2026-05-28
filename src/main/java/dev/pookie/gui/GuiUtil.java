package dev.pookie.gui;

import net.minecraft.client.gui.DrawContext;

/** Small drawing helpers shared by the Pookie screens. */
public final class GuiUtil {

	private GuiUtil() {
	}

	/** Draws a 1px rectangular border (DrawContext has no drawBorder in 1.21.11). */
	public static void drawBorder(DrawContext context, int x, int y, int width, int height, int color) {
		context.drawHorizontalLine(x, x + width - 1, y, color);
		context.drawHorizontalLine(x, x + width - 1, y + height - 1, color);
		context.drawVerticalLine(x, y, y + height - 1, color);
		context.drawVerticalLine(x + width - 1, y, y + height - 1, color);
	}
}
