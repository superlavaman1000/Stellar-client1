package com.stellarclient.ui.widgets;

import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Ease;
import com.stellarclient.ui.anim.Tween;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.List;
import net.minecraft.util.FormattedCharSequence;

/**
 * The tooltip the root shows for a node's {@link Node#tooltip(String)} after the mouse rests on it
 * ({@link Tokens#TOOLTIP_DELAY_MS}): a small dark rounded box under the cursor, wrapped at 160 px,
 * kept on screen, fading in over 100 ms. You don't create these yourself.
 */
public final class Tooltip extends Node {
	private static final float MAX_W = 160;
	private String text;
	private List<FormattedCharSequence> lines;
	private float textW;
	private final Tween fade = new Tween(0);
	private boolean showing;
	private int scale;

	public void show(String text, float mx, float my, int screenW, int screenH) {
		int s = Text.guiScale();
		if (!text.equals(this.text) || s != scale) {
			this.text = text;
			this.scale = s;
			lines = Text.wrap(TextRole.SMALL, text, MAX_W);
			textW = 0;
			for (FormattedCharSequence l : lines) textW = Math.max(textW, Text.width(l));
		}
		if (!showing) {
			showing = true;
			fade.from(0, 1, 100, Ease.OUT_CUBIC);
		}
		float bw = textW + 10;
		float bh = lines.size() * TextRole.SMALL.lineHeight() + 6;
		float bx = Math.min(mx + 8, screenW - bw - 4);
		float by = my + 12;
		if (by + bh > screenH - 4) by = my - bh - 6;
		bounds(Math.max(4, bx), Math.max(4, by), bw, bh);
	}

	public void hide() {
		showing = false;
	}

	@Override
	protected void draw(Ctx c) {
		Paint.pushAlpha(fade.update(c.dt));
		Paint.shadow(c.g, x, y, w, h, Tokens.R_CONTROL, 4, 1, Tokens.SHADOW);
		Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL, Tokens.TOOLTIP);
		Paint.outline(c.g, x, y, w, h, Tokens.R_CONTROL, 1, Tokens.HAIRLINE);
		Text.drawWrapped(c.g, TextRole.SMALL, lines, x + 5, y + 3, Tokens.g(0xFFE6E6E6));
		Paint.popAlpha();
	}
}
