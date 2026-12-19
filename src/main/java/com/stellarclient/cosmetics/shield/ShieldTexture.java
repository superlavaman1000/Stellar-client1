package com.stellarclient.cosmetics.shield;

/**
 * Builds a shield skin's texture: the vanilla shield texture (64 x 64, its wooden rim, edges, back and
 * handle untouched) scaled up four times so the face can carry finer artwork, with the skin's face painted
 * inside the front's one-texel rim. The vanilla shield model draws it unchanged. Plain Java, no game classes.
 */
public final class ShieldTexture {
	public static final int SCALE = 4;
	public static final int SIZE = 64 * SCALE;
	/** The front face of the plate in the vanilla layout, in vanilla texels. */
	public static final int FACE_U = 1, FACE_V = 1, FACE_W = 12, FACE_H = 22;
	/** The painted area: the face less its one-texel rim, in texture pixels. */
	public static final int ART_X = (FACE_U + 1) * SCALE, ART_Y = (FACE_V + 1) * SCALE, ART_W = (FACE_W - 2) * SCALE, ART_H = (FACE_H - 2) * SCALE;

	private ShieldTexture() {
	}

	/** The vanilla texture (ARGB, 64 x 64) scaled up, with the face painted as it is with animation off. */
	public static int[] build(int[] vanilla, ShieldFaces.Face face) {
		int[] out = new int[SIZE * SIZE];
		for (int y = 0; y < SIZE; y++) {
			for (int x = 0; x < SIZE; x++) out[y * SIZE + x] = vanilla[(y / SCALE) * 64 + x / SCALE];
		}
		int[] art = new int[ART_W * ART_H];
		art(face, still(face), shade(), 0, art);
		for (int j = 0; j < ART_H; j++) System.arraycopy(art, j * ART_W, out, (ART_Y + j) * SIZE + ART_X, ART_W);
		return out;
	}

	/** The face's still colours over the painted area (ART_W x ART_H), worked out once. */
	public static int[] still(ShieldFaces.Face face) {
		int[] out = new int[ART_W * ART_H];
		for (int j = 0; j < ART_H; j++) {
			for (int i = 0; i < ART_W; i++) out[j * ART_W + i] = face.color(-5 + (i + 0.5f) / SCALE, -10 + (j + 0.5f) / SCALE);
		}
		return out;
	}

	/** The cloth weave and the shade under the rim over the painted area, as brightness factors. */
	public static float[] shade() {
		float[] out = new float[ART_W * ART_H];
		for (int j = 0; j < ART_H; j++) {
			for (int i = 0; i < ART_W; i++) {
				float x = -5 + (i + 0.5f) / SCALE, y = -10 + (j + 0.5f) / SCALE;
				float weave = ((int) Math.floor(x * 4) + (int) Math.floor(y * 4) & 1) == 0 ? 1.02f : 0.98f;
				float fold = 0.96f + 0.06f * (float) Math.sin(x * 0.9f + 1.3f) * (float) Math.cos(y * 0.25f);
				float e = Math.min(5 - Math.abs(x), 10 - Math.abs(y));
				out[j * ART_W + i] = weave * fold * (e < 0.5f ? 0.72f + 0.56f * e : 1);
			}
		}
		return out;
	}

	/** The painted area (ART_W x ART_H, opaque ARGB) at time t: the still colours with the moving parts over them. */
	public static void art(ShieldFaces.Face face, int[] still, float[] shade, float t, int[] out) {
		for (int j = 0; j < ART_H; j++) {
			float y = -10 + (j + 0.5f) / SCALE;
			for (int i = 0; i < ART_W; i++) {
				int k = j * ART_W + i;
				out[k] = P.mul(face.animate(still[k], -5 + (i + 0.5f) / SCALE, y, t), shade[k]) | 0xFF000000;
			}
		}
	}

	/** The light the face gives off at time t over the painted area (ART_W x ART_H). */
	public static void glowArt(ShieldFaces.Face face, float t, int[] out) {
		for (int j = 0; j < ART_H; j++) {
			for (int i = 0; i < ART_W; i++) out[j * ART_W + i] = face.glow(-5 + (i + 0.5f) / SCALE, -10 + (j + 0.5f) / SCALE, t);
		}
	}

	/** The light the face gives off at time t (only the face has any; everything else is clear). */
	public static void glow(ShieldFaces.Face face, float t, int[] out) {
		int[] art = new int[ART_W * ART_H];
		glowArt(face, t, art);
		for (int j = 0; j < ART_H; j++) System.arraycopy(art, j * ART_W, out, (ART_Y + j) * SIZE + ART_X, ART_W);
	}

	/**
	 * A picture of the shield's front for cards (ARGB, size x size): the face with its rim, upright and centred,
	 * with a little of the glow mixed in and a soft shadow.
	 */
	public static int[] icon(int[] tex, ShieldFaces.Face face, int size) {
		int fw = FACE_W * SCALE, fh = FACE_H * SCALE;
		int[] glow = new int[SIZE * SIZE];
		if (face.glows()) glow(face, 1.3f, glow);
		float scale = size * 0.9f / fh;
		int w = Math.round(fw * scale), h = Math.round(fh * scale);
		int ox = (size - w) / 2, oy = (size - h) / 2;
		int[] px = new int[size * size];
		int sh = Math.max(1, size / 48);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int sx = FACE_U * SCALE + Math.min(fw - 1, (int) (x / scale)), sy = FACE_V * SCALE + Math.min(fh - 1, (int) (y / scale));
				int c = tex[sy * SIZE + sx];
				int g = glow[sy * SIZE + sx];
				if ((g >>> 24) > 0) c = P.mix(c | 0xFF000000, g | 0xFF000000, (g >>> 24) / 255f * 0.8f);
				int dx = ox + x + sh, dy = oy + y + sh;
				if (dx < size && dy < size && px[dy * size + dx] == 0) px[dy * size + dx] = 0x60000000;
				px[(oy + y) * size + ox + x] = c | 0xFF000000;
			}
		}
		return px;
	}
}
