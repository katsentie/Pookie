package dev.pookie.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A vanilla-style scrollable list of player rows: head, name, optional online
 * dot, and a hover action label. Clicking a row runs its action. Kept simple
 * and self-contained (mouse-wheel scrolling + a drawn scrollbar).
 */
public class PlayerRowList extends AbstractWidget {

	/** One row. {@code onClick} runs when the row is left-clicked. */
	public record Row(UUID uuid, String name, boolean online, boolean showDot,
					   String actionLabel, int actionColor, Runnable onClick) {
	}

	private static final int ROW_HEIGHT = 24;
	private static final int HEAD_SIZE = 16;

	private List<Row> rows = new ArrayList<>();
	private Component emptyMessage = Component.literal("Nothing here yet.");
	private double scroll;

	public PlayerRowList(int x, int y, int width, int height) {
		super(x, y, width, height, Component.literal("Pookie list"));
	}

	public void setRows(List<Row> rows) {
		this.rows = rows;
		clampScroll();
	}

	public void setEmptyMessage(Component message) {
		this.emptyMessage = message;
	}

	private int contentHeight() {
		return rows.size() * ROW_HEIGHT;
	}

	private double maxScroll() {
		return Math.max(0, contentHeight() - getHeight());
	}

	private void clampScroll() {
		scroll = Math.clamp(scroll, 0, maxScroll());
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor context) {
		int mouseX = context.mouseX();
		int mouseY = context.mouseY();
		Minecraft client = Minecraft.getInstance();
		int left = getX();
		int top = getY();
		int right = getX() + getWidth();
		int bottom = getY() + getHeight();

		// Panel background + border.
		context.fill(left, top, right, bottom, 0x88000000);
		context.outline(left, top, getWidth(), getHeight(), 0xFF000000);

		if (rows.isEmpty()) {
			context.centeredText(client.font, emptyMessage,
					left + getWidth() / 2, top + getHeight() / 2 - 4, 0xFFAAAAAA);
			return;
		}

		context.enableScissor(left + 1, top + 1, right - 1, bottom - 1);
		for (int i = 0; i < rows.size(); i++) {
			int ry = top - (int) scroll + i * ROW_HEIGHT;
			if (ry + ROW_HEIGHT < top || ry > bottom) {
				continue;
			}
			Row row = rows.get(i);
			boolean hovered = mouseX >= left && mouseX < right - 6
					&& mouseY >= Math.max(ry, top) && mouseY < Math.min(ry + ROW_HEIGHT, bottom);

			if (hovered) {
				context.fill(left + 1, ry, right - 1, ry + ROW_HEIGHT, 0x33FFFFFF);
			}
			context.fill(left + 1, ry + ROW_HEIGHT - 1, right - 1, ry + ROW_HEIGHT, 0x22FFFFFF);

			HeadRenderer.draw(context, row.uuid(), left + 6, ry + (ROW_HEIGHT - HEAD_SIZE) / 2, HEAD_SIZE);
			int textY = ry + (ROW_HEIGHT - 8) / 2;
			context.text(client.font, Component.literal(row.name()), left + 30, textY, 0xFFFFFFFF, false);

			if (row.showDot() && row.online()) {
				int nameRight = left + 30 + client.font.width(row.name()) + 8;
				int dotY = ry + ROW_HEIGHT / 2 - 2;
				context.fill(nameRight, dotY, nameRight + 4, dotY + 4, 0xFF55DD55);
			}

			if (hovered && row.actionLabel() != null) {
				Component label = Component.literal(row.actionLabel()).withColor(row.actionColor());
				int lw = client.font.width(label);
				context.text(client.font, label, right - 10 - lw, textY, row.actionColor(), false);
			}
		}
		context.disableScissor();

		drawScrollbar(context, right, top, bottom);
	}

	private void drawScrollbar(GuiGraphicsExtractor context, int right, int top, int bottom) {
		double max = maxScroll();
		if (max <= 0) {
			return;
		}
		int trackX = right - 5;
		int trackHeight = getHeight();
		int thumbHeight = Math.max(16, (int) ((float) trackHeight * trackHeight / contentHeight()));
		int thumbY = top + (int) ((trackHeight - thumbHeight) * (scroll / max));
		context.fill(trackX, top, trackX + 4, bottom, 0x55000000);
		context.fill(trackX, thumbY, trackX + 4, thumbY + thumbHeight, 0xFFBBBBBB);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (!isMouseOver(mouseX, mouseY)) {
			return false;
		}
		scroll -= verticalAmount * (ROW_HEIGHT * 0.75);
		clampScroll();
		return true;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
		if (!isMouseOver(click.x(), click.y()) || click.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return false;
		}
		int index = (int) ((click.y() - getY() + scroll) / ROW_HEIGHT);
		if (index >= 0 && index < rows.size()) {
			rows.get(index).onClick().run();
			return true;
		}
		return false;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		// List contents are visual; nothing concise to narrate.
	}
}
