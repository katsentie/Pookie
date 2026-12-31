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
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

/** Registers and implements the {@code /pookie} client command tree. */
public final class PookieCommand {

	private PookieCommand() {
	}

	private static final SuggestionProvider<FabricClientCommandSource> ONLINE_PLAYERS = (ctx, builder) -> {
		List<String> names = new ArrayList<>();
		ClientPacketListener handler = ctx.getSource().getClient().getConnection();
		if (handler != null) {
			for (PlayerInfo entry : handler.getOnlinePlayers()) {
				names.add(entry.getProfile().name());
			}
		}
		return SharedSuggestionProvider.suggest(names, builder);
	};

	private static final SuggestionProvider<FabricClientCommandSource> POOKIE_NAMES = (ctx, builder) -> {
		List<String> names = new ArrayList<>();
		for (Pookie p : PookieManager.all()) {
			if (p.lastKnownName() != null) {
				names.add(p.lastKnownName());
			}
		}
		return SharedSuggestionProvider.suggest(names, builder);
	};

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
				dispatcher.register(ClientCommands.literal("pookie")
						.then(ClientCommands.literal("add")
								.then(ClientCommands.argument("name", StringArgumentType.word())
										.suggests(ONLINE_PLAYERS)
										.executes(PookieCommand::add)))
						.then(ClientCommands.literal("remove")
								.then(ClientCommands.argument("name", StringArgumentType.word())
										.suggests(POOKIE_NAMES)
										.executes(PookieCommand::remove)))
						.then(ClientCommands.literal("list")
								.executes(PookieCommand::list))
						.then(ClientCommands.literal("clear")
								.executes(PookieCommand::clearPrompt)
								.then(ClientCommands.literal("confirm")
										.executes(PookieCommand::doClearAll))
								.then(ClientCommands.literal("online")
										.executes(PookieCommand::clearOnlinePrompt)
										.then(ClientCommands.literal("confirm")
												.executes(PookieCommand::doClearOnline))))
						.then(ClientCommands.literal("gui")
								.executes(PookieCommand::gui))
						.then(ClientCommands.literal("help")
								.executes(PookieCommand::help))
						.executes(PookieCommand::help)));
	}

	// ---- messaging ---------------------------------------------------------

	private static void send(Minecraft client, Component message) {
		if (client.player != null) {
			PookieText.chat(client, message);
		}
	}

	// ---- add / remove ------------------------------------------------------

	private static int add(CommandContext<FabricClientCommandSource> ctx) {
		FabricClientCommandSource source = ctx.getSource();
		Minecraft client = source.getClient();
		String name = StringArgumentType.getString(ctx, "name");

		// Prefer an exact match among players currently online (no API call needed).
		ClientPacketListener handler = client.getConnection();
		PlayerInfo entry = handler != null ? handler.getPlayerInfo(name) : null;
		if (entry != null && entry.getProfile() != null) {
			GameProfile profile = entry.getProfile();
			finishAdd(client, profile.id(), profile.name());
			return 1;
		}

		// Otherwise resolve the offline name via Mojang.
		send(client, PookieText.message(Component.literal("Looking up \"" + name + "\"…").withStyle(ChatFormatting.GRAY)));
		MojangApi.resolve(name).thenAccept(opt -> client.execute(() -> {
			if (opt.isPresent()) {
				finishAdd(client, opt.get().uuid(), opt.get().name());
			} else {
				// No Mojang account — still add it (no head), keyed by the offline
				// UUID so it also matches the player on offline/cracked servers.
				send(client, PookieText.message(Component.literal("No Minecraft account named \"" + name + "\".")
						.withStyle(ChatFormatting.RED)));
				finishAdd(client, MojangApi.offlineUuid(name), name);
			}
		}));
		return 1;
	}

	private static void finishAdd(Minecraft client, java.util.UUID uuid, String name) {
		boolean added = PookieManager.add(uuid, name);
		if (added) {
			MutableComponent body = Component.literal("Added ");
			if (PookieText.hasAccount(uuid)) {
				body.append(PookieText.head(uuid)).append(Component.literal(" "));
			}
			send(client, PookieText.message(body
					.append(Component.literal(name).withColor(PookieText.ACCENT))
					.append(Component.literal(" as a pookie."))));
		} else {
			send(client, PookieText.message(Component.literal(name + " is already a pookie.")
					.withStyle(ChatFormatting.YELLOW)));
		}
	}

	private static int remove(CommandContext<FabricClientCommandSource> ctx) {
		FabricClientCommandSource source = ctx.getSource();
		Minecraft client = source.getClient();
		String name = StringArgumentType.getString(ctx, "name");

		var found = PookieManager.findByName(name);
		if (found.isEmpty()) {
			send(client, PookieText.message(Component.literal(name + " is not a pookie.").withStyle(ChatFormatting.RED)));
			return 0;
		}
		PookieManager.remove(found.get().uuid());
		send(client, PookieText.message(Component.literal("Removed ")
				.append(Component.literal(found.get().lastKnownName()).withColor(PookieText.ACCENT))
				.append(Component.literal(" from your pookies."))));
		return 1;
	}

	// ---- list --------------------------------------------------------------

	private static int list(CommandContext<FabricClientCommandSource> ctx) {
		Minecraft client = ctx.getSource().getClient();
		List<Pookie> pookies = PookieManager.all();
		if (pookies.isEmpty()) {
			send(client, PookieText.message(Component.literal("You have no pookies yet. Add one with /pookie add <name>.")
					.withStyle(ChatFormatting.GRAY)));
			return 1;
		}

		var online = PookieManager.onlinePookieUuids();
		send(client, PookieText.message(Component.literal("Your pookies (" + pookies.size() + "):")
				.withStyle(ChatFormatting.WHITE)));
		for (Pookie p : pookies) {
			MutableComponent row = Component.literal("  ");
			if (PookieText.hasAccount(p.uuid())) {
				row.append(PookieText.head(p.uuid())).append(Component.literal(" "));
			}
			row.append(PookieText.clickableRemove(p.lastKnownName()));
			if (online.contains(p.uuid())) {
				row.append(Component.literal(" ●").withStyle(ChatFormatting.GREEN)); // online dot
			}
			send(client, row);
		}
		return 1;
	}

	// ---- clear -------------------------------------------------------------

	private static int clearPrompt(CommandContext<FabricClientCommandSource> ctx) {
		Minecraft client = ctx.getSource().getClient();
		int n = PookieManager.count();
		if (n == 0) {
			send(client, PookieText.message(Component.literal("You have no pookies to clear.").withStyle(ChatFormatting.GRAY)));
			return 1;
		}
		if (!PookieConfig.settings().confirmationMessages) {
			return doClearAll(ctx);
		}
		send(client, PookieText.message(Component.literal("Clear all " + n + " pookies? ")
				.append(confirmButton("/pookie clear confirm", "Click to clear all " + n + " pookies"))));
		return 1;
	}

	private static int doClearAll(CommandContext<FabricClientCommandSource> ctx) {
		Minecraft client = ctx.getSource().getClient();
		int removed = PookieManager.clearAll();
		send(client, PookieText.message(Component.literal("Cleared " + removed + " pookies.").withStyle(ChatFormatting.GREEN)));
		return 1;
	}

	private static int clearOnlinePrompt(CommandContext<FabricClientCommandSource> ctx) {
		Minecraft client = ctx.getSource().getClient();
		int n = PookieManager.onlinePookieUuids().size();
		if (n == 0) {
			send(client, PookieText.message(Component.literal("No pookies are online to clear.").withStyle(ChatFormatting.GRAY)));
			return 1;
		}
		if (!PookieConfig.settings().confirmationMessages) {
			return doClearOnline(ctx);
		}
		send(client, PookieText.message(Component.literal("Clear " + n + " online pookies? ")
				.append(confirmButton("/pookie clear online confirm", "Click to clear " + n + " online pookies"))));
		return 1;
	}

	private static int doClearOnline(CommandContext<FabricClientCommandSource> ctx) {
		Minecraft client = ctx.getSource().getClient();
		int removed = PookieManager.removeOnline();
		send(client, PookieText.message(Component.literal("Cleared " + removed + " online pookies.").withStyle(ChatFormatting.GREEN)));
		return 1;
	}

	private static MutableComponent confirmButton(String command, String tooltip) {
		return Component.literal("[Confirm]").withStyle(style -> style
				.withColor(ChatFormatting.RED)
				.withBold(true)
				.withClickEvent(new ClickEvent.RunCommand(command))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal(tooltip))));
	}

	// ---- gui / help --------------------------------------------------------

	private static int gui(CommandContext<FabricClientCommandSource> ctx) {
		Minecraft client = ctx.getSource().getClient();
		// Screens can't be opened mid-command-dispatch; defer to the next tick.
		client.execute(() -> client.gui.setScreen(PookieScreens.create(null)));
		return 1;
	}

	private static int help(CommandContext<FabricClientCommandSource> ctx) {
		Minecraft client = ctx.getSource().getClient();
		send(client, PookieText.message(Component.literal("Commands").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD)));
		helpLine(client, "/pookie add <name>", "Add a pookie (autocompletes online players).");
		helpLine(client, "/pookie remove <name>", "Remove a pookie.");
		helpLine(client, "/pookie list", "List your pookies with heads; click a name to remove.");
		helpLine(client, "/pookie clear", "Remove all pookies.");
		helpLine(client, "/pookie clear online", "Remove pookies on this server.");
		helpLine(client, "/pookie gui", "Open the Pookie screen.");
		helpLine(client, "/pookie help", "Show this list.");
		return 1;
	}

	private static void helpLine(Minecraft client, String command, String description) {
		send(client, Component.literal("  ")
				.append(Component.literal(command).withColor(PookieText.ACCENT))
				.append(Component.literal(" – " + description).withStyle(ChatFormatting.GRAY)));
	}
}
