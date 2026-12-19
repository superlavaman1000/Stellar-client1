package com.stellarclient.ui.core;

import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Ease;
import com.stellarclient.ui.anim.Tween;
import com.stellarclient.ui.render.Paint;
import net.minecraft.util.ARGB;

/**
 * A layer above the screen's tree: popovers, dropdown lists, modals. Opened with
 * {@link UiRoot#open(Overlay)}; drawn in its own GUI stratum so it is always on top; fades and rises in
 * over {@link Tokens#OPEN_MS} and fades out on {@link #close()}.
 *
 * <p>{@link #modal} dims the screen and blocks input below; {@link #dismissOnOutside} closes the overlay
 * when you click outside it (the click is used up). Esc closes the top overlay.
 */
public class Overlay extends Node {
	public boolean modal;
	public boolean dismissOnOutside = true;
	private final Tween show = new Tween(0);
	private boolean closing;
	private Runnable onClose;

	public Overlay onClose(Runnable r) {
		this.onClose = r;
		return this;
	}

	void opened() {
		closing = false;
		show.from(0, 1, Tokens.OPEN_MS, Ease.OUT_CUBIC);
	}

	/** Fades out, then removes itself from the root. */
	public void close() {
		if (closing) return;
		closing = true;
		show.to(0, Tokens.OPEN_MS * 0.7f, Ease.OUT_CUBIC);
		if (modal) Sfx.close();
		if (onClose != null) onClose.run();
	}

	public boolean closing() {
		return closing;
	}

	boolean finished() {
		return closing && show.done();
	}

	@Override
	public void render(Ctx c) {
		float t = show.update(c.dt);
		//? if !=1.21.4 {
		if (modal) Paint.rect(c.g, 0, 0, c.width, c.height, 0, ARGB.multiplyAlpha(Tokens.SCRIM, t));
		//?} else {
		/*if (modal) Paint.rect(c.g, 0, 0, c.width, c.height, 0, Paint.alphaTimes(Tokens.SCRIM, t));
		*///?}
		Paint.pushAlpha(t);
		float saved = offsetY;
		offsetY = saved + (1f - t) * (closing ? 2f : Tokens.RISE * 0.5f);
		super.render(c);
		offsetY = saved;
		Paint.popAlpha();
	}

	/** While closing it no longer takes input. */
	@Override
	public Node pick(float lx, float ly) {
		return closing ? null : super.pick(lx, ly);
	}

	/**
	 * Called when the overlay opens and whenever the screen is resized: position yourself here. Default
	 * does nothing (overlays placed with {@link #placeNear} keep their spot).
	 */
	public void relayout(int screenW, int screenH) {
	}

	/** True when the point is on the overlay's own box (for outside-click detection). */
	public boolean contains(float mx, float my) {
		return hit(mx, my);
	}

	/**
	 * Places a {@code w x h} overlay next to an anchor box (screen space): below it if there is room,
	 * otherwise above, kept inside the screen with a margin.
	 */
	public void placeNear(float ax, float ay, float aw, float ah, float w, float h, int screenW, int screenH) {
		float gap = 4;
		float px = Math.max(6, Math.min(ax, screenW - w - 6));
		float py = ay + ah + gap;
		if (py + h > screenH - 6) py = ay - gap - h;
		py = Math.max(6, Math.min(py, screenH - h - 6));
		bounds(px, py, w, h);
	}
}
