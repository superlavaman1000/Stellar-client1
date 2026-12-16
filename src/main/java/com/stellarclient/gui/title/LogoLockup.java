package com.stellarclient.gui.title;

import com.stellarclient.StellarClient;
import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import net.minecraft.resources.Identifier;

/**
 * The Stellar logo lockup for the title screen and Esc menu: the S mark on the left, "STELLAR" in heavy
 * caps with "CLIENT" spaced out underneath, centred in the node's box. {@link #compact} uses smaller type
 * for short windows.
 */
public class LogoLockup extends Node {
	public static final Identifier MARK = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/gui/logo.png");
	private static final String WORD = "STELLAR";
	private static final String SUB = "CLIENT";

	public boolean compact;

	public LogoLockup compact(boolean on) {
		this.compact = on;
		return this;
	}

	private TextRole wordRole() {
		return compact ? TextRole.HEADING : TextRole.DISPLAY;
	}

	private float wordTracking() {
		return compact ? 0.8f : 1.4f;
	}

	private float subTracking() {
		return compact ? 2.2f : 3.6f;
	}

	/** Height of the S mark (and of the whole lockup). */
	public float markSize() {
		return compact ? 26 : 40;
	}

	private float gap() {
		return compact ? 7 : 10;
	}

	private float textWidth() {
		return Math.max(Text.widthTracked(wordRole(), WORD, wordTracking()), Text.widthTracked(TextRole.CAPTION, SUB, subTracking()));
	}

	@Override
	public float prefWidth() {
		return markSize() + gap() + textWidth();
	}

	@Override
	public float prefHeight() {
		return markSize();
	}

	@Override
	protected void draw(Ctx c) {
		float s = markSize();
		float total = prefWidth();
		float x0 = x + (w - total) / 2f;
		float midY = y + h / 2f;
		// A soft accent halo behind the mark.
		Paint.glow(c.g, x0 + s / 2f, midY, s * 0.9f, s * 0.7f, Theme.withAlpha(Tokens.accent(), 0x2A));
		Paint.image(c.g, MARK, x0, midY - s / 2f, s, s, 0, 0, 0, 1, 1, 0xFFFFFFFF);
		float tx = x0 + s + gap();
		TextRole word = wordRole();
		float wordH = word.capHeight();
		float subH = TextRole.CAPTION.capHeight();
		float spacing = compact ? 4 : 6;
		float block = wordH + spacing + subH;
		float top = midY - block / 2f;
		Text.drawTracked(c.g, word, WORD, tx, top + wordH / 2f, wordTracking(), Tokens.TEXT);
		Text.drawTracked(c.g, TextRole.CAPTION, SUB, tx + 1, top + wordH + spacing + subH / 2f, subTracking(), 0xB3FFFFFF);
	}
}
