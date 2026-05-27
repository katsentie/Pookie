package dev.pookie.data;

import java.util.UUID;

/**
 * A single protected friend.
 *
 * <p>Pookies are keyed by {@link #uuid}; {@link #lastKnownName} is a display
 * fallback that gets refreshed whenever we observe the player online.
 *
 * @param uuid          the player's account UUID (authoritative identity)
 * @param lastKnownName the most recent username we've seen for this UUID
 * @param addedAt       epoch millis when this pookie was added
 */
public record Pookie(UUID uuid, String lastKnownName, long addedAt) {

	/** Returns a copy with a refreshed display name (identity (uuid) unchanged). */
	public Pookie withName(String name) {
		if (name == null || name.equals(lastKnownName)) {
			return this;
		}
		return new Pookie(uuid, name, addedAt);
	}
}
