package dev.stellarclient.modules;

import dev.stellarclient.core.Anchor;
import dev.stellarclient.core.WidgetLayout;
import dev.stellarclient.module.Category;
import dev.stellarclient.module.HudModule;
import dev.stellarclient.module.Setting;
import dev.stellarclient.module.Size;
import dev.stellarclient.ui.Theme;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The player's own worn armour with remaining durability. */
public final class ArmorModule extends HudModule {
	public static final int MIN_WIDTH = 44;
	private static final int ROW = 17;

	private final List<ItemStack> rows = new ArrayList<>();
	private final List<ItemStack> sample = List.of(
		damaged(new ItemStack(Items.DIAMOND_HELMET), 40),
		damaged(new ItemStack(Items.DIAMOND_CHESTPLATE), 120),
		damaged(new ItemStack(Items.DIAMOND_LEGGINGS), 300),
		damaged(new ItemStack(Items.DIAMOND_BOOTS), 400));

	public ArmorModule() {
		super("armor", "Armor", "Worn armor with remaining durability.", Category.PVP, "A");
		add(Setting.choice("display", "Show", "durability", "durability", "Durability", "percent", "Percentage"));
		add(Setting.integer("low", "Warn below", 20, 5, 50, 5, "%"));
		add(Setting.choice("order", "Order", "head", "head", "Helmet first", "feet", "Boots first"));
	}

	private static ItemStack damaged(ItemStack s, int damage) {
		s.setDamageValue(damage);
		return s;
	}

	@Override
	public boolean enabledByDefault() {
		return true;
	}

	@Override
	public WidgetLayout defaultLayout() {
		// Immediately right of the 182px hotbar: half hotbar + 6px gap + half widget width from the centre line.
		return new WidgetLayout(Anchor.BOTTOM_CENTER, 91 + 6 + MIN_WIDTH / 2, 1);
	}

	@Override
	public Size measure(Minecraft mc, Font font, boolean allowSample) {
		rows.clear();
		setShowingSample(false);
		if (mc.player != null) {
			// Inventory.armor is feet, legs, chest, head.
			for (int i = 3; i >= 0; i--) {
				ItemStack s = mc.player.getInventory().armor.get(i);
				if (!s.isEmpty()) {
					rows.add(s);
				}
			}
		}
		if (rows.isEmpty()) {
			if (!allowSample) {
				return null;
			}
			rows.addAll(sample);
			setShowingSample(true);
		}
		if (get("order").equals("feet")) {
			java.util.Collections.reverse(rows);
		}
		int textW = 0;
		for (ItemStack s : rows) {
			textW = Math.max(textW, font.width(label(s)));
		}
		return new Size(Math.max(MIN_WIDTH, 20 + textW + 3), rows.size() * ROW + 1);
	}

	@Override
	public void render(GuiGraphics g, Minecraft mc, Font font, Size size) {
		background(g, size.w(), size.h());
		int y = 1;
		for (ItemStack s : rows) {
			g.renderItem(s, 1, y);
			g.renderItemDecorations(font, s, 1, y);
			text(g, font, label(s), 20, y + 4, color(s));
			y += ROW;
		}
	}

	private String label(ItemStack s) {
		if (!s.isDamageableItem()) {
			return "";
		}
		int left = s.getMaxDamage() - s.getDamageValue();
		if (get("display").equals("percent")) {
			return Math.round(100f * left / s.getMaxDamage()) + "%";
		}
		return Integer.toString(left);
	}

	private int color(ItemStack s) {
		if (!s.isDamageableItem()) {
			return Theme.TEXT;
		}
		float pct = 100f * (s.getMaxDamage() - s.getDamageValue()) / s.getMaxDamage();
		int low = integer("low");
		if (pct <= low / 2f) {
			return Theme.ERROR;
		}
		return pct <= low ? Theme.WARNING : Theme.TEXT;
	}
}
