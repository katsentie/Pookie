package dev.pookie.data;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * On-disk container for the global, cross-server pookie state.
 * Serialized to {@code config/pookie/pookies.json} by Gson.
 *
 * <p>Both maps are keyed by player UUID. Gson's built-in UUID adapter emits the
 * key as its canonical string form, so this round-trips cleanly.
 */
public class PookieData {

	/** The protected friends, keyed by UUID. */
	public Map<UUID, Pookie> pookies = new HashMap<>();

	/** "Last seen" cache for every observed player, keyed by UUID. */
	public Map<UUID, LastSeenEntry> lastSeen = new HashMap<>();
}
