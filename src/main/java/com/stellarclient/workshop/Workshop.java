package com.stellarclient.workshop;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.hud.HudModule;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.social.Notifications;
import com.stellarclient.social.SocialClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Stellar Workshop on the client: what's listed, and sharing or installing items. */
public final class Workshop {
	/** What can be shared, and which modules each kind may change when installed. */
	public enum Kind {
		HUD("hud", "HUD layouts"),
		CROSSHAIR("crosshair", "Crosshairs"),
		THEME("theme", "Themes"),
		CONFIG("config", "Configs");

		public final String id;
		public final String displayName;

		Kind(String id, String displayName) {
			this.id = id;
			this.displayName = displayName;
		}

		static Kind byId(String id) {
			for (Kind k : values()) if (k.id.equals(id)) return k;
			return null;
		}

		/** Modules an item of this kind may touch. Configs never change social or streamer privacy settings. */
		boolean allows(Module m) {
			return switch (this) {
				case HUD -> m instanceof HudModule;
				case CROSSHAIR -> m == Modules.CROSSHAIR;
				case THEME -> m == Modules.SETTINGS;
				case CONFIG -> m != Modules.SOCIAL && m != Modules.STREAMER && m != Modules.SYNC && m != Modules.STATISTICS;
			};
		}
	}

	public record Item(String id, Kind kind, String name, String description, String author, boolean mine,
		int downloads, int likes, boolean liked) {
	}

	public static List<Item> items = List.of();
	public static boolean loading;
	public static String status = "";
	private static final Set<String> INSTALLING = new java.util.HashSet<>();

	private Workshop() {
	}

	public static void list(Kind kind, boolean newest, String query, boolean mine) {
		if (!SocialClient.online()) return;
		loading = true;
		SocialClient.send("workshop_list", "kind", kind.id, "sort", newest ? "new" : "popular", "query", query, "mine", mine ? "true" : null);
	}

	/** Shares your current setup of this kind. */
	public static void publish(Kind kind, String name, String description) {
		if (!SocialClient.online()) return;
		JsonObject all = StellarConfig.modulesToJson();
		JsonObject modules = new JsonObject();
		for (Module m : Modules.all()) {
			if (!kind.allows(m) || !all.has(m.id())) continue;
			JsonObject entry = all.getAsJsonObject(m.id()).deepCopy();
			entry.remove("keybind");
			entry.remove("favorite");
			if (kind == Kind.THEME || kind == Kind.CROSSHAIR) entry.remove("enabled");
			modules.add(m.id(), entry);
		}
		JsonObject data = new JsonObject();
		data.add("modules", modules);
		status = "Sharing…";
		SocialClient.send("workshop_publish", "kind", kind.id, "name", name, "description", description, "data", data);
	}

	public static void install(Item item) {
		if (!SocialClient.online()) return;
		INSTALLING.add(item.id());
		status = "Installing " + item.name() + "…";
		SocialClient.send("workshop_get", "id", item.id());
	}

	public static void like(Item item) {
		SocialClient.send("workshop_like", "id", item.id());
	}

	public static void delete(Item item) {
		SocialClient.send("workshop_delete", "id", item.id());
		items = items.stream().filter(i -> !i.id().equals(item.id())).toList();
	}

	// ---- replies from Stellar Social ----

	public static void onList(JsonArray array) {
		List<Item> out = new ArrayList<>();
		for (JsonElement e : array) {
			Item item = read(e.getAsJsonObject());
			if (item != null) out.add(item);
		}
		items = out;
		loading = false;
	}

	public static void onUpdated(JsonObject json) {
		Item updated = read(json);
		if (updated == null) return;
		items = items.stream().map(i -> i.id().equals(updated.id()) ? updated : i).toList();
	}

	public static void onPublished(JsonObject json) {
		Item item = read(json);
		if (item == null) return;
		status = "Shared " + item.name() + ".";
		Notifications.toast("Stellar Workshop", "Shared " + item.name() + ".", 0xFF4ADE80);
		List<Item> out = new ArrayList<>(items);
		out.add(0, item);
		items = out;
	}

	public static void onItem(JsonObject json) {
		Item item = read(json);
		if (item == null || !INSTALLING.remove(item.id())) return;
		JsonObject data = json.has("data") && json.get("data").isJsonObject() ? json.getAsJsonObject("data") : new JsonObject();
		apply(item.kind(), data);
		onUpdated(json);
		status = "Installed " + item.name() + ".";
		Notifications.toast("Stellar Workshop", "Installed " + item.name() + " by " + item.author() + ".", 0xFF4ADE80);
	}

	/** Applies only the modules this kind is allowed to change. */
	static void apply(Kind kind, JsonObject data) {
		if (!data.has("modules") || !data.get("modules").isJsonObject()) return;
		JsonObject incoming = data.getAsJsonObject("modules");
		JsonObject allowed = new JsonObject();
		for (Module m : Modules.all()) {
			if (kind.allows(m) && incoming.has(m.id()) && incoming.get(m.id()).isJsonObject()) {
				JsonObject entry = incoming.getAsJsonObject(m.id()).deepCopy();
				entry.remove("keybind");
				allowed.add(m.id(), entry);
			}
		}
		StellarConfig.applyModules(allowed);
		StellarConfig.save();
	}

	private static Item read(JsonObject o) {
		try {
			Kind kind = Kind.byId(o.get("kind").getAsString());
			if (kind == null) return null;
			String author = o.has("author") && o.get("author").isJsonObject() ? o.getAsJsonObject("author").get("name").getAsString() : "?";
			return new Item(o.get("id").getAsString(), kind, o.get("name").getAsString(),
				o.has("description") ? o.get("description").getAsString() : "", author,
				o.has("mine") && o.get("mine").getAsBoolean(), o.get("downloads").getAsInt(), o.get("likes").getAsInt(),
				o.has("liked") && o.get("liked").getAsBoolean());
		} catch (RuntimeException e) {
			return null;
		}
	}
}
