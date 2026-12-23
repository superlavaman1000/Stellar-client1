package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.HudText;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.setting.NumberSetting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Lists worn and held items that are about to break, including shields and elytra. */
public class DurabilityWarningModule extends HudModule {
	private static final EquipmentSlot[] SLOTS = {
		EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
	};
	private final NumberSetting threshold = add(new NumberSetting("threshold", "Warn below", 15, 1, 50, 1, "%"));

	public DurabilityWarningModule() {
		super("durability_warning", "Durability Warning", "Warns when armor, weapons or shields are about to break.", Category.PVP, false, 4, 120, true, false);
	}

	private static int percent(ItemStack s) {
		return Math.round(100f * (s.getMaxDamage() - s.getDamageValue()) / s.getMaxDamage());
	}

	/** The items of the drawing going on, or null when they still have to be looked up. */
	private List<ItemStack> kept;

	@Override
	protected void forget() {
		kept = null;
	}

	private List<ItemStack> low(Minecraft mc) {
		if (!holding()) return find(mc);
		if (kept == null) kept = find(mc);
		return kept;
	}

	private List<ItemStack> find(Minecraft mc) {
		List<ItemStack> list = new ArrayList<>();
		if (mc.player == null) return list;
		for (EquipmentSlot slot : SLOTS) {
			ItemStack s = mc.player.getItemBySlot(slot);
			if (!s.isEmpty() && s.isDamageableItem() && percent(s) <= threshold.get()) list.add(s);
		}
		return list;
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return !low(mc).isEmpty();
	}

	@Override
	public int width(Minecraft mc) {
		return 52;
	}

	@Override
	public int height(Minecraft mc) {
		return Math.max(1, low(mc).size()) * 18 + 2;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		accentPanel(g, left, top, width(mc), height(mc));
		boolean blink = (System.currentTimeMillis() / 400) % 2 == 0;
		int y = top + 1;
		for (ItemStack s : low(mc)) {
			g.item(s, left + 3, y + 1);
			int p = percent(s);
			HudText.draw(g, mc.font, p + "%", left + 23, y + 5, p <= 5 && blink ? Theme.TEXT : Theme.BAD, true);
			y += 18;
		}
	}
}
