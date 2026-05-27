package dev.pookie.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.pookie.PookieClient;
import dev.pookie.data.PookieData;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Loads and persists both the settings and the pookie data as JSON in
 * {@code <configDir>/pookie/}. State is held statically and shared across the
 * whole mod; everything is global (one set of pookies for all servers).
 */
public final class PookieConfig {

	private static final Gson GSON = new GsonBuilder()
			.setPrettyPrinting()
			.disableHtmlEscaping()
			.create();

	private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("pookie");
	private static final Path SETTINGS_FILE = DIR.resolve("settings.json");
	private static final Path DATA_FILE = DIR.resolve("pookies.json");

	private static PookieSettings settings = new PookieSettings();
	private static PookieData data = new PookieData();

	private PookieConfig() {
	}

	public static PookieSettings settings() {
		return settings;
	}

	public static PookieData data() {
		return data;
	}

	/** Loads both files from disk, falling back to defaults if missing or corrupt. */
	public static void load() {
		settings = read(SETTINGS_FILE, PookieSettings.class, PookieSettings::new);
		data = read(DATA_FILE, PookieData.class, PookieData::new);
		// Persist immediately so defaults/migrations land on disk and files exist.
		saveSettings();
		saveData();
	}

	public static void saveSettings() {
		write(SETTINGS_FILE, settings);
	}

	public static void saveData() {
		write(DATA_FILE, data);
	}

	private static <T> T read(Path file, Class<T> type, java.util.function.Supplier<T> fallback) {
		if (!Files.exists(file)) {
			return fallback.get();
		}
		try {
			String json = Files.readString(file);
			T parsed = GSON.fromJson(json, type);
			return parsed != null ? parsed : fallback.get();
		} catch (Exception e) {
			PookieClient.LOGGER.error("Failed to read {} - using defaults", file.getFileName(), e);
			return fallback.get();
		}
	}

	/** Writes JSON atomically (temp file + move) so a crash can't corrupt the real file. */
	private static void write(Path file, Object value) {
		try {
			Files.createDirectories(DIR);
			Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(tmp, GSON.toJson(value));
			try {
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (IOException atomicUnsupported) {
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			PookieClient.LOGGER.error("Failed to write {}", file.getFileName(), e);
		}
	}
}
