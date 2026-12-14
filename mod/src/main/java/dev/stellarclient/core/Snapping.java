package dev.stellarclient.core;

import java.util.ArrayList;
import java.util.List;

/** Grid snapping and alignment guides for the HUD editor. Pure maths, no rendering. */
public final class Snapping {
	private Snapping() {
	}

	public static int toGrid(int value, int grid) {
		if (grid <= 1) {
			return value;
		}
		return Math.round(value / (float) grid) * grid;
	}

	/** A guide line: vertical when {@code vertical}, at {@code pos} on the other axis. */
	public record Guide(boolean vertical, int pos) {
	}

	public record Result(int x, int y, List<Guide> guides) {
	}

	/**
	 * Snaps {@code moving} to edges and centres of {@code others} and of the screen when within
	 * {@code threshold} pixels. Edge-to-edge, edge-to-opposite-edge and centre-to-centre all count.
	 */
	public static Result align(Rect moving, List<Rect> others, int screenW, int screenH, int threshold) {
		List<Rect> targets = new ArrayList<>(others);
		targets.add(new Rect(0, 0, screenW, screenH));

		int bestDx = threshold + 1;
		int guideX = 0;
		int bestDy = threshold + 1;
		int guideY = 0;
		int[] movingXs = {moving.x(), moving.centerX(), moving.right()};
		int[] movingYs = {moving.y(), moving.centerY(), moving.bottom()};
		for (Rect t : targets) {
			for (int tx : new int[] {t.x(), t.centerX(), t.right()}) {
				for (int mx : movingXs) {
					int d = tx - mx;
					if (Math.abs(d) < Math.abs(bestDx)) {
						bestDx = d;
						guideX = tx;
					}
				}
			}
			for (int ty : new int[] {t.y(), t.centerY(), t.bottom()}) {
				for (int my : movingYs) {
					int d = ty - my;
					if (Math.abs(d) < Math.abs(bestDy)) {
						bestDy = d;
						guideY = ty;
					}
				}
			}
		}
		List<Guide> guides = new ArrayList<>();
		int x = moving.x();
		int y = moving.y();
		if (Math.abs(bestDx) <= threshold) {
			x += bestDx;
			guides.add(new Guide(true, guideX));
		}
		if (Math.abs(bestDy) <= threshold) {
			y += bestDy;
			guides.add(new Guide(false, guideY));
		}
		return new Result(x, y, guides);
	}
}
