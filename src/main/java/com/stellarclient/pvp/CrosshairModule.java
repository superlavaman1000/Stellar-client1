package com.stellarclient.pvp;

import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
//? if !=1.21.4 {
//? if =1.21.2
/*import net.minecraft.client.gui.components.debug.DebugScreenEntries;*/
//? if >=1.21.9
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
//?}
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;

/**
 * Replaces the vanilla crosshair with a configurable one. Sizes are in real screen pixels,
 * so the crosshair looks the same at every GUI scale.
 */
public class CrosshairModule extends Module {
	public final ModeSetting style = add(new ModeSetting("style", "Style", "Cross", "Cross", "T", "X", "Dot", "Circle", "Box"));
	public final NumberSetting size = add(new NumberSetting("size", "Size", 8, 2, 30, 1, "px"));
	public final NumberSetting gap = add(new NumberSetting("gap", "Gap", 3, 0, 20, 1, "px"));
	public final NumberSetting thickness = add(new NumberSetting("thickness", "Thickness", 2, 1, 8, 1, "px"));
	public final ColorSetting color = add(new ColorSetting("color", "Color", Theme.TEXT));
	public final BooleanSetting outline = add(new BooleanSetting("outline", "Outline", true));
	public final BooleanSetting centerDot = add(new BooleanSetting("center_dot", "Center dot", false));
	public final BooleanSetting dynamic = add(new BooleanSetting("dynamic", "Dynamic gap", false));
	public final BooleanSetting targetHighlight = add(new BooleanSetting("target_highlight", "Change color on target", true));
	public final ColorSetting targetColor = add(new ColorSetting("target_color", "Target color", 0xFFF87171));
	public final BooleanSetting thirdPerson = add(new BooleanSetting("third_person", "Show in third person", false));

	private float spread;

	public CrosshairModule() {
		super("crosshair", "Custom Crosshair", "Your own crosshair: style, size, gap, color and outline.", Category.PVP, false);
	}

	public void register() {
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (g, delta) -> {
			Minecraft mc = Minecraft.getInstance();
			if (enabled && canDraw(mc)) {
				g.nextStratum();
				render(g, mc);
			} else {
				vanilla.extractRenderState(g, delta);
			}
		});
	}

	/** Spectator mode and the F3 3D crosshair keep their vanilla behavior. */
	private boolean canDraw(Minecraft mc) {
		if (mc.player == null || mc.gameMode == null) return false;
		if (mc.gameMode.getPlayerMode() == GameType.SPECTATOR) return false;
		//? if !=1.21.4 {
		//? if <1.21.2 || =1.21.6 {
		/*if (mc.getDebugOverlay().showDebugScreen() && !mc.player.isReducedDebugInfo() && !mc.options.reducedDebugInfo().get()) return false;
		*///?} else if >1.21.2 <1.21.9 {
		/*if (mc.getDebugOverlay().showDebugScreen() && !mc.player.isReducedDebugInfo() && !mc.options.reducedDebugInfo().get()) return false; // the 3D crosshair
		*///?} else
		if (mc.debugEntries.isCurrentlyEnabled(DebugScreenEntries.THREE_DIMENSIONAL_CROSSHAIR)) return false;
		//?} else {
		/*if (mc.getDebugOverlay().showDebugScreen() && !mc.showOnlyReducedInfo()) return false;
		*///?}
		return true;
	}

	@Override
	public void tick(Minecraft mc) {
		float target = 0;
		if (dynamic.get() && mc.player != null) {
			double dx = mc.player.getX() - mc.player.xo;
			double dz = mc.player.getZ() - mc.player.zo;
			if (dx * dx + dz * dz > 0.003) target += 3;
			if (!mc.player.onGround()) target += 4;
			target += (1 - mc.player.getAttackStrengthScale(0)) * 6;
		}
		spread += (target - spread) * 0.5f;
	}

	private void render(GuiGraphicsExtractor g, Minecraft mc) {
		boolean firstPerson = mc.options.getCameraType().isFirstPerson();
		if (!firstPerson && !thirdPerson.get()) return;
		boolean onTarget = mc.crosshairPickEntity instanceof LivingEntity living && living.isAlive();
		int c = targetHighlight.get() && onTarget ? targetColor.get() : color.get();
		// Crosshair Indicators draws a square instead while your target is in reach.
		if (!com.stellarclient.module.Modules.CROSSHAIR_INDICATORS.hidesCrosshair(mc)) draw(g, mc, g.guiWidth() / 2, g.guiHeight() / 2, Math.round(spread), c);

		if (firstPerson && !com.stellarclient.module.Modules.CROSSHAIR_INDICATORS.drawsCharge() && mc.options.attackIndicator().get() == AttackIndicatorStatus.CROSSHAIR) {
			float strength = mc.player.getAttackStrengthScale(0);
			if (strength < 1) {
				int x = g.guiWidth() / 2 - 8;
				int y = g.guiHeight() / 2 + 9;
				g.fill(x, y, x + 16, y + 2, 0x80000000);
				g.fill(x, y, x + Math.round(16 * strength), y + 2, c);
			}
		}
	}

	/** Draws the crosshair centered on (cx, cy) in GUI coordinates. */
	public void draw(GuiGraphicsExtractor g, Minecraft mc, int cx, int cy, int extraGap, int c) {
		float s = (float) mc.getWindow().getGuiScale();
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(1 / s, 1 / s);
		if (outline.get()) shape(g, 0xFF000000, extraGap, 1);
		shape(g, c, extraGap, 0);
		g.pose().popMatrix();
	}

	/** One pass of the shape in real pixels around (0, 0); grow expands every rectangle for the outline. */
	private void shape(GuiGraphicsExtractor g, int c, int extraGap, int grow) {
		int len = size.get().intValue();
		int gp = gap.get().intValue() + extraGap;
		int t = thickness.get().intValue();
		int a = -t / 2;
		switch (style.get()) {
			case "Cross", "T" -> {
				rect(g, gp, a, gp + len, a + t, c, grow); // right
				rect(g, -gp - len, a, -gp, a + t, c, grow); // left
				rect(g, a, gp, a + t, gp + len, c, grow); // down
				if (style.is("Cross")) rect(g, a, -gp - len, a + t, -gp, c, grow); // up
			}
			case "X" -> {
				for (int i = gp; i < gp + len; i++) {
					rect(g, i + a, i + a, i + a + t, i + a + t, c, grow);
					rect(g, -i + a, i + a, -i + a + t, i + a + t, c, grow);
					rect(g, i + a, -i + a, i + a + t, -i + a + t, c, grow);
					rect(g, -i + a, -i + a, -i + a + t, -i + a + t, c, grow);
				}
			}
			case "Dot" -> disc(g, Math.max(1, len / 3), c, grow);
			case "Circle" -> ring(g, len, t, c, grow);
			case "Box" -> {
				rect(g, -len, -len, len, -len + t, c, grow);
				rect(g, -len, len - t, len, len, c, grow);
				rect(g, -len, -len + t, -len + t, len - t, c, grow);
				rect(g, len - t, -len + t, len, len - t, c, grow);
			}
			default -> {
			}
		}
		if (centerDot.get() && !style.is("Dot")) rect(g, a, a, a + t, a + t, c, grow);
	}

	private static void rect(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int c, int grow) {
		g.fill(x0 - grow, y0 - grow, x1 + grow, y1 + grow, c);
	}

	private static void disc(GuiGraphicsExtractor g, int r, int c, int grow) {
		int rr = r + grow;
		for (int y = -rr; y <= rr; y++) {
			int half = (int) Math.round(Math.sqrt(rr * rr - y * y + 0.25));
			g.fill(-half, y, half + 1, y + 1, c);
		}
	}

	private static void ring(GuiGraphicsExtractor g, int r, int t, int c, int grow) {
		double outer = r + 0.5 + grow;
		double inner = Math.max(0, r - t + 0.5 - grow);
		int lim = (int) Math.ceil(outer);
		for (int y = -lim; y <= lim; y++) {
			int runStart = Integer.MIN_VALUE;
			for (int x = -lim; x <= lim + 1; x++) {
				double d = Math.sqrt(x * x + y * y);
				boolean in = x <= lim && d <= outer && d >= inner;
				if (in && runStart == Integer.MIN_VALUE) runStart = x;
				if (!in && runStart != Integer.MIN_VALUE) {
					g.fill(runStart, y, x, y + 1, c);
					runStart = Integer.MIN_VALUE;
				}
			}
		}
	}

	@Override
	public int previewHeight() {
		return 56;
	}

	@Override
	public void drawPreview(GuiGraphicsExtractor g, Minecraft mc, int x, int y, int w, int h) {
		// A small sky-and-grass scene so the crosshair is judged against a real background.
		g.fillGradient(x, y, x + w, y + h * 2 / 3, 0xFF6E9BE0, 0xFFA9C6F0);
		g.fill(x, y + h * 2 / 3, x + w, y + h, 0xFF4E7A35);
		draw(g, mc, x + w / 2, y + h / 2, 0, color.get());
	}
}
