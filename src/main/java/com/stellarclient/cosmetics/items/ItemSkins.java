package com.stellarclient.cosmetics.items;

import com.stellarclient.StellarClient;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.PreviewAvatar;
import com.stellarclient.cosmetics.RemoteCosmetics;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.module.Modules;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Weapon and tool skins: a sword, axe, pickaxe or mace held by someone wearing a skin for it is drawn with the
 * skin's item model instead of its own (ItemModelResolverMixin swaps the model id as the game looks it up).
 * Only the picture changes: the item, its hitbox, swing and cooldown are untouched, and an enchanted item keeps
 * its glint.
 *
 * <p>Each skin is one model for every material (made by tools/itemskins/build.js): the item models
 * stellar:skins/&lt;skin&gt;/&lt;tier&gt; all draw it, with its gem in the tier's colour (brown wood, grey stone,
 * copper, white iron, gold, cyan diamond, dark netherite) so you can still tell a netherite sword from a stone
 * one. The mace has one model.
 *
 * <p>Whose skin: your own on items you hold (first and third person) and in your item slots; another Stellar
 * player's on what they hold, unless "Show other players' cosmetics" or "Other players' item skins" is off.
 * Items with a model of their own (a server's custom item_model or custom_model_data) always stay as they are,
 * and so do items lying on the ground, in frames or held by mobs.
 */
public final class ItemSkins {
	/** What a kind of item is for skins: its slot and material, or NONE. */
	private record Kind(Cosmetic.Slot slot, String tier) {
	}

	private static final Kind NONE = new Kind(null, null);
	private static final Map<Item, Kind> KINDS = new ConcurrentHashMap<>();
	/** The materials skins have a tinted model for (vanilla's tool tiers). */
	private static final Set<String> TIERS = Set.of("wooden", "stone", "copper", "iron", "golden", "diamond", "netherite");

	private ItemSkins() {
	}

	/** True for the slots this class draws (swords, axes, pickaxes, maces). */
	public static boolean isItemSlot(Cosmetic.Slot slot) {
		return slot == Cosmetic.Slot.SWORD || slot == Cosmetic.Slot.AXE || slot == Cosmetic.Slot.PICKAXE || slot == Cosmetic.Slot.MACE;
	}

	private static Kind kind(Item item) {
		return KINDS.computeIfAbsent(item, i -> {
			Identifier id = BuiltInRegistries.ITEM.getKey(i);
			if (id == null || !"minecraft".equals(id.getNamespace())) return NONE;
			String path = id.getPath();
			if (path.equals("mace")) return new Kind(Cosmetic.Slot.MACE, null);
			Kind k = tiered(path, "_sword", Cosmetic.Slot.SWORD);
			if (k == NONE) k = tiered(path, "_pickaxe", Cosmetic.Slot.PICKAXE);
			if (k == NONE) k = tiered(path, "_axe", Cosmetic.Slot.AXE);
			return k;
		});
	}

	private static Kind tiered(String path, String suffix, Cosmetic.Slot slot) {
		if (!path.endsWith(suffix)) return NONE;
		String tier = path.substring(0, path.length() - suffix.length());
		return TIERS.contains(tier) ? new Kind(slot, tier) : NONE;
	}

	/** The slot whose skins apply to this item, or null. */
	public static Cosmetic.Slot slotOf(ItemStack stack) {
		return stack.isEmpty() ? null : kind(stack.getItem()).slot;
	}

	/** The item model that draws skin c on an item of this kind (stellar:skins/c or stellar:skins/c/tier). */
	private static Identifier model(Cosmetic c, Kind k) {
		String path = "skins/" + c.name().toLowerCase(java.util.Locale.ROOT) + (k.tier == null ? "" : "/" + k.tier);
		return Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, path);
	}

	/**
	 * The model to draw for a stack the game is about to draw with {@code model} (the item's own model id), held
	 * or shown by {@code owner} (null when nobody holds it); returns {@code model} when no skin applies.
	 */
	public static Identifier swap(ItemStack stack, Identifier model, Entity owner) {
		if (model == null || owner == null) return model;
		Kind k = kind(stack.getItem());
		if (k == NONE) return model;
		// Only the item's own look is replaced, never a model a server or pack picked for it.
		if (!model.equals(BuiltInRegistries.ITEM.getKey(stack.getItem())) || stack.has(DataComponents.CUSTOM_MODEL_DATA)) return model;
		Cosmetic c = worn(owner, k.slot);
		return c == null ? model : model(c, k);
	}

	/**
	 * The skin someone wears in a slot of the weapon, tool or elytra kind, if it should show: yours (when "Show
	 * weapon, tool and elytra skins" is on), or another Stellar player's when others' cosmetics and item skins
	 * are shown.
	 */
	public static Cosmetic worn(Entity entity, Cosmetic.Slot slot) {
		if (entity == null || !Modules.COSMETICS.enabled || !Modules.COSMETICS.itemSkins.get()) return null;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && entity.getId() == mc.player.getId()) return Wardrobe.equipped(slot);
		if (!othersShown()) return null;
		return RemoteCosmetics.equipped(entity, slot);
	}

	/** Whether other players' weapon, tool, elytra and shield skins show (off for tier tests: everyone looks vanilla). */
	public static boolean othersShown() {
		return Modules.COSMETICS.showOthers.get() && Modules.COSMETICS.othersItemSkins.get() && !Modules.FOCUS.hidesOthersCosmetics();
	}

	/** The item the wardrobe preview holds to show skin c (a diamond one, already wearing the skin), or null. */
	public static ItemStack previewStack(Cosmetic c) {
		//? if <1.21.4
		/*if (true) return null;*/
		if (c == null || !isItemSlot(c.slot) || !PreviewAvatar.canHoldItems()) return null;
		Item item = switch (c.slot) {
			case SWORD -> net.minecraft.world.item.Items.DIAMOND_SWORD;
			case AXE -> net.minecraft.world.item.Items.DIAMOND_AXE;
			case PICKAXE -> net.minecraft.world.item.Items.DIAMOND_PICKAXE;
			default -> net.minecraft.world.item.Items.MACE;
		};
		ItemStack stack = new ItemStack(item);
		//? if >=1.21.4
		stack.set(DataComponents.ITEM_MODEL, model(c, kind(item)));
		return stack;
	}
}
