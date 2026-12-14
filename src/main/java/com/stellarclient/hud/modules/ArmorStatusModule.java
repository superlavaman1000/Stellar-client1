package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.Theme;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Worn armor plus the held item, each with remaining durability (or stack size). */
public class ArmorStatusModule extends HudModule {
	private static final EquipmentSlot[] SLOTS = {
		EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND
	};
	private static final int ROW = 18;
	private static final int PAD = 3;

	public ArmorStatusModule() {
		super("armor_status", "Armor Status", "Armor and held item with durability.", 4, 40, true, true);
	}

	private List<ItemStack> items(Minecraft mc) {
		List<ItemStack> list = new ArrayList<>();
		if (mc.player == null) return list;
		for (EquipmentSlot slot : SLOTS) {
			ItemStack stack = mc.player.getItemBySlot(slot);
			if (!stack.isEmpty()) list.add(stack);
		}
		return list;
	}

	private static String label(ItemStack stack) {
		if (stack.isDamageableItem()) {
			return Integer.toString(stack.getMaxDamage() - stack.getDamageValue());
		}
		return stack.getCount() > 1 ? Integer.toString(stack.getCount()) : "";
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return !items(mc).isEmpty();
	}

	@Override
	public int width(Minecraft mc) {
		int text = 0;
		for (ItemStack stack : items(mc)) {
			text = Math.max(text, mc.font.width(label(stack)));
		}
		return PAD * 2 + 16 + (text > 0 ? 4 + text : 0);
	}

	@Override
	public int height(Minecraft mc) {
		return PAD * 2 + items(mc).size() * ROW - 2;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		accentPanel(g, left, top, width(mc), height(mc));
		int y = top + PAD;
		for (ItemStack stack : items(mc)) {
			g.item(stack, left + PAD, y);
			String label = label(stack);
			int color = text();
			if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
				color = Theme.ratioColor(1f - (float) stack.getDamageValue() / stack.getMaxDamage());
			}
			g.text(mc.font, label, left + PAD + 20, y + 4, color, true);
			y += ROW;
		}
	}
}
