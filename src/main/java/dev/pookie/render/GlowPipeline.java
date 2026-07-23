package dev.pookie.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.util.Identifier;

/**
 * The Pookie glow's render pipeline + layer.
 *
 * <p>Built on {@link RenderPipelines#POSITION_COLOR_SNIPPET} (vertex format
 * {@code POSITION_COLOR}, vanilla {@code core/position_color} shaders) rather
 * than the outline snippet. That choice is deliberate: the outline fragment
 * shader emits {@code vec4(vertexColor.rgb, 1.0)} — it <em>forces alpha to 1</em>,
 * and the outline snippet doesn't enable any blend, so any user-chosen alpha
 * we put into the vertex stream silently disappeared. {@code position_color}
 * passes alpha through ({@code vertexColor * ColorModulator}) and the snippet
 * already enables {@link com.mojang.blaze3d.pipeline.BlendFunction#TRANSLUCENT},
 * so vertex alpha actually controls the silhouette's transparency.
 *
 * <p>We override depth test to {@code LEQUAL} so the silhouette is occluded
 * by terrain in front of the entity (non-x-ray). The pipeline reuses vanilla
 * shaders, so it compiles lazily on first use via the GPU device's pipeline
 * cache — no registration needed.
 */
public final class GlowPipeline {

	/** Custom pipeline: depth-tested, translucent, no culling, no depth write. */
	public static final RenderPipeline POOKIE_GLOW = RenderPipeline
			.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
			.withLocation(Identifier.of("pookie", "pipeline/glow"))
			.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
			.withCull(false)
			.build();

	/** Single shared layer; renders into the main framebuffer (default target). */
	public static final RenderLayer GLOW_LAYER = RenderLayer.of(
			"pookie_glow",
			RenderSetup.builder(POOKIE_GLOW).build());

	private GlowPipeline() {
	}
}
