package dev.pookie.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A vanilla-style scrollable list of player rows: head, name, optional online
 * dot, and a hover action label. Clicking a row runs its action. Kept simple
 * and self-contained (mouse-wheel scrolling + a drawn scrollbar).
 */
public class PlayerRowList extends ClickableWidget {

	/** One row. {@code onClick} runs when the row is left-clicked. */
	public record Row(UUID uuid, String name, boolean online, boolean showDot,
					   String actionLabel, int actionColor, Runnable onClick) {
	}

	private static final int ROW_HEIGHT = 24;
	private static final int HEAD_SIZE = 16;

	private List<Row> rows = new ArrayList<>();
	private Text emptyMessage = Text.literal("Nothing here yet.");
	private double scroll;

	public PlayerRowList(int x, int y, int width, int height) {
		super(x, y, width, height, Text.literal("Pookie list"));
	}

	public void setRows(List<Row> rows) {
		this.rows = rows;
		clampScroll();
	}

	public void setEmptyMessage(Text message) {
		this.emptyMessage = message;
	}

	private int contentHeight() {
		return rows.size() * ROW_HEIGHT;
	}

	private double maxScroll() {
		return Math.max(0, contentHeight() - getHeight());
	}

	private void clampScroll() {
		scroll = MathHelper.clamp(scroll, 0, maxScroll());
	}

	@Override
	protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
		MinecraftClient client = MinecraftClient.getInstance();
		int left = getX();
		int top = getY();
		int right = getX() + getWidth();
		int bottom = getY() + getHeight();

		// Panel background + border.
		context.fill(left, top, right, bottom, 0x88000000);
		GuiUtil.drawBorder(context, left, top, getWidth(), getHeight(), 0xFF000000);

		if (rows.isEmpty()) {
			context.drawCenteredTextWithShadow(client.textRenderer, emptyMessage,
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
			context.drawText(client.textRenderer, Text.literal(row.name()), left + 30, textY, 0xFFFFFFFF, false);

			if (row.showDot() && row.online()) {
				int nameRight = left + 30 + client.textRenderer.getWidth(row.name()) + 8;
				int dotY = ry + ROW_HEIGHT / 2 - 2;
				context.fill(nameRight, dotY, nameRight + 4, dotY + 4, 0xFF55DD55);
			}

			if (hovered && row.actionLabel() != null) {
				Text label = Text.literal(row.actionLabel()).withColor(row.actionColor());
				int lw = client.textRenderer.getWidth(label);
				context.drawText(client.textRenderer, label, right - 10 - lw, textY, row.actionColor(), false);
			}
		}
		context.disableScissor();

		drawScrollbar(context, right, top, bottom);
	}

	private void drawScrollbar(DrawContext context, int right, int top, int bottom) {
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
	public boolean mouseClicked(Click click, boolean doubled) {
		if (!isMouseOver(click.x(), click.y()) || click.button() != 0) {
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
	protected void appendClickableNarrations(NarrationMessageBuilder builder) {
		// List contents are visual; nothing concise to narrate.
	}
}
