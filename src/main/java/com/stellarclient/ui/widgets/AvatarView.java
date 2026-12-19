package com.stellarclient.ui.widgets;

import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.stellarclient.cosmetics.AuraPreview;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.PreviewAvatar;
import com.stellarclient.gui.wardrobe.SpinController;
import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import java.util.function.Supplier;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Your own avatar (skin and equipped cosmetics: cape, 3D hats, back items and pets, and an aura's particles
 * around it) drawn in a fixed box: the model is sized from the box, never
 * from the window, so it doesn't jump when the screen resizes. Head and body follow the mouse like the
 * vanilla inventory, the body sways gently when idle, and with {@link #draggable()} you can drag to spin
 * it (with inertia, via the wardrobe's SpinController). A soft accent glow sits under the feet.
 *
 * <pre>{@code
 * AvatarView avatar = root.tree.add(new AvatarView().draggable());
 * avatar.bounds(x, y, 70, 120);
 * }</pre>
 */
public class AvatarView extends Node {
	private SpinController spin;
	public boolean followMouse = true;
	public boolean sway = true;
	public boolean glow = true;
	/** Body angle in degrees when not draggable (0 = facing you). */
	public float angle = 0;
	private Supplier<Cosmetic> tryOn = () -> null;
	private float lastMx;

	/** Drag to spin (left-drag); it keeps turning a moment after you let go. */
	public AvatarView draggable() {
		spin = new SpinController(0);
		return this;
	}

	/**
	 * Extra room the model may draw into around its box, as a fraction of the box width on each side (and a
	 * quarter of that above and below). 0 clips the model to the box, which suits cards; a free-standing avatar
	 * uses some so a turned arm, a cape, wings or a pet aren't cut off in a straight line. It never goes past
	 * the window, and it shrinks evenly on both sides so the model stays centred.
	 */
	public float bleed = 0;

	/** Model size as a fraction of the default (smaller leaves room around it for hats and pets). */
	public float modelScale = 1f;

	/** Shows this cosmetic instead of what's equipped in its slot (wardrobe hover preview, store try-on). */
	public AvatarView tryOn(Supplier<Cosmetic> tryOn) {
		this.tryOn = tryOn;
		return this;
	}

	/** Where the model's feet are, as a fraction of the box height from its top. */
	public float feetFraction() {
		return 0.5f + 0.96f * modelScale / 2.15f;
	}

	public SpinController spinner() {
		return spin;
	}

	@Override
	public boolean interactive() {
		return spin != null;
	}

	@Override
	public CursorType cursor() {
		return CursorTypes.RESIZE_EW;
	}

	@Override
	public boolean mouseDown(float lx, float ly, int button) {
		if (spin == null || button != 0) return false;
		spin.startDrag();
		lastMx = lx;
		return true;
	}

	@Override
	public void mouseDrag(float lx, float ly, int button, double dx, double dy) {
		if (spin != null) spin.drag(-(lx - lastMx));
		lastMx = lx;
	}

	@Override
	public void mouseUp(float lx, float ly, int button, boolean inside) {
		if (spin != null) spin.release();
	}

	@Override
	protected void draw(Ctx c) {
		Cosmetic picture = PreviewAvatar.pictureInstead(tryOn.get());
		net.minecraft.resources.Identifier icon = picture == null ? null : com.stellarclient.cosmetics.CosmeticIcons.icon(picture);
		if (icon != null) {
			float s = Math.min(w, h) * 0.8f;
			Paint.image(c.g, icon, x + (w - s) / 2f, y + (h - s) / 2f, s, s, 0, 0, 0, 1, 1, 0xFFFFFFFF);
			return;
		}
		float time = c.time;
		float body = angle;
		float speed = 0;
		if (spin != null) {
			spin.pause(isHovered());
			body = spin.update();
			speed = spin.velocity();
		}
		if (sway && Tokens.motion() && (spin == null || !spin.dragging())) body += (float) Math.sin(time * 0.7) * 5f;

		AvatarRenderState state = PreviewAvatar.state(body, time * 20f, tryOn.get(), speed);
		float cx = x + w / 2f;
		float headY = y + h * 0.22f;
		float fx = 0;
		float fy = 0;
		if (followMouse && (spin == null || !spin.dragging())) {
			// Vanilla's 40 px suits its ~30 px inventory model; scale it with the box so a big model doesn't
			// swing to its full angle as soon as the mouse leaves it.
			float reach = Math.max(40f, h * 0.45f);
			fx = (float) Math.atan((cx - c.mouseX(this)) / reach);
			fy = (float) Math.atan((headY - c.mouseY(this)) / reach);
		}
		state.bodyRot += fx * 20f;
		state.yRot = fx * 20f;
		state.xRot = -fy * 20f;

		if (glow) {
			Paint.glow(c.g, cx, y + h - 4, w * 0.42f, 5, Theme.withAlpha(Tokens.accent(), 0x55));
		}

		// Vanilla draws entity previews above every GUI layer, so hide the model under popovers and modals.
		com.stellarclient.ui.core.UiRoot r = root();
		float tx0 = c.g.pose().m20() + x;
		float ty0 = c.g.pose().m21() + y;
		if (r != null && r.overlayCovers(tx0, ty0, w, h)) return;
		float size = h / 2.15f * modelScale;
		Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
		Quaternionf tilt = new Quaternionf().rotateX(fy * 20f * (float) (Math.PI / 180.0));
		rotation.mul(tilt);
		Vector3f translation = new Vector3f(0.0F, state.boundingBoxHeight / 2.0F + 0.0625F, 0.0F);
		float tx = c.g.pose().m20();
		float ty = c.g.pose().m21();
		int x0 = Math.round(tx + x);
		int y0 = Math.round(ty + y);
		int x1 = x0 + Math.round(w);
		int y1 = y0 + Math.round(h);
		if (bleed > 0) {
			// Grow the drawing area evenly (the model is centred in it, at the same size), but not off the window.
			var window = net.minecraft.client.Minecraft.getInstance().getWindow();
			int sw = window.getGuiScaledWidth();
			int sh = window.getGuiScaledHeight();
			int padX = Math.max(0, Math.min(Math.round(w * bleed), Math.min(x0, sw - x1)));
			int padY = Math.max(0, Math.min(Math.round(w * bleed / 4f), Math.min(y0, sh - y1)));
			x0 -= padX;
			x1 += padX;
			y0 -= padY;
			y1 += padY;
		}
		// An aura's particles: the ones behind the player first, then the model, then the ones in front.
		Cosmetic aura = PreviewAvatar.wearing(Cosmetic.Slot.AURA);
		int floorY = Math.round(y0 + h * feetFraction());
		int acx = Math.round(tx + cx);
		if (aura != null) drawAura(c, aura, acx, floorY, size, time, true, x0 - tx, y0 - ty, x1 - tx, y1 - ty);
		c.g.entity(state, size, translation, rotation, tilt, x0, y0, x1, y1);
		if (aura != null) drawAura(c, aura, acx, floorY, size, time, false, x0 - tx, y0 - ty, x1 - tx, y1 - ty);
	}

	/** Aura particles stay inside the area the model draws in (the view's box plus any bleed). */
	private void drawAura(Ctx c, Cosmetic aura, int acx, int floorY, float size, float time, boolean back,
			float ax0, float ay0, float ax1, float ay1) {
		c.g.enableScissor((int) Math.floor(ax0), (int) Math.floor(ay0), (int) Math.ceil(ax1), (int) Math.ceil(ay1));
		AuraPreview.draw(c.g, aura, acx, floorY, Math.round(size), time * 20f, back);
		c.g.disableScissor();
	}
}
