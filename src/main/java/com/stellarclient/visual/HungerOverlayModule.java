package com.stellarclient.visual;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

/**
 * Hunger bar extras in the spirit of AppleSkin: your saturation drawn over the hunger bar, and
 * the hunger and saturation the food in your hand would restore, flashing ahead of time.
 */
public class HungerOverlayModule extends Module {
	private static final Identifier FOOD_FULL = Identifier.withDefaultNamespace("hud/food_full");
	private static final Identifier FOOD_HALF = Identifier.withDefaultNamespace("hud/food_half");
	private static final Identifier FOOD_FULL_HUNGER = Identifier.withDefaultNamespace("hud/food_full_hunger");
	private static final Identifier FOOD_HALF_HUNGER = Identifier.withDefaultNamespace("hud/food_half_hunger");
	private static final int SATURATION = 0xFFFFC233;

	public final BooleanSetting saturation = add(new BooleanSetting("saturation", "Saturation on the hunger bar", true));
	public final BooleanSetting preview = add(new BooleanSetting("preview", "Preview the food you're holding", true));

	public HungerOverlayModule() {
		super("hunger_overlay", "Hunger Overlay", "See saturation on your hunger bar, and what the food you hold will restore.",
			Category.HUD, true);
	}

	/** The food you're holding (main hand first, then off hand), or null. */
	private static FoodProperties heldFood(Player player) {
		for (ItemStack stack : new ItemStack[] {player.getMainHandItem(), player.getOffhandItem()}) {
			FoodProperties food = stack.get(DataComponents.FOOD);
			if (food != null) return food;
		}
		return null;
	}

	/** Draws over vanilla's hunger bar (called after it). */
	public void draw(GuiGraphicsExtractor g, Player player, int yLineBase, int xRight) {
		if (!enabled) return;
		int food = player.getFoodData().getFoodLevel();
		float sat = player.getFoodData().getSaturationLevel();
		FoodProperties held = preview.get() ? heldFood(player) : null;
		// Food you can't eat right now (a full hunger bar) restores nothing: no preview.
		if (held != null && !player.canEat(held.canAlwaysEat())) held = null;
		float flash = (float) (0.55 + 0.25 * Math.sin(System.currentTimeMillis() / 160.0));

		if (held != null && food < 20) {
			int newFood = Math.min(20, food + held.nutrition());
			boolean hunger = player.hasEffect(MobEffects.HUNGER);
			for (int i = 0; i < 10; i++) {
				int was = state(food, i), now = state(newFood, i);
				if (now <= was) continue;
				int xo = xRight - i * 8 - 9;
				Identifier sprite = now == 2 ? (hunger ? FOOD_FULL_HUNGER : FOOD_FULL) : (hunger ? FOOD_HALF_HUNGER : FOOD_HALF);
				//? if !=1.21.4 {
				g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, xo, yLineBase, 9, 9, flash);
				//?} else {
				/*g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, xo, yLineBase, 9, 9, net.minecraft.util.ARGB.white(flash));
				*///?}
			}
		}

		if (saturation.get()) {
			float newSat = held == null ? sat : Math.min(Math.min(20, food + held.nutrition()), sat + held.saturation());
			for (int i = 0; i < 10; i++) {
				int xo = xRight - i * 8 - 9;
				float have = Math.max(0, Math.min(2, sat - i * 2));
				float will = Math.max(0, Math.min(2, newSat - i * 2));
				if (will > have) outline(g, xo, yLineBase, will, (int) (flash * 255) << 24 | (SATURATION & 0xFFFFFF));
				if (have > 0) outline(g, xo, yLineBase, have, SATURATION);
			}
		}
	}

	/** 0 empty, 1 half, 2 full for hunger icon i at a food level. */
	private static int state(int food, int i) {
		return food >= i * 2 + 2 ? 2 : food == i * 2 + 1 ? 1 : 0;
	}

	/** The dark outline pixels of vanilla's 9x9 drumstick (hud/food_empty), as x,y pairs. */
	private static final int[] DRUMSTICK_EDGE = {
		2, 0, 3, 0,
		1, 1, 4, 1,
		0, 2, 5, 2,
		0, 3, 6, 3,
		1, 4, 6, 4,
		2, 5, 6, 5,
		3, 6, 4, 6, 5, 6, 7, 6, 8, 6,
		6, 7, 8, 7,
		6, 8, 7, 8,
	};

	/**
	 * Traces the drumstick's own outline in gold; a half point traces only the right half (icons fill right to left).
	 */
	private static void outline(GuiGraphicsExtractor g, int x, int y, float points, int color) {
		for (int i = 0; i < DRUMSTICK_EDGE.length; i += 2) {
			int px = DRUMSTICK_EDGE[i], py = DRUMSTICK_EDGE[i + 1];
			if (points < 2 && px < 4) continue;
			g.fill(x + px, y + py, x + px + 1, y + py + 1, color);
		}
	}

	public static boolean active(Minecraft mc) {
		return com.stellarclient.module.Modules.byId("hunger_overlay") instanceof HungerOverlayModule m && m.enabled;
	}
}
