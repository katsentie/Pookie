package dev.pookie.track;

import dev.pookie.data.LastSeenEntry;
import dev.pookie.data.Pookie;
import dev.pookie.data.PookieData;
import dev.pookie.config.PookieConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Maintains the global "last seen" cache. Every player visible in the tab list
 * is recorded (with the current timestamp) on a light poll, which also refreshes
 * pookie display names. Writes are throttled and flushed on disconnect.
 *
 * <p>Entries older than the configured window are pruned once at startup.
 */
public final class LastSeenTracker {

	private static final int POLL_INTERVAL_TICKS = 20;   // ~1s
	private static final int SAVE_INTERVAL_TICKS = 600;  // ~30s

	private static int pollCounter;
	private static int saveCounter;
	private static boolean dirty;

	private LastSeenTracker() {
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(LastSeenTracker::onTick);
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> poll());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> flush());
	}

	/** Prunes cache entries older than the configured window. Call once at startup. */
	public static void pruneOnStartup() {
		long window = PookieConfig.settings().lastSeenWindowMillis();
		if (window <= 0) {
			return; // 0 days configured -> keep everything
		}
		long cutoff = System.currentTimeMillis() - window;
		Map<UUID, LastSeenEntry> cache = PookieConfig.data().lastSeen;
		boolean removed = cache.entrySet().removeIf(e -> e.getValue().lastSeen() < cutoff);
		if (removed) {
			PookieConfig.saveData();
		}
	}

	private static void onTick(MinecraftClient client) {
		if (++pollCounter >= POLL_INTERVAL_TICKS) {
			pollCounter = 0;
			poll();
		}
		if (dirty && ++saveCounter >= SAVE_INTERVAL_TICKS) {
			flush();
		}
	}

	private static void poll() {
		ClientPlayNetworkHandler handler = MinecraftClient.getInstance().getNetworkHandler();
		if (handler == null) {
			return;
		}
		PookieData data = PookieConfig.data();
		long now = System.currentTimeMillis();
		for (PlayerListEntry entry : handler.getPlayerList()) {
			UUID uuid = entry.getProfile().id();
			String name = entry.getProfile().name();
			if (uuid == null || name == null || name.isBlank()) {
				continue;
			}
			// Refresh a pookie's display name if it changed.
			Pookie pookie = data.pookies.get(uuid);
			if (pookie != null) {
				Pookie refreshed = pookie.withName(name);
				if (refreshed != pookie) {
					data.pookies.put(uuid, refreshed);
				}
			}
			data.lastSeen.put(uuid, new LastSeenEntry(name, now));
			dirty = true;
		}
	}

	private static void flush() {
		if (dirty) {
			PookieConfig.saveData();
			dirty = false;
			saveCounter = 0;
		}
	}
}
