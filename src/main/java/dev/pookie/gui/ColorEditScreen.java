package dev.pookie.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.IntConsumer;

/**
 * A vanilla-style color editor: a large preview swatch (rendered over a
 * checkerboard so transparency is visible), a {@code #RRGGBBAA} hex line, and
 * four R/G/B/A sliders. Changes are applied immediately via the two consumers.
 */
public class ColorEditScreen extends Screen {

	private final Screen parent;
	private final IntConsumer onColorChange;
	private final IntConsumer onAlphaChange;
	private int red;
	private int green;
	private int blue;
	private int alpha;

	public ColorEditScreen(Screen parent, Component title, int initialRgb, int initialAlpha,
						   IntConsumer onColorChange, IntConsumer onAlphaChange) {
		super(title);
		this.parent = parent;
		this.onColorChange = onColorChange;
		this.onAlphaChange = onAlphaChange;
		this.red = (initialRgb >> 16) & 0xFF;
		this.green = (initialRgb >> 8) & 0xFF;
		this.blue = initialRgb & 0xFF;
		this.alpha = Math.clamp(initialAlpha, 0, 255);
	}

	private int rgb() {
		return (red << 16) | (green << 8) | blue;
	}

	// Layout anchors — top of the column.
	private int columnTop() {
		return Math.max(40, this.height / 2 - 110);
	}

	private int columnWidth() {
		return 220;
	}

	private int columnLeft() {
		return this.width / 2 - columnWidth() / 2;
	}

	@Override
	protected void init() {
		int x = columnLeft();
		int w = columnWidth();
		int y = columnTop() + 90; // sliders start under swatch + hex

		addRenderableWidget(new ChannelSlider(x, y, w, 20, "Red", red, v -> {
			red = v;
			onColorChange.accept(rgb());
		}));
		addRenderableWidget(new ChannelSlider(x, y + 24, w, 20, "Green", green, v -> {
			green = v;
			onColorChange.accept(rgb());
		}));
		addRenderableWidget(new ChannelSlider(x, y + 48, w, 20, "Blue", blue, v -> {
			blue = v;
			onColorChange.accept(rgb());
		}));
		addRenderableWidget(new ChannelSlider(x, y + 72, w, 20, "Alpha", alpha, v -> {
			alpha = v;
			onAlphaChange.accept(alpha);
		}));

		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
				.bounds(this.width / 2 - 75, y + 104, 150, 20)
				.build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor context) {
		int mouseX = context.mouseX();
		int mouseY = context.mouseY();
		super.extractRenderState(context);

		int top = columnTop();
		int x = columnLeft();
		int w = columnWidth();

		// Title.
		context.centeredText(this.font, this.title, this.width / 2, top, 0xFFFFFFFF);

		// Preview swatch (with checkerboard so transparency is visible).
		int swatchTop = top + 14;
		int swatchHeight = 40;
		drawCheckerboard(context, x, swatchTop, w, swatchHeight);
		int argb = (alpha << 24) | rgb();
		context.fill(x, swatchTop, x + w, swatchTop + swatchHeight, argb);
		context.outline(x, swatchTop, w, swatchHeight, 0xFFFFFFFF);

		// Hex line.
		String hex = String.format("#%02X%02X%02X%02X", red, green, blue, alpha);
		context.centeredText(this.font, Component.literal(hex),
				this.width / 2, swatchTop + swatchHeight + 8, 0xFFCCCCCC);
	}

	/** Draws a small grey/dark-grey checkerboard so alpha is visible behind the swatch. */
	private static void drawCheckerboard(GuiGraphicsExtractor context, int x, int y, int w, int h) {
		final int cell = 6;
		final int dark = 0xFF555555;
		final int light = 0xFF888888;
		for (int j = 0; j < h; j += cell) {
			for (int i = 0; i < w; i += cell) {
				int color = (((i / cell) + (j / cell)) % 2 == 0) ? light : dark;
				context.fill(x + i, y + j,
						Math.min(x + i + cell, x + w),
						Math.min(y + j + cell, y + h), color);
			}
		}
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}

	private static final class ChannelSlider extends AbstractSliderButton {
		private final String label;
		private final IntConsumer setter;

		ChannelSlider(int x, int y, int width, int height, String label, int value0to255, IntConsumer setter) {
			super(x, y, width, height, Component.empty(), Math.clamp(value0to255, 0, 255) / 255.0);
			this.label = label;
			this.setter = setter;
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			setMessage(Component.literal(label + ": " + (int) Math.round(this.value * 255)));
		}

		@Override
		protected void applyValue() {
			setter.accept((int) Math.round(this.value * 255));
		}
	}
}
