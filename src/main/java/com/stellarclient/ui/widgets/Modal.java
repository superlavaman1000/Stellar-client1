package com.stellarclient.ui.widgets;

import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.Overlay;
import com.stellarclient.ui.core.UiRoot;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.FormattedCharSequence;

/**
 * A centred dialog over a dimmed screen: title, wrapped body text, optional custom content and a row of
 * buttons on the right. Esc or a click outside closes it (set {@link #dismissOnOutside} false for
 * dialogs that need an answer).
 *
 * <pre>{@code
 * Modal.confirmDanger(root, "Delete profile?", "This can't be undone.", "Delete", () -> delete(p));
 *
 * Modal m = new Modal("Rename", null);
 * TextField name = m.content(new TextField("Name"), 18);
 * m.button(Button.secondary("Cancel", m::close).back());
 * m.button(Button.primary("Save", () -> { save(name.value()); m.close(); }));
 * root.open(m);
 * }</pre>
 */
public class Modal extends Overlay {
	private static final float PAD = 12;
	private final String title;
	private final String body;
	private float width = 220;
	private List<FormattedCharSequence> bodyLines = List.of();
	private final List<Button> buttons = new ArrayList<>();
	private Node content;
	private float contentH;

	public Modal(String title, String body) {
		this.title = title;
		this.body = body;
		this.modal = true;
	}

	/** Width of the dialog box (default 220). */
	public Modal width(float w) {
		this.width = w;
		return this;
	}

	/** Adds a button to the bottom row (left to right; put the main action last). */
	public Modal button(Button b) {
		buttons.add(add(b));
		return this;
	}

	/** Puts a custom node (a field, a list...) between the body text and the buttons. */
	public <T extends Node> T content(T node, float height) {
		if (content != null) remove(content);
		content = add(node);
		contentH = height;
		return node;
	}

	/** A yes/no dialog: Cancel plus an accent confirm button. Returns the opened modal. */
	public static Modal confirm(UiRoot root, String title, String body, String confirmText, Runnable onConfirm) {
		return confirm(root, title, body, confirmText, onConfirm, false);
	}

	/**
	 * A yes/no dialog for something that can't be taken back (Delete, Remove, Block, Leave, Reset all):
	 * Cancel plus a red confirm button. Returns the opened modal.
	 */
	public static Modal confirmDanger(UiRoot root, String title, String body, String confirmText, Runnable onConfirm) {
		return confirm(root, title, body, confirmText, onConfirm, true);
	}

	private static Modal confirm(UiRoot root, String title, String body, String confirmText, Runnable onConfirm, boolean danger) {
		Modal m = new Modal(title, body);
		m.button(Button.secondary("Cancel", m::close).back());
		Button ok = danger ? Button.destructive(confirmText, null) : Button.primary(confirmText, null);
		ok.onClick(() -> {
			m.close();
			if (onConfirm != null) onConfirm.run();
		});
		m.button(ok);
		return root.open(m);
	}

	/** A message with one OK button. */
	public static Modal alert(UiRoot root, String title, String body) {
		Modal m = new Modal(title, body);
		m.button(Button.primary("OK", m::close));
		return root.open(m);
	}

	@Override
	public void relayout(int screenW, int screenH) {
		float inner = width - PAD * 2;
		bodyLines = body == null || body.isEmpty() ? List.of() : Text.wrap(TextRole.BODY, body, inner);
		float hgt = PAD + TextRole.TITLE.lineHeight();
		if (!bodyLines.isEmpty()) hgt += 4 + bodyLines.size() * TextRole.BODY.lineHeight();
		float contentY = hgt + 8;
		if (content != null) hgt += 8 + contentH;
		hgt += buttons.isEmpty() ? PAD : 12 + Tokens.H_CONTROL + PAD;
		bounds(Math.round((screenW - width) / 2f), Math.round((screenH - hgt) / 2f), width, hgt);
		if (content != null) content.bounds(x + PAD, y + contentY, inner, contentH);
		float bx = x + w - PAD;
		float by = y + h - PAD - Tokens.H_CONTROL;
		for (int i = buttons.size() - 1; i >= 0; i--) {
			Button b = buttons.get(i);
			float bw = Math.max(54, b.prefWidth());
			bx -= bw;
			b.bounds(bx, by, bw, Tokens.H_CONTROL);
			bx -= 6;
		}
	}

	@Override
	protected void draw(Ctx c) {
		Paint.shadow(c.g, x, y, w, h, Tokens.R_PANEL, 14, 4, 0x80000000);
		Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Tokens.DIALOG);
		Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
		Text.draw(c.g, TextRole.TITLE, title, x + PAD, y + PAD, Tokens.TEXT);
		if (!bodyLines.isEmpty()) {
			Text.drawWrapped(c.g, TextRole.BODY, bodyLines, x + PAD, y + PAD + TextRole.TITLE.lineHeight() + 4, Tokens.TEXT_LABEL);
		}
	}
}
