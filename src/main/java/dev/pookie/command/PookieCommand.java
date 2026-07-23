package dev.pookie.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.pookie.PookieManager;
import dev.pookie.config.PookieConfig;
import dev.pookie.data.Pookie;
import dev.pookie.gui.PookieScreens;
import dev.pookie.util.MojangApi;
import dev.pookie.util.PookieText;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.command.CommandSource;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;

/** Registers and implements the {@code /pookie} client command tree. */
public final class PookieCommand {

	private PookieCommand() {
	}

	private static final SuggestionProvider<FabricClientCommandSource> ONLINE_PLAYERS = (ctx, builder) -> {
		List<String> names = new ArrayList<>();
		ClientPlayNetworkHandler handler = ctx.getSource().getClient().getNetworkHandler();
		if (handler != null) {
			for (PlayerListEntry entry : handler.getPlayerList()) {
				names.add(entry.getProfile().name());
			}
		}
		return CommandSource.suggestMatching(names, builder);
	};

	private static final SuggestionProvider<FabricClientCommandSource> POOKIE_NAMES = (ctx, builder) -> {
		List<String> names = new ArrayList<>();
		for (Pookie p : PookieManager.all()) {
			if (p.lastKnownName() != null) {
				names.add(p.lastKnownName());
			}
		}
		return CommandSource.suggestMatching(names, builder);
	};

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
				dispatcher.register(ClientCommandManager.literal("pookie")
						.then(ClientCommandManager.literal("add")
								.then(ClientCommandManager.argument("name", StringArgumentType.word())
										.suggests(ONLINE_PLAYERS)
										.executes(PookieCommand::add)))
						.then(ClientCommandManager.literal("remove")
								.then(ClientCommandManager.argument("name", StringArgumentType.word())
										.suggests(POOKIE_NAMES)
										.executes(PookieCommand::remove)))
						.then(ClientCommandManager.literal("list")
								.executes(PookieCommand::list))
						.then(ClientCommandManager.literal("clear")
								.executes(PookieCommand::clearPrompt)
								.then(ClientCommandManager.literal("confirm")
										.executes(PookieCommand::doClearAll))
								.then(ClientCommandManager.literal("online")
										.executes(PookieCommand::clearOnlinePrompt)
										.then(ClientCommandManager.literal("confirm")
												.executes(PookieCommand::doClearOnline))))
						.then(ClientCommandManager.literal("gui")
								.executes(PookieCommand::gui))
						.then(ClientCommandManager.literal("help")
								.executes(PookieCommand::help))
						.executes(PookieCommand::help)));
	}

	// ---- messaging ---------------------------------------------------------

	private static void send(MinecraftClient client, Text message) {
		if (client.player != null) {
			client.player.sendMessage(message, false);
		}
	}

	// ---- add / remove ------------------------------------------------------

	private static int add(CommandContext<FabricClientCommandSource> ctx) {
		FabricClientCommandSource source = ctx.getSource();
		MinecraftClient client = source.getClient();
		String name = StringArgumentType.getString(ctx, "name");

		// Prefer an exact match among players currently online (no API call needed).
		ClientPlayNetworkHandler handler = client.getNetworkHandler();
		PlayerListEntry entry = handler != null ? handler.getPlayerListEntry(name) : null;
		if (entry != null && entry.getProfile() != null) {
			GameProfile profile = entry.getProfile();
			finishAdd(client, profile.id(), profile.name());
			return 1;
		}

		// Otherwise resolve the offline name via Mojang.
		send(client, PookieText.message(Text.literal("Looking up \"" + name + "\"...").formatted(Formatting.GRAY)));
		MojangApi.resolve(name).thenAccept(opt -> client.execute(() -> {
			if (opt.isPresent()) {
				finishAdd(client, opt.get().uuid(), opt.get().name());
			} else {
				// No Mojang account — still add it (no head), keyed by the offline
				// UUID so it also matches the player on offline/cracked servers.
				send(client, PookieText.message(Text.literal("No Minecraft account named \"" + name + "\".")
						.formatted(Formatting.RED)));
				finishAdd(client, MojangApi.offlineUuid(name), name);
			}
		}));
		return 1;
	}

	private static void finishAdd(MinecraftClient client, java.util.UUID uuid, String name) {
		boolean added = PookieManager.add(uuid, name);
		if (added) {
			MutableText body = Text.literal("Added ");
			if (PookieText.hasAccount(uuid)) {
				body.append(PookieText.head(uuid)).append(Text.literal(" "));
			}
			send(client, PookieText.message(body
					.append(Text.literal(name).withColor(PookieText.ACCENT))
					.append(Text.literal(" as a pookie."))));
		} else {
			send(client, PookieText.message(Text.literal(name + " is already a pookie.")
					.formatted(Formatting.YELLOW)));
		}
	}

	private static int remove(CommandContext<FabricClientCommandSource> ctx) {
		FabricClientCommandSource source = ctx.getSource();
		MinecraftClient client = source.getClient();
		String name = StringArgumentType.getString(ctx, "name");

		var found = PookieManager.findByName(name);
		if (found.isEmpty()) {
			send(client, PookieText.message(Text.literal(name + " is not a pookie.").formatted(Formatting.RED)));
			return 0;
		}
		PookieManager.remove(found.get().uuid());
		send(client, PookieText.message(Text.literal("Removed ")
				.append(Text.literal(found.get().lastKnownName()).withColor(PookieText.ACCENT))
				.append(Text.literal(" from your pookies."))));
		return 1;
	}

	// ---- list --------------------------------------------------------------

	private static int list(CommandContext<FabricClientCommandSource> ctx) {
		MinecraftClient client = ctx.getSource().getClient();
		List<Pookie> pookies = PookieManager.all();
		if (pookies.isEmpty()) {
			send(client, PookieText.message(Text.literal("You have no pookies yet. Add one with /pookie add <name>.")
					.formatted(Formatting.GRAY)));
			return 1;
		}

		var online = PookieManager.onlinePookieUuids();
		send(client, PookieText.message(Text.literal("Your pookies (" + pookies.size() + "):")
				.formatted(Formatting.WHITE)));
		for (Pookie p : pookies) {
			MutableText row = Text.literal("  ");
			if (PookieText.hasAccount(p.uuid())) {
				row.append(PookieText.head(p.uuid())).append(Text.literal(" "));
			}
			row.append(PookieText.clickableRemove(p.lastKnownName()));
			if (online.contains(p.uuid())) {
				row.append(Text.literal(" ●").formatted(Formatting.GREEN)); // online dot
			}
			send(client, row);
		}
		return 1;
	}

	// ---- clear -------------------------------------------------------------

	private static int clearPrompt(CommandContext<FabricClientCommandSource> ctx) {
		MinecraftClient client = ctx.getSource().getClient();
		int n = PookieManager.count();
		if (n == 0) {
			send(client, PookieText.message(Text.literal("You have no pookies to clear.").formatted(Formatting.GRAY)));
			return 1;
		}
		if (!PookieConfig.settings().confirmationMessages) {
			return doClearAll(ctx);
		}
		send(client, PookieText.message(Text.literal("Clear all " + n + " pookies? ")
				.append(confirmButton("/pookie clear confirm", "Click to clear all " + n + " pookies"))));
		return 1;
	}

	private static int doClearAll(CommandContext<FabricClientCommandSource> ctx) {
		MinecraftClient client = ctx.getSource().getClient();
		int removed = PookieManager.clearAll();
		send(client, PookieText.message(Text.literal("Cleared " + removed + " pookies.").formatted(Formatting.GREEN)));
		return 1;
	}

	private static int clearOnlinePrompt(CommandContext<FabricClientCommandSource> ctx) {
		MinecraftClient client = ctx.getSource().getClient();
		int n = PookieManager.onlinePookieUuids().size();
		if (n == 0) {
			send(client, PookieText.message(Text.literal("No pookies are online to clear.").formatted(Formatting.GRAY)));
			return 1;
		}
		if (!PookieConfig.settings().confirmationMessages) {
			return doClearOnline(ctx);
		}
		send(client, PookieText.message(Text.literal("Clear " + n + " online pookies? ")
				.append(confirmButton("/pookie clear online confirm", "Click to clear " + n + " online pookies"))));
		return 1;
	}

	private static int doClearOnline(CommandContext<FabricClientCommandSource> ctx) {
		MinecraftClient client = ctx.getSource().getClient();
		int removed = PookieManager.removeOnline();
		send(client, PookieText.message(Text.literal("Cleared " + removed + " online pookies.").formatted(Formatting.GREEN)));
		return 1;
	}

	private static MutableText confirmButton(String command, String tooltip) {
		return Text.literal("[Confirm]").styled(style -> style
				.withColor(Formatting.RED)
				.withBold(true)
				.withClickEvent(new ClickEvent.RunCommand(command))
				.withHoverEvent(new HoverEvent.ShowText(Text.literal(tooltip))));
	}

	// ---- gui / help --------------------------------------------------------

	private static int gui(CommandContext<FabricClientCommandSource> ctx) {
		MinecraftClient client = ctx.getSource().getClient();
		// Screens can't be opened mid-command-dispatch; defer to the next tick.
		client.execute(() -> client.setScreen(PookieScreens.create(null)));
		return 1;
	}

	private static int help(CommandContext<FabricClientCommandSource> ctx) {
		MinecraftClient client = ctx.getSource().getClient();
		send(client, PookieText.message(Text.literal("Commands").formatted(Formatting.WHITE, Formatting.BOLD)));
		helpLine(client, "/pookie add <name>", "Add a pookie (autocompletes online players).");
		helpLine(client, "/pookie remove <name>", "Remove a pookie.");
		helpLine(client, "/pookie list", "List your pookies with heads; click a name to remove.");
		helpLine(client, "/pookie clear", "Remove all pookies.");
		helpLine(client, "/pookie clear online", "Remove pookies on this server.");
		helpLine(client, "/pookie gui", "Open the Pookie screen.");
		helpLine(client, "/pookie help", "Show this list.");
		return 1;
	}

	private static void helpLine(MinecraftClient client, String command, String description) {
		send(client, Text.literal("  ")
				.append(Text.literal(command).withColor(PookieText.ACCENT))
				.append(Text.literal(" - " + description).formatted(Formatting.GRAY)));
	}
}
