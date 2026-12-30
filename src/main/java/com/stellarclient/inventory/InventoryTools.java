package com.stellarclient.inventory;

import com.stellarclient.module.Modules;
import com.stellarclient.social.Notifications;
import java.util.Optional;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;

/** The logic behind Inventory Tools; mixins call in for shulker previews and drop protection. */
public final class InventoryTools {
	private static final long CONFIRM_MS = 1500;
	private static final int SHULKER_PURPLE = 0x976997;

	private static ItemStack pendingDrop = ItemStack.EMPTY;
	private static long pendingAt;

	private InventoryTools() {
	}

	public static void register() {
		ClientTooltipComponentCallback.EVENT.register(data -> data instanceof ShulkerPreview p ? new ClientShulkerPreview(p) : null);
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			InventoryModule m = Modules.INVENTORY;
			if (!m.enabled) return;
			if (m.shulkerPreview.get()) shulkerLines(stack, lines);
			if (m.durability.get() && stack.isDamageableItem() && stack.getMaxDamage() > 0) {
				int max = stack.getMaxDamage(), left = max - stack.getDamageValue();
				int pct = Math.round(left * 100f / max);
				ChatFormatting color = pct > 60 ? ChatFormatting.GREEN : pct > 25 ? ChatFormatting.YELLOW : ChatFormatting.RED;
				lines.add(Math.min(1, lines.size()), Component.literal("Durability: ").withStyle(ChatFormatting.GRAY)
					.append(Component.literal(pct + "%").withStyle(color))
					.append(Component.literal(" (" + left + "/" + max + ")").withStyle(ChatFormatting.DARK_GRAY)));
			}
			if (m.enchantDescriptions.get()) enchantments(stack, lines);
			if (m.potionDescriptions.get()) potions(stack, lines);
			if (m.anvilCost.get()) anvil(stack, lines);
			if (m.itemInfo.get()) itemInfo(stack, lines);
		});
	}

	private static void enchantments(ItemStack stack, List<Component> lines) {
		ItemEnchantments stored = stack.get(DataComponents.STORED_ENCHANTMENTS);
		boolean book = stored != null && !stored.isEmpty();
		ItemEnchantments enchants = book ? stored : stack.get(DataComponents.ENCHANTMENTS);
		if (enchants == null || enchants.isEmpty()) return;
		List<Component> found = new ArrayList<>();
		for (Holder<Enchantment> holder : enchants.keySet()) {
			String text = Descriptions.enchantment(holder.getRegisteredName());
			if (text != null) {
				found.add(Component.literal(" ").append(holder.value().description().copy().withStyle(ChatFormatting.DARK_AQUA))
					.append(Component.literal(": " + text).withStyle(ChatFormatting.DARK_GRAY)));
			}
		}
		if (found.isEmpty()) return;
		if (book || Minecraft.getInstance().hasShiftDown()) {
			lines.addAll(found);
		} else {
			lines.add(Component.literal("Hold Shift for enchantment details").withStyle(ChatFormatting.DARK_GRAY));
		}
	}

	private static void potions(ItemStack stack, List<Component> lines) {
		PotionContents potion = stack.get(DataComponents.POTION_CONTENTS);
		if (potion == null) return;
		Set<String> seen = new HashSet<>();
		for (MobEffectInstance effect : potion.getAllEffects()) {
			String id = effect.getEffect().getRegisteredName();
			String text = Descriptions.effect(id);
			if (text != null && seen.add(id)) {
				lines.add(Component.literal(" " + effect.getEffect().value().getDisplayName().getString() + ": " + text).withStyle(ChatFormatting.DARK_GRAY));
			}
		}
	}

	/** What earlier anvil work adds to the next: past 39 levels in all, an anvil refuses ("Too Expensive!"). */
	private static void anvil(ItemStack stack, List<Component> lines) {
		int cost = stack.getOrDefault(DataComponents.REPAIR_COST, 0);
		if (cost <= 0) return;
		lines.add(Component.literal("Anvil: ").withStyle(ChatFormatting.GRAY)
			.append(Component.literal("+" + cost + (cost == 1 ? " level" : " levels")).withStyle(cost >= 31 ? ChatFormatting.RED : ChatFormatting.GREEN))
			.append(Component.literal(cost > 39 ? ", too expensive to work on" : " from earlier work").withStyle(ChatFormatting.DARK_GRAY)));
	}

	private static void itemInfo(ItemStack stack, List<Component> lines) {
		FoodProperties food = stack.get(DataComponents.FOOD);
		if (food != null) {
			lines.add(Component.literal("Food: ").withStyle(ChatFormatting.GRAY)
				.append(Component.literal(food.nutrition() + " hunger").withStyle(ChatFormatting.GOLD))
				.append(Component.literal(", " + String.format(java.util.Locale.ROOT, "%.1f", food.saturation()) + " saturation").withStyle(ChatFormatting.YELLOW)));
		}
		lines.add(Component.literal(BuiltInRegistries.ITEM.getKey(stack.getItem()) + " · stacks to " + stack.getMaxStackSize()).withStyle(ChatFormatting.DARK_GRAY));
	}

	/**
	 * Replaces vanilla's "Item x3" list on a shulker box with a summary ("12 stacks, 640 items" or "Empty"),
	 * and a hint to hold Shift for the picture when there's something inside.
	 */
	private static void shulkerLines(ItemStack stack, List<Component> lines) {
		if (box(stack) == null) return;
		int at = -1;
		for (int i = lines.size() - 1; i >= 1; i--) {
			if (lines.get(i).getContents() instanceof TranslatableContents t
				&& (t.getKey().equals("item.container.item_count") || t.getKey().equals("item.container.more_items"))) {
				lines.remove(i);
				at = i;
			}
		}
		if (at < 0) at = Math.min(1, lines.size());
		int stacks = 0, items = 0;
		ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
		if (contents != null) {
			for (ItemStack s : contents.nonEmptyItemCopyStream().toList()) {
				stacks++;
				items += s.getCount();
			}
		}
		if (stacks == 0) {
			lines.add(at, Component.literal("Empty").withStyle(ChatFormatting.GRAY));
			return;
		}
		lines.add(at, Component.literal(stacks + (stacks == 1 ? " stack, " : " stacks, ") + items + (items == 1 ? " item" : " items"))
			.withStyle(ChatFormatting.GRAY));
		if (!Minecraft.getInstance().hasShiftDown()) {
			lines.add(at + 1, Component.literal("Hold Shift to see inside").withStyle(ChatFormatting.DARK_GRAY));
		}
	}

	/** The shulker box block behind an item, or null when it isn't one. */
	private static ShulkerBoxBlock box(ItemStack stack) {
		return stack.getItem() instanceof BlockItem block && block.getBlock() instanceof ShulkerBoxBlock box ? box : null;
	}

	/** A picture of the box's contents, while Shift is held over a shulker box with something inside. */
	public static Optional<TooltipComponent> shulkerPreview(ItemStack stack) {
		if (!Modules.INVENTORY.enabled || !Modules.INVENTORY.shulkerPreview.get()) return Optional.empty();
		ShulkerBoxBlock box = box(stack);
		if (box == null || !Minecraft.getInstance().hasShiftDown()) return Optional.empty();
		ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
		if (contents == null || contents.nonEmptyItemCopyStream().findAny().isEmpty()) return Optional.empty();
		NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
		contents.copyInto(items);
		DyeColor dye = box.getColor();
		//? if >=26.4 {
		/*int color = dye == null ? SHULKER_PURPLE : net.minecraft.util.CommonColors.TEXTURE_TINT_COLORS.pick(dye) & 0xFFFFFF;
		*///?} else
		int color = dye == null ? SHULKER_PURPLE : dye.getTextureDiffuseColor() & 0xFFFFFF;
		return Optional.of(new ShulkerPreview(items, color));
	}

	/** Worth a second press before dropping: enchanted, rare, or a shulker box or totem. */
	static boolean valuable(ItemStack stack) {
		if (stack.isEmpty()) return false;
		if (stack.isEnchanted() || stack.getRarity() != Rarity.COMMON) return true;
		if (stack.is(Items.TOTEM_OF_UNDYING) || stack.is(Items.ELYTRA)) return true;
		if (stack.getItem() instanceof BlockItem b && b.getBlock() instanceof ShulkerBoxBlock) return true;
		return stack.isDamageableItem() && stack.getMaxDamage() >= 1561; // diamond gear and up
	}

	/** Called before the drop key drops the held item. Returns false to hold the drop until it's pressed again. */
	public static boolean allowDrop(ItemStack held) {
		InventoryModule m = Modules.INVENTORY;
		if (!m.enabled || !m.dropProtection.get() || !valuable(held)) return true;
		long now = System.currentTimeMillis();
		if (ItemStack.isSameItemSameComponents(held, pendingDrop) && now - pendingAt <= CONFIRM_MS) {
			pendingDrop = ItemStack.EMPTY;
			return true;
		}
		pendingDrop = held.copy();
		pendingAt = now;
		Notifications.toast("Drop protection", "Press drop again to drop " + held.getHoverName().getString() + ".", 0xFFFACC15);
		return false;
	}
}
