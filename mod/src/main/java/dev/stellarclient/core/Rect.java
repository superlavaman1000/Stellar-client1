package dev.stellarclient.core;

/** Integer rectangle in GUI-scaled pixels. */
public record Rect(int x, int y, int w, int h) {
	public int right() {
		return x + w;
	}

	public int bottom() {
		return y + h;
	}

	public int centerX() {
		return x + w / 2;
	}

	public int centerY() {
		return y + h / 2;
	}

	public boolean contains(double px, double py) {
		return px >= x && px < x + w && py >= y && py < y + h;
	}

	public boolean intersects(Rect o) {
		return x < o.right() && o.x < right() && y < o.bottom() && o.y < bottom();
	}

	public Rect withPos(int nx, int ny) {
		return new Rect(nx, ny, w, h);
	}
}
