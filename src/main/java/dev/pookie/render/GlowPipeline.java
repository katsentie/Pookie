package dev.pookie.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.util.Identifier;

/**
 * The Pookie glow's render pipeline + layer. Clones vanilla's
 * {@code rendertype_outline} (a flat-color silhouette of the entity model) but
 * with depth testing enabled and rendered into the main framebuffer, so the
 * result is occluded by terrain instead of x-raying through it.
 *
 * <p>The pipeline reuses vanilla shaders ({@code core/rendertype_outline}), so
 * it compiles lazily on first use via the GPU device's pipeline cache — no
 * registration needed.
 *
 * <p>A single shared 1×1 white texture is bound as {@code Sampler0} so the
 * outline shader's alpha-cutout pass always passes; the visible silhouette is
 * therefore the model's full geometry (no per-skin cutout).
 */
public final class GlowPipeline {

	/** Custom outline pipeline: depth-tested, no culling, no depth write. */
	public static final RenderPipeline POOKIE_GLOW = RenderPipeline
			.builder(RenderPipelines.RENDERTYPE_OUTLINE_SNIPPET)
			.withLocation(Identifier.of("pookie", "pipeline/glow"))
			.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
			.withCull(false)
			.build();

	/** 1×1 opaque white texture bound as the outline shader's Sampler0. */
	public static final Identifier WHITE_TEXTURE =
			Identifier.of("pookie", "textures/glow/white.png");

	/** Single shared layer; renders into the main framebuffer (default target). */
	public static final RenderLayer GLOW_LAYER = RenderLayer.of(
			"pookie_glow",
			RenderSetup.builder(POOKIE_GLOW)
					.texture("Sampler0", WHITE_TEXTURE)
					.build());

	private GlowPipeline() {
	}
}
