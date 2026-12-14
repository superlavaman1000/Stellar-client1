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
			if (m.shulkerPreview.get() && shulkerPreview(stack).isPresent()) {
				// The picture replaces vanilla's "Item x3" list.
				lines.removeIf(c -> c.getContents() instanceof TranslatableContents t
					&& (t.getKey().equals("item.container.item_count") || t.getKey().equals("item.container.more_items")));
			}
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

	private static void itemInfo(ItemStack stack, List<Component> lines) {
		FoodProperties food = stack.get(DataComponents.FOOD);
		if (food != null) {
			lines.add(Component.literal("Food: ").withStyle(ChatFormatting.GRAY)
				.append(Component.literal(food.nutrition() + " hunger").withStyle(ChatFormatting.GOLD))
				.append(Component.literal(", " + String.format(java.util.Locale.ROOT, "%.1f", food.saturation()) + " saturation").withStyle(ChatFormatting.YELLOW)));
		}
		lines.add(Component.literal(BuiltInRegistries.ITEM.getKey(stack.getItem()) + " · stacks to " + stack.getMaxStackSize()).withStyle(ChatFormatting.DARK_GRAY));
	}

	/** A picture of the box's contents, when the stack is a shulker box with something inside. */
	public static Optional<TooltipComponent> shulkerPreview(ItemStack stack) {
		if (!Modules.INVENTORY.enabled || !Modules.INVENTORY.shulkerPreview.get()) return Optional.empty();
		if (!(stack.getItem() instanceof BlockItem block) || !(block.getBlock() instanceof ShulkerBoxBlock box)) return Optional.empty();
		ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
		if (contents == null || contents.nonEmptyItemCopyStream().findAny().isEmpty()) return Optional.empty();
		NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
		contents.copyInto(items);
		DyeColor dye = box.getColor();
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
