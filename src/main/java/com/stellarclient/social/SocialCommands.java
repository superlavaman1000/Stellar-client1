package com.stellarclient.social;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.stellarclient.config.Profiles;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

/**
 * /stellar friend|party|msg|join|social and /spc for party chat. Everything lives under /stellar so it
 * never hides a server's own /party or /friend command.
 */
public final class SocialCommands {
	private SocialCommands() {
	}

	private static final SuggestionProvider<FabricClientCommandSource> FRIENDS = (ctx, builder) -> {
		SocialClient.friends.forEach(f -> builder.suggest(f.name()));
		return builder.buildFuture();
	};

	private static final SuggestionProvider<FabricClientCommandSource> REQUESTS = (ctx, builder) -> {
		SocialClient.incoming.forEach(p -> builder.suggest(p.name()));
		SocialClient.partyInvites.forEach(i -> builder.suggest(i.from().name()));
		return builder.buildFuture();
	};

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> {
			dispatcher.register(literal("stellar")
				.executes(c -> open())
				.then(literal("social").executes(c -> open()))
				.then(literal("friend")
					.then(literal("add").then(argument("name", StringArgumentType.word()).executes(c -> {
						if (!ready(c)) return 0;
						SocialClient.send("friend_add", "name", StringArgumentType.getString(c, "name"));
						return 1;
					})))
					.then(literal("accept").then(argument("name", StringArgumentType.word()).suggests(REQUESTS).executes(c -> request(c, "friend_accept"))))
					.then(literal("decline").then(argument("name", StringArgumentType.word()).suggests(REQUESTS).executes(c -> request(c, "friend_decline"))))
					.then(literal("remove").then(argument("name", StringArgumentType.word()).suggests(FRIENDS).executes(c -> {
						SocialClient.Friend f = friend(c);
						if (f == null) return 0;
						SocialClient.send("friend_remove", "uuid", f.uuid());
						say(c, "Removed " + f.name() + " from your friends.");
						return 1;
					})))
					.then(literal("favorite").then(argument("name", StringArgumentType.word()).suggests(FRIENDS).executes(c -> {
						SocialClient.Friend f = friend(c);
						if (f == null) return 0;
						SocialClient.send("friend_favorite", "uuid", f.uuid(), "on", !f.favorite());
						say(c, (f.favorite() ? "Unstarred " : "Starred ") + f.name() + ".");
						return 1;
					})))
					.then(literal("list").executes(SocialCommands::list)))
				.then(literal("block").then(argument("name", StringArgumentType.word()).suggests(FRIENDS).executes(c -> {
					if (!ready(c)) return 0;
					SocialClient.send("block", "name", StringArgumentType.getString(c, "name"));
					return 1;
				})))
				.then(literal("unblock").then(argument("name", StringArgumentType.word()).suggests((ctx, builder) -> {
					SocialClient.blocked.forEach(p -> builder.suggest(p.name()));
					return builder.buildFuture();
				}).executes(c -> {
					if (!ready(c)) return 0;
					String name = StringArgumentType.getString(c, "name");
					for (SocialClient.Person p : SocialClient.blocked) {
						if (p.name().equalsIgnoreCase(name)) {
							SocialClient.send("unblock", "uuid", p.uuid());
							return 1;
						}
					}
					error(c, name + " isn't blocked.");
					return 0;
				})))
				.then(literal("report").then(argument("name", StringArgumentType.word())
					.then(argument("reason", StringArgumentType.greedyString()).executes(c -> {
						if (!ready(c)) return 0;
						SocialClient.send("report", "name", StringArgumentType.getString(c, "name"), "reason", StringArgumentType.getString(c, "reason"));
						return 1;
					}))))
				.then(literal("party")
					.then(literal("create").executes(c -> ready(c) ? send("party_create") : 0))
					.then(literal("invite").then(argument("name", StringArgumentType.word()).suggests(FRIENDS).executes(c -> {
						SocialClient.Friend f = friend(c);
						if (f == null) return 0;
						SocialClient.send("party_invite", "uuid", f.uuid());
						return 1;
					})))
					.then(literal("accept").then(argument("name", StringArgumentType.word()).suggests(REQUESTS).executes(c -> {
						if (!ready(c)) return 0;
						String name = StringArgumentType.getString(c, "name");
						for (SocialClient.Invite i : SocialClient.partyInvites) {
							if (i.from().name().equalsIgnoreCase(name)) {
								SocialClient.send("party_accept", "id", i.id());
								return 1;
							}
						}
						error(c, "No party invite from " + name + ".");
						return 0;
					})))
					.then(literal("leave").executes(c -> ready(c) ? send("party_leave") : 0))
					.then(literal("warp").executes(c -> {
						if (!ready(c)) return 0;
						String here = Profiles.currentKey(Minecraft.getInstance());
						if (here == null || here.equals(Profiles.SINGLEPLAYER)) {
							error(c, "Join a server first, then warp your party to it.");
							return 0;
						}
						SocialClient.send("party_warp", "server", here);
						return 1;
					}))
					.then(literal("chat").then(argument("message", StringArgumentType.greedyString()).executes(SocialCommands::partyChat)))
					.then(literal("waypoint").executes(c -> shareWaypoint(c, "Here"))
						.then(argument("name", StringArgumentType.greedyString()).executes(c -> shareWaypoint(c, StringArgumentType.getString(c, "name"))))))
				.then(literal("invite").then(argument("name", StringArgumentType.word()).suggests(FRIENDS).executes(c -> {
					SocialClient.Friend f = friend(c);
					if (f == null) return 0;
					String here = Profiles.currentKey(Minecraft.getInstance());
					if (here == null || here.equals(Profiles.SINGLEPLAYER)) {
						error(c, "Join a server first, then invite friends to it.");
						return 0;
					}
					SocialClient.send("server_invite", "to", f.uuid(), "server", here);
					return 1;
				})))
				.then(literal("askjoin").then(argument("name", StringArgumentType.word()).suggests(FRIENDS).executes(c -> {
					SocialClient.Friend f = friend(c);
					if (f == null) return 0;
					SocialClient.send("join_request", "to", f.uuid());
					return 1;
				})))
				.then(literal("msg").then(argument("name", StringArgumentType.word()).suggests(FRIENDS)
					.then(argument("message", StringArgumentType.greedyString()).executes(c -> {
						SocialClient.Friend f = friend(c);
						if (f == null) return 0;
						SocialClient.send("dm", "to", f.uuid(), "text", StringArgumentType.getString(c, "message"));
						return 1;
					}))))
				.then(literal("join").then(argument("server", StringArgumentType.greedyString()).executes(c -> {
					String server = StringArgumentType.getString(c, "server").trim();
					Minecraft mc = Minecraft.getInstance();
					mc.execute(() -> join(mc, server));
					return 1;
				}))));
			dispatcher.register(literal("spc").then(argument("message", StringArgumentType.greedyString()).executes(SocialCommands::partyChat)));
		});
	}

	/** Shares where you stand with your party, as a waypoint. */
	private static int shareWaypoint(com.mojang.brigadier.context.CommandContext<FabricClientCommandSource> c, String name) {
		if (!ready(c)) return 0;
		Minecraft mc = Minecraft.getInstance();
		if (SocialClient.party == null) {
			error(c, "You're not in a party.");
			return 0;
		}
		if (mc.player == null) return 0;
		SocialClient.send("party_waypoint", "name", name, "x", mc.player.getBlockX(), "y", mc.player.getBlockY(), "z", mc.player.getBlockZ(),
			"server", String.valueOf(Profiles.currentKey(mc)), "dimension", com.stellarclient.waypoints.Waypoints.dimension(mc));
		return 1;
	}

	/** Leaves the current world and connects to a server (used by party warp). */
	public static void join(Minecraft mc, String server) {
		if (mc.level != null) mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
		ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(server),
			new ServerData(server, server, ServerData.Type.OTHER), false, null);
	}

	private static int open() {
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> mc.gui.setScreen(new SocialScreen(null)));
		return 1;
	}

	private static int send(String type) {
		SocialClient.send(type);
		return 1;
	}

	private static int partyChat(CommandContext<FabricClientCommandSource> c) {
		if (!ready(c)) return 0;
		if (SocialClient.party == null) {
			error(c, "You're not in a party. Invite a friend with /stellar party invite <name>.");
			return 0;
		}
		SocialClient.send("party_chat", "text", StringArgumentType.getString(c, "message"));
		return 1;
	}

	private static int request(CommandContext<FabricClientCommandSource> c, String type) {
		if (!ready(c)) return 0;
		String name = StringArgumentType.getString(c, "name");
		for (SocialClient.Person p : SocialClient.incoming) {
			if (p.name().equalsIgnoreCase(name)) {
				SocialClient.send(type, "uuid", p.uuid());
				if (type.equals("friend_decline")) say(c, "Declined " + p.name() + "'s request.");
				return 1;
			}
		}
		error(c, "No friend request from " + name + ".");
		return 0;
	}

	private static int list(CommandContext<FabricClientCommandSource> c) {
		if (!ready(c)) return 0;
		if (SocialClient.friends.isEmpty()) {
			say(c, "No friends yet. Add one with /stellar friend add <name>.");
			return 1;
		}
		long online = SocialClient.friends.stream().filter(SocialClient.Friend::online).count();
		say(c, "Friends (" + online + "/" + SocialClient.friends.size() + " online):");
		for (SocialClient.Friend f : SocialClient.friends) {
			c.getSource().sendFeedback(Component.literal(" ● ").withStyle(f.online() ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY)
				.append(Component.literal(f.name()).withStyle(ChatFormatting.WHITE))
				.append(Component.literal(f.online() ? (f.server() != null ? "  " + f.server() : "  online") : "  offline").withStyle(ChatFormatting.GRAY)));
		}
		return 1;
	}

	private static SocialClient.Friend friend(CommandContext<FabricClientCommandSource> c) {
		if (!ready(c)) return null;
		String name = StringArgumentType.getString(c, "name");
		SocialClient.Friend f = SocialClient.friendByName(name);
		if (f == null) error(c, name + " isn't on your friends list. Add them with /stellar friend add " + name + ".");
		return f;
	}

	private static boolean ready(CommandContext<FabricClientCommandSource> c) {
		if (SocialClient.online()) return true;
		error(c, SocialClient.status().label + ".");
		return false;
	}

	private static void say(CommandContext<FabricClientCommandSource> c, String message) {
		c.getSource().sendFeedback(Notifications.prefix().append(Component.literal(message).withStyle(ChatFormatting.WHITE)));
	}

	private static void error(CommandContext<FabricClientCommandSource> c, String message) {
		c.getSource().sendFeedback(Notifications.prefix().append(Component.literal(message).withStyle(ChatFormatting.RED)));
	}
}
