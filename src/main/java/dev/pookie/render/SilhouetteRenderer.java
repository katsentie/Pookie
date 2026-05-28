package dev.pookie.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.BatchingRenderCommandQueue;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Re-renders an entity's model through a private command queue + dispatcher
 * with {@link PookieOutlineVCP}, producing a depth-tested model silhouette
 * onto the main framebuffer.
 *
 * <p>The trick: vanilla's {@code ModelCommandRenderer} already routes every
 * model command with a non-zero {@code outlineColor} to a supplied
 * {@code OutlineVertexConsumerProvider}. We temporarily set the entity's
 * render-state outline color, render it into our own queue, then dispatch only
 * the model commands through our outline VCP — which redirects them to a
 * depth-tested glow layer instead of vanilla's x-ray outline framebuffer.
 */
public final class SilhouetteRenderer {

	private static final PookieOutlineVCP OUTLINE_VCP = new PookieOutlineVCP();

	// Vanilla's ModelCommandRenderer also writes main and crumbling layers; we
	// hand it dummy immediates we never flush so those draws are dropped.
	private static final VertexConsumerProvider.Immediate NOP_MAIN =
			VertexConsumerProvider.immediate(new BufferAllocator(256));
	private static final VertexConsumerProvider.Immediate NOP_CRUMBLING =
			VertexConsumerProvider.immediate(new BufferAllocator(256));

	private static final ModelCommandRenderer MODEL_RENDERER = new ModelCommandRenderer();

	private SilhouetteRenderer() {
	}

	/**
	 * Draws a depth-tested colored silhouette of {@code entity}.
	 *
	 * @param matrices     the world render matrix stack (camera origin)
	 * @param entity       the entity to outline (typically a player)
	 * @param cameraPos    the current camera position
	 * @param cameraState  the current frame's camera render state
	 * @param tickProgress partial tick for smooth position interpolation
	 * @param rgb          {@code 0xRRGGBB} outline color
	 * @param alphaScale   0..1 alpha multiplier (for pulse / fade)
	 */
	public static void render(MatrixStack matrices, Entity entity, Vec3d cameraPos,
							  CameraRenderState cameraState, float tickProgress, int rgb, float alphaScale) {
		if (entity == null || cameraState == null) {
			return;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		EntityRenderManager mgr = client.getEntityRenderDispatcher();

		EntityRenderState state = mgr.getAndUpdateRenderState(entity, tickProgress);
		int savedColor = state.outlineColor;

		int alpha = MathHelper.clamp((int) (0xFF * alphaScale), 1, 0xFF);
		int argb = (alpha << 24) | (rgb & 0xFFFFFF);
		state.outlineColor = argb;

		try {
			// Lerped position for smooth rendering between ticks.
			double ex = MathHelper.lerp((double) tickProgress, entity.lastRenderX, entity.getX());
			double ey = MathHelper.lerp((double) tickProgress, entity.lastRenderY, entity.getY());
			double ez = MathHelper.lerp((double) tickProgress, entity.lastRenderZ, entity.getZ());

			OrderedRenderCommandQueueImpl queue = new OrderedRenderCommandQueueImpl();
			mgr.render(state, cameraState,
					ex - cameraPos.x, ey - cameraPos.y, ez - cameraPos.z,
					matrices, queue);

			// Dispatch only model commands — body silhouette is what we want.
			for (BatchingRenderCommandQueue batch : queue.getBatchingQueues().values()) {
				MODEL_RENDERER.render(batch, NOP_MAIN, OUTLINE_VCP, NOP_CRUMBLING);
			}
			OUTLINE_VCP.flush();

			// Discard everything we sent to the dummy immediates so memory doesn't grow.
			NOP_MAIN.draw();
			NOP_CRUMBLING.draw();
			queue.clear();
		} finally {
			state.outlineColor = savedColor;
		}
	}
}
