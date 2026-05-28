package dev.pookie.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.function.IntConsumer;

/**
 * A small vanilla-style color editor: three R/G/B sliders with a live preview
 * swatch. Changes are applied immediately via the supplied consumer.
 */
public class ColorEditScreen extends Screen {

	private final Screen parent;
	private final IntConsumer onChange;
	private int red;
	private int green;
	private int blue;

	public ColorEditScreen(Screen parent, Text title, int initialRgb, IntConsumer onChange) {
		super(title);
		this.parent = parent;
		this.onChange = onChange;
		this.red = (initialRgb >> 16) & 0xFF;
		this.green = (initialRgb >> 8) & 0xFF;
		this.blue = initialRgb & 0xFF;
	}

	private int rgb() {
		return (red << 16) | (green << 8) | blue;
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		int w = 200;
		int x = cx - w / 2;
		int y = this.height / 2 - 40;

		addDrawableChild(new ChannelSlider(x, y, w, 20, "Red", red, v -> {
			red = v;
			onChange.accept(rgb());
		}));
		addDrawableChild(new ChannelSlider(x, y + 24, w, 20, "Green", green, v -> {
			green = v;
			onChange.accept(rgb());
		}));
		addDrawableChild(new ChannelSlider(x, y + 48, w, 20, "Blue", blue, v -> {
			blue = v;
			onChange.accept(rgb());
		}));

		addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
				.dimensions(cx - 75, y + 96, 150, 20)
				.build());
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, this.height / 2 - 70, 0xFFFFFFFF);

		// Preview swatch + hex.
		int sw = this.width / 2 - 100;
		int sy = this.height / 2 + 4;
		context.fill(sw, sy, sw + 200, sy + 12, 0xFF000000 | rgb());
		GuiUtil.drawBorder(context, sw, sy, 200, 12, 0xFFFFFFFF);
		context.drawCenteredTextWithShadow(this.textRenderer,
				Text.literal(String.format("#%06X", rgb())), this.width / 2, sy + 16, 0xFFBBBBBB);
	}

	@Override
	public void close() {
		this.client.setScreen(parent);
	}

	private static final class ChannelSlider extends SliderWidget {
		private final String label;
		private final IntConsumer setter;

		ChannelSlider(int x, int y, int width, int height, String label, int value0to255, IntConsumer setter) {
			super(x, y, width, height, Text.empty(), MathHelper.clamp(value0to255, 0, 255) / 255.0);
			this.label = label;
			this.setter = setter;
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			setMessage(Text.literal(label + ": " + (int) Math.round(this.value * 255)));
		}

		@Override
		protected void applyValue() {
			setter.accept((int) Math.round(this.value * 255));
		}
	}
}
