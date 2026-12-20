package com.stellarclient.inventory;

import com.stellarclient.mixin.AbstractContainerScreenAccessor;
import com.stellarclient.module.Modules;
import com.stellarclient.ui.render.Paint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;

/**
 * Draws container screens in the Inventory Style look. Simple screens (inventory, chests, barrels, ender chests,
 * shulkers, crafting tables, furnaces, brewing stands, hoppers, dispensers) get a fresh panel with a well behind each slot; every other
 * container keeps its vanilla artwork, tinted to match, so its arrows and icons stay where players expect them.
 */
public final class InventoryStyle {
	/** A resolved style. {@code strip} and {@code outline} are 0 when not drawn. */
	public record Look(int panel, int slot, int slotBorder, float radius, float shade, int strip, int outline,
		int hover, int title, boolean titleShadow, float dim, boolean blur) {
	}

	/** Vanilla's label grey; only text in exactly this colour is recoloured, so coloured counts and costs keep theirs. */
	private static final int LABEL_GREY = 0xFF404040;
	/** Vanilla's grey panel and slots, for our own panels when Inventory Style is off. */
	public static final Look VANILLA_LOOK = new Look(0xFFC6C6C6, 0xFF8B8B8B, 0xFF373737, 1, 0, 0, 0xFF555555, 0x80FFFFFF, LABEL_GREY, false, 0.6f, false);
	private static final String CONTAINER_TEXTURES = "textures/gui/container/";
	private static final String CREATIVE_TABS = "container/creative_inventory/tab_";
	private static final String RECIPE_BOOK_TEXTURE = "textures/gui/recipe_book.png";
	private static final String RECIPE_SPRITES = "recipe_book/";
	private static final int CRAFTABLE = 0x3050D070;
	private static final int UNCRAFTABLE = 0x24E04A50;

	private static Look current;
	private static AbstractContainerScreen<?> screen;
	private static boolean full;
	private static boolean inBackground;
	private static boolean inContents;
	private static boolean panelDrawn;
	private static int bookX = Integer.MIN_VALUE;

	private InventoryStyle() {
	}

	/** The look for this screen, or null when it stays vanilla. */
	public static Look lookFor(Screen s) {
		if (!(s instanceof AbstractContainerScreen<?>)) return null;
		return Modules.INVENTORY_STYLE.look();
	}

	/** Whether a screen is simple enough to redraw from scratch (everything on its texture is slots and labels). */
	public static boolean redrawn(Screen s) {
		return s instanceof InventoryScreen || s instanceof ContainerScreen || s instanceof ShulkerBoxScreen
			|| s instanceof CraftingScreen || s instanceof AbstractFurnaceScreen<?> || s instanceof HopperScreen
			|| s instanceof DispenserScreen || s instanceof BrewingStandScreen;
	}

	public static void beginBackground(Screen s) {
		current = lookFor(s);
		screen = current == null ? null : (AbstractContainerScreen<?>) s;
		full = current != null && redrawn(s);
		panelDrawn = false;
		inBackground = current != null;
	}

	public static void endBackground() {
		inBackground = false;
	}

	public static void beginContents(Screen s) {
		current = lookFor(s);
		inContents = current != null;
	}

	public static void endContents() {
		inContents = false;
	}

	/** Replaces the dark gradient behind a container. Returns false to keep vanilla's. */
	public static boolean drawDim(Screen s, GuiGraphicsExtractor g) {
		Look look = lookFor(s);
		if (look == null) return false;
		if (look.blur()) g.blurBeforeThisStratum();
		int a = Math.round(look.dim() * 0xE0);
		if (a > 0) Paint.rect(g, 0, 0, s.width, s.height, 0, alpha(0xFF0A0B10, a));
		return true;
	}

	/** Called for every textured blit; true cancels it (the panel was drawn instead). */
	public static boolean replaceBlit(GuiGraphicsExtractor g, Identifier texture, int x, int y, int width, int height) {
		if (replaceRecipeBook(g, texture, x, y, width, height)) return true;
		if (!inBackground || !full || !texture.getPath().startsWith(CONTAINER_TEXTURES)) return false;
		AbstractContainerScreenAccessor acc = (AbstractContainerScreenAccessor) screen;
		if (x != acc.stellar$leftPos() || width != acc.stellar$imageWidth()) return false;
		if (!panelDrawn) {
			panelDrawn = true;
			drawScreen(g, screen, current, acc);
		}
		return true;
	}

	/** The recipe book beside a styled container: its page becomes a panel like the container's. */
	private static boolean replaceRecipeBook(GuiGraphicsExtractor g, Identifier texture, int x, int y, int width, int height) {
		if (current == null || screen == null || !texture.getPath().equals(RECIPE_BOOK_TEXTURE)) return false;
		bookX = x;
		drawPanel(g, current, x, y, width, height);
		return true;
	}

	/** Recipe book tabs, recipe slots and the pick-a-recipe pop-up in the style's colours; true cancels the sprite. */
	public static boolean replaceSprite(GuiGraphicsExtractor g, Identifier sprite, int x, int y, int w, int h) {
		if (current == null || screen == null || !sprite.getPath().startsWith(RECIPE_SPRITES)) return false;
		Look look = current;
		String name = sprite.getPath().substring(RECIPE_SPRITES.length());
		float r = slotRadius(look);
		switch (name) {
			case "tab", "tab_selected" -> {
				boolean selected = name.equals("tab_selected");
				// Tabs stop just short of the page, so a see-through panel never doubles up where they meet.
				int right = bookX == Integer.MIN_VALUE ? x + w : Math.min(x + w, bookX - 2);
				int fill = selected ? lighten(look.panel(), 0.10f) : darken(look.panel(), 0.25f);
				float tr = Math.max(r, 2);
				Paint.rect(g, x, y, right - x, h, tr, fill);
				if (look.outline() != 0) Paint.outline(g, x, y, right - x, h, tr, 1, look.outline());
				if (selected) Paint.rect(g, x + 1, y + 5, 2, h - 10, 1, look.strip() != 0 ? look.strip() : look.title());
			}
			case "slot_craftable", "slot_uncraftable", "slot_many_craftable", "slot_many_uncraftable" -> {
				int tint = name.contains("uncraftable") ? UNCRAFTABLE : CRAFTABLE;
				if (name.contains("many")) {
					// A second card peeking out behind: this result has more than one recipe.
					well(g, look, x + 2, y + 2, w - 2, h - 2, r);
					well(g, look, x, y, w - 2, h - 2, r);
					Paint.rect(g, x, y, w - 2, h - 2, r, tint);
				} else {
					well(g, look, x, y, w, h, r);
					Paint.rect(g, x, y, w, h, r, tint);
				}
			}
			case "overlay_recipe" -> drawPanel(g, look, x, y, w, h);
			default -> {
				if (!name.startsWith("crafting_overlay") && !name.startsWith("furnace_overlay")) return false;
				well(g, look, x, y, w, h, r);
				if (name.contains("disabled")) Paint.rect(g, x, y, w, h, r, UNCRAFTABLE);
				if (name.endsWith("highlighted")) Paint.rect(g, x, y, w, h, r, look.hover());
			}
		}
		return true;
	}

	/** The colour to blit container artwork with on screens that keep it. */
	public static int tintBlit(Identifier texture, int color) {
		if (!inBackground || full || !texture.getPath().startsWith(CONTAINER_TEXTURES)) return color;
		return multiply(color, tint(current));
	}

	public static int tintSprite(Identifier sprite, int color) {
		if (!inBackground || full || !sprite.getPath().startsWith(CREATIVE_TABS)) return color;
		return multiply(color, tint(current));
	}

	public static int labelColor(int color) {
		return inContents && color == LABEL_GREY ? current.title() : color;
	}

	public static boolean labelShadow(int originalColor, boolean shadow) {
		return inContents && originalColor == LABEL_GREY ? current.titleShadow() : shadow;
	}

	public static boolean active() {
		return inContents;
	}

	/** Our own hovered-slot highlight, behind the item. */
	public static void highlightBack(GuiGraphicsExtractor g, Slot slot) {
		Paint.rect(g, slot.x - 1, slot.y - 1, 18, 18, slotRadius(current), current.hover());
	}

	/** A faint wash over the hovered item, like vanilla's, light enough to keep the count readable. */
	public static void highlightFront(GuiGraphicsExtractor g, Slot slot) {
		g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, alpha(current.hover(), Math.min(0x30, (current.hover() >>> 24) / 2)));
	}

	private static void drawScreen(GuiGraphicsExtractor g, AbstractContainerScreen<?> s, Look look, AbstractContainerScreenAccessor acc) {
		int x = acc.stellar$leftPos();
		int y = acc.stellar$topPos();
		int w = acc.stellar$imageWidth();
		int h = acc.stellar$imageHeight();
		drawPanel(g, look, x, y, w, h);
		int deco = alpha(look.title(), 0x50);
		if (s instanceof InventoryScreen) {
			// The box the player model stands in.
			well(g, look, x + 26, y + 8, 49, 70, look.radius() * 0.6f);
			arrow(g, x + 135, y + 29, 16, 13, deco);
		} else if (s instanceof CraftingScreen) {
			arrow(g, x + 90, y + 35, 22, 15, deco);
		} else if (s instanceof AbstractFurnaceScreen<?>) {
			arrow(g, x + 79, y + 34, 22, 16, deco);
			flame(g, x + 56, y + 36, deco);
		} else if (s instanceof BrewingStandScreen) {
			// Tracks for the fuel gauge, the bubbles and the brewing arrow; vanilla draws the live progress into them.
			g.fill(x + 86, y + 35, x + 89, y + 57, deco);
			well(g, look, x + 59, y + 43, 20, 6, 2);
			well(g, look, x + 62, y + 13, 14, 31, 3);
			Paint.circle(g, x + 66, y + 36, 2, deco);
			Paint.circle(g, x + 71, y + 28, 2, deco);
			Paint.circle(g, x + 67, y + 20, 1.5f, deco);
			well(g, look, x + 96, y + 15, 11, 30, 3);
			downArrow(g, x + 97, y + 16, 9, 28, deco);
		}
		for (Slot slot : s.getMenu().slots) {
			if (!slot.isActive()) continue;
			if (slot instanceof ResultSlot || slot instanceof FurnaceResultSlot) {
				well(g, look, x + slot.x - 5, y + slot.y - 5, 26, 26, slotRadius(look) + 1);
			} else {
				well(g, look, x + slot.x - 1, y + slot.y - 1, 18, 18, slotRadius(look));
			}
		}
	}

	/** The panel itself: a soft shadow, a top-to-bottom shade, an outline and the optional accent strip. */
	public static void drawPanel(GuiGraphicsExtractor g, Look look, float x, float y, float w, float h) {
		float r = look.radius();
		int pa = look.panel() >>> 24;
		if (pa >= 0x40) Paint.shadow(g, x, y, w, h, r, 10, 3, alpha(0xFF000000, pa * 2 / 5));
		int top = lighten(look.panel(), look.shade() * 0.10f);
		int bottom = darken(look.panel(), look.shade() * 0.40f);
		Paint.gradientV(g, x, y, w, h, r, top, bottom);
		if (look.outline() != 0) Paint.outline(g, x, y, w, h, r, 1, look.outline());
		if (look.strip() != 0) Paint.rect(g, x + Math.max(r, 4), y + 1, w - 2 * Math.max(r, 4), 2, 1, look.strip());
	}

	public static void well(GuiGraphicsExtractor g, Look look, float x, float y, float w, float h, float r) {
		if ((look.slot() >>> 24) > 0) Paint.rect(g, x, y, w, h, r, look.slot());
		if ((look.slotBorder() >>> 24) > 0) Paint.outline(g, x, y, w, h, r, 1, look.slotBorder());
	}

	private static float slotRadius(Look look) {
		return Math.min(look.radius() * 0.5f, 4);
	}

	private static void arrow(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		int cy = y + h / 2;
		int head = Math.min(h / 2, 7);
		g.fill(x + 1, cy - 1, x + w - head, cy + 2, color);
		for (int i = 0; i < head; i++) {
			g.fill(x + w - head + i, cy - head + i + 1, x + w - head + i + 1, cy + head - i, color);
		}
	}

	private static void downArrow(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		int cx = x + w / 2;
		int head = Math.min(w / 2, 5);
		g.fill(cx - 1, y + 2, cx + 2, y + h - head, color);
		for (int i = 0; i < head; i++) g.fill(cx - head + i + 1, y + h - head + i, cx + head - i, y + h - head + i + 1, color);
	}

	private static void flame(GuiGraphicsExtractor g, int x, int y, int color) {
		Paint.circle(g, x + 7, y + 9, 4, color);
		for (int i = 0; i < 4; i++) g.fill(x + 6 - i / 2, y + 1 + i, x + 8 + i / 2, y + 2 + i, color);
	}

	/** The live preview on the module page: a tiny chest-and-inventory panel. */
	public static void drawPreview(GuiGraphicsExtractor g, Minecraft mc, Look look, int x, int y, int w, int h) {
		g.fillGradient(x, y, x + w, y + h, 0xFF5E86C8, 0xFF3F6B2C);
		if (look == null) look = VANILLA_LOOK;
		int dimA = Math.round(look.dim() * 0xE0);
		if (dimA > 0) g.fill(x, y, x + w, y + h, alpha(0xFF0C0D12, dimA));
		int cols = 9;
		int pw = cols * 18 + 14;
		int ph = 2 * 18 + 22;
		int px = x + (w - pw) / 2;
		int py = y + (h - ph) / 2;
		drawPanel(g, look, px, py, pw, ph);
		g.text(mc.font, Component.translatable("container.chest"), px + 7, py + 5, look.title(), look.titleShadow());
		net.minecraft.world.item.ItemStack[] items = {
			new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD),
			new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE, 12),
			new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ENDER_PEARL, 16),
			new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING),
		};
		for (int row = 0; row < 2; row++) {
			for (int c = 0; c < cols; c++) {
				int sx = px + 7 + c * 18;
				int sy = py + 16 + row * 18;
				well(g, look, sx, sy, 18, 18, slotRadius(look));
				if (row == 0 && c == 2) Paint.rect(g, sx, sy, 18, 18, slotRadius(look), look.hover());
				int i = row * cols + c;
				if (i < items.length * 2 && i % 2 == 0) {
					net.minecraft.world.item.ItemStack stack = items[i / 2];
					g.item(stack, sx + 1, sy + 1);
					g.itemDecorations(mc.font, stack, sx + 1, sy + 1);
				}
			}
		}
	}

	// Colour helpers.

	public static int alpha(int argb, int a) {
		return (Math.max(0, Math.min(255, a)) << 24) | (argb & 0xFFFFFF);
	}

	public static int mix(int a, int b, float t) {
		int r = Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
		int gg = Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
		int bb = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
		int al = Math.round((a >>> 24) * (1 - t) + (b >>> 24) * t);
		return (al << 24) | (r << 16) | (gg << 8) | bb;
	}

	private static int lighten(int argb, float t) {
		return (argb & 0xFF000000) | (mix(argb, 0xFFFFFFFF, t) & 0xFFFFFF);
	}

	private static int darken(int argb, float t) {
		return (argb & 0xFF000000) | (mix(argb, 0xFF000000, t) & 0xFFFFFF);
	}

	private static int multiply(int a, int b) {
		int al = (a >>> 24) * (b >>> 24) / 255;
		int r = ((a >> 16) & 0xFF) * ((b >> 16) & 0xFF) / 255;
		int gg = ((a >> 8) & 0xFF) * ((b >> 8) & 0xFF) / 255;
		int bb = (a & 0xFF) * (b & 0xFF) / 255;
		return (al << 24) | (r << 16) | (gg << 8) | bb;
	}

	/** Vanilla's panel grey is 0xC6; scale so a tinted panel lands on the style's panel colour. */
	private static int tint(Look look) {
		int p = look.panel();
		int r = Math.min(255, Math.round(((p >> 16) & 0xFF) / 0.776f));
		int gg = Math.min(255, Math.round(((p >> 8) & 0xFF) / 0.776f));
		int b = Math.min(255, Math.round((p & 0xFF) / 0.776f));
		int a = Math.max(p >>> 24, 0xB0);
		return (a << 24) | (r << 16) | (gg << 8) | b;
	}
}
