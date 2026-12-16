package com.stellarclient.waypoints;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.stellarclient.social.Notifications;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** /stellar waypoint add [name] | remove <name> | list | clear, and /stellar seed <seed> | clear for slime chunks. */
public final class WaypointCommands {
	private WaypointCommands() {
	}

	public static void register() {
		registerSeed();
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(literal("stellar")
			.then(literal("waypoint")
				.then(literal("add")
					.executes(c -> add(null))
					.then(argument("name", StringArgumentType.greedyString()).executes(c -> add(StringArgumentType.getString(c, "name")))))
				.then(literal("at").then(argument("x", IntegerArgumentType.integer()).then(argument("y", IntegerArgumentType.integer())
					.then(argument("z", IntegerArgumentType.integer())
						.executes(c -> at(c, null))
						.then(argument("name", StringArgumentType.greedyString()).executes(c -> at(c, StringArgumentType.getString(c, "name"))))))))
				.then(literal("remove").then(argument("name", StringArgumentType.greedyString())
					.suggests((c, b) -> {
						Waypoints.here(Minecraft.getInstance()).forEach(w -> b.suggest(w.name));
						return b.buildFuture();
					})
					.executes(c -> {
						String name = StringArgumentType.getString(c, "name");
						say(Waypoints.remove(Minecraft.getInstance(), name) ? "Removed " + name + "." : "No waypoint called " + name + ".");
						return 1;
					})))
				.then(literal("list").executes(c -> {
					Minecraft mc = Minecraft.getInstance();
					var list = Waypoints.nearby(mc);
					if (list.isEmpty()) {
						say("No waypoints here yet. Add one with /stellar waypoint add <name>.");
						return 1;
					}
					for (Waypoints.Waypoint w : list) {
						Notifications.chat(Component.literal(" ● ").withStyle(s -> s.withColor(w.color & 0xFFFFFF))
							.append(Component.literal(w.name).withStyle(ChatFormatting.WHITE))
							.append(Component.literal("  " + w.x + ", " + w.y + ", " + w.z + "  " + Math.round(Waypoints.distance(mc, w)) + "m")
								.withStyle(ChatFormatting.GRAY)));
					}
					return 1;
				}))
				.then(literal("clear").executes(c -> {
					say("Removed " + Waypoints.clear(Minecraft.getInstance()) + " waypoints on this server.");
					return 1;
				})))));
	}

	/** /stellar seed: the world seed for this server, so the maps can show slime chunks. */
	private static void registerSeed() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(literal("stellar")
			.then(literal("seed")
				.executes(c -> {
					Long seed = com.stellarclient.map.SlimeChunks.seed(Minecraft.getInstance());
					say(seed == null ? "No seed saved for this server. Use /stellar seed <seed>." : "Seed: " + seed);
					return 1;
				})
				.then(literal("clear").executes(c -> {
					com.stellarclient.map.SlimeChunks.setSeed(Minecraft.getInstance(), null);
					say("Forgot the seed for this server.");
					return 1;
				}))
				.then(argument("seed", StringArgumentType.greedyString()).executes(c -> {
					Minecraft mc = Minecraft.getInstance();
					if (com.stellarclient.map.SlimeChunks.automatic(mc)) {
						say("In singleplayer Stellar already knows the seed.");
						return 1;
					}
					Long seed = com.stellarclient.map.SlimeChunks.parse(StringArgumentType.getString(c, "seed"));
					com.stellarclient.map.SlimeChunks.setSeed(mc, seed);
					say("Saved. Press S on the world map, or turn on Slime chunks in the Minimap, to see slime chunks.");
					return 1;
				})))));
	}

	private static int at(com.mojang.brigadier.context.CommandContext<?> c, String name) {
		Waypoints.Waypoint w = Waypoints.add(Minecraft.getInstance(), name, IntegerArgumentType.getInteger(c, "x"),
			IntegerArgumentType.getInteger(c, "y"), IntegerArgumentType.getInteger(c, "z"));
		say("Added " + w.name + " at " + w.x + ", " + w.y + ", " + w.z + ".");
		return 1;
	}

	private static int add(String name) {
		Waypoints.Waypoint w = Waypoints.addHere(Minecraft.getInstance(), name);
		if (w != null) say("Added " + w.name + " at " + w.x + ", " + w.y + ", " + w.z + ".");
		return 1;
	}

	private static void say(String message) {
		Notifications.chat(Notifications.prefix().append(Component.literal(message).withStyle(ChatFormatting.WHITE)));
	}
}
