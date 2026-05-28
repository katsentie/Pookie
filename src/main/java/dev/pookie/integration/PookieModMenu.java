package dev.pookie.integration;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.pookie.gui.PookieScreens;

/**
 * Mod Menu integration: opens the Pookie GUI from the mod list. This class is
 * only loaded when Mod Menu is present (it reads the "modmenu" entrypoint), so
 * the dependency stays optional and absence is handled gracefully.
 */
public class PookieModMenu implements ModMenuApi {

	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return PookieScreens::create;
	}
}
