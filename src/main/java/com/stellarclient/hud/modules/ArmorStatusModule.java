package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.HudText;
import com.stellarclient.hud.Theme;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * Worn armor plus the held item (and the offhand item, if you switch it on) with remaining durability or
 * stack size. Shown as a list you can place anywhere, or as extra hotbar slots right beside the hotbar.
 * Durability can be a number, a percentage, a bar or hidden.
 */
public class ArmorStatusModule extends HudModule {
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final Identifier HOTBAR = Identifier.withDefaultNamespace("hud/hotbar");
	private static final int ROW = 18;
	private static final int PAD = 3;

	public final ModeSetting style = add(new ModeSetting("style", "Style", "List", "List", "Next to hotbar"));
	public final ModeSetting side = add(new ModeSetting("side", "Hotbar side", "Left", "Left", "Right"));
	public final ModeSetting durability = add(new ModeSetting("durability", "Durability", "Number", "Number", "Percent", "Bar", "Off"));
	public final BooleanSetting held = add(new BooleanSetting("held", "Include held item", true));
	public final BooleanSetting offhand = add(new BooleanSetting("offhand", "Include offhand item", false));

	public ArmorStatusModule() {
		super("armor_status", "Armor Status", "Armor, held and offhand items with durability, as a list or beside your hotbar.", 4, 40, true, true);
	}

	private boolean nextToHotbar() {
		return style.is("Next to hotbar");
	}

	/** The items of the drawing going on, or null when they still have to be looked up. */
	private List<ItemStack> kept;

	@Override
	protected void forget() {
		kept = null;
	}

	private List<ItemStack> items(Minecraft mc) {
		if (!holding()) return find(mc);
		if (kept == null) kept = find(mc);
		return kept;
	}

	private List<ItemStack> find(Minecraft mc) {
		List<ItemStack> list = new ArrayList<>();
		if (mc.player == null) return list;
		for (EquipmentSlot slot : ARMOR) {
			ItemStack stack = mc.player.getItemBySlot(slot);
			if (!stack.isEmpty()) list.add(stack);
		}
		if (held.get()) {
			ItemStack hand = mc.player.getItemBySlot(EquipmentSlot.MAINHAND);
			if (!hand.isEmpty()) list.add(hand);
		}
		if (offhand.get()) {
			ItemStack off = mc.player.getItemBySlot(EquipmentSlot.OFFHAND);
			if (!off.isEmpty()) list.add(off);
		}
		return list;
	}

	/** Remaining durability as chosen ("" for none or not damageable; stack size for stackables in the list). */
	private String label(ItemStack stack, boolean list) {
		if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
			int left = stack.getMaxDamage() - stack.getDamageValue();
			return switch (durability.get()) {
				case "Number" -> Integer.toString(left);
				case "Percent" -> Math.round(left * 100f / stack.getMaxDamage()) + "%";
				default -> "";
			};
		}
		return list && stack.getCount() > 1 ? Integer.toString(stack.getCount()) : "";
	}

	private static float fraction(ItemStack stack) {
		return stack.isDamageableItem() && stack.getMaxDamage() > 0 ? 1f - (float) stack.getDamageValue() / stack.getMaxDamage() : 1f;
	}

	// ---------- list style (placed in the HUD editor) ----------

	@Override
	public boolean shouldRender(Minecraft mc) {
		return !nextToHotbar() && !items(mc).isEmpty();
	}

	@Override
	public int width(Minecraft mc) {
		int text = 0;
		for (ItemStack stack : items(mc)) text = Math.max(text, HudText.width(mc.font, label(stack, true)));
		if (durability.is("Bar")) text = Math.max(text, 22);
		return PAD * 2 + 16 + (text > 0 ? 4 + text : 0);
	}

	@Override
	public int height(Minecraft mc) {
		return PAD * 2 + items(mc).size() * ROW - 2;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		accentPanel(g, left, top, unscaledWidth(mc), unscaledHeight(mc));
		int y = top + PAD;
		for (ItemStack stack : items(mc)) {
			g.item(stack, left + PAD, y);
			boolean damageable = stack.isDamageableItem() && stack.getMaxDamage() > 0;
			int color = damageable ? Theme.ratioColor(fraction(stack)) : text();
			if (durability.is("Bar") && damageable) {
				int bx = left + PAD + 20, by = y + 6;
				g.fill(bx, by, bx + 22, by + 4, 0xC0000000);
				g.fill(bx, by, bx + Math.max(1, Math.round(22 * fraction(stack))), by + 4, color);
			} else {
				HudText.draw(g, mc.font, label(stack, true), left + PAD + 20, y + 4, color, true);
			}
			y += ROW;
		}
	}

	// ---------- hotbar style ----------

	@Override
	public void renderScreenOverlay(GuiGraphicsExtractor g, Minecraft mc) {
		if (!nextToHotbar() || mc.player == null || mc.player.isSpectator()) return;
		List<ItemStack> items = items(mc);
		if (items.isEmpty()) return;
		int n = items.size();
		int stripW = n * 20 + 2;
		int center = g.guiWidth() / 2;
		int y = g.guiHeight() - 22;
		// Keep clear of the offhand slot and the attack indicator, wherever the player has them.
		boolean offhandLeft = mc.player.getMainArm() == HumanoidArm.RIGHT;
		boolean offhand = !mc.player.getOffhandItem().isEmpty();
		int x;
		if (side.is("Left")) {
			int edge = center - 91 - (offhand && offhandLeft ? 29 : 0) - (!offhandLeft ? 22 : 0) - 4;
			x = edge - stripW;
		} else {
			int edge = center + 91 + (offhand && !offhandLeft ? 29 : 0) + (offhandLeft ? 22 : 0) + 4;
			x = edge;
		}
		// On a narrow window the strip stays on screen.
		x = Math.max(1, Math.min(x, g.guiWidth() - stripW - 1));
		// The vanilla hotbar's own look: its left part, then its right edge.
		g.blitSprite(RenderPipelines.GUI_TEXTURED, HOTBAR, 182, 22, 0, 0, x, y, stripW - 1, 22);
		g.blitSprite(RenderPipelines.GUI_TEXTURED, HOTBAR, 182, 22, 181, 0, x + stripW - 1, y, 1, 22);
		for (int i = 0; i < n; i++) {
			ItemStack stack = items.get(i);
			int sx = x + 3 + i * 20, sy = y + 3;
			g.item(stack, sx, sy);
			if (durability.is("Bar") || !stack.isDamageableItem()) {
				// Vanilla's own decorations: the durability bar, or the stack size of totems, pearls, blocks...
				g.itemDecorations(mc.font, stack, sx, sy);
			} else {
				String text = label(stack, false);
				if (!text.isEmpty()) {
					// Small text just above the slot, coloured by how worn it is.
					float s = 0.75f;
					int tw = Math.round(HudText.width(mc.font, text) * s);
					g.pose().pushMatrix();
					g.pose().translate(sx + 8 - tw / 2f, y - 7);
					g.pose().scale(s, s);
					HudText.draw(g, mc.font, text, 0, 0, Theme.ratioColor(fraction(stack)), true);
					g.pose().popMatrix();
				}
			}
		}
	}
}
