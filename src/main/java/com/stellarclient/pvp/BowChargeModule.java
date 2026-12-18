package com.stellarclient.pvp;

import com.stellarclient.StellarClient;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * How far your bow (or crossbow) is drawn, around the crosshair: red while the shot would still be weak,
 * orange when it's nearly there, and green with a little pulse once it's fully drawn.
 */
public class BowChargeModule extends Module {
	public final ModeSetting style = add(new ModeSetting("style", "Style", "Ring", "Ring", "Bar"));
	public final NumberSetting scale = add(new NumberSetting("scale", "Size", 100, 50, 200, 10, "%"));

	static final int FRESH = 0xFFFF4A4A, ALMOST = 0xFFFF9A2E, DONE = 0xFF5BE37A;
	/** Below this much power the shot is still weak (a bow reaches it about halfway through the draw). */
	private static final float ALMOST_AT = 0.55F;

	private long fullAt = -1;

	public BowChargeModule() {
		super("bow_charge", "Bow Charge",
			"Shows how far your bow is drawn around the crosshair: red when you start, orange when it's nearly ready, green when it's fully drawn.",
			Category.PVP, false);
	}

	public void register() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "bow_charge"),
			this::render);
	}

	/** The draw, 0 to 1, or -1 when you aren't drawing a bow or loading a crossbow. */
	public static float charge(Player player, float partial) {
		if (player == null || !player.isUsingItem()) return -1;
		ItemStack stack = player.getUseItem();
		float ticks = player.getTicksUsingItem() + partial;
		if (stack.getItem() instanceof BowItem) {
			float f = ticks / BowItem.MAX_DRAW_DURATION;
			return Math.min(1, (f * f + f * 2) / 3);
		}
		if (stack.getItem() instanceof CrossbowItem && !CrossbowItem.isCharged(stack)) {
			int duration = Math.max(1, CrossbowItem.getChargeDuration(stack, player));
			return Math.min(1, ticks / duration);
		}
		return -1;
	}

	/** The colour for a draw: red, then orange, then green when full. */
	public static int color(float charge) {
		return charge >= 1 ? DONE : charge >= ALMOST_AT ? ALMOST : FRESH;
	}

	private void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (!enabled || mc.player == null || mc.gameMode == null || mc.gameMode.getPlayerMode() == GameType.SPECTATOR) return;
		if (!mc.options.getCameraType().isFirstPerson()) return;
		float charge = charge(mc.player, delta.getGameTimeDeltaPartialTick(false));
		long now = System.currentTimeMillis();
		if (charge < 0) {
			fullAt = -1;
			return;
		}
		if (charge < 1) fullAt = -1;
		else if (fullAt < 0) fullAt = now;
		// a short pop when the bow is fully drawn
		float since = fullAt < 0 ? 1 : (now - fullAt) / 1000f;
		float pop = since < 0.18f ? 1 + 0.18f * Mth.sin(since / 0.18f * Mth.PI) : 1;
		int c = color(charge);

		float gs = (float) mc.getWindow().getGuiScale();
		float u = gs * scale.get().floatValue() / 100f;
		g.pose().pushMatrix();
		g.pose().translate(g.guiWidth() / 2, g.guiHeight() / 2);
		g.pose().scale(1 / gs, 1 / gs);
		if (style.is("Bar")) {
			int w = Math.round(20 * u * pop), h = Math.max(2, Math.round(1.6f * u));
			int x = -w / 2, y = Math.round(9 * u);
			g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0x90000000);
			g.fill(x, y, x + Math.round(w * charge), y + h, c);
		} else {
			// just outside Crosshair Indicators' attack ring, inside its hit arrows
			float r = 13 * u * pop;
			int t = Math.max(2, Math.round(u * 1.1f));
			CrosshairIndicatorsModule.ring(g, r, t, 0, Math.PI * 2, 0x66000000);
			CrosshairIndicatorsModule.ring(g, r, t, 0, Math.PI * 2 * charge, CrosshairIndicatorsModule.withAlpha(c, 0.95f));
		}
		g.pose().popMatrix();
	}
}
