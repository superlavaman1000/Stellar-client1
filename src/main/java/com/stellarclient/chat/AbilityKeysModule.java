package com.stellarclient.chat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.data.ServerRules;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.setting.Setting;
import com.stellarclient.social.Notifications;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;

/**
 * Ability Keys: bind a key (or a key with Ctrl, Shift or Alt) to server commands, like /ability 1, /spell fire
 * or /kit pvp. Each key has a mode: send its command, cycle through its commands one press at a time, send all
 * of them in order (a short wait between each), or type the first one into the chat box to finish yourself.
 * Commands may use %x% %y% %z% (where you stand), %name% (you) and %target% (the player you look at).
 *
 * A press counts once (holding never repeats), each key has a short cooldown, and servers whose rules forbid
 * hotkey messages (Auto Text) switch this off too.
 */
public class AbilityKeysModule extends Module {
	/** The most keys you can have, and commands per key. */
	public static final int MAX_KEYS = 30, MAX_COMMANDS = 5;
	public static final List<String> MODIFIERS = List.of("None", "Ctrl", "Shift", "Alt");
	public static final List<String> MODES = List.of("Send", "Cycle", "Send all", "Type");

	public final NumberSetting cooldown = add(new NumberSetting("cooldown", "Cooldown per key", 0.5, 0.25, 5, 0.25, "s"));
	public final NumberSetting delay = add(new NumberSetting("delay", "Wait between commands (Send all)", 0.5, 0.25, 3, 0.25, "s"));
	public final Keys keys = add(new Keys());

	/** Commands waiting to be sent by "Send all" keys: one line each, with when it may go. */
	private final Deque<Queued> queue = new ArrayDeque<>();
	private ClientLevel lastLevel;

	private record Queued(String line, long at) {
	}

	public AbilityKeysModule() {
		super("ability_keys", "Ability Keys", "Bind keys to server commands like /ability 1: one command, a cycle of them, "
			+ "several in a row, or typed into chat for you to finish. Works with Ctrl, Shift and Alt combos.", Category.CHAT, false);
	}

	@Override
	public Screen screen(Screen parent) {
		return new AbilityKeysScreen(parent);
	}

	public long cooldownMs() {
		return Math.max(250, Math.round(cooldown.get() * 1000));
	}

	public long delayMs() {
		return Math.max(250, Math.round(delay.get() * 1000));
	}

	/** Allowed here: on, and the server's rules don't forbid hotkey messages. */
	public boolean allowed() {
		return enabled && ServerRules.allows(id()) && ServerRules.allows("auto_text");
	}

	@Override
	protected void onDisable() {
		queue.clear();
	}

	@Override
	public void tick(Minecraft mc) {
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			queue.clear();
		}
		boolean allowed = allowed() && mc.player != null && mc.gui.screen() == null;
		long now = System.currentTimeMillis();
		// Presses: a new press only, never key repeat. A key with Ctrl, Shift or Alt wins over the same key alone.
		List<Key> pressed = new ArrayList<>();
		for (Key k : keys.get()) {
			if (k.unbound()) continue;
			KeyMapping m = k.mapping();
			boolean clicked = false;
			while (m.consumeClick()) clicked = true;
			boolean down = m.isDown();
			boolean fresh = (clicked || down) && !k.wasDown;
			k.wasDown = down;
			if (fresh) pressed.add(k);
		}
		if (allowed && !pressed.isEmpty()) {
			boolean comboHeld = false;
			for (Key k : pressed) if (!k.modifier.equals("None") && modifierDown(mc, k.modifier)) comboHeld = true;
			for (Key k : pressed) {
				boolean plain = k.modifier.equals("None");
				if (plain ? comboHeld : !modifierDown(mc, k.modifier)) continue;
				if (now - k.lastUsed < cooldownMs()) continue;
				if (use(mc, k, now)) k.lastUsed = now;
			}
		}
		if (!allowed) {
			queue.clear();
			return;
		}
		while (!queue.isEmpty() && queue.peekFirst().at <= now) ChatMacros.send(mc, queue.pollFirst().line);
	}

	/** Runs one key. False when nothing was sent (no commands, no target to fill in). */
	private boolean use(Minecraft mc, Key k, long now) {
		List<String> lines = k.commands();
		if (lines.isEmpty()) return false;
		switch (k.mode) {
			case "Cycle" -> {
				int i = Math.floorMod(k.next, lines.size());
				String line = fill(mc, lines.get(i));
				if (line == null || !ChatMacros.send(mc, line)) return false;
				k.next = i + 1;
				return true;
			}
			case "Send all" -> {
				List<String> filled = new ArrayList<>();
				for (String l : lines) {
					String f = fill(mc, l);
					if (f == null) return false;
					filled.add(f);
				}
				if (!ChatMacros.send(mc, filled.getFirst())) return false;
				long at = now;
				for (int i = 1; i < filled.size(); i++) queue.add(new Queued(filled.get(i), at += delayMs()));
				return true;
			}
			case "Type" -> {
				String line = fill(mc, lines.getFirst());
				if (line == null) return false;
				//? if >=1.21.9 {
				mc.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen(line, false));
				//?} else
				/*mc.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen(line));*/
				return true;
			}
			default -> {
				String line = fill(mc, lines.getFirst());
				return line != null && ChatMacros.send(mc, line);
			}
		}
	}

	/** The command with its placeholders filled in, or null when it needs a target and you aren't looking at one. */
	static String fill(Minecraft mc, String line) {
		if (mc.player == null) return null;
		String out = line.replace("%x%", Integer.toString(mc.player.getBlockX()))
			.replace("%y%", Integer.toString(mc.player.getBlockY()))
			.replace("%z%", Integer.toString(mc.player.getBlockZ()))
			.replace("%name%", mc.player.getName().getString());
		if (out.contains("%target%")) {
			if (!(mc.crosshairPickEntity instanceof Player target)) {
				Notifications.toast("Ability Keys", "Look at a player first: this command needs a target.", 0xFFF87171);
				return null;
			}
			out = out.replace("%target%", target.getName().getString());
		}
		return out;
	}

	/** Hidden key mappings on left and right Ctrl, Shift and Alt, so held modifiers read the same as the keys. */
	private static KeyMapping[] mods;

	private static boolean modifierDown(Minecraft mc, String modifier) {
		if (mods == null) {
			int[] codes = {InputConstants.KEY_LCONTROL, InputConstants.KEY_RCONTROL, InputConstants.KEY_LSHIFT, InputConstants.KEY_RSHIFT,
				InputConstants.KEY_LALT, InputConstants.KEY_RALT};
			KeyMapping[] m = new KeyMapping[codes.length];
			for (int i = 0; i < codes.length; i++) {
				m[i] = new KeyMapping("stellar.ability_keys.modifier." + i, com.stellarclient.compat.Keys.KEYBOARD, codes[i], Keybinds.MODULES);
			}
			KeyMapping.resetMapping();
			mods = m;
		}
		return switch (modifier) {
			case "Ctrl" -> mods[0].isDown() || mods[1].isDown();
			case "Shift" -> mods[2].isDown() || mods[3].isDown();
			case "Alt" -> mods[4].isDown() || mods[5].isDown();
			default -> true;
		};
	}

	/** One key: what to press and the commands it sends. */
	public static final class Key {
		private static int ids;
		private String key = InputConstants.UNKNOWN.getName();
		public String modifier = "None";
		public String mode = "Send";
		/** The commands, separated by ";". */
		public String text = "";
		private KeyMapping mapping;
		private boolean wasDown;
		private long lastUsed;
		/** The next command a "Cycle" key sends. */
		private int next;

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

		/** The key as shown: "R", "Ctrl + R". */
		public String label() {
			if (unbound()) return "Not bound";
			String k = key().getDisplayName().getString();
			return modifier.equals("None") ? k : modifier + " + " + k;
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
		}

		public void setText(String t) {
			text = clean(t);
			next = 0;
		}

		/** The commands to send, in order (at most {@link #MAX_COMMANDS}). */
		public List<String> commands() {
			List<String> out = new ArrayList<>();
			for (String part : text.split(";")) {
				String line = ChatMacros.clean(part);
				if (!line.isEmpty() && !line.equals("/")) out.add(line);
				if (out.size() >= MAX_COMMANDS) break;
			}
			return out;
		}

		/** A Minecraft key mapping (so keyboard keys and mouse buttons both work), kept out of Controls. */
		public KeyMapping mapping() {
			if (mapping == null) {
				mapping = new KeyMapping("stellar.ability_keys." + ++ids, com.stellarclient.compat.Keys.KEYBOARD, InputConstants.UNKNOWN.getValue(), Keybinds.MODULES);
				mapping.setKey(key());
				KeyMapping.resetMapping();
			}
			return mapping;
		}

		void dispose() {
			if (mapping == null) return;
			mapping.setKey(InputConstants.UNKNOWN);
			KeyMapping.resetMapping();
			mapping = null;
		}
	}

	/** The commands as saved: each one cleaned, joined with "; ". */
	static String clean(String text) {
		if (text == null) return "";
		String one = text.replaceAll("[\\r\\n\\u0000-\\u001f\\u007f\\u00a7]", " ");
		List<String> parts = new ArrayList<>();
		for (String p : one.split(";")) {
			String t = p.trim();
			if (!t.isEmpty()) parts.add(t.length() > ChatMacros.MAX_LENGTH ? t.substring(0, ChatMacros.MAX_LENGTH) : t);
		}
		return String.join("; ", parts.subList(0, Math.min(parts.size(), MAX_COMMANDS)));
	}

	/** The keys, saved with the module as [{key, modifier, mode, text}, ...]. */
	public static final class Keys extends Setting<List<Key>> {
		Keys() {
			super("keys", "Ability keys", new ArrayList<>());
		}

		@Override
		public void set(List<Key> list) {
			for (Key old : value) if (!list.contains(old)) old.dispose();
			value = new ArrayList<>(list);
		}

		@Override
		public void reset() {
			set(new ArrayList<>());
		}

		public Key add() {
			Key k = new Key();
			value.add(k);
			return k;
		}

		public void remove(Key k) {
			if (value.remove(k)) k.dispose();
		}

		@Override
		public JsonElement toJson() {
			JsonArray a = new JsonArray();
			for (Key k : value) {
				JsonObject o = new JsonObject();
				o.addProperty("key", k.key);
				o.addProperty("modifier", k.modifier);
				o.addProperty("mode", k.mode);
				o.addProperty("text", k.text);
				a.add(o);
			}
			return a;
		}

		@Override
		public void fromJson(JsonElement json) {
			if (!json.isJsonArray()) return;
			List<Key> list = new ArrayList<>();
			for (JsonElement el : json.getAsJsonArray()) {
				if (!el.isJsonObject() || list.size() >= MAX_KEYS) continue;
				JsonObject o = el.getAsJsonObject();
				Key k = new Key();
				if (o.has("key")) k.key = o.get("key").getAsString();
				if (o.has("modifier") && MODIFIERS.contains(o.get("modifier").getAsString())) k.modifier = o.get("modifier").getAsString();
				if (o.has("mode") && MODES.contains(o.get("mode").getAsString())) k.mode = o.get("mode").getAsString();
				if (o.has("text")) k.text = clean(o.get("text").getAsString());
				list.add(k);
			}
			set(list);
		}
	}

	// ---------- read by tests ----------

	/** Commands waiting to go (Send all). */
	public List<String> queued() {
		return Arrays.asList(queue.stream().map(Queued::line).toArray(String[]::new));
	}
}
