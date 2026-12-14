package com.stellarclient.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Inventory search: Ctrl+F in a container, then type; items that don't match are dimmed. */
public final class InventorySearch {
	private static Screen screen;
	private static boolean typing;
	private static String query = "";

	private InventorySearch() {
	}

	private static boolean enabled() {
		return Modules.INVENTORY.enabled && Modules.INVENTORY.search.get();
	}

	/** Forgets the search when a different container opens. */
	private static void follow(Screen current) {
		if (current != screen) {
			screen = current;
			typing = false;
			query = "";
		}
	}

	public static boolean filtering(Screen current) {
		follow(current);
		return enabled() && !query.isBlank();
	}

	public static boolean typing(Screen current) {
		follow(current);
		return enabled() && typing;
	}

	public static void start(Screen current, String text) {
		follow(current);
		typing = true;
		query = text;
	}

	/** Whether a key press was used by the search. While typing, every key is (so E and Q don't act). */
	public static boolean keyPressed(Screen current, KeyEvent event) {
		follow(current);
		if (!enabled()) return false;
		if (event.key() == InputConstants.KEY_F && Ui.ctrl(event)) {
			typing = !typing;
			return true;
		}
		if (!typing) return false;
		switch (event.key()) {
			case InputConstants.KEY_ESCAPE -> {
				typing = false;
				query = "";
			}
			case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> typing = false;
			case InputConstants.KEY_BACKSPACE -> {
				if (!query.isEmpty()) query = Ui.ctrl(event) ? "" : query.substring(0, query.length() - 1);
			}
			default -> {
			}
		}
		return true;
	}

	public static boolean charTyped(Screen current, CharacterEvent event) {
		if (!typing(current)) return false;
		if (event.isAllowedChatCharacter() && query.length() < 32) query += event.codepointAsString();
		return true;
	}

	public static boolean matches(ItemStack stack) {
		if (stack.isEmpty()) return false;
		String q = query.toLowerCase(Locale.ROOT).trim();
		if (stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)) return true;
		if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().replace('_', ' ').contains(q)) return true;
		for (ItemEnchantments enchants : new ItemEnchantments[] {stack.get(DataComponents.ENCHANTMENTS), stack.get(DataComponents.STORED_ENCHANTMENTS)}) {
			if (enchants == null) continue;
			for (Holder<Enchantment> e : enchants.keySet()) {
				if (e.value().description().getString().toLowerCase(Locale.ROOT).contains(q)) return true;
			}
		}
		PotionContents potion = stack.get(DataComponents.POTION_CONTENTS);
		if (potion != null) {
			for (MobEffectInstance effect : potion.getAllEffects()) {
				if (effect.getEffect().value().getDisplayName().getString().toLowerCase(Locale.ROOT).contains(q)) return true;
			}
		}
		return false;
	}

	/** The search box, drawn just above the container. */
	public static void renderBox(Screen current, GuiGraphicsExtractor g, Font font, int left, int top, int width) {
		follow(current);
		if (!enabled() || (!typing && query.isEmpty())) return;
		int h = 14, y = top - h - 2;
		Theme.rounded(g, left, y, width, h, 2, 0xE00E0E18);
		g.outline(left, y, width, h, Theme.withAlpha(Theme.PRIMARY, typing ? 0xCC : 0x55));
		boolean caret = typing && (System.currentTimeMillis() / 500) % 2 == 0;
		g.text(font, "⌕ " + query + (caret ? "_" : ""), left + 4, y + 3, Theme.TEXT, false);
		if (query.isEmpty()) g.text(font, "Search items…", left + 4 + font.width("⌕ _ "), y + 3, Theme.TEXT_FAINT, false);
		else if (!typing) {
			String hint = "Ctrl+F";
			g.text(font, hint, left + width - 4 - font.width(hint), y + 3, Theme.TEXT_FAINT, false);
		}
	}
}
