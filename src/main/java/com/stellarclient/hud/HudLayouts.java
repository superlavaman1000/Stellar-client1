package com.stellarclient.hud;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.stellarclient.StellarClient;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.social.Notifications;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

/**
 * Saved HUD layouts: where each element sits, its size, and whether it's on.
 *
 * Named layouts live in config/stellar/hud-layouts. A layout can also travel as a short code
 * ("stellar-hud:..."), to paste to a friend. With per-resolution layouts on, each GUI size
 * keeps its own arrangement, swapped in when the window changes size.
 */
public final class HudLayouts {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("hud-layouts");
	private static final String CODE_PREFIX = "stellar-hud:";
	private static final String RESOLUTION_PREFIX = "_size-";

	private static String currentSize;

	private HudLayouts() {
	}

	// ---------- layout data ----------

	public static JsonObject capture() {
		JsonObject layout = new JsonObject();
		for (HudModule m : StellarHud.MODULES) {
			JsonObject e = new JsonObject();
			e.addProperty("enabled", com.stellarclient.input.Keybinds.savedState(m)); // not what a server's rules made of it
			e.addProperty("x", m.x);
			e.addProperty("y", m.y);
			e.addProperty("right", m.anchorRight);
			e.addProperty("bottom", m.anchorBottom);
			e.addProperty("scale", m.scale.get());
			e.addProperty("locked", m.locked.get());
			layout.add(m.id(), e);
		}
		return layout;
	}

	/** Applies a layout; elements it doesn't mention keep their place. Returns how many it moved. */
	public static int apply(JsonObject layout) {
		int[] count = {0};
		// a layout can't bring back what the server forbids
		com.stellarclient.data.ServerRules.whileLoading(() -> count[0] = place(layout), false);
		StellarConfig.save();
		return count[0];
	}

	private static int place(JsonObject layout) {
		int count = 0;
		for (HudModule m : StellarHud.MODULES) {
			if (!layout.has(m.id()) || !layout.get(m.id()).isJsonObject()) continue;
			JsonObject e = layout.getAsJsonObject(m.id());
			if (e.has("enabled")) m.setEnabledQuietly(e.get("enabled").getAsBoolean());
			if (e.has("x")) m.x = Math.max(0, e.get("x").getAsInt());
			if (e.has("y")) m.y = Math.max(0, e.get("y").getAsInt());
			if (e.has("right")) m.anchorRight = e.get("right").getAsBoolean();
			if (e.has("bottom")) m.anchorBottom = e.get("bottom").getAsBoolean();
			if (e.has("scale")) m.scale.set(e.get("scale").getAsDouble());
			if (e.has("locked")) m.locked.set(e.get("locked").getAsBoolean());
			count++;
		}
		return count;
	}

	// ---------- named layouts ----------

	private static Path file(String name) {
		return DIR.resolve(name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "_") + ".json");
	}

	public static boolean save(String name) {
		try {
			Files.createDirectories(DIR);
			try (Writer w = Files.newBufferedWriter(file(name))) {
				GSON.toJson(capture(), w);
			}
			return true;
		} catch (IOException e) {
			StellarClient.LOGGER.warn("Couldn't save HUD layout {}", name, e);
			return false;
		}
	}

	/** Loads a named layout; -1 if there is no such layout. */
	public static int load(String name) {
		Path f = file(name);
		if (!Files.exists(f)) return -1;
		try (Reader r = Files.newBufferedReader(f)) {
			JsonObject layout = GSON.fromJson(r, JsonObject.class);
			return layout == null ? -1 : apply(layout);
		} catch (IOException | RuntimeException e) {
			StellarClient.LOGGER.warn("Couldn't read HUD layout {}", name, e);
			return -1;
		}
	}

	public static List<String> names() {
		List<String> names = new ArrayList<>();
		if (!Files.isDirectory(DIR)) return names;
		try (Stream<Path> files = Files.list(DIR)) {
			files.map(p -> p.getFileName().toString())
				.filter(n -> n.endsWith(".json") && !n.startsWith(RESOLUTION_PREFIX))
				.map(n -> n.substring(0, n.length() - 5))
				.sorted()
				.forEach(names::add);
		} catch (IOException ignored) {
		}
		return names;
	}

	public static boolean delete(String name) {
		try {
			return Files.deleteIfExists(file(name));
		} catch (IOException e) {
			return false;
		}
	}

	// ---------- share codes ----------

	public static String exportCode() {
		return CODE_PREFIX + Base64.getUrlEncoder().withoutPadding()
			.encodeToString(new Gson().toJson(capture()).getBytes(StandardCharsets.UTF_8));
	}

	/** Applies a share code; -1 if it isn't one. */
	public static int importCode(String code) {
		code = code.trim();
		if (!code.startsWith(CODE_PREFIX)) return -1;
		try {
			String json = new String(Base64.getUrlDecoder().decode(code.substring(CODE_PREFIX.length())), StandardCharsets.UTF_8);
			JsonObject layout = new Gson().fromJson(json, JsonObject.class);
			return layout == null ? -1 : apply(layout);
		} catch (RuntimeException e) {
			return -1;
		}
	}

	// ---------- per-resolution layouts ----------

	private static String sizeKey(Minecraft mc) {
		return RESOLUTION_PREFIX + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight();
	}

	/** Keeps the current size's layout file up to date (after an edit). */
	public static void rememberForSize(Minecraft mc) {
		if (!StellarConfig.perResolutionLayouts) return;
		currentSize = sizeKey(mc);
		save(currentSize);
	}

	private static void tick(Minecraft mc) {
		if (!StellarConfig.perResolutionLayouts) {
			currentSize = null;
			return;
		}
		String size = sizeKey(mc);
		if (size.equals(currentSize)) return;
		if (currentSize != null) save(currentSize); // what the old size looked like
		currentSize = size;
		if (load(size) < 0) save(size); // first time at this size: start from the current layout
	}

	// ---------- commands ----------

	private static void say(String text, ChatFormatting color) {
		Notifications.chat(Component.literal(text).withStyle(color));
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(HudLayouts::tick);
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(literal("stellar")
			.then(literal("hud")
				.then(literal("save").then(argument("name", StringArgumentType.word()).executes(c -> {
					String name = StringArgumentType.getString(c, "name");
					if (save(name)) say("Saved HUD layout \"" + name + "\".", ChatFormatting.GREEN);
					else say("Couldn't save the layout.", ChatFormatting.RED);
					return 1;
				})))
				.then(literal("load").then(argument("name", StringArgumentType.word())
					.suggests((c, b) -> {
						names().forEach(b::suggest);
						return b.buildFuture();
					})
					.executes(c -> {
						String name = StringArgumentType.getString(c, "name");
						int n = load(name);
						if (n < 0) say("No HUD layout called \"" + name + "\". See /stellar hud list.", ChatFormatting.RED);
						else say("Loaded HUD layout \"" + name + "\".", ChatFormatting.GREEN);
						return 1;
					})))
				.then(literal("delete").then(argument("name", StringArgumentType.word()).executes(c -> {
					String name = StringArgumentType.getString(c, "name");
					say(delete(name) ? "Deleted \"" + name + "\"." : "No HUD layout called \"" + name + "\".", ChatFormatting.GRAY);
					return 1;
				})))
				.then(literal("list").executes(c -> {
					List<String> names = names();
					say(names.isEmpty() ? "No saved HUD layouts. Save one with /stellar hud save <name>." : "HUD layouts: " + String.join(", ", names),
						ChatFormatting.GRAY);
					return 1;
				}))
				.then(literal("export").executes(c -> {
					String code = exportCode();
					Minecraft.getInstance().keyboardHandler.setClipboard(code);
					Notifications.chat(Component.literal("Layout code copied to your clipboard. ").withStyle(ChatFormatting.GREEN)
						.append(Component.literal("[Copy again]").withStyle(s -> s.withColor(ChatFormatting.AQUA)
							.withClickEvent(new ClickEvent.CopyToClipboard(code))
							.withHoverEvent(new HoverEvent.ShowText(Component.literal("Share it; others load it with /stellar hud import"))))));
					return 1;
				}))
				.then(literal("import").then(argument("code", StringArgumentType.greedyString()).executes(c -> {
					int n = importCode(StringArgumentType.getString(c, "code"));
					if (n < 0) say("That isn't a Stellar HUD layout code.", ChatFormatting.RED);
					else say("Imported a layout for " + n + " elements.", ChatFormatting.GREEN);
					return 1;
				})))
				.then(literal("per-resolution").executes(c -> {
					StellarConfig.perResolutionLayouts = !StellarConfig.perResolutionLayouts;
					StellarConfig.save();
					if (StellarConfig.perResolutionLayouts) rememberForSize(Minecraft.getInstance());
					say("Per-resolution layouts " + (StellarConfig.perResolutionLayouts ? "on: each window size keeps its own layout." : "off."),
						ChatFormatting.GRAY);
					return 1;
				})))));
	}
}
