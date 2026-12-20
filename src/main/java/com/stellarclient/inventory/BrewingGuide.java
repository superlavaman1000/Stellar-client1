package com.stellarclient.inventory;

import com.mojang.blaze3d.platform.Window;
import com.stellarclient.module.Modules;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/**
 * A recipe card beside the brewing stand: how to start (water and nether wart), what each ingredient makes from an
 * Awkward Potion, what a fermented spider eye turns potions into, and the four upgrades. Recipes you are missing the
 * ingredient for are dimmed; hovering one spells it out at the bottom.
 */
public final class BrewingGuide {
	private static final int W = 172;
	private static final int H = 222;
	private static final int GAP = 4;
	private static final int PAD = 7;
	private static final int CELL_W = 40;
	private static final int ROW = 18;

	/** One recipe: {@code from} plus {@code ingredient} makes {@code result}. */
	private record Recipe(ItemStack from, ItemStack ingredient, ItemStack result, String label) {
		Recipe(Holder<Potion> from, Item ingredient, Holder<Potion> result) {
			this(potion(from), new ItemStack(ingredient), potion(result), null);
		}
	}

	private static List<Recipe> start;
	private static List<Recipe> awkward;
	private static List<Recipe> corrupt;
	private static List<Recipe> upgrades;
	private static AbstractContainerScreen<?> open;

	private BrewingGuide() {
	}

	private static ItemStack potion(Holder<Potion> p) {
		return PotionContents.createItemStack(Items.POTION, p);
	}

	private static void build() {
		if (start != null) return;
		start = List.of(new Recipe(Potions.WATER, Items.NETHER_WART, Potions.AWKWARD));
		awkward = List.of(
			new Recipe(Potions.AWKWARD, Items.SUGAR, Potions.SWIFTNESS),
			new Recipe(Potions.AWKWARD, Items.BLAZE_POWDER, Potions.STRENGTH),
			new Recipe(Potions.AWKWARD, Items.GLISTERING_MELON_SLICE, Potions.HEALING),
			new Recipe(Potions.AWKWARD, Items.GHAST_TEAR, Potions.REGENERATION),
			new Recipe(Potions.AWKWARD, Items.MAGMA_CREAM, Potions.FIRE_RESISTANCE),
			new Recipe(Potions.AWKWARD, Items.GOLDEN_CARROT, Potions.NIGHT_VISION),
			new Recipe(Potions.AWKWARD, Items.PUFFERFISH, Potions.WATER_BREATHING),
			new Recipe(Potions.AWKWARD, Items.RABBIT_FOOT, Potions.LEAPING),
			new Recipe(Potions.AWKWARD, Items.PHANTOM_MEMBRANE, Potions.SLOW_FALLING),
			new Recipe(Potions.AWKWARD, Items.TURTLE_HELMET, Potions.TURTLE_MASTER),
			new Recipe(Potions.AWKWARD, Items.SPIDER_EYE, Potions.POISON),
			new Recipe(Potions.AWKWARD, Items.BREEZE_ROD, Potions.WIND_CHARGED),
			new Recipe(Potions.AWKWARD, Items.COBWEB, Potions.WEAVING),
			new Recipe(Potions.AWKWARD, Items.SLIME_BLOCK, Potions.OOZING),
			new Recipe(Potions.AWKWARD, Items.STONE, Potions.INFESTED));
		corrupt = List.of(
			new Recipe(Potions.WATER, Items.FERMENTED_SPIDER_EYE, Potions.WEAKNESS),
			new Recipe(Potions.HEALING, Items.FERMENTED_SPIDER_EYE, Potions.HARMING),
			new Recipe(Potions.SWIFTNESS, Items.FERMENTED_SPIDER_EYE, Potions.SLOWNESS),
			new Recipe(Potions.NIGHT_VISION, Items.FERMENTED_SPIDER_EYE, Potions.INVISIBILITY));
		ItemStack any = potion(Potions.SWIFTNESS);
		upgrades = List.of(
			new Recipe(any, new ItemStack(Items.REDSTONE), potion(Potions.LONG_SWIFTNESS), "Longer"),
			new Recipe(any, new ItemStack(Items.GLOWSTONE_DUST), potion(Potions.STRONG_SWIFTNESS), "Stronger"),
			new Recipe(any, new ItemStack(Items.GUNPOWDER), PotionContents.createItemStack(Items.SPLASH_POTION, Potions.SWIFTNESS), "Splash"),
			new Recipe(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.SWIFTNESS), new ItemStack(Items.DRAGON_BREATH),
				PotionContents.createItemStack(Items.LINGERING_POTION, Potions.SWIFTNESS), "Lingering"));
	}

	/** Draws the guide left of a brewing stand's panel, when it's on and there's room. */
	public static void render(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g, int left, int top, int imageHeight) {
		if (!(screen instanceof BrewingStandScreen) || !Modules.INVENTORY.enabled || !Modules.INVENTORY.brewingGuide.get()) return;
		int x = left - W - GAP;
		if (x < 2 || screen.height < H + 4) return;
		int y = Math.max(2, Math.min(top, screen.height - H - 2));
		build();
		open = screen;

		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		Window window = mc.getWindow();
		//? if >=26.4 {
		/*double mx = mc.mouseHandler.getScaledXPos(window);
		double my = mc.mouseHandler.getScaledYPos(window);
		*///?} else {
		double mx = mc.mouseHandler.xpos() * window.getGuiScaledWidth() / Math.max(1, window.getScreenWidth());
		double my = mc.mouseHandler.ypos() * window.getGuiScaledHeight() / Math.max(1, window.getScreenHeight());
		//?}

		InventoryStyle.Look look = InventoryStyle.lookFor(screen);
		if (look == null) look = InventoryStyle.VANILLA_LOOK;
		InventoryStyle.drawPanel(g, look, x, y, W, H);
		int sub = InventoryStyle.alpha(look.title(), 0x99);

		text(g, font, "Brewing Guide", x + PAD, y + 6, look.title(), look.titleShadow());
		Recipe hovered = null;

		int cy = y + 18;
		hovered = pick(hovered, row(g, mc, look, start.get(0), x + PAD, cy, mx, my));
		text(g, font, "Start every potion", x + PAD + 66, cy + 4, sub, false);

		cy += 22;
		text(g, font, "Add to Awkward Potion", x + PAD, cy, sub, false);
		cy += 10;
		for (int i = 0; i < awkward.size(); i++) {
			hovered = pick(hovered, cell(g, mc, look, awkward.get(i), x + PAD + (i % 4) * CELL_W, cy + (i / 4) * ROW, mx, my));
		}
		cy += 4 * ROW + 4;
		text(g, font, "Add Fermented Spider Eye", x + PAD, cy, sub, false);
		cy += 10;
		for (int i = 0; i < corrupt.size(); i++) {
			// The potion it starts from, then what it turns into.
			Recipe r = corrupt.get(i);
			hovered = pick(hovered, cell(g, mc, look, r, r.from(), x + PAD + i * CELL_W, cy, mx, my));
		}
		cy += ROW + 4;
		text(g, font, "Upgrade any potion", x + PAD, cy, sub, false);
		cy += 10;
		for (int i = 0; i < upgrades.size(); i++) {
			Recipe r = upgrades.get(i);
			int cx = x + PAD + (i % 2) * 79;
			int ry = cy + (i / 2) * ROW;
			boolean have = has(mc, r.ingredient());
			boolean over = mx >= cx && mx < cx + 77 && my >= ry && my < ry + ROW - 1;
			if (over) hovered = r;
			back(g, look, cx, ry, 77, over);
			g.item(r.ingredient(), cx + 1, ry);
			text(g, font, r.label(), cx + 20, ry + 4, have ? look.title() : sub, false);
			if (!have) dim(g, cx, ry, 77);
		}
		cy += 2 * ROW + 2;

		if (hovered != null) {
			String name = hovered.label() != null ? hovered.label() + ": " + hovered.ingredient().getHoverName().getString()
				: hovered.result().getHoverName().getString();
			String how = hovered.label() != null ? "Brew it into any potion"
				: hovered.from().getHoverName().getString() + " + " + hovered.ingredient().getHoverName().getString();
			text(g, font, font.plainSubstrByWidth(name, W - 2 * PAD), x + PAD, cy, look.title(), look.titleShadow());
			text(g, font, font.plainSubstrByWidth(how, W - 2 * PAD), x + PAD, cy + 10, sub, false);
		} else {
			text(g, font, "Point at a recipe for its name.", x + PAD, cy + 5, sub, false);
		}
	}

	private static Recipe pick(Recipe current, Recipe found) {
		return found != null ? found : current;
	}

	/** Starting potion, plus, ingredient, arrow, result: the full first step. */
	private static Recipe row(GuiGraphicsExtractor g, Minecraft mc, InventoryStyle.Look look, Recipe r, int x, int y, double mx, double my) {
		boolean over = mx >= x && mx < x + 62 && my >= y && my < y + ROW - 1;
		back(g, look, x, y, 62, over);
		g.item(r.from(), x + 1, y);
		text(g, mc.font, "+", x + 18, y + 4, look.title(), false);
		g.item(r.ingredient(), x + 24, y);
		arrow(g, x + 41, y + 5, InventoryStyle.alpha(look.title(), 0x80));
		g.item(r.result(), x + 45, y);
		if (!has(mc, r.ingredient())) dim(g, x, y, 62);
		return over ? r : null;
	}

	private static Recipe cell(GuiGraphicsExtractor g, Minecraft mc, InventoryStyle.Look look, Recipe r, int x, int y, double mx, double my) {
		return cell(g, mc, look, r, r.ingredient(), x, y, mx, my);
	}

	/** {@code shown}, a small arrow, then the result, in a 38 wide box. */
	private static Recipe cell(GuiGraphicsExtractor g, Minecraft mc, InventoryStyle.Look look, Recipe r, ItemStack shown, int x, int y,
			double mx, double my) {
		boolean over = mx >= x && mx < x + CELL_W - 2 && my >= y && my < y + ROW - 1;
		back(g, look, x, y, CELL_W - 2, over);
		g.item(shown, x + 1, y);
		arrow(g, x + 17, y + 5, InventoryStyle.alpha(look.title(), 0x80));
		g.item(r.result(), x + 21, y);
		if (!has(mc, r.ingredient())) dim(g, x, y, CELL_W - 2);
		return over ? r : null;
	}

	private static void back(GuiGraphicsExtractor g, InventoryStyle.Look look, int x, int y, int w, boolean over) {
		InventoryStyle.well(g, look, x, y - 1, w, ROW - 1, Math.min(look.radius() * 0.5f, 4));
		if (over) com.stellarclient.ui.render.Paint.rect(g, x, y - 1, w, ROW - 1, Math.min(look.radius() * 0.5f, 4), look.hover());
	}

	/** Greys out a recipe whose ingredient isn't in your inventory. */
	private static void dim(GuiGraphicsExtractor g, int x, int y, int w) {
		g.fill(x, y - 1, x + w, y + ROW - 2, 0x80101014);
	}

	private static void arrow(GuiGraphicsExtractor g, int x, int y, int color) {
		g.fill(x, y + 2, x + 2, y + 4, color);
		g.fill(x + 2, y, x + 3, y + 6, color);
		g.fill(x + 3, y + 1, x + 4, y + 5, color);
		g.fill(x + 4, y + 2, x + 5, y + 4, color);
	}

	/** Whether the ingredient is anywhere on screen: your inventory or the stand itself. */
	private static boolean has(Minecraft mc, ItemStack ingredient) {
		if (open == null) return false;
		for (net.minecraft.world.inventory.Slot slot : open.getMenu().slots) if (slot.getItem().is(ingredient.getItem())) return true;
		return false;
	}

	private static void text(GuiGraphicsExtractor g, Font font, String s, int x, int y, int color, boolean shadow) {
		g.text(font, Component.literal(s), x, y, color, shadow);
	}
}
