package dev.stellarclient.hud;

import dev.stellarclient.StellarClient;
import dev.stellarclient.core.Rect;
import dev.stellarclient.core.WidgetLayout;
import dev.stellarclient.module.HudModule;
import dev.stellarclient.module.Size;
import dev.stellarclient.ui.HudEditorScreen;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Draws enabled widgets each frame. No IO or allocation-heavy work happens here. */
public final class HudRenderer {
	private HudRenderer() {
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.options.hideGui || mc.getDebugOverlay().showDebugScreen() || mc.screen instanceof HudEditorScreen) {
			return;
		}
		int sw = g.guiWidth();
		int sh = g.guiHeight();
		for (HudModule m : StellarClient.modules().all()) {
			if (m.config().enabled && !m.config().layout.hidden) {
				draw(g, mc, m, m.config().layout, false, sw, sh);
			}
		}
	}

	/** Measures and draws one widget at its layout. Returns its screen rect and base size, or null when hidden. */
	public static Placed draw(GuiGraphics g, Minecraft mc, HudModule m, WidgetLayout layout, boolean allowSample,
			int sw, int sh) {
		Size size = m.measure(mc, mc.font, allowSample);
		if (size == null) {
			return null;
		}
		Rect r = layout.resolve(sw, sh, Math.round(size.w() * layout.scale), Math.round(size.h() * layout.scale));
		g.pose().pushPose();
		g.pose().translate(r.x(), r.y(), 0);
		g.pose().scale(layout.scale, layout.scale, 1);
		m.render(g, mc, mc.font, size);
		g.pose().popPose();
		return new Placed(r, size, m.isShowingSample());
	}

	public record Placed(Rect rect, Size base, boolean sample) {
	}
}
