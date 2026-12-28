package com.stellarclient.inventory;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.stellarclient.StellarClient;
import com.stellarclient.input.Keybinds;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Kits: your whole inventory (hotbar, backpack, armor and offhand) saved under a name, to load again later.
 *
 * Loading only ever uses what the game itself allows. In creative mode each slot is set the way the creative
 * inventory and vanilla's saved hotbars set it (one creative-slot packet per changed slot, which a server only
 * accepts from a creative player). In a singleplayer world with cheats on, your own world's server sets the
 * items, as {@code /item replace} would. Anywhere else nothing is sent and you are told kits are creative only.
 *
 * Kits live in config/stellar/kits.json. Items are kept as the game's own item JSON and only turned back into
 * items when a kit is loaded, with the registries of the world you are in.
 */
public final class Kits {
	public static final int MAX_KITS = 30;
	public static final int MAX_NAME = 24;
	/** Inventory slots a kit holds: hotbar 0-8, backpack 9-35, feet, legs, chest and head 36-39, offhand 40. */
	public static final int SLOTS = 41;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("kits.json");
	private static final List<Kit> KITS = new ArrayList<>();
	private static boolean loaded;
	private static boolean dirty;

	private Kits() {
	}

	/** What happened when a kit was saved or loaded, as a title and a line for a toast. */
	public record Result(boolean ok, String title, String message) {
	}

	/** One saved inventory. */
	public static final class Kit {
		private static int ids;
		public String name;
		private String key = InputConstants.UNKNOWN.getName();
		/** Slot to the item's JSON; empty slots are left out. */
		private final Map<Integer, JsonElement> items = new TreeMap<>();
		private KeyMapping mapping;
		boolean wasDown;
		private ItemStack icon;
		private Object iconRegistries;

		Kit(String name) {
			this.name = name;
		}

		/** How many slots hold something. */
		public int size() {
			return items.size();
		}

		public InputConstants.Key key() {
			try {
				return InputConstants.getKey(key);
			} catch (RuntimeException e) {
				return InputConstants.UNKNOWN;
			}
		}

		public boolean unbound() {
			return key().equals(InputConstants.UNKNOWN);
		}

		/** The bound key as the game names it ("G", "Button 4"), or null when the kit has no key. */
		public String keyLabel() {
			return unbound() ? null : mapping().getTranslatedKeyMessage().getString();
		}

		public void setKey(InputConstants.Key k) {
			key = k.getName();
			mapping().setKey(k);
			KeyMapping.resetMapping();
			mapping.setDown(false);
			while (mapping.consumeClick()) {
				// drop presses counted under the old key
			}
			wasDown = false;
			Kits.save();
		}

		/** A Minecraft key mapping (so keyboard keys and mouse buttons both work), kept out of Controls. */
		public KeyMapping mapping() {
			if (mapping == null) {
				mapping = new KeyMapping("stellar.kit." + ++ids, com.stellarclient.compat.Keys.KEYBOARD, InputConstants.UNKNOWN.getValue(), Keybinds.MODULES);
				mapping.setKey(key());
				KeyMapping.resetMapping();
			}
			return mapping;
		}

		/** Unbinds the mapping of a deleted kit so it never fires again. */
		void dispose() {
			if (mapping == null) return;
			mapping.setKey(InputConstants.UNKNOWN);
			KeyMapping.resetMapping();
			mapping = null;
		}

		/** The item that stands for this kit in the list: the first one on its hotbar (or anywhere), or empty. */
		public ItemStack icon(Minecraft mc) {
			if (mc.level == null) return ItemStack.EMPTY;
			HolderLookup.Provider registries = mc.level.registryAccess();
			if (icon == null || iconRegistries != registries) {
				icon = ItemStack.EMPTY;
				iconRegistries = registries;
				DynamicOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
				for (JsonElement el : items.values()) {
					ItemStack s = decode(ops, el);
					if (!s.isEmpty()) {
						icon = s;
						break;
					}
				}
			}
			return icon;
		}

		/** Replaces this kit's items with the player's inventory. */
		void capture(LocalPlayer player) {
			items.clear();
			icon = null;
			DynamicOps<JsonElement> ops = player.registryAccess().createSerializationContext(JsonOps.INSTANCE);
			Inventory inv = player.getInventory();
			for (int i = 0; i < SLOTS; i++) {
				ItemStack s = inv.getItem(i);
				if (s.isEmpty()) continue;
				int slot = i;
				ItemStack.CODEC.encodeStart(ops, s).result().ifPresent(el -> items.put(slot, el));
			}
		}

		/** The slots as JSON, for another thread to decode. */
		Map<Integer, JsonElement> copyItems() {
			Map<Integer, JsonElement> copy = new TreeMap<>();
			items.forEach((slot, el) -> copy.put(slot, el.deepCopy()));
			return copy;
		}
	}

	private static ItemStack decode(DynamicOps<JsonElement> ops, JsonElement el) {
		if (el == null) return ItemStack.EMPTY;
		try {
			return ItemStack.CODEC.parse(ops, el).result().orElse(ItemStack.EMPTY);
		} catch (RuntimeException e) {
			return ItemStack.EMPTY;
		}
	}

	// ---------- the list ----------

	public static List<Kit> list() {
		load();
		return Collections.unmodifiableList(KITS);
	}

	public static Kit byName(String name) {
		for (Kit k : list()) if (k.name.equalsIgnoreCase(name)) return k;
		return null;
	}

	/** A kit name as it is kept: one line, trimmed, at most {@link #MAX_NAME} characters. */
	public static String clean(String name) {
		if (name == null) return "";
		String one = name.replaceAll("[\\r\\n\\u0000-\\u001f\\u007f\\u00a7]", " ").trim();
		return one.length() > MAX_NAME ? one.substring(0, MAX_NAME).trim() : one;
	}

	/** "Kit 1", "Kit 2", ...: the first one not taken. */
	public static String freeName() {
		for (int i = 1; ; i++) {
			String name = "Kit " + i;
			if (byName(name) == null) return name;
		}
	}

	public static void rename(Kit kit, String name) {
		String clean = clean(name);
		if (clean.isEmpty() || clean.equals(kit.name)) return;
		kit.name = clean;
		dirty = true;
	}

	public static void delete(Kit kit) {
		load();
		if (!KITS.remove(kit)) return;
		kit.dispose();
		save();
	}

	// ---------- saving your inventory ----------

	/** Saves the player's inventory as a new kit. */
	public static Result saveCurrent(Minecraft mc, String name) {
		load();
		if (mc.player == null) return new Result(false, "Join a world first", "A kit is saved from the inventory you have in a world.");
		if (KITS.size() >= MAX_KITS) return new Result(false, "That's the limit", MAX_KITS + " kits at most. Delete one first.");
		String clean = clean(name);
		Kit kit = new Kit(clean.isEmpty() ? freeName() : clean);
		kit.capture(mc.player);
		if (kit.size() == 0) return new Result(false, "Nothing to save", "Your inventory is empty.");
		KITS.add(kit);
		save();
		return new Result(true, "Kit saved", kit.name + ": " + items(kit.size()) + ".");
	}

	/** Replaces a kit's items with the player's inventory. */
	public static Result overwrite(Minecraft mc, Kit kit) {
		if (mc.player == null) return new Result(false, "Join a world first", "A kit is saved from the inventory you have in a world.");
		if (mc.player.getInventory().isEmpty()) return new Result(false, "Nothing to save", "Your inventory is empty.");
		kit.capture(mc.player);
		save();
		return new Result(true, "Kit updated", kit.name + ": " + items(kit.size()) + ".");
	}

	private static String items(int n) {
		return n + (n == 1 ? " item" : " items");
	}

	// ---------- loading a kit ----------

	/** How a kit can be loaded right now. */
	public enum Access {
		/** Not in a world. */
		NONE,
		/** Creative mode: the creative inventory's own way of setting a slot. */
		CREATIVE,
		/** Your own singleplayer world with cheats on. */
		CHEATS,
		/** Survival or adventure where commands aren't yours to use: kits don't load. */
		DENIED
	}

	public static Access access(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.gameMode == null) return Access.NONE;
		if (p.hasInfiniteMaterials()) return Access.CREATIVE;
		IntegratedServer server = mc.getSingleplayerServer();
		if (server != null) {
			ServerPlayer sp = server.getPlayerList().getPlayer(p.getUUID());
			//? if >=1.21.9
			if (sp != null && server.getPlayerList().isOp(sp.nameAndId())) return Access.CHEATS;
			//? else
			//if (sp != null && server.getPlayerList().isOp(sp.getGameProfile())) return Access.CHEATS;
		}
		return Access.DENIED;
	}

	/** The inventory-menu slot for an inventory slot (what a creative-slot packet names). */
	static int menuSlot(int slot) {
		if (slot < 9) return 36 + slot; // hotbar
		if (slot < 36) return slot; // backpack
		if (slot < 40) return 8 - (slot - 36); // feet 36 -> 8 ... head 39 -> 5
		return 45; // offhand
	}

	/** Loads a kit over your inventory, where that is allowed. */
	public static Result apply(Minecraft mc, Kit kit) {
		Access access = access(mc);
		if (access == Access.NONE) return new Result(false, "Join a world first", "Kits load into the inventory you have in a world.");
		if (access == Access.DENIED) {
			return new Result(false, "Creative mode only", "Kits load in creative mode, or in a singleplayer world with cheats on.");
		}
		LocalPlayer p = mc.player;
		DynamicOps<JsonElement> ops = p.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		ItemStack[] stacks = new ItemStack[SLOTS];
		int unreadable = 0;
		for (int i = 0; i < SLOTS; i++) {
			JsonElement el = kit.items.get(i);
			stacks[i] = decode(ops, el);
			if (el != null && stacks[i].isEmpty()) unreadable++;
		}
		if (access == Access.CREATIVE) {
			if (p.containerMenu != p.inventoryMenu) return new Result(false, "Close the container first", "A kit loads into your own inventory.");
			Inventory inv = p.getInventory();
			for (int i = 0; i < SLOTS; i++) {
				if (ItemStack.matches(inv.getItem(i), stacks[i])) continue;
				// Exactly what vanilla's saved hotbars do for each slot.
				inv.setItem(i, stacks[i]);
				mc.gameMode.handleCreativeModeItemAdd(stacks[i], menuSlot(i));
			}
			p.inventoryMenu.broadcastChanges();
		} else {
			IntegratedServer server = mc.getSingleplayerServer();
			ServerPlayer sp = server.getPlayerList().getPlayer(p.getUUID());
			Map<Integer, JsonElement> items = kit.copyItems();
			// Your own world sets the items, with its own registries (like /item replace would).
			server.execute(() -> {
				DynamicOps<JsonElement> serverOps = sp.registryAccess().createSerializationContext(JsonOps.INSTANCE);
				Inventory inv = sp.getInventory();
				for (int i = 0; i < SLOTS; i++) inv.setItem(i, decode(serverOps, items.get(i)));
				sp.inventoryMenu.broadcastChanges();
			});
		}
		String note = unreadable == 0 ? "" : " " + items(unreadable) + " couldn't be read in this world.";
		return new Result(true, "Kit loaded", kit.name + "." + note);
	}

	// ---------- the file ----------

	private static void load() {
		if (loaded) return;
		loaded = true;
		if (!Files.exists(FILE)) return;
		try (Reader reader = Files.newBufferedReader(FILE)) {
			JsonObject root = GSON.fromJson(reader, JsonObject.class);
			if (root == null || !root.has("kits")) return;
			for (JsonElement el : root.getAsJsonArray("kits")) {
				if (!el.isJsonObject() || KITS.size() >= MAX_KITS) continue;
				JsonObject o = el.getAsJsonObject();
				Kit kit = new Kit(clean(o.has("name") ? o.get("name").getAsString() : ""));
				if (kit.name.isEmpty()) kit.name = freeName();
				if (o.has("key")) kit.key = o.get("key").getAsString();
				if (o.has("items") && o.get("items").isJsonObject()) {
					for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("items").entrySet()) {
						try {
							int slot = Integer.parseInt(e.getKey());
							if (slot >= 0 && slot < SLOTS && e.getValue().isJsonObject()) kit.items.put(slot, e.getValue());
						} catch (NumberFormatException ignored) {
							// not a slot
						}
					}
				}
				KITS.add(kit);
				kit.mapping(); // so its key works from the start
			}
		} catch (Exception e) {
			StellarClient.LOGGER.error("Could not read {}", FILE, e);
		}
	}

	/** Writes the kits if a rename is waiting to be saved. */
	public static void flush() {
		if (dirty) save();
	}

	public static void save() {
		load();
		dirty = false;
		JsonArray kits = new JsonArray();
		for (Kit kit : KITS) {
			JsonObject o = new JsonObject();
			o.addProperty("name", kit.name);
			o.addProperty("key", kit.key);
			JsonObject items = new JsonObject();
			kit.items.forEach((slot, el) -> items.add(Integer.toString(slot), el));
			o.add("items", items);
			kits.add(o);
		}
		JsonObject root = new JsonObject();
		root.addProperty("version", 1);
		root.add("kits", kits);
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer writer = Files.newBufferedWriter(FILE)) {
				GSON.toJson(root, writer);
			}
		} catch (IOException e) {
			StellarClient.LOGGER.error("Could not save {}", FILE, e);
		}
	}

	/** For the game test: forget every kit (and the file). */
	public static void testClear() {
		load();
		for (Kit k : KITS) k.dispose();
		KITS.clear();
		save();
	}
}
