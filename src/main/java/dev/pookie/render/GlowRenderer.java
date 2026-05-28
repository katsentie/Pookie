package dev.pookie.render;

import dev.pookie.PookieClient;
import dev.pookie.config.PookieConfig;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShapes;

/**
 * Draws Pookie's glows after entities are rendered, using the depth-tested
 * {@code LINES} layer so terrain occludes them (never x-ray, per spec).
 *
 * <p>The visual is a colored box outline hugging the target's hitbox, with a
 * faint expanded second pass for a soft halo. The rendering technique is fully
 * encapsulated here, so it can be swapped (e.g. for a model silhouette) without
 * touching the look-at/keybind logic.
 */
public final class GlowRenderer {

	private GlowRenderer() {
	}

	public static void register() {
		WorldRenderEvents.AFTER_ENTITIES.register(context -> {
			if (!PookieConfig.settings().modEnabled || !GlowManager.hasAnything()) {
				GlowManager.tickFlashes();
				return;
			}
			try {
				render(context.matrices(), context.consumers());
			} catch (Exception e) {
				PookieClient.LOGGER.error("Glow render failed", e);
				GlowManager.clearAll();
			}
			GlowManager.tickFlashes();
		});
	}

	private static void render(MatrixStack matrices, VertexConsumerProvider consumers) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.gameRenderer == null || client.getCameraEntity() == null) {
			return;
		}
		Vec3d cam = client.gameRenderer.getCamera().getCameraPos();
		float delta = client.getRenderTickCounter().getTickProgress(true);
		VertexConsumer lines = consumers.getBuffer(RenderLayers.LINES);

		Entity preview = GlowManager.previewEntity();
		if (preview != null && !preview.isRemoved()) {
			// Gentle pulse while holding to confirm.
			float pulse = 0.55F + 0.45F * (float) Math.sin(System.currentTimeMillis() / 150.0);
			drawGlow(matrices, lines, preview, cam, delta, GlowManager.previewRgb(), pulse);
		}

		for (Entity flashed : GlowManager.flashEntities()) {
			if (flashed != null && !flashed.isRemoved()) {
				drawGlow(matrices, lines, flashed, cam, delta, GlowManager.flashRgb(flashed), GlowManager.flashAlpha(flashed));
			}
		}
	}

	private static void drawGlow(MatrixStack matrices, VertexConsumer lines, Entity entity, Vec3d cam, float delta, int rgb, float alphaScale) {
		alphaScale = Math.max(0F, Math.min(1F, alphaScale));
		double rx = MathHelper.lerp((double) delta, entity.lastRenderX, entity.getX());
		double ry = MathHelper.lerp((double) delta, entity.lastRenderY, entity.getY());
		double rz = MathHelper.lerp((double) delta, entity.lastRenderZ, entity.getZ());
		Box box = entity.getBoundingBox().offset(rx - entity.getX(), ry - entity.getY(), rz - entity.getZ());

		// Bright outline hugging the hitbox.
		VertexRendering.drawOutline(matrices, lines, VoxelShapes.cuboid(box.expand(0.02)),
				-cam.x, -cam.y, -cam.z, argb(rgb, (int) (0xE6 * alphaScale)), 2.5F);
		// Faint expanded halo.
		VertexRendering.drawOutline(matrices, lines, VoxelShapes.cuboid(box.expand(0.12)),
				-cam.x, -cam.y, -cam.z, argb(rgb, (int) (0x4D * alphaScale)), 1.5F);
	}

	private static int argb(int rgb, int alpha) {
		return (alpha & 0xFF) << 24 | (rgb & 0xFFFFFF);
	}
}
