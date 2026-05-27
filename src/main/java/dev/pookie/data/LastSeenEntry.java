package dev.pookie.data;

/**
 * A "last seen" cache record for a player we've observed online (whether or not
 * they're a pookie). Used to power the Add tab's ranked search results.
 *
 * @param name     the username observed at {@code lastSeen}
 * @param lastSeen epoch millis of the most recent sighting
 */
public record LastSeenEntry(String name, long lastSeen) {
}
