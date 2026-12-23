package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.Quads;
import com.stellarclient.module.Category;
import com.stellarclient.setting.BooleanSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/** Your main inventory (the 27 slots above the hotbar) on screen. */
public class InventoryHudModule extends HudModule {
	private static final int SLOT = 18;

	public final BooleanSetting hideWhenEmpty = add(new BooleanSetting("hide_when_empty", "Hide when empty", true));

	public InventoryHudModule() {
		super("inventory_hud", "Inventory HUD", "A preview of your inventory, so you can see what you carry without opening it.",
			Category.HUD, false, 4, 160, false, false);
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		if (mc.player == null) return false;
		// The real inventory is on screen; a copy behind it is only clutter.
		if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) return false;
		if (!hideWhenEmpty.get()) return true;
		for (int i = 9; i < 36; i++) if (!mc.player.getInventory().getItem(i).isEmpty()) return true;
		return false;
	}

	@Override
	public int width(Minecraft mc) {
		return 9 * SLOT + 4;
	}

	@Override
	public int height(Minecraft mc) {
		return 3 * SLOT + 4;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		accentPanel(g, left, top, width(mc), height(mc));
		Quads slots = new Quads(g, 27);
		for (int i = 0; i < 27; i++) {
			int x = left + 2 + (i % 9) * SLOT, y = top + 2 + (i / 9) * SLOT;
			slots.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0x22FFFFFF);
		}
		slots.draw();
		if (mc.player == null) return;
		for (int i = 0; i < 27; i++) {
			int x = left + 2 + (i % 9) * SLOT, y = top + 2 + (i / 9) * SLOT;
			ItemStack stack = mc.player.getInventory().getItem(9 + i);
			if (stack.isEmpty()) continue;
			g.item(stack, x + 1, y + 1);
			g.itemDecorations(mc.font, stack, x + 1, y + 1);
		}
	}
}
