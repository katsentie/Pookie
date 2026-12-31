package dev.pookie.util;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.ObjectContents;
import net.minecraft.network.chat.contents.objects.PlayerSprite;
import net.minecraft.world.item.component.ResolvableProfile;

import java.util.Optional;
import java.util.UUID;

/**
 * Text-building helpers: the chat prefix, inline player-head sprites (the
 * object text component), and clickable pookie names.
 */
public final class PookieText {

	/** Soft pink, on-brand for "pookie". */
	public static final int ACCENT = 0xFF7FB0;

	private PookieText() {
	}

	/** The {@code [Pookie]} chat prefix. */
	public static MutableComponent prefix() {
		return Component.literal("[")
				.withStyle(ChatFormatting.GRAY)
				.append(Component.literal("Pookie").withColor(ACCENT))
				.append(Component.literal("] ").withStyle(ChatFormatting.GRAY));
	}

	/** A full message line with the prefix prepended. */
	public static MutableComponent message(Component body) {
		return prefix().append(body);
	}

	/**
	 * Posts a line straight into the chat box. 26.x dropped the client-side
	 * message helper on Player, so client-only text now goes through the HUD's
	 * chat component — which also keeps it out of the action bar.
	 */
	public static void chat(Minecraft client, Component line) {
		if (client != null && client.gui != null) {
			client.gui.hud.getChat().addClientSystemMessage(line);
		}
	}

	/**
	 * True if {@code uuid} is a real (version-4) Minecraft account, so it has a
	 * resolvable skin/head. Pookies added by a name with no Mojang account use a
	 * version-3 offline UUID instead — those have no head to draw, so callers
	 * skip {@link #head(UUID)} for them.
	 */
	public static boolean hasAccount(UUID uuid) {
		return uuid != null && uuid.version() == 4;
	}

	/**
	 * An inline player head sprite for the given account, using the vanilla
	 * object text component. The skin is resolved dynamically.
	 */
	public static MutableComponent head(UUID uuid) {
		return MutableComponent.create(new ObjectContents(
				new PlayerSprite(ResolvableProfile.createUnresolved(uuid), true), Optional.empty()));
	}

	/**
	 * A clickable name that runs {@code /pookie remove <name>} when clicked,
	 * with a hover tooltip explaining it.
	 */
	public static MutableComponent clickableRemove(String name) {
		return Component.literal(name).withStyle(style -> style
				.withColor(ACCENT)
				.withClickEvent(new ClickEvent.RunCommand("/pookie remove " + name))
				.withHoverEvent(new HoverEvent.ShowText(
						Component.literal("Click to remove " + name).withStyle(ChatFormatting.RED))));
	}
}
