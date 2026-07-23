package dev.pookie.util;

import net.minecraft.component.type.ProfileComponent;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.ObjectTextContent;
import net.minecraft.text.Text;
import net.minecraft.text.object.PlayerTextObjectContents;
import net.minecraft.util.Formatting;

import java.util.UUID;

/**
 * Text-building helpers: the chat prefix, inline player-head sprites (the
 * 1.21.9+ object text component), and clickable pookie names.
 */
public final class PookieText {

	/** Soft pink, on-brand for "pookie". */
	public static final int ACCENT = 0xFF7FB0;

	private PookieText() {
	}

	/** The {@code [Pookie]} chat prefix. */
	public static MutableText prefix() {
		return Text.literal("[")
				.formatted(Formatting.GRAY)
				.append(Text.literal("Pookie").withColor(ACCENT))
				.append(Text.literal("] ").formatted(Formatting.GRAY));
	}

	/** A full message line with the prefix prepended. */
	public static MutableText message(Text body) {
		return prefix().append(body);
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
	 * 1.21.9+ object text component. The skin is resolved dynamically.
	 */
	public static MutableText head(UUID uuid) {
		return MutableText.of(new ObjectTextContent(
				new PlayerTextObjectContents(ProfileComponent.ofDynamic(uuid), true)));
	}

	/**
	 * A clickable name that runs {@code /pookie remove <name>} when clicked,
	 * with a hover tooltip explaining it.
	 */
	public static MutableText clickableRemove(String name) {
		return Text.literal(name).styled(style -> style
				.withColor(ACCENT)
				.withClickEvent(new ClickEvent.RunCommand("/pookie remove " + name))
				.withHoverEvent(new HoverEvent.ShowText(
						Text.literal("Click to remove " + name).formatted(Formatting.RED))));
	}
}
