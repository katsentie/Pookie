package dev.pookie;

import dev.pookie.command.PookieCommand;
import dev.pookie.config.PookieConfig;
import dev.pookie.keybind.PookieKeybinds;
import dev.pookie.lookat.LookAtHandler;
import dev.pookie.render.GlowRenderer;
import dev.pookie.track.LastSeenTracker;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client entrypoint for Pookie. Everything in this mod runs on the client only.
 *
 * <p>Subsystems are wired up here phase by phase: config, commands, the look-at
 * keybind, glow rendering, attack protection, the GUI and the last-seen cache.
 */
public class PookieClient implements ClientModInitializer {
	public static final String MOD_ID = "pookie";
	public static final Logger LOGGER = LoggerFactory.getLogger("Pookie");

	@Override
	public void onInitializeClient() {
		LOGGER.info("Pookie initializing");
		PookieConfig.load();
		LastSeenTracker.pruneOnStartup();
		PookieCommand.register();
		PookieKeybinds.register();
		LookAtHandler.register();
		GlowRenderer.register();
		LastSeenTracker.register();
	}
}
