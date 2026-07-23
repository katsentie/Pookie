package dev.pookie.render;

import dev.pookie.PookieClient;
import dev.pookie.config.PookieConfig;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShapes;

/**
 * Draws Pookie's glows after entities are rendered. Two implementations live
 * here:
 *
 * <ol>
 *   <li><b>Model silhouette</b> (preferred) — re-renders the entity through a
 *       depth-tested clone of vanilla's outline shader via
 *       {@link SilhouetteRenderer}, producing a colored model-shaped silhouette
 *       that's occluded by terrain. Looks like the vanilla glow effect except
 *       not x-ray.</li>
 *   <li><b>Box outline</b> (fallback) — a depth-tested colored hitbox outline
 *       on the {@code LINES} layer. Used if the silhouette path throws (e.g.
 *       an upstream API change), so the glow degrades gracefully instead of
 *       vanishing.</li>
 * </ol>
 */
public final class GlowRenderer {

	private static boolean silhouetteDisabled;

	private GlowRenderer() {
	}

	public static void register() {
		WorldRenderEvents.AFTER_ENTITIES.register(context -> {
			try {
				if (!PookieConfig.settings().modEnabled || !GlowManager.hasAnything()) {
					return;
				}
				render(context);
			} catch (Exception e) {
				PookieClient.LOGGER.error("Glow render failed", e);
				GlowManager.clearAll();
			} finally {
				GlowManager.tickFlashes();
			}
		});
	}

	private static void render(WorldRenderContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.gameRenderer == null || client.getCameraEntity() == null) {
			return;
		}
		Vec3d cam = client.gameRenderer.getCamera().getCameraPos();
		float delta = client.getRenderTickCounter().getTickProgress(true);
		CameraRenderState cameraState = context.worldState().cameraRenderState;

		Entity preview = GlowManager.previewEntity();
		if (preview != null && !preview.isRemoved()) {
			// Gentle pulse while holding to confirm, scaled by user alpha.
			float pulse = 0.55F + 0.45F * (float) Math.sin(System.currentTimeMillis() / 150.0);
			drawOne(context, preview, cam, cameraState, delta,
					GlowManager.previewRgb(), pulse * GlowManager.previewAlpha());
		}

		for (Entity flashed : GlowManager.flashEntities()) {
			if (flashed != null && !flashed.isRemoved()) {
				drawOne(context, flashed, cam, cameraState, delta,
						GlowManager.flashRgb(flashed), GlowManager.flashAlpha(flashed));
			}
		}
	}

	private static void drawOne(WorldRenderContext context, Entity entity, Vec3d cam,
								CameraRenderState cameraState, float delta, int rgb, float alphaScale) {
		alphaScale = Math.max(0F, Math.min(1F, alphaScale));

		if (!silhouetteDisabled) {
			try {
				SilhouetteRenderer.render(context.matrices(), entity, cam, cameraState, delta, rgb, alphaScale);
				return;
			} catch (Throwable t) {
				PookieClient.LOGGER.error("Silhouette render failed; falling back to box outline for the rest of the session", t);
				silhouetteDisabled = true;
				// fall through to box outline
			}
		}

		drawBoxOutline(context.matrices(), context.consumers(), entity, cam, delta, rgb, alphaScale);
	}

	// Fallback: depth-tested hitbox outline.
	private static void drawBoxOutline(MatrixStack matrices, VertexConsumerProvider consumers,
									   Entity entity, Vec3d cam, float delta, int rgb, float alphaScale) {
		VertexConsumer lines = consumers.getBuffer(RenderLayers.LINES);
		double rx = MathHelper.lerp((double) delta, entity.lastRenderX, entity.getX());
		double ry = MathHelper.lerp((double) delta, entity.lastRenderY, entity.getY());
		double rz = MathHelper.lerp((double) delta, entity.lastRenderZ, entity.getZ());
		Box box = entity.getBoundingBox().offset(rx - entity.getX(), ry - entity.getY(), rz - entity.getZ());

		VertexRendering.drawOutline(matrices, lines, VoxelShapes.cuboid(box.expand(0.02)),
				-cam.x, -cam.y, -cam.z, argb(rgb, (int) (0xE6 * alphaScale)), 2.5F);
		VertexRendering.drawOutline(matrices, lines, VoxelShapes.cuboid(box.expand(0.12)),
				-cam.x, -cam.y, -cam.z, argb(rgb, (int) (0x4D * alphaScale)), 1.5F);
	}

	private static int argb(int rgb, int alpha) {
		return (alpha & 0xFF) << 24 | (rgb & 0xFFFFFF);
	}
}
