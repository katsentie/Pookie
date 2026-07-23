package dev.pookie;

import com.mojang.authlib.GameProfile;
import dev.pookie.config.PookieConfig;
import dev.pookie.data.LastSeenEntry;
import dev.pookie.data.Pookie;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Central, in-memory API over the global pookie list. All mutations write
 * through to disk via {@link PookieConfig}. This is the single source of truth
 * the commands, keybind, GUI and protection logic talk to.
 */
public final class PookieManager {

	private PookieManager() {
	}

	// ---- Queries -----------------------------------------------------------

	public static boolean isPookie(UUID uuid) {
		return uuid != null && PookieConfig.data().pookies.containsKey(uuid);
	}

	public static Optional<Pookie> get(UUID uuid) {
		return Optional.ofNullable(PookieConfig.data().pookies.get(uuid));
	}

	/** Case-insensitive lookup by last-known name. */
	public static Optional<Pookie> findByName(String name) {
		if (name == null) {
			return Optional.empty();
		}
		String needle = name.toLowerCase(Locale.ROOT);
		return PookieConfig.data().pookies.values().stream()
				.filter(p -> p.lastKnownName() != null && p.lastKnownName().toLowerCase(Locale.ROOT).equals(needle))
				.findFirst();
	}

	/** Snapshot of all pookies, sorted online-first then alphabetically. */
	public static List<Pookie> all() {
		Set<UUID> online = onlinePookieUuids();
		List<Pookie> list = new ArrayList<>(PookieConfig.data().pookies.values());
		list.sort(Comparator
				.comparing((Pookie p) -> !online.contains(p.uuid())) // online (false) sorts first
				.thenComparing(p -> p.lastKnownName() == null ? "" : p.lastKnownName(), String.CASE_INSENSITIVE_ORDER));
		return list;
	}

	public static int count() {
		return PookieConfig.data().pookies.size();
	}

	/** Snapshot of every pookie's last-known name (drops nulls/blanks). */
	public static Set<String> allNames() {
		Set<String> names = new HashSet<>();
		for (Pookie p : PookieConfig.data().pookies.values()) {
			if (p.lastKnownName() != null && !p.lastKnownName().isBlank()) {
				names.add(p.lastKnownName());
			}
		}
		return names;
	}

	// ---- Mutations ---------------------------------------------------------

	/**
	 * Adds (or refreshes the name of) a pookie.
	 *
	 * @return {@code true} if this was a new pookie, {@code false} if already present.
	 */
	public static boolean add(UUID uuid, String name) {
		if (uuid == null) {
			return false;
		}
		Pookie existing = PookieConfig.data().pookies.get(uuid);
		if (existing != null) {
			Pookie refreshed = existing.withName(name);
			if (refreshed != existing) {
				PookieConfig.data().pookies.put(uuid, refreshed);
				PookieConfig.saveData();
			}
			return false;
		}
		PookieConfig.data().pookies.put(uuid, new Pookie(uuid, name, System.currentTimeMillis()));
		PookieConfig.saveData();
		return true;
	}

	/** @return {@code true} if a pookie was removed. */
	public static boolean remove(UUID uuid) {
		if (uuid != null && PookieConfig.data().pookies.remove(uuid) != null) {
			PookieConfig.saveData();
			return true;
		}
		return false;
	}

	/** Removes every pookie. @return the number removed. */
	public static int clearAll() {
		int n = PookieConfig.data().pookies.size();
		if (n > 0) {
			PookieConfig.data().pookies.clear();
			PookieConfig.saveData();
		}
		return n;
	}

	/** Removes only pookies currently online on this server. @return the number removed. */
	public static int removeOnline() {
		Set<UUID> online = onlinePookieUuids();
		int removed = 0;
		for (UUID uuid : online) {
			if (PookieConfig.data().pookies.remove(uuid) != null) {
				removed++;
			}
		}
		if (removed > 0) {
			PookieConfig.saveData();
		}
		return removed;
	}

	/**
	 * Records that we've seen this player online: refreshes a pookie's display
	 * name and updates the global last-seen cache. Cheap to call repeatedly.
	 */
	public static void observe(UUID uuid, String name) {
		if (uuid == null || name == null || name.isBlank()) {
			return;
		}
		boolean dirty = false;

		Pookie existing = PookieConfig.data().pookies.get(uuid);
		if (existing != null) {
			Pookie refreshed = existing.withName(name);
			if (refreshed != existing) {
				PookieConfig.data().pookies.put(uuid, refreshed);
				dirty = true;
			}
		}

		LastSeenEntry prev = PookieConfig.data().lastSeen.get(uuid);
		if (prev == null || !name.equals(prev.name())) {
			dirty = true;
		}
		PookieConfig.data().lastSeen.put(uuid, new LastSeenEntry(name, System.currentTimeMillis()));

		if (dirty) {
			PookieConfig.saveData();
		}
	}

	// ---- Online detection (reads the client's tab list) --------------------

	/** UUIDs of players currently in the client's player list. */
	public static Set<UUID> onlineUuids() {
		Set<UUID> result = new HashSet<>();
		ClientPlayNetworkHandler handler = MinecraftClient.getInstance().getNetworkHandler();
		if (handler != null) {
			for (PlayerListEntry entry : handler.getPlayerList()) {
				result.add(entry.getProfile().id());
			}
		}
		return result;
	}

	/** UUIDs of pookies currently online on this server. */
	public static Set<UUID> onlinePookieUuids() {
		Set<UUID> online = onlineUuids();
		online.retainAll(PookieConfig.data().pookies.keySet());
		return online;
	}

	public static boolean isOnline(UUID uuid) {
		ClientPlayNetworkHandler handler = MinecraftClient.getInstance().getNetworkHandler();
		return handler != null && handler.getPlayerListEntry(uuid) != null;
	}

	/** Profiles of all players currently online (for the GUI Add tab). */
	public static List<GameProfile> onlineProfiles() {
		List<GameProfile> result = new ArrayList<>();
		ClientPlayNetworkHandler handler = MinecraftClient.getInstance().getNetworkHandler();
		if (handler != null) {
			for (PlayerListEntry entry : handler.getPlayerList()) {
				result.add(entry.getProfile());
			}
		}
		return result;
	}
}
