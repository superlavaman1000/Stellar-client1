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
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Auto Text hotkeys: each entry binds one key to one chat message or command ("/rq", "gg", "/duel").
 * A press sends that one message, once: holding the key never repeats it, nothing is ever chained, and each
 * key has a cooldown. Servers whose rules forbid it switch it off (module id {@code auto_text}).
 */
public class AutoTextModule extends Module {
	/** The most hotkeys you can have. */
	public static final int MAX_ENTRIES = 20;

	public final NumberSetting cooldown = add(new NumberSetting("cooldown", "Cooldown per key", 1, 1, 10, 0.5, "s"));
	public final Entries entries = add(new Entries());

	public AutoTextModule() {
		super("auto_text", "Auto Text", "Keys that send one chat message or command each, like /rq, gg or /duel. One message per press, never repeated, with a cooldown.",
			Category.CHAT, false);
	}

	@Override
	public Screen screen(Screen parent) {
		return new AutoTextScreen(parent);
	}

	/** The cooldown as "1s" or "1.5s". */
	public String cooldownLabel() {
		double v = cooldown.get();
		return (v == Math.rint(v) ? Long.toString(Math.round(v)) : Double.toString(v)) + "s";
	}

	public long cooldownMs() {
		return Math.max(1000, Math.round(cooldown.get() * 1000));
	}

	@Override
	public void tick(Minecraft mc) {
		boolean allowed = enabled && ServerRules.allows(id()) && mc.player != null && mc.gui.screen() == null;
		long now = System.currentTimeMillis();
		for (Entry e : entries.get()) {
			if (e.unbound()) continue;
			KeyMapping k = e.mapping();
			boolean clicked = false;
			while (k.consumeClick()) clicked = true;
			boolean down = k.isDown();
			// A new press only: key-repeat clicks while it is held don't count.
			boolean fresh = (clicked || down) && !e.wasDown;
			e.wasDown = down;
			if (!fresh || !allowed || now - e.lastSent < cooldownMs()) continue;
			if (ChatMacros.send(mc, e.text)) e.lastSent = now;
		}
	}

	/** One hotkey: a key and the message it sends. */
	public static final class Entry {
		private static int ids;
		private String key = InputConstants.UNKNOWN.getName();
		public String text = "";
		private KeyMapping mapping;
		private boolean wasDown;
		private long lastSent;

		public Entry() {
		}

		public Entry(InputConstants.Key key, String text) {
			this.key = key.getName();
			this.text = text;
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

		/** A Minecraft key mapping (so keyboard keys and mouse buttons both work), kept out of Controls. */
		public KeyMapping mapping() {
			if (mapping == null) {
				mapping = new KeyMapping("stellar.auto_text." + ++ids, com.stellarclient.compat.Keys.KEYBOARD, InputConstants.UNKNOWN.getValue(), Keybinds.MODULES);
				mapping.setKey(key());
				KeyMapping.resetMapping();
			}
			return mapping;
		}

		/** Unbinds the mapping of a removed entry so it never fires again. */
		void dispose() {
			if (mapping == null) return;
			mapping.setKey(InputConstants.UNKNOWN);
			KeyMapping.resetMapping();
			mapping = null;
		}
	}

	/** The hotkeys, saved with the module as [{key, text}, ...]. */
	public static final class Entries extends Setting<List<Entry>> {
		Entries() {
			super("entries", "Hotkeys", new ArrayList<>());
		}

		@Override
		public void set(List<Entry> list) {
			for (Entry old : value) if (!list.contains(old)) old.dispose();
			value = new ArrayList<>(list);
		}

		@Override
		public void reset() {
			set(new ArrayList<>());
		}

		public Entry add(InputConstants.Key key, String text) {
			Entry e = new Entry(key, text);
			value.add(e);
			return e;
		}

		public void remove(Entry e) {
			if (value.remove(e)) e.dispose();
		}

		@Override
		public JsonElement toJson() {
			JsonArray a = new JsonArray();
			for (Entry e : value) {
				JsonObject o = new JsonObject();
				o.addProperty("key", e.key);
				o.addProperty("text", e.text);
				a.add(o);
			}
			return a;
		}

		@Override
		public void fromJson(JsonElement json) {
			if (!json.isJsonArray()) return;
			List<Entry> list = new ArrayList<>();
			for (JsonElement el : json.getAsJsonArray()) {
				if (!el.isJsonObject() || list.size() >= MAX_ENTRIES) continue;
				JsonObject o = el.getAsJsonObject();
				Entry e = new Entry();
				if (o.has("key")) e.key = o.get("key").getAsString();
				if (o.has("text")) e.text = ChatMacros.clean(o.get("text").getAsString());
				list.add(e);
			}
			set(list);
		}
	}
}
