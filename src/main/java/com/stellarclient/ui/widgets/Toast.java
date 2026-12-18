package com.stellarclient.ui.widgets;

import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Spring;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.ArrayList;
import java.util.List;

/**
 * A short notification card in the bottom-right corner: icon, title, one line of text, an accent strip
 * and a shrinking progress line; it slides in, stays {@link Tokens#TOAST_MS} and slides out. Hovering
 * pauses the countdown (Essential-style); click to dismiss early. Show one with {@code root.toast(Toast.info("Saved", "Profile created"))}.
 */
public final class Toast extends Node {
	public enum Kind { INFO, SUCCESS, ERROR }

	private final String title;
	private final String body;
	private final Kind kind;
	/** Time shown so far (ms); it stops counting while the mouse rests on the toast. */
	private float elapsed;
	private final float lifeMs;
	private final Spring slide = new Spring(300, 0.95f);
	private final Spring lift = Spring.smooth();
	private boolean leaving;
	private float targetY;

	public Toast(Kind kind, String title, String body, float lifeMs) {
		this.kind = kind;
		this.title = title;
		this.body = body;
		this.lifeMs = lifeMs;
		this.w = 150;
		this.h = body == null || body.isEmpty() ? 22 : 32;
		slide.snap(0);
	}

	public static Toast info(String title, String body) {
		return new Toast(Kind.INFO, title, body, Tokens.TOAST_MS);
	}

	public static Toast success(String title, String body) {
		return new Toast(Kind.SUCCESS, title, body, Tokens.TOAST_MS);
	}

	public static Toast error(String title, String body) {
		return new Toast(Kind.ERROR, title, body, Tokens.TOAST_MS + 1500);
	}

	private int color() {
		return switch (kind) {
			case SUCCESS -> Tokens.SUCCESS;
			case ERROR -> Tokens.DANGER;
			default -> Tokens.accent();
		};
	}

	private String icon() {
		return switch (kind) {
			case SUCCESS -> Icons.CHECK;
			case ERROR -> Icons.WARNING;
			default -> Icons.BELL;
		};
	}

	@Override
	public boolean interactive() {
		return true;
	}

	@Override
	protected void draw(Ctx c) {
		float s = slide.update(leaving ? 0 : 1, c.dt);
		float ly = lift.update(targetY, c.dt);
		float dx = (1 - s) * (w + 12);
		boolean paused = !leaving && c.mx >= x + dx && c.mx < x + dx + w && c.my >= ly && c.my < ly + h;
		if (!paused) elapsed += c.dt * 1000f;
		float age = elapsed;
		if (age > lifeMs) leaving = true;
		Paint.pushAlpha(Math.max(0, Math.min(1, s * 1.4f - 0.2f)));
		float px = x + dx;
		float py = ly;
		Paint.shadow(c.g, px, py, w, h, Tokens.R_PANEL, 8, 3, Tokens.SHADOW);
		Paint.rect(c.g, px, py, w, h, Tokens.R_PANEL, Tokens.DIALOG | 0xFF000000);
		Paint.outline(c.g, px, py, w, h, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
		Paint.rect(c.g, px + 1, py + 4, 2, h - 8, 1, color());
		Icons.drawCentered(c.g, icon(), Icons.Weight.FILL, px + 14, py + (body == null || body.isEmpty() ? h / 2f : 11), 9, color());
		float tx = px + 24;
		float tw = w - 30;
		if (body == null || body.isEmpty()) {
			Text.drawEllipsized(c.g, TextRole.STRONG, title, tx, py + h / 2f, tw, Tokens.TEXT);
		} else {
			Text.drawEllipsized(c.g, TextRole.STRONG, title, tx, py + 11, tw, Tokens.TEXT);
			Text.drawEllipsized(c.g, TextRole.SMALL, body, tx, py + 22, tw, Tokens.TEXT_LABEL);
		}
		float left = 1f - Math.min(1f, age / lifeMs);
		Paint.rect(c.g, px + 4, py + h - 1.5f, w - 8, 1, 0, Tokens.HAIRLINE);
		Paint.rect(c.g, px + 4, py + h - 1.5f, (w - 8) * left, 1, 0, Theme.withAlpha(color(), paused ? 0xFF : 0xA0));
		Paint.popAlpha();
	}

	@Override
	public boolean mouseDown(float lx, float ly, int button) {
		leaving = true;
		return true;
	}

	boolean gone() {
		return leaving && slide.value() < 0.02f;
	}

	/** Stacks toasts in the bottom-right corner. Owned by {@code UiRoot}. */
	public static final class Host extends Node {
		private final List<Toast> toasts = new ArrayList<>();

		public void push(Toast t) {
			toasts.add(t);
			add(t);
			if (t.kind == Kind.ERROR) Sfx.error();
			else if (t.kind == Kind.SUCCESS) Sfx.success();
			else Sfx.notifySound();
		}

		public boolean isEmpty() {
			return toasts.isEmpty();
		}

		public void layoutIn(int screenW, int screenH) {
			toasts.removeIf(t -> {
				if (t.gone()) {
					remove(t);
					return true;
				}
				return false;
			});
			float by = screenH - 8;
			for (int i = toasts.size() - 1; i >= 0; i--) {
				Toast t = toasts.get(i);
				by -= t.h;
				t.x = screenW - t.w - 8;
				if (t.targetY == 0) t.lift.snap(by);
				t.targetY = by;
				t.y = t.lift.value();
				by -= 5;
			}
		}

		/** Clicks on a toast dismiss it. */
		public boolean mouseDown(float mx, float my, int button) {
			for (Toast t : toasts) {
				if (t.hit(mx, my)) {
					t.mouseDown(mx, my, button);
					return true;
				}
			}
			return false;
		}
	}
}
