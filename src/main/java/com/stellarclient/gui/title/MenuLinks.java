package com.stellarclient.gui.title;

import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;

/** Small buttons shared by the title screen and the Esc menu. */
public final class MenuLinks {
	private MenuLinks() {
	}

	/** A quiet grey text link (the Esc menu's secondary row: Advancements, Statistics, ...). */
	public static Button muted(String text, Runnable onClick) {
		return new Button(text, TextRole.SMALL, Button.Variant.GHOST, onClick) {
			{
				padX = 5;
				h = Tokens.H_SMALL;
			}

			@Override
			protected void draw(Ctx c) {
				float hv = hoverAmount();
				if (!enabled) Paint.pushAlpha(0.4f);
				if (hv > 0.01f) Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL, Theme.withAlpha(0xFFFFFF, Math.round(0x14 * hv)));
				int color = Theme.mix(Tokens.TEXT_MUTED, Tokens.TEXT, hv);
				color = Theme.mix(color, Tokens.TEXT_LABEL, pressAmount());
				drawContent(c, color);
				if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, Tokens.R_CONTROL + 1.5f, 1, Tokens.accent());
				if (!enabled) Paint.popAlpha();
			}
		};
	}

	/**
	 * Feather's "QUIT GAME": accent caps with wide letter spacing over a soft accent glow, no box. The glow
	 * brightens on hover.
	 */
	public static Button glowLink(String caps, Runnable onClick) {
		return new Button(caps, TextRole.STRONG, Button.Variant.LINK, onClick) {
			private static final float TRACK = 1.6f;

			{
				h = Tokens.H_CONTROL;
				padX = 10;
			}

			@Override
			public float prefWidth() {
				return (float) Math.ceil(Text.widthTracked(TextRole.STRONG, label.text(), TRACK) + padX * 2);
			}

			@Override
			protected void draw(Ctx c) {
				float hv = hoverAmount();
				float cx = x + w / 2f;
				float cy = y + h / 2f;
				int accent = Tokens.accent();
				Paint.glow(c.g, cx, cy, w * 0.62f, h * 0.95f, Theme.withAlpha(accent, Math.round(0x2E + 0x2A * hv)));
				int color = Theme.mix(Theme.mix(accent, 0xFFFFFFFF, 0.25f), 0xFFFFFFFF, hv * 0.6f);
				color = Theme.mix(color, Tokens.accentPressed(), pressAmount());
				float tw = Text.widthTracked(TextRole.STRONG, label.text(), TRACK);
				Text.drawTracked(c.g, TextRole.STRONG, label.text(), cx - tw / 2f, cy, TRACK, color);
				if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, Tokens.R_CONTROL + 1.5f, 1, accent);
			}
		};
	}

	/**
	 * The one accent button of a Feather-style menu column (Stellar Mods, Stellar Settings): solid accent on
	 * the left fading into a dark accent on the right, like Feather's STORE button, with a soft glow on hover.
	 */
	public static Button featherPrimary(String text, Runnable onClick) {
		return new Button(text, Button.Variant.PRIMARY, onClick) {
			@Override
			protected void draw(Ctx c) {
				float hv = hoverAmount();
				float pr = pressAmount();
				if (!enabled) Paint.pushAlpha(0.4f);
				int accent = Tokens.accent();
				int left = Theme.mix(Theme.mix(accent, Tokens.accentHover(), hv), Tokens.accentPressed(), pr);
				int right = Theme.mix(Theme.mix(accent, 0xFF0E1114, 0.72f - 0.12f * hv), 0xFF000000, pr * 0.2f);
				if (hv > 0.01f) Paint.glow(c.g, x + w * 0.4f, y + h / 2f, w * 0.6f, h * 1.1f, Theme.withAlpha(accent, Math.round(0x38 * hv)));
				float r = Tokens.R_CONTROL;
				Paint.gradientH(c.g, x, y, w, h, r, left, Theme.withAlpha(right, 0xEB));
				Paint.outline(c.g, x, y, w, h, r, 1, Theme.withAlpha(0xFFFFFF, 0x14 + Math.round(0x10 * hv)));
				drawContent(c, Tokens.TEXT);
				if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.accent());
				if (!enabled) Paint.popAlpha();
			}
		};
	}
}
