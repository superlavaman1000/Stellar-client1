package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.module.Category;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Item cooldowns that matter in PvP: ender pearl, wind charge, shield, chorus fruit, goat horn. */
public class CooldownsModule extends HudModule {
	// Built on first use: item stacks can't be created while the game is still starting.
	private static List<ItemStack> watched;
	private static final int ROW = 18;

	public CooldownsModule(int x, int y) {
		super("cooldowns", "Item Cooldowns", "Pearl, wind charge, shield and other item cooldowns.", Category.PVP, false, x, y, false, false);
	}

	/** The items of the drawing going on, or null when they still have to be looked up. */
	private List<ItemStack> kept;

	@Override
	protected void forget() {
		kept = null;
	}

	private List<ItemStack> active(Minecraft mc) {
		if (!holding()) return find(mc);
		if (kept == null) kept = find(mc);
		return kept;
	}

	private List<ItemStack> find(Minecraft mc) {
		List<ItemStack> list = new ArrayList<>();
		if (mc.player == null) return list;
		if (watched == null) {
			watched = List.of(new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.WIND_CHARGE), new ItemStack(Items.SHIELD),
				new ItemStack(Items.CHORUS_FRUIT), new ItemStack(Items.GOAT_HORN));
		}
		for (ItemStack s : watched) {
			if (mc.player.getCooldowns().isOnCooldown(s)) list.add(s);
		}
		return list;
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return !active(mc).isEmpty();
	}

	@Override
	public int width(Minecraft mc) {
		return 80;
	}

	@Override
	public int height(Minecraft mc) {
		return Math.max(1, active(mc).size()) * ROW + 2;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		accentPanel(g, left, top, width(mc), height(mc));
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		int y = top + 1;
		for (ItemStack s : active(mc)) {
			float left01 = mc.player.getCooldowns().getCooldownPercent(s, partial);
			g.item(s, left + 3, y + 1);
			int bx = left + 23;
			int bw = width(mc) - 28;
			g.fill(bx, y + 8, bx + bw, y + 10, 0x40FFFFFF);
			g.fill(bx, y + 8, bx + Math.round(bw * (1 - left01)), y + 10, accent());
			y += ROW;
		}
	}
}
