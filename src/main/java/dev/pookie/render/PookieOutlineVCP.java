package dev.pookie.render;

import net.minecraft.client.render.OutlineVertexConsumerProvider;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;

/**
 * A drop-in replacement for vanilla's {@link OutlineVertexConsumerProvider}
 * that routes every requested layer to the depth-tested {@link GlowPipeline#GLOW_LAYER}
 * and forces a single configurable color on every vertex.
 *
 * <p>The renderer (see {@code ModelCommandRenderer}) calls
 * {@code setColor(model.outlineColor())} before {@code getBuffer(...)} on every
 * model command, so per-call color is honored automatically.
 */
public class PookieOutlineVCP extends OutlineVertexConsumerProvider {

	private final VertexConsumerProvider.Immediate immediate =
			VertexConsumerProvider.immediate(new BufferAllocator(1536));

	private int color = 0xFFFFFFFF;

	@Override
	public void setColor(int argb) {
		this.color = argb;
	}

	@Override
	public VertexConsumer getBuffer(RenderLayer layer) {
		return new FlatColorConsumer(immediate.getBuffer(GlowPipeline.GLOW_LAYER), color);
	}

	/** Flush all queued silhouette geometry to the main framebuffer. */
	public void flush() {
		immediate.draw();
	}

	/**
	 * Translates entity model vertex calls into {@code POSITION_TEXTURE_COLOR}
	 * (the outline pipeline's vertex format), dropping overlay/light/normal and
	 * forcing color to the fixed outline tint.
	 */
	private record FlatColorConsumer(VertexConsumer delegate, int color) implements VertexConsumer {
		@Override
		public VertexConsumer vertex(float x, float y, float z) {
			this.delegate.vertex(x, y, z).color(this.color);
			return this;
		}

		@Override
		public VertexConsumer color(int r, int g, int b, int a) {
			return this;
		}

		@Override
		public VertexConsumer color(int argb) {
			return this;
		}

		@Override
		public VertexConsumer texture(float u, float v) {
			this.delegate.texture(u, v);
			return this;
		}

		@Override
		public VertexConsumer overlay(int u, int v) {
			return this;
		}

		@Override
		public VertexConsumer light(int u, int v) {
			return this;
		}

		@Override
		public VertexConsumer normal(float x, float y, float z) {
			return this;
		}

		@Override
		public VertexConsumer lineWidth(float width) {
			return this;
		}
	}
}
