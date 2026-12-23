package com.stellarclient.social;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.stellarclient.StellarClient;
import com.stellarclient.config.Profiles;
import com.stellarclient.data.SaveQueue;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Players you've recently been on a server with, so you can add them as friends afterwards. */
public final class RecentPlayers {
	/** One player: their name, the server you were both on, and when you last saw them. */
	public record Seen(String name, String server, long at) {
	}

	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("recent-players.json");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");
	private static final int MAX = 100;
	/** Big servers list hundreds of players; only the first ones count. */
	private static final int MAX_PER_SCAN = 40;

	private static Map<String, Seen> seen;
	private static int ticks;
	private static boolean dirty;

	private RecentPlayers() {
	}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(literal("stellar")
			.then(literal("recent").executes(c -> {
				show();
				return 1;
			}))));
		SaveQueue.beforeStop(() -> {
			if (dirty) save();
		});
	}

	private static void ensureLoaded() {
		if (seen != null) return;
		seen = new LinkedHashMap<>();
		if (!Files.exists(FILE)) return;
		try (Reader reader = Files.newBufferedReader(FILE)) {
			List<Seen> list = GSON.fromJson(reader, new TypeToken<List<Seen>>() { }.getType());
			if (list != null) for (Seen s : list) if (s != null && s.name() != null) seen.put(s.name().toLowerCase(Locale.ROOT), s);
		} catch (IOException | RuntimeException e) {
			StellarClient.LOGGER.warn("Couldn't read recent players", e);
		}
	}

	/** Saves in the background; list() is a new list of records, so it is a snapshot already. */
	private static void save() {
		List<Seen> now = list();
		SaveQueue.write(FILE, () -> GSON.toJson(now));
		dirty = false;
	}

	/** Called every tick; looks at the tab list every five seconds on multiplayer servers. */
	public static void tick(Minecraft mc) {
		if (++ticks % 100 != 0) return;
		String server = Profiles.currentKey(mc);
		if (mc.player == null || mc.getConnection() == null || server == null || server.equals(Profiles.SINGLEPLAYER)) {
			if (dirty) save();
			return;
		}
		ensureLoaded();
		long now = System.currentTimeMillis();
		int counted = 0;
		for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
			if (counted++ >= MAX_PER_SCAN) break;
			String name = info.getProfile().name();
			if (name == null || !NAME.matcher(name).matches() || name.equalsIgnoreCase(mc.getUser().getName())) continue;
			seen.put(name.toLowerCase(Locale.ROOT), new Seen(name, server, now));
			dirty = true;
		}
		if (seen.size() > MAX) {
			List<Seen> keep = list().subList(0, MAX);
			seen.clear();
			for (Seen s : keep) seen.put(s.name().toLowerCase(Locale.ROOT), s);
		}
		// Save at most once a minute while playing.
		if (dirty && ticks % 1200 == 0) save();
	}

	/** Most recent first. */
	public static List<Seen> list() {
		ensureLoaded();
		List<Seen> out = new ArrayList<>(seen.values());
		out.sort(Comparator.comparingLong(Seen::at).reversed());
		return out;
	}

	/** Records a player directly (used by tests). */
	public static void add(String name, String server) {
		ensureLoaded();
		seen.put(name.toLowerCase(Locale.ROOT), new Seen(name, server, System.currentTimeMillis()));
		dirty = true;
	}

	private static void show() {
		List<Seen> recent = list();
		if (recent.isEmpty()) {
			Notifications.chat(Component.literal("Nobody yet. Players you share a server with show up here.").withStyle(ChatFormatting.GRAY));
			return;
		}
		Notifications.chat(Component.literal("Recent players:").withStyle(ChatFormatting.LIGHT_PURPLE));
		long now = System.currentTimeMillis();
		for (Seen s : recent.subList(0, Math.min(10, recent.size()))) {
			boolean friend = SocialClient.friendByName(s.name()) != null;
			MutableComponent line = Component.literal(" " + s.name()).withStyle(ChatFormatting.WHITE)
				.append(Component.literal("  " + s.server() + " · " + ago(now - s.at())).withStyle(ChatFormatting.DARK_GRAY));
			if (!friend) {
				line.append(Component.literal("  [+ Friend]").withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA)
					.withClickEvent(new ClickEvent.RunCommand("/stellar friend add " + s.name()))
					.withHoverEvent(new HoverEvent.ShowText(Component.literal("Send " + s.name() + " a friend request")))));
			}
			Notifications.chat(line);
		}
	}

	static String ago(long ms) {
		long m = ms / 60_000;
		if (m < 1) return "just now";
		if (m < 60) return m + "m ago";
		if (m < 60 * 24) return (m / 60) + "h ago";
		return (m / 60 / 24) + "d ago";
	}
}
