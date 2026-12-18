package com.stellarclient.chat;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.stellarclient.StellarClient;
import com.stellarclient.module.Modules;
import com.stellarclient.social.Notifications;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * The spam filter and blocked words of Stellar Chat. A message is hidden when it contains a
 * blocked word, or when the spam filter is on, it is a player's chat message (never a server or
 * NPC line) and its sender is flooding the chat or it is one letter or digit repeated.
 */
public final class ChatFilter {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("chat-filter.json");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	/** One letter or digit typed over and over ("AAAAAAAAAAAA"). Symbols are left alone: separator bars aren't spam. */
	private static final Pattern REPEATED = Pattern.compile("([\\p{L}\\p{N}])\\1{11,}");
	/** Server characters talking ("[NPC] Name: ..."), never a player. */
	private static final Pattern NPC = Pattern.compile("^\\s*\\[NPC\\]", Pattern.CASE_INSENSITIVE);
	/** How many messages one sender may send inside the flood window before the rest are hidden. */
	static final int FLOOD_LIMIT = 4;
	static final long FLOOD_WINDOW_MS = 5_000;

	private static final List<String> blocked = new ArrayList<>();
	private static final Map<String, ArrayDeque<Long>> recent = new HashMap<>();
	private static int hiddenCount;
	/** Set while Stellar itself is writing to chat. */
	public static boolean bypass;

	private ChatFilter() {
	}

	public static void register() {
		load();
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(literal("stellar")
			.then(literal("chat")
				.then(literal("block").then(argument("word", StringArgumentType.greedyString())
					.executes(c -> block(StringArgumentType.getString(c, "word")))))
				.then(literal("unblock").then(argument("word", StringArgumentType.greedyString())
					.executes(c -> unblock(StringArgumentType.getString(c, "word")))))
				.then(literal("blocked").executes(c -> list())))));
	}

	/**
	 * Whether this message should be hidden by the filter. Blocked words apply to every message; the spam
	 * filter only to player chat (playerChat), so server messages and NPC lines always show.
	 */
	public static boolean filtered(String text, boolean playerChat) {
		if (!Modules.CHAT.enabled || bypass) return false;
		String lower = text.toLowerCase(Locale.ROOT);
		for (String word : blocked) {
			if (lower.contains(word)) return count();
		}
		if (!playerChat || !Modules.CHAT.spamFilter.get() || NPC.matcher(text).find()) return false;
		if (REPEATED.matcher(text).find()) return count();
		String sender = StellarChat.sender(text);
		if (sender != null && !sender.equalsIgnoreCase(StellarChat.myName()) && flooding(sender, System.currentTimeMillis())) return count();
		return false;
	}

	private static boolean count() {
		hiddenCount++;
		return true;
	}

	/** Messages hidden since the game started. */
	public static int hiddenCount() {
		return hiddenCount;
	}

	static boolean flooding(String sender, long now) {
		ArrayDeque<Long> times = recent.computeIfAbsent(sender.toLowerCase(Locale.ROOT), k -> new ArrayDeque<>());
		while (!times.isEmpty() && now - times.peekFirst() > FLOOD_WINDOW_MS) times.removeFirst();
		times.addLast(now);
		if (recent.size() > 200) recent.entrySet().removeIf(e -> e.getValue().isEmpty() || now - e.getValue().peekLast() > FLOOD_WINDOW_MS);
		return times.size() > FLOOD_LIMIT;
	}

	public static List<String> blocked() {
		return List.copyOf(blocked);
	}

	public static int block(String word) {
		String w = word.trim().toLowerCase(Locale.ROOT);
		if (w.isEmpty()) return 0;
		if (!blocked.contains(w)) {
			blocked.add(w);
			save();
		}
		Notifications.chat(Component.literal("Messages containing \"" + w + "\" are now hidden.").withStyle(ChatFormatting.GRAY));
		return 1;
	}

	public static int unblock(String word) {
		String w = word.trim().toLowerCase(Locale.ROOT);
		boolean removed = blocked.remove(w);
		if (removed) save();
		Notifications.chat(Component.literal(removed ? "\"" + w + "\" is no longer blocked." : "\"" + w + "\" wasn't blocked.").withStyle(ChatFormatting.GRAY));
		return removed ? 1 : 0;
	}

	private static int list() {
		Notifications.chat(Component.literal(blocked.isEmpty()
			? "No blocked words. Add one with /stellar chat block <word>."
			: "Blocked words: " + String.join(", ", blocked)).withStyle(ChatFormatting.GRAY));
		return 1;
	}

	private static void load() {
		blocked.clear();
		if (!Files.exists(FILE)) return;
		try (Reader reader = Files.newBufferedReader(FILE)) {
			List<String> words = GSON.fromJson(reader, new TypeToken<List<String>>() { }.getType());
			if (words != null) {
				for (String w : words) {
					if (w != null && !w.isBlank()) blocked.add(w.trim().toLowerCase(Locale.ROOT));
				}
			}
		} catch (IOException | RuntimeException e) {
			StellarClient.LOGGER.warn("Couldn't read the chat filter", e);
		}
	}

	private static void save() {
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer writer = Files.newBufferedWriter(FILE)) {
				GSON.toJson(blocked, writer);
			}
		} catch (IOException e) {
			StellarClient.LOGGER.warn("Couldn't save the chat filter", e);
		}
	}
}
