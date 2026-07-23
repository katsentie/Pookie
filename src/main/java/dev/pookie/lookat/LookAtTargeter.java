package dev.pookie.lookat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.Optional;

/**
 * Finds the player nearest the crosshair within a visual tolerance.
 *
 * <p>The pick is a ray-vs-AABB intersection where each candidate's bounding box
 * is expanded by {@code tan(tolerance) * distance} — so the {@code tolerance}
 * is measured from the <em>edge</em> of the player's hitbox, not its center.
 * Among the candidates the ray actually hits, we choose the <em>closest</em>
 * (smallest hit distance), which matches what's visually in front of you and
 * gracefully handles the case of standing right on top of someone.
 */
public final class LookAtTargeter {

	/** Players beyond this distance are ignored. */
	private static final double MAX_DISTANCE = 96.0;

	private LookAtTargeter() {
	}

	public static PlayerEntity findTarget(double toleranceDegrees) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientWorld world = client.world;
		PlayerEntity self = client.player;
		if (world == null || self == null) {
			return null;
		}

		Vec3d eye = self.getEyePos();
		Vec3d look = self.getRotationVec(1.0F).normalize();
		Vec3d end = eye.add(look.multiply(MAX_DISTANCE));
		double tanTol = Math.tan(Math.toRadians(Math.max(0.05, toleranceDegrees)));

		PlayerEntity best = null;
		double bestDistance = Double.MAX_VALUE;

		for (AbstractClientPlayerEntity candidate : world.getPlayers()) {
			if (candidate == self || candidate.isRemoved() || candidate.isSpectator()) {
				continue;
			}

			Box box = candidate.getBoundingBox();
			// Distance from eye to box center, used to scale the angular pad.
			double distToCenter = box.getCenter().subtract(eye).length();
			if (distToCenter > MAX_DISTANCE) {
				continue;
			}

			// Expand the box by tan(tolerance) * distance. At close range the pad
			// is tiny but the hitbox is huge — at long range the pad grows so the
			// degree tolerance is preserved at the visual edge.
			double pad = Math.max(0.05, distToCenter * tanTol);
			Box padded = box.expand(pad);

			// If we're inside the padded box (point-blank range), it always counts.
			if (padded.contains(eye)) {
				double d2 = box.getCenter().squaredDistanceTo(eye);
				if (d2 < bestDistance) {
					bestDistance = d2;
					best = candidate;
				}
				continue;
			}

			Optional<Vec3d> hit = padded.raycast(eye, end);
			if (hit.isEmpty()) {
				continue;
			}
			double d2 = hit.get().squaredDistanceTo(eye);
			if (d2 < bestDistance) {
				bestDistance = d2;
				best = candidate;
			}
		}
		return best;
	}
}
