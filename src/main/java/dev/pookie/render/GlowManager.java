package dev.pookie.render;

import net.minecraft.entity.Entity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Holds the transient glow state the {@link GlowRenderer} draws each frame:
 * an optional hold-to-confirm preview, and zero or more short commit flashes.
 *
 * <p>Colors are {@code 0xRRGGBB}. All glows here are drawn depth-tested, so they
 * are occluded by terrain (never x-ray).
 */
public final class GlowManager {

	/** One fading commit flash on a specific entity. */
	private record Flash(Entity entity, int rgb, long startMillis, long endMillis) {
		float alpha(long now) {
			float span = endMillis - startMillis;
			return span <= 0 ? 0f : Math.max(0f, (endMillis - now) / span);
		}
	}

	private static Entity previewEntity;
	private static int previewRgb;

	private static final List<Flash> FLASHES = new ArrayList<>();

	private GlowManager() {
	}

	// ---- preview (set every tick while holding) ----------------------------

	public static void setPreview(Entity entity, int rgb) {
		previewEntity = entity;
		previewRgb = rgb;
	}

	public static void clearPreview() {
		previewEntity = null;
	}

	public static Entity previewEntity() {
		return previewEntity;
	}

	public static int previewRgb() {
		return previewRgb;
	}

	// ---- commit flashes ----------------------------------------------------

	/** Flashes {@code entity} in {@code rgb} for {@code ticks} (20 ticks = 1s). */
	public static void flash(Entity entity, int rgb, int ticks) {
		if (entity == null) {
			return;
		}
		long now = System.currentTimeMillis();
		long durationMs = Math.max(1, ticks) * 50L;
		FLASHES.add(new Flash(entity, rgb, now, now + durationMs));
	}

	/** Removes expired flashes; called each render frame. */
	public static void tickFlashes() {
		long now = System.currentTimeMillis();
		Iterator<Flash> it = FLASHES.iterator();
		while (it.hasNext()) {
			Flash f = it.next();
			if (now >= f.endMillis() || f.entity().isRemoved()) {
				it.remove();
			}
		}
	}

	/** @return active flashes as (entity, rgb) pairs for rendering. */
	public static List<Entity> flashEntities() {
		List<Entity> entities = new ArrayList<>(FLASHES.size());
		for (Flash f : FLASHES) {
			entities.add(f.entity());
		}
		return entities;
	}

	public static int flashRgb(Entity entity) {
		for (Flash f : FLASHES) {
			if (f.entity() == entity) {
				return f.rgb();
			}
		}
		return 0xFFFFFF;
	}

	/** Remaining flash strength in [0,1] for a fade-out, or 0 if not flashing. */
	public static float flashAlpha(Entity entity) {
		long now = System.currentTimeMillis();
		for (Flash f : FLASHES) {
			if (f.entity() == entity) {
				return f.alpha(now);
			}
		}
		return 0f;
	}

	public static boolean hasAnything() {
		return previewEntity != null || !FLASHES.isEmpty();
	}

	public static void clearAll() {
		previewEntity = null;
		FLASHES.clear();
	}
}
