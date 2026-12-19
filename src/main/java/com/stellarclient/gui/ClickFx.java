package com.stellarclient.gui;

import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** Click effects for Stellar screens: an expanding ring and a burst of star sparks where you click. */
public final class ClickFx {
	private static final int[] COLORS = {0xFFFFFFFF, 0xFFC4B5FD, 0xFF8B5CF6, 0xFF38BDF8, 0xFF22D3EE, 0xFFA5F3FC};

	private static final class Spark {
		float x, y, vx, vy;
		final long born = System.currentTimeMillis();
		final int life;
		final int color;
		final boolean star;

		Spark(float x, float y, float vx, float vy, int life, int color, boolean star) {
			this.x = x;
			this.y = y;
			this.vx = vx;
			this.vy = vy;
			this.life = life;
			this.color = color;
			this.star = star;
		}
	}

	private record Ring(float x, float y, long born, int max) {
	}

	private static final List<Spark> SPARKS = new ArrayList<>();
	private static final List<Ring> RINGS = new ArrayList<>();
	private static long lastStep = System.currentTimeMillis();

	private ClickFx() {
	}

	public static boolean enabled() {
		return Modules.SETTINGS.clickEffects.get() && com.stellarclient.ui.Tokens.motion();
	}

	/** Bursts at the mouse pointer on the current screen. */
	public static void spawnAtMouse() {
		Minecraft mc = Minecraft.getInstance();
		Screen screen = mc.gui.screen();
		if (screen == null) return;
		//? if >=26.4 {
		/*double x = mc.mouseHandler.getScaledXPos(mc.getWindow());
		double y = mc.mouseHandler.getScaledYPos(mc.getWindow());
		*///?} else {
		double x = mc.mouseHandler.xpos() * screen.width / Math.max(1, mc.getWindow().getScreenWidth());
		double y = mc.mouseHandler.ypos() * screen.height / Math.max(1, mc.getWindow().getScreenHeight());
		//?}
		spawn(x, y, 1f);
	}

	public static void spawn(double x, double y, float power) {
		if (!enabled()) return;
		int count = Math.round(10 * power);
		for (int i = 0; i < count; i++) {
			double a = Math.PI * 2 * i / count + Math.random() * 0.5;
			float sp = (float) (0.8 + Math.random() * 1.6) * power;
			SPARKS.add(new Spark((float) x, (float) y, (float) Math.cos(a) * sp, (float) Math.sin(a) * sp - 0.3f,
				350 + (int) (Math.random() * 300), COLORS[(int) (Math.random() * COLORS.length)], Math.random() < 0.5));
		}
		RINGS.add(new Ring((float) x, (float) y, System.currentTimeMillis(), Math.round(16 * power)));
		if (SPARKS.size() > 300) SPARKS.subList(0, SPARKS.size() - 300).clear();
	}

	/** Call at the very end of a screen's render so the effects sit on top. */
	public static void draw(GuiGraphicsExtractor g) {
		long now = System.currentTimeMillis();
		float steps = Math.min(4f, (now - lastStep) / 16f);
		lastStep = now;
		for (Iterator<Ring> it = RINGS.iterator(); it.hasNext();) {
			Ring r = it.next();
			float t = (now - r.born) / 380f;
			if (t >= 1) {
				it.remove();
				continue;
			}
			float ease = 1 - (1 - t) * (1 - t) * (1 - t);
			float radius = 2 + ease * r.max;
			int alpha = Math.round(200 * (1 - t));
			int color = Theme.withAlpha(t < 0.5f ? Theme.LAVENDER : Theme.CYAN, alpha);
			int points = Math.max(16, Math.round(radius * 5));
			for (int i = 0; i < points; i++) {
				double a = Math.PI * 2 * i / points;
				int px = Math.round(r.x + (float) Math.cos(a) * radius);
				int py = Math.round(r.y + (float) Math.sin(a) * radius);
				g.fill(px, py, px + 1, py + 1, color);
			}
		}
		for (Iterator<Spark> it = SPARKS.iterator(); it.hasNext();) {
			Spark s = it.next();
			float t = (now - s.born) / (float) s.life;
			if (t >= 1) {
				it.remove();
				continue;
			}
			for (int k = 0; k < Math.round(steps); k++) {
				s.vx *= 0.9f;
				s.vy = s.vy * 0.9f + 0.05f;
				s.x += s.vx;
				s.y += s.vy;
			}
			int alpha = Math.round(255 * (1 - t));
			int c = Theme.withAlpha(s.color, alpha);
			int x = Math.round(s.x);
			int y = Math.round(s.y);
			if (s.star && t < 0.6f) {
				g.fill(x - 1, y, x + 2, y + 1, c);
				g.fill(x, y - 1, x + 1, y + 2, c);
			} else {
				g.fill(x, y, x + 1, y + 1, c);
			}
		}
	}
}
