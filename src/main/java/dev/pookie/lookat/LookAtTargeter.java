package dev.pookie.lookat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * Finds the player nearest the crosshair, within an angular tolerance.
 *
 * <p>For each candidate we measure the angle between the camera look vector and
 * the direction to the candidate's hitbox; the smallest angle under the
 * tolerance wins. This naturally favors whoever is most centered on screen.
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
		double cosTolerance = Math.cos(Math.toRadians(toleranceDegrees));

		PlayerEntity best = null;
		double bestDot = cosTolerance; // candidates must beat the tolerance cone

		for (AbstractClientPlayerEntity candidate : world.getPlayers()) {
			if (candidate == self || candidate.isRemoved() || candidate.isSpectator()) {
				continue;
			}
			// Aim at the vertical center of the hitbox.
			Vec3d center = candidate.getBoundingBox().getCenter();
			Vec3d toTarget = center.subtract(eye);
			double distance = toTarget.length();
			if (distance < 0.01 || distance > MAX_DISTANCE) {
				continue;
			}
			double dot = look.dotProduct(toTarget.multiply(1.0 / distance));
			if (dot > bestDot) {
				bestDot = dot;
				best = candidate;
			}
		}
		return best;
	}
}
