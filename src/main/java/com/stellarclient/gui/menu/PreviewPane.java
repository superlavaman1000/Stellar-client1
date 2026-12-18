package com.stellarclient.gui.menu;

import com.stellarclient.hud.HudModule;
import com.stellarclient.module.Module;
import com.stellarclient.pvp.CrosshairModule;
import com.stellarclient.ui.Backdrop;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Segmented;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;

/**
 * Feather's "Mod Preview" pane on a settings page: the mod's HUD element (or its own preview, such as the
 * crosshair) drawn live on a sample background, so every change shows straight away. The background can
 * be switched between the End scenes; the element is shown at its real scale when it fits.
 */
public final class PreviewPane extends Node {
	private static final List<String> SCENES = List.of("Forest", "Pillars", "Storm");
	private static String scene = "Forest";

	private final Module module;
	private final Segmented sceneSwitch;

	public PreviewPane(Module module) {
		this.module = module;
		this.sceneSwitch = add(new Segmented(SCENES, () -> scene, s -> scene = s));
		sceneSwitch.tooltip("Background");
	}

	/** True when the module has something to preview. */
	public static boolean supports(Module m) {
		return m instanceof HudModule || m.previewHeight() > 0;
	}

	private float boxBottom() {
		return y + h - Tokens.H_SMALL - 8;
	}

	@Override
	protected void layout() {
		float sw = Math.min(sceneSwitch.prefWidth(), w);
		sceneSwitch.bounds(x + w - sw, y + h - Tokens.H_SMALL, sw, Tokens.H_SMALL);
	}

	@Override
	protected void draw(Ctx c) {
		Text.drawTracked(c.g, TextRole.STRONG, "PREVIEW", x, y + 5, 0.8f, Tokens.g(0xFFD5D7DA));
		float bx = x;
		float by = y + 14;
		float bw = w;
		float bh = boxBottom() - by;
		if (bh < 20) return;
		float r = Tokens.R_PANEL;
		Backdrop.Image img = Backdrop.IMAGES.get(Math.max(0, SCENES.indexOf(scene)));
		// Cover-fit the scene into the box.
		float imgAspect = img.w() / (float) img.h();
		float boxAspect = bw / bh;
		float u0 = 0, v0 = 0, u1 = 1, v1 = 1;
		if (imgAspect > boxAspect) {
			float keep = boxAspect / imgAspect;
			u0 = (1 - keep) / 2f;
			u1 = u0 + keep;
		} else {
			float keep = imgAspect / boxAspect;
			v0 = (1 - keep) / 2f;
			v1 = v0 + keep;
		}
		Paint.image(c.g, img.sharp(), bx, by, bw, bh, r, u0, v0, u1, v1, 0xFFFFFFFF);
		Paint.outline(c.g, bx, by, bw, bh, r, 1, Tokens.HAIRLINE);

		Minecraft mc = Minecraft.getInstance();
		int ix = (int) Math.ceil(bx + 1);
		int iy = (int) Math.ceil(by + 1);
		int iw = (int) Math.floor(bw - 2);
		int ih = (int) Math.floor(bh - 2);
		c.g.enableScissor(ix, iy, ix + iw, iy + ih);
		String caption = null;
		try {
			if (module instanceof HudModule hud) {
				int uw = Math.max(1, hud.unscaledWidth(mc));
				int uh = Math.max(1, hud.unscaledHeight(mc));
				float s = Math.min(hud.scaleFactor(), Math.min((iw - 16f) / uw, (ih - 16f) / uh));
				s = Math.max(0.25f, s);
				int left = Math.round(ix + (iw - uw * s) / 2f);
				int top = Math.round(iy + (ih - uh * s) / 2f);
				hud.drawAt(c.g, mc, left, top, s);
				caption = s + 0.001f < hud.scaleFactor() ? String.format(Locale.ROOT, "Shown at %.2fx to fit", s)
					: String.format(Locale.ROOT, "Scale %.2fx", hud.scaleFactor());
			} else if (module instanceof CrosshairModule ch) {
				// The crosshair straight on the scene, twice its size so the details read.
				c.g.pose().pushMatrix();
				c.g.pose().translate(ix + iw / 2, iy + ih / 2);
				c.g.pose().scale(2, 2);
				ch.draw(c.g, mc, 0, 0, 0, ch.color.get());
				c.g.pose().popMatrix();
				caption = "Shown at 2x";
			} else {
				int ph = Math.min(ih, module.previewHeight() * 2);
				module.drawPreview(c.g, mc, ix, iy + (ih - ph) / 2, iw, ph);
			}
		} catch (RuntimeException e) {
			caption = "Preview shows in a world";
		}
		c.g.disableScissor();
		if (caption != null) {
			float tw = Text.width(TextRole.CAPTION, caption) + 8;
			Paint.rect(c.g, bx + 4, by + bh - 13, tw, 9, Tokens.R_CONTROL, 0x99000000);
			Text.drawMid(c.g, TextRole.CAPTION, caption, bx + 8, by + bh - 8.5f, 0xFFD5D7DA);
		}
		Text.drawMid(c.g, TextRole.CAPTION, "Background", x, y + h - Tokens.H_SMALL / 2f, Tokens.TEXT_LABEL);
	}
}
