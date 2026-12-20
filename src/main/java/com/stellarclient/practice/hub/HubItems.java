package com.stellarclient.practice.hub;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;

/**
 * Items in the hub data: an ItemStack as its own codec writes it ({"id", "count", "components"}), each component
 * as that component's JSON. Reading one back builds it component by component with the running version's
 * codecs, after the version filter took out what that version lacks (items, enchantments, potions, banner
 * patterns, component types). A component that still doesn't decode is tried once more as a JSON string (text
 * components were strings before 1.21.5) and otherwise left off. Every removal is recorded.
 */
public final class HubItems {
	private HubItems() {
	}

	/** Something the target version doesn't have: where it was, what it was, the version it needs (or null). */
	public record Removed(String where, String what, String since) {
	}

	public static JsonElement write(ItemStack stack, HolderLookup.Provider registries) {
		//? if !=1.21.4 {
		JsonElement json = ItemStack.CODEC.encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), stack).getOrThrow();
		if (json.isJsonObject() && json.getAsJsonObject().get("components") instanceof JsonObject comps) dropSingleCounts(comps);
		return json;
	}

	/**
	 * Items inside a container component (shulker box contents) as 26.2 and newer write them: a count of 1 is left
	 * out. 1.21.11 writes it, which would make an identical chest digest differently. Nothing changes on 26.2+.
	 */
	private static void dropSingleCounts(JsonObject comps) {
		if (!(comps.get("minecraft:container") instanceof JsonArray slots)) return;
		for (JsonElement slot : slots) {
			if (!slot.isJsonObject() || !(slot.getAsJsonObject().get("item") instanceof JsonObject item)) continue;
			if (item.get("count") instanceof JsonPrimitive n && n.isNumber() && n.getAsInt() == 1) item.remove("count");
			if (item.get("components") instanceof JsonObject inner) dropSingleCounts(inner);
		}
		//?} else {
		/*return ItemStack.CODEC.encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), stack).getOrThrow();
		*///?}
	}

	public static Identifier id(String s) {
		try {
			return Identifier.parse(s);
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** True when the item exists in the target version. */
	public static boolean item(String id) {
		Identifier k = id(id);
		return k != null && BuiltInRegistries.ITEM.containsKey(k) && HubVersions.allowed("item", id);
	}

	static boolean enchantment(HolderLookup.Provider registries, String id) {
		Identifier k = id(id);
		return k != null && HubVersions.allowed("enchantment", id)
			&& registries.lookupOrThrow(Registries.ENCHANTMENT).get(ResourceKey.create(Registries.ENCHANTMENT, k)).isPresent();
	}

	static boolean bannerPattern(HolderLookup.Provider registries, String id) {
		Identifier k = id(id);
		return k != null && registries.lookupOrThrow(Registries.BANNER_PATTERN).get(ResourceKey.create(Registries.BANNER_PATTERN, k)).isPresent();
	}

	static boolean potion(String id) {
		Identifier k = id(id);
		return k != null && BuiltInRegistries.POTION.containsKey(k) && HubVersions.allowed("potion", id);
	}

	/**
	 * The stack for the target version, or EMPTY when its item is missing (an enchanted book whose enchantments
	 * are all missing goes too). Removals are added to removed, labelled with where.
	 */
	public static ItemStack read(JsonObject json, HolderLookup.Provider registries, String where, List<Removed> removed) {
		JsonObject o = filter(json.deepCopy(), registries, where, removed);
		if (o == null) return ItemStack.EMPTY;
		var item = BuiltInRegistries.ITEM.getValue(id(o.get("id").getAsString()));
		int count = o.has("count") ? o.get("count").getAsInt() : 1;
		ItemStack stack = new ItemStack(item, count);
		DynamicOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
		JsonObject comps = o.has("components") ? o.getAsJsonObject("components") : new JsonObject();
		for (Map.Entry<String, JsonElement> e : comps.entrySet()) {
			String key = e.getKey();
			boolean remove = key.startsWith("!");
			DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(id(remove ? key.substring(1) : key));
			if (type == null) {
				removed.add(new Removed(where, o.get("id").getAsString() + " component " + key, HubVersions.since("component", key)));
				continue;
			}
			if (remove) {
				stack.remove(type);
				continue;
			}
			if (!apply(stack, type, ops, e.getValue()) && !apply(stack, type, ops, new JsonPrimitive(e.getValue().toString()))) {
				removed.add(new Removed(where, o.get("id").getAsString() + " component " + key, null));
			}
		}
		return stack;
	}

	private static <T> boolean apply(ItemStack stack, DataComponentType<T> type, DynamicOps<JsonElement> ops, JsonElement value) {
		var codec = type.codec();
		if (codec == null) return false;
		var result = codec.parse(ops, value).result();
		if (result.isEmpty()) return false;
		stack.set(type, result.get());
		return true;
	}

	/** Takes out what the target version lacks. Null when the item itself has to go. */
	static JsonObject filter(JsonObject o, HolderLookup.Provider registries, String where, List<Removed> removed) {
		String id = o.get("id").getAsString();
		if (!item(id)) {
			removed.add(new Removed(where, id, HubVersions.since("item", id)));
			return null;
		}
		if (!o.has("components")) return o;
		JsonObject comps = o.getAsJsonObject("components");
		for (String key : new ArrayList<>(comps.keySet())) {
			if (key.startsWith("!")) continue;
			if (!HubVersions.allowed("component", key)) {
				removed.add(new Removed(where, id + " component " + key, HubVersions.since("component", key)));
				comps.remove(key);
				continue;
			}
			JsonElement v = comps.get(key);
			switch (HubVersions.bare(key)) {
				case "enchantments", "stored_enchantments" -> {
					JsonObject levels = v.isJsonObject() && v.getAsJsonObject().has("levels") ? v.getAsJsonObject().getAsJsonObject("levels") : v.getAsJsonObject();
					for (String e : new ArrayList<>(levels.keySet())) {
						if (!enchantment(registries, e)) {
							removed.add(new Removed(where, id + " enchantment " + e, HubVersions.since("enchantment", e)));
							levels.remove(e);
						}
					}
					if (levels.isEmpty() && HubVersions.bare(key).equals("stored_enchantments") && HubVersions.bare(id).equals("enchanted_book")) return null;
				}
				case "container" -> {
					JsonArray kept = new JsonArray();
					for (JsonElement s : v.getAsJsonArray()) {
						JsonObject slot = s.getAsJsonObject();
						JsonObject inner = filter(slot.getAsJsonObject("item"), registries, where + " in " + HubVersions.bare(id), removed);
						if (inner == null) continue;
						slot.add("item", inner);
						kept.add(slot);
					}
					comps.add(key, kept);
				}
				case "bundle_contents", "charged_projectiles" -> {
					JsonArray kept = new JsonArray();
					for (JsonElement s : v.getAsJsonArray()) {
						JsonObject inner = filter(s.getAsJsonObject(), registries, where + " in " + HubVersions.bare(id), removed);
						if (inner != null) kept.add(inner);
					}
					comps.add(key, kept);
				}
				case "potion_contents" -> {
					String potion = v.isJsonPrimitive() ? v.getAsString() : v.getAsJsonObject().has("potion") ? v.getAsJsonObject().get("potion").getAsString() : null;
					if (potion != null && !potion(potion)) {
						removed.add(new Removed(where, id + " potion " + potion, HubVersions.since("potion", potion)));
						comps.remove(key);
					}
				}
				case "banner_patterns" -> {
					JsonArray kept = new JsonArray();
					for (JsonElement s : v.getAsJsonArray()) {
						JsonElement p = s.isJsonObject() ? s.getAsJsonObject().get("pattern") : null;
						if (p != null && p.isJsonPrimitive() && !bannerPattern(registries, p.getAsString())) {
							removed.add(new Removed(where, id + " banner pattern " + p.getAsString(), null));
							continue;
						}
						kept.add(s);
					}
					comps.add(key, kept);
				}
				default -> {
				}
			}
		}
		return o;
	}
}
