package dev.pookie.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.pookie.PookieClient;
import dev.pookie.config.PookieConfig;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * Draws Pookie's glows as a depth-tested, colored outline of the target's
 * hitbox: a bright inner line plus a softer outer halo, both submitted to the
 * level's shape-outline phase so terrain in front of the player occludes them
 * (never x-ray).
 *
 * <p>26.x replaced the immediate-mode buffer sources with the submit-node
 * pipeline, and with them went {@code OutlineVertexConsumerProvider} and the
 * model command dispatcher that the old model-silhouette glow was built on.
 * {@code SubmitNodeCollector#submitCustomGeometry} is the way to draw a
 * world-space outline in 26.1, and unlike vanilla's entity-outline effect it
 * respects both the depth buffer and the user's alpha.
 */
public final class GlowRenderer {

	private GlowRenderer() {
	}

	public static void register() {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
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

	private static void render(LevelRenderContext context) {
		Vec3 cam = context.levelState().cameraRenderState.pos;
		if (cam == null) {
			return;
		}
		float delta = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
		PoseStack pose = context.poseStack();
		SubmitNodeCollector collector = context.submitNodeCollector();

		Entity preview = GlowManager.previewEntity();
		if (preview != null && !preview.isRemoved()) {
			// Gentle pulse while holding to confirm, scaled by user alpha.
			float pulse = 0.55F + 0.45F * (float) Math.sin(System.currentTimeMillis() / 150.0);
			drawOne(collector, pose, preview, cam, delta,
					GlowManager.previewRgb(), pulse * GlowManager.previewAlpha());
		}

		for (Entity flashed : GlowManager.flashEntities()) {
			if (flashed != null && !flashed.isRemoved()) {
				drawOne(collector, pose, flashed, cam, delta,
						GlowManager.flashRgb(flashed), GlowManager.flashAlpha(flashed));
			}
		}
	}

	private static void drawOne(SubmitNodeCollector collector, PoseStack pose, Entity entity,
								Vec3 cam, float delta, int rgb, float alphaScale) {
		alphaScale = Math.max(0F, Math.min(1F, alphaScale));

		// Interpolated position so the outline doesn't lag the model between ticks.
		AABB box = entity.getBoundingBox().move(entity.getPosition(delta).subtract(entity.position()));

		pose.pushPose();
		pose.translate(-cam.x, -cam.y, -cam.z);
		outline(collector, pose, box.inflate(0.02), argb(rgb, (int) (0xE6 * alphaScale)), 2.5F);
		outline(collector, pose, box.inflate(0.12), argb(rgb, (int) (0x4D * alphaScale)), 1.5F);
		pose.popPose();
	}

	private static void outline(SubmitNodeCollector collector, PoseStack pose, AABB box, int color, float lineWidth) {
		collector.submitCustomGeometry(pose, RenderTypes.lines(), (last, lines) -> {
			PoseStack at = new PoseStack();
			at.last().set(last);
			ShapeRenderer.renderShape(at, lines, Shapes.create(box), 0, 0, 0, color, lineWidth);
		});
	}

	private static int argb(int rgb, int alpha) {
		return (alpha & 0xFF) << 24 | (rgb & 0xFFFFFF);
	}
}
