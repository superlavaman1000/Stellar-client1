package com.stellarclient.stats;

import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Ease;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.List;
import java.util.function.Supplier;

/**
 * A grid of statistic tiles (label, big value, a coloured marker, an optional note such as "+12% vs usual").
 * The values are read every frame, so the grid stays live. Tiles come in with a short staggered fade.
 * Used by the statistics, session summary and insights screens.
 */
public class StatGrid extends Node {
	/** One tile. {@code note} (may be null) is drawn small at the right of the value in {@code noteColor}. */
	public record Card(String label, String value, int color, boolean estimated, String note, int noteColor) {
		public Card(String label, String value, int color, boolean estimated) {
			this(label, value, color, estimated, null, 0);
		}
	}

	public static final float CARD_H = 29;
	public static final float GAP = 5;

	private final Supplier<List<Card>> cards;
	public int columns;
	private float age;

	public StatGrid(Supplier<List<Card>> cards, int columns) {
		this.cards = cards;
		this.columns = columns;
	}

	/** Plays the entrance again (after switching what the grid shows). */
	public void replay() {
		age = 0;
	}

	@Override
	public float prefHeight() {
		int rows = (cards.get().size() + columns - 1) / columns;
		return Math.max(0, rows * (CARD_H + GAP) - GAP);
	}

	@Override
	protected void draw(Ctx c) {
		List<Card> list = cards.get();
		age += c.dt * 1000f;
		float cw = (w - GAP * (columns - 1)) / columns;
		float mx = c.mouseX(this);
		float my = c.mouseY(this);
		for (int i = 0; i < list.size(); i++) {
			Card card = list.get(i);
			int col = i % columns;
			int row = i / columns;
			float cx = x + col * (cw + GAP);
			float cy = y + row * (CARD_H + GAP);
			float a = 1f;
			if (Tokens.motion()) {
				float delay = Math.min((row + col) * Tokens.STAGGER_MS, Tokens.STAGGER_MAX_MS - Tokens.OPEN_MS / 2f);
				a = Ease.OUT_CUBIC.apply(Math.max(0, Math.min(1, (age - delay) / Tokens.OPEN_MS)));
			}
			if (a <= 0.01f) continue;
			Paint.pushAlpha(a);
			cy += (1 - a) * 4;
			boolean hover = mx >= cx && mx < cx + cw && my >= cy && my < cy + CARD_H;
			Paint.rect(c.g, cx, cy, cw, CARD_H, Tokens.R_PANEL, hover ? Tokens.CARD_HOVER : Tokens.RAISED);
			Paint.outline(c.g, cx, cy, cw, CARD_H, Tokens.R_PANEL, 1, hover ? Tokens.CARD_OUTLINE_HOVER : Tokens.HAIRLINE);
			Paint.pill(c.g, cx + 7, cy + 8, 2, CARD_H - 16, card.color());
			float tx = cx + 14;
			float inner = cw - 20;
			String label = card.estimated() ? card.label() + " ~" : card.label();
			Text.drawEllipsized(c.g, TextRole.CAPTION, label, tx, cy + 9.5f, inner, Tokens.TEXT_MUTED);
			float valueW = Text.width(TextRole.TITLE, card.value());
			Text.drawEllipsized(c.g, TextRole.TITLE, card.value(), tx, cy + 20f, inner, Tokens.TEXT);
			if (card.note() != null && !card.note().isEmpty()) {
				float room = inner - valueW - 6;
				if (room > 14) {
					String note = Text.ellipsize(TextRole.CAPTION, card.note(), room);
					Text.drawRight(c.g, TextRole.CAPTION, note, cx + cw - 7, cy + 20.5f, card.noteColor());
				}
			}
			Paint.popAlpha();
		}
	}
}
