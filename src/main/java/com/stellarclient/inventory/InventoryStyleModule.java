package com.stellarclient.inventory;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.ui.Tokens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** How the inventory, chests, crafting tables, furnaces and other container screens look: Dark, Midnight, Glass, Clear or your own. */
public class InventoryStyleModule extends Module {
	public static final String VANILLA = "Vanilla";
	public static final String DARK = "Dark";
	public static final String MIDNIGHT = "Midnight";
	public static final String GLASS = "Glass";
	public static final String CLEAR = "Clear";
	public static final String CUSTOM = "Custom";

	public final ModeSetting preset = add("Style", new ModeSetting("preset", "Style", DARK, VANILLA, DARK, MIDNIGHT, GLASS, CLEAR, CUSTOM),
		"Midnight follows your client accent. Custom uses the options below.");

	public final ColorSetting panelColor = add(CUSTOM, new ColorSetting("panel_color", "Panel colour", 0xFF1A1D24));
	public final NumberSetting panelOpacity = add(CUSTOM, new NumberSetting("panel_opacity", "Panel opacity", 90, 0, 100, 5, "%"));
	public final ColorSetting slotColor = add(CUSTOM, new ColorSetting("slot_color", "Slot colour", 0xFF0C0E12));
	public final NumberSetting slotOpacity = add(CUSTOM, new NumberSetting("slot_opacity", "Slot opacity", 85, 0, 100, 5, "%"));
	public final ColorSetting slotBorder = add(CUSTOM, new ColorSetting("slot_border", "Slot border", 0xFF2C313A));
	public final NumberSetting roundness = add(CUSTOM, new NumberSetting("roundness", "Corner roundness", 6, 0, 12, 1, "px"));
	public final NumberSetting shade = add(CUSTOM, new NumberSetting("shade", "Shade (top to bottom)", 35, 0, 100, 5, "%"));
	public final BooleanSetting accentStrip = add(CUSTOM, new BooleanSetting("accent_strip", "Accent strip along the top", true));
	public final ColorSetting outlineColor = add(CUSTOM, new ColorSetting("outline_color", "Outline and strip colour", 0xFF8B5CF6));
	public final ColorSetting hoverColor = add(CUSTOM, new ColorSetting("hover_color", "Hovered slot highlight", 0xFFFFFFFF));
	public final ColorSetting titleColor = add(CUSTOM, new ColorSetting("title_color", "Title text colour", 0xFFE6E8EB));
	public final BooleanSetting titleShadow = add(CUSTOM, new BooleanSetting("title_shadow", "Title text shadow", false));
	public final NumberSetting dim = add(CUSTOM, new NumberSetting("dim", "Background dim", 45, 0, 100, 5, "%"));
	public final BooleanSetting blur = add(CUSTOM, new BooleanSetting("blur", "Blur the world behind", false));

	public InventoryStyleModule() {
		super("inventory_style", "Inventory Style",
			"Restyle the inventory, chests, crafting tables, furnaces and other containers: Dark, Midnight, Glass, Clear or your own colours.", Category.INVENTORY, false);
	}

	/** The style to draw with this frame, or null to leave containers vanilla. */
	public InventoryStyle.Look look() {
		return enabled ? styleFor(preset.get()) : null;
	}

	/** The look a preset draws with, enabled or not (null for Vanilla). */
	public InventoryStyle.Look styleFor(String p) {
		int accent = Tokens.accent();
		return switch (p) {
			case DARK -> new InventoryStyle.Look(0xF2181B21, 0xFF0D0F13, 0xFF2B3038, 6, 0.35f, 0, 0xFF3A404A, 0x55FFFFFF, 0xFFE6E8EB, false, 0.45f, false);
			case MIDNIGHT -> new InventoryStyle.Look(
				InventoryStyle.alpha(InventoryStyle.mix(0xFF0A0D16, accent, 0.10f), 0xF4),
				InventoryStyle.mix(0xFF05070C, accent, 0.06f),
				InventoryStyle.mix(0xFF1A1E2A, accent, 0.30f), 7, 0.55f, accent,
				InventoryStyle.alpha(InventoryStyle.mix(0xFF2A2F3C, accent, 0.5f), 0xFF),
				InventoryStyle.alpha(accent, 0x70), InventoryStyle.mix(0xFFFFFFFF, accent, 0.25f), false, 0.55f, false);
			case GLASS -> new InventoryStyle.Look(0x7A161A22, 0x66050608, 0x38FFFFFF, 8, 0.25f, 0, 0x30FFFFFF, 0x50FFFFFF, 0xFFFFFFFF, true, 0.15f, true);
			case CLEAR -> new InventoryStyle.Look(0x14000000, 0x99000000, 0x50FFFFFF, 4, 0f, 0, 0, 0x60FFFFFF, 0xFFFFFFFF, true, 0.30f, false);
			case CUSTOM -> new InventoryStyle.Look(
				InventoryStyle.alpha(panelColor.get(), Math.round(panelOpacity.get().floatValue() * 2.55f)),
				InventoryStyle.alpha(slotColor.get(), Math.round(slotOpacity.get().floatValue() * 2.55f)),
				InventoryStyle.alpha(slotBorder.get(), 0xFF), roundness.get().floatValue(), shade.get().floatValue() / 100f,
				accentStrip.get() ? InventoryStyle.alpha(outlineColor.get(), 0xFF) : 0,
				InventoryStyle.alpha(outlineColor.get(), 0x90),
				InventoryStyle.alpha(hoverColor.get(), 0x60), InventoryStyle.alpha(titleColor.get(), 0xFF), titleShadow.get(),
				dim.get().floatValue() / 100f, blur.get());
			default -> null;
		};
	}

	@Override
	public int previewHeight() {
		return 78;
	}

	@Override
	public void drawPreview(GuiGraphicsExtractor g, Minecraft mc, int x, int y, int w, int h) {
		InventoryStyle.drawPreview(g, mc, styleFor(preset.get()), x, y, w, h);
	}
}
