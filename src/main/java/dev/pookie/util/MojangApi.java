package dev.pookie.util;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.pookie.PookieClient;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves offline usernames to UUIDs via Mojang's public API:
 * {@code https://api.mojang.com/users/profiles/minecraft/{name}}.
 *
 * <p>All lookups are asynchronous and results are memoized (including negative
 * results) so repeated queries — e.g. from the GUI search box — don't hammer
 * the endpoint. Callers are responsible for debouncing rapid keystrokes.
 */
public final class MojangApi {

	/** A resolved Mojang profile. */
	public record Profile(UUID uuid, String name) {
	}

	private static final HttpClient HTTP = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(5))
			.build();

	// Cache keyed by lowercased name. Optional.empty() = confirmed non-existent.
	private static final ConcurrentHashMap<String, CompletableFuture<Optional<Profile>>> CACHE =
			new ConcurrentHashMap<>();

	private MojangApi() {
	}

	/**
	 * Resolves a username to a profile. Never completes exceptionally: failures
	 * and 404s resolve to {@link Optional#empty()}.
	 */
	public static CompletableFuture<Optional<Profile>> resolve(String name) {
		if (name == null || name.isBlank()) {
			return CompletableFuture.completedFuture(Optional.empty());
		}
		String key = name.toLowerCase(Locale.ROOT);
		return CACHE.computeIfAbsent(key, MojangApi::fetch);
	}

	/** Clears the negative-result entry for a name so it can be retried. */
	public static void forget(String name) {
		if (name != null) {
			CACHE.remove(name.toLowerCase(Locale.ROOT));
		}
	}

	private static CompletableFuture<Optional<Profile>> fetch(String lowerName) {
		HttpRequest request = HttpRequest.newBuilder()
				.uri(URI.create("https://api.mojang.com/users/profiles/minecraft/" + lowerName))
				.timeout(Duration.ofSeconds(8))
				.header("Accept", "application/json")
				.GET()
				.build();

		return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
				.thenApply(response -> {
					if (response.statusCode() != 200) {
						return Optional.<Profile>empty();
					}
					try {
						JsonObject obj = JsonParser.parseString(response.body()).getAsJsonObject();
						UUID uuid = parseUndashedUuid(obj.get("id").getAsString());
						String name = obj.get("name").getAsString();
						return Optional.of(new Profile(uuid, name));
					} catch (Exception e) {
						PookieClient.LOGGER.warn("Malformed Mojang response for '{}'", lowerName, e);
						return Optional.<Profile>empty();
					}
				})
				.exceptionally(t -> {
					PookieClient.LOGGER.warn("Mojang lookup failed for '{}': {}", lowerName, t.toString());
					// Don't cache transient network failures permanently.
					CACHE.remove(lowerName);
					return Optional.empty();
				});
	}

	/**
	 * The deterministic offline-mode UUID Minecraft derives from a bare username
	 * ({@code OfflinePlayer:<name>}, a version-3 name UUID). Used as the stand-in
	 * identity for a pookie added by a name with no Mojang account — and since it
	 * matches the player's UUID on offline/cracked servers, protection still
	 * applies there. Real Mojang accounts are version-4, so the UUID version also
	 * tells callers whether there's a real head to show.
	 */
	public static UUID offlineUuid(String name) {
		return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
	}

	/** Converts Mojang's 32-char dashless hex id into a {@link UUID}. */
	public static UUID parseUndashedUuid(String undashed) {
		String dashed = undashed.replaceFirst(
				"(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{12})",
				"$1-$2-$3-$4-$5");
		return UUID.fromString(dashed);
	}
}
