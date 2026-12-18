package com.stellarclient.cosmetics.shield;

/**
 * How one shield skin looks, as functions of a point on the shield's face. Units are shield-model pixels
 * (the vanilla plate is 12 wide and 22 tall): x from -8 (left) to 8, y from -12 (top) to 12, the centre at
 * 0, 0. {@code e} is how far inside the outline the point is, in the same units (0 at the edge).
 * {@link ShieldDesign} turns a look into textures and a relief mesh. Plain Java, no game classes.
 */
public abstract class ShieldLook {
	/** The outline: true where there is shield. */
	public abstract boolean inside(float x, float y);

	/** How far the front stands out here, 0 (flush) to about 2; drawn in quarter steps. */
	public float relief(float x, float y, float e) {
		return 0;
	}

	/** True where the shield is a see-through pane (drawn with the front colour's alpha). */
	public boolean glass(float x, float y, float e) {
		return false;
	}

	/** The front's colour (ARGB; alpha only matters on glass). */
	public abstract int front(float x, float y, float e);

	/** The colour of the side facing the holder. */
	public int back(float x, float y, float e) {
		return Looks.woodBack(x, y, e, 0xFF6B4A2B, 0xFF3A2A1C);
	}

	/** Light the front gives off by itself (ARGB, alpha is its strength), at time t in seconds. */
	public int glow(float x, float y, float e, float t) {
		return 0;
	}

	public boolean hasGlow() {
		return false;
	}

	/** True when {@link #glow} changes with time. */
	public boolean animated() {
		return false;
	}

	/** The grip's colour: u across (0 to 1), v along it (0 to 1). */
	public int grip(float u, float v) {
		return Looks.leatherGrip(u, v, 0xFF5A3A22);
	}

	/** How strongly the relief is shaded into the front's colours (0 for none). */
	public float shading() {
		return 1f;
	}

	/** Called once before painting, for looks that prepare tables. */
	public void prepare() {
	}
}
