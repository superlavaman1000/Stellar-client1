package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.Quads;
import com.stellarclient.module.Category;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/** A small pad with a dot that follows how fast you turn: handy on recordings of aim. */
public class MouseMovementModule extends HudModule {
	private static final int SIZE = 44;
	private static final int TRAIL = 14;

	private final NumberSetting sensitivity = add(new NumberSetting("sensitivity", "Sensitivity", 1, 0.25, 4, 0.25, "x"));

	private final float[] trailX = new float[TRAIL], trailY = new float[TRAIL];
	private int head;
	private float lastYaw = Float.NaN, lastPitch;
	private long lastNanos;
	private float dotX, dotY;

	public MouseMovementModule() {
		super("mouse_movement", "Input Display", "Shows your mouse movement as a dot with a fading trail.", Category.HUD, false, 4, 240, false, false);
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return mc.player != null;
	}

	@Override
	public int width(Minecraft mc) {
		return SIZE;
	}

	@Override
	public int height(Minecraft mc) {
		return SIZE;
	}

	/** Moves the dot from how far the view turned since the last frame. */
	private void sample(Minecraft mc) {
		long now = System.nanoTime();
		float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
		if (!Float.isNaN(lastYaw) && now > lastNanos) {
			double seconds = Math.min(0.1, (now - lastNanos) / 1e9);
			// Degrees per second; about 400 reaches the edge at 1x.
			float vx = (float) (Mth.wrapDegrees(yaw - lastYaw) / seconds), vy = (float) ((pitch - lastPitch) / seconds);
			float scale = (float) (sensitivity.get() * (SIZE / 2 - 3) / 400.0);
			float targetX = Mth.clamp(vx * scale, -(SIZE / 2 - 3), SIZE / 2 - 3);
			float targetY = Mth.clamp(vy * scale, -(SIZE / 2 - 3), SIZE / 2 - 3);
			float ease = (float) Math.min(1, seconds * 18); // smooth jitter between frames
			dotX += (targetX - dotX) * ease;
			dotY += (targetY - dotY) * ease;
			head = (head + 1) % TRAIL;
			trailX[head] = dotX;
			trailY[head] = dotY;
		}
		lastYaw = yaw;
		lastPitch = pitch;
		lastNanos = now;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		if (mc.player != null) sample(mc);
		accentPanel(g, left, top, SIZE, SIZE);
		int cx = left + SIZE / 2, cy = top + SIZE / 2;
		Quads q = new Quads(g, TRAIL + 2);
		q.fill(cx, top + 3, cx + 1, top + SIZE - 3, 0x22FFFFFF);
		q.fill(left + 3, cy, left + SIZE - 3, cy + 1, 0x22FFFFFF);
		int accent = accent() & 0xFFFFFF;
		for (int i = 1; i < TRAIL; i++) {
			int idx = Math.floorMod(head - i, TRAIL);
			int alpha = (int) (0x90 * (1 - i / (float) TRAIL));
			int x = cx + Math.round(trailX[idx]), y = cy + Math.round(trailY[idx]);
			q.fill(x - 1, y - 1, x + 1, y + 1, alpha << 24 | accent);
		}
		int x = cx + Math.round(dotX), y = cy + Math.round(dotY);
		q.fill(x - 2, y - 2, x + 2, y + 2, 0xFF000000 | accent);
		q.draw();
	}
}
