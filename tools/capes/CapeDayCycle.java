import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The two day-cycle capes, City Skyline (sunrise to sunset over a city) and Ocean Horizon (the same over the
 * sea), painted as layers for the mod's CapeAnimations with the helpers in CapeAnimated.java.
 *
 * One day lasts {@link #DAY} seconds and loops: dawn at 0, noon at a quarter, sunset at a half, midnight at
 * three quarters. The skies are whole pictures that fade over each other on that clock (each one stays fully
 * on until the next has covered it, so the night never shows through a fade). The sun and moon ride one
 * "polar" picture turning once a day round a point on the horizon, so they really rise, arc over and set
 * behind the city or into the sea. Lights, stars, glitter and clouds fade in and out on the same clock.
 *
 * Run from the repo root (JDK 25): java tools/capes/CapeDayCycle.java [--sheet dir] [city_skyline|ocean_horizon]
 */
public class CapeDayCycle {
	static final int W = CapeAnimated.W, H = CapeAnimated.H;
	/** Seconds in one day of the cycle. The polar sun picture is SUN_W wide and turns at SUN_W / DAY pixels a second. */
	static final double DAY = 48;
	static final int SUN_W = 480;

	public static void main(String[] args) throws Exception {
		String sheet = null;
		List<String> only = new ArrayList<>();
		for (int i = 0; i < args.length; i++) {
			if (args[i].equals("--sheet")) sheet = args[++i];
			else only.add(args[i]);
		}
		if (only.isEmpty() || only.contains("city_skyline")) write(city(), sheet);
		if (only.isEmpty() || only.contains("ocean_horizon")) write(ocean(), sheet);
	}

	/** Writes the cape, and for --sheet eight moments round the day side by side. */
	static void write(CapeAnimated.A a, String sheetDir) throws Exception {
		a.write(null);
		if (sheetDir == null) return;
		int n = 8;
		BufferedImage sheet = new BufferedImage((W * 2 + 6) * n, H * 2, BufferedImage.TYPE_INT_RGB);
		java.awt.Graphics2D g = sheet.createGraphics();
		for (int i = 0; i < n; i++) g.drawImage(a.frame(DAY * i / n + 0.01), i * (W * 2 + 6), 0, W * 2, H * 2, null);
		g.dispose();
		new java.io.File(sheetDir).mkdirs();
		javax.imageio.ImageIO.write(sheet, "png", new java.io.File(sheetDir, a.art + ".png"));
	}

	// ---------------------------------------------------------------- shared sky

	static int rgb(int c, double a) {
		return CapeAnimated.rgb(c, a);
	}

	static int mix(int a, int b, double t) {
		return CapeAnimated.mix(a, b, t);
	}

	static double clamp(double v) {
		return CapeAnimated.clamp(v);
	}

	static double ss(double a, double b, double v) {
		return CapeAnimated.smoothstep(a, b, v);
	}

	/**
	 * A sky: a gradient from top to the horizon (stops evenly spaced down to horizonY), brightened towards
	 * one side where the sun is low ({@code glowX}, {@code glowColour}, strength), opaque all over.
	 */
	static BufferedImage sky(int horizonY, int[] stops, double glowX, int glowColour, double strength, int seed) {
		return CapeAnimated.each(W, H, (x, y) -> {
			double t = clamp(y / (double) horizonY);
			int c = CapeAnimated.ramp(t, stops);
			double d = Math.hypot((x - glowX) / 1.3, (y - horizonY) * 1.25);
			double g = Math.exp(-d / 52) * strength + Math.exp(-d / 16) * strength * 0.6;
			c = mix(c, glowColour, clamp(g));
			// faint streaks of high cloud lying along the horizon
			double n = CapeAnimated.tfbm(x * 0.6, y * 3.2, W, H, 4, 20, seed, 4);
			c = mix(c, mix(c, glowColour, 0.5), ss(0.58, 0.78, n) * 0.25 * ss(0, 0.6, t));
			return 0xFF000000 | c;
		});
	}

	/** Opacity keys over the day, in fractions of it. */
	static double[] k(double... v) {
		return v;
	}

	/**
	 * The sun and moon on one polar picture (radius in pixels = picture rows): the sun at the start of the
	 * picture (on the left horizon at dawn), the moon half a turn round. sunBody true paints the discs,
	 * false their glow (for an "add" layer). colour picks the sun's colour (the white noon sun or the low red one).
	 */
	static BufferedImage sunMoon(int arc, int radius, int sunColour, boolean glow, boolean moon) {
		BufferedImage img = CapeAnimated.img(SUN_W, radius);
		double sunU = 0, moonU = SUN_W / 2.0;
		for (int v = 0; v < radius; v++)
			for (int u = 0; u < SUN_W; u++) {
				// distance in face pixels between this picture point and the bodies (u runs round the circle)
				double du = Math.min(Math.abs(u + 0.5 - sunU), SUN_W - Math.abs(u + 0.5 - sunU)) * (2 * Math.PI * (v + 0.5) / SUN_W);
				double dS = Math.hypot(du, v + 0.5 - arc);
				double dmU = Math.abs(u + 0.5 - moonU) * (2 * Math.PI * (v + 0.5) / SUN_W);
				double dM = Math.hypot(dmU, v + 0.5 - arc);
				int c = 0;
				double a = 0;
				if (glow) {
					double s = Math.exp(-dS / 9) * 0.9 + Math.exp(-dS / 30) * 0.45;
					double m = moon ? Math.exp(-dM / 8) * 0.35 + Math.exp(-dM / 26) * 0.12 : 0;
					if (s >= m) {
						c = sunColour;
						a = s;
					} else {
						c = 0xBFD0FF;
						a = m;
					}
				} else {
					if (dS < 8.2) {
						c = mix(0xFFFFFF, sunColour, ss(2, 8, dS));
						a = ss(8.2, 7.2, dS);
					} else if (moon && dM < 6.4) {
						// a pale moon with darker seas on it
						double mx = du, my = v + 0.5 - arc;
						mx = (u + 0.5 - moonU) * (2 * Math.PI * (v + 0.5) / SUN_W);
						double sea = CapeScenes.fbm(mx * 0.35 + 9, my * 0.35 + 3, 11, 3);
						c = mix(0xF4F1E6, 0xB9B8C8, ss(0.5, 0.7, sea) * 0.8 + ss(2, 6.4, dM) * 0.25);
						a = ss(6.4, 5.5, dM);
					}
				}
				if (glow) a *= ss(radius, radius - 16, v + 0.5);
				if (a > 0.004) img.setRGB(u, v, rgb(c, a));
			}
		return img;
	}

	/** Stars for the night sky above maxY, with brighter ones getting a cross of light. */
	static BufferedImage stars(int maxY, long seed) {
		BufferedImage img = CapeAnimated.img();
		Random rnd = new Random(seed);
		for (int i = 0; i < 150; i++) {
			double x = rnd.nextDouble() * W, y = rnd.nextDouble() * maxY * rnd.nextDouble() * 1.2;
			if (y > maxY) continue;
			double b = 0.35 + 0.65 * Math.pow(rnd.nextDouble(), 3);
			int col = rnd.nextInt(5) == 0 ? 0xFFE6C8 : rnd.nextInt(4) == 0 ? 0xC8DCFF : 0xFFFFFF;
			CapeAnimated.over(img, (int) x, (int) y, col, b * ss(maxY, maxY - 30, y));
		}
		return img;
	}

	/** Soft drifting clouds in a band, tiling sideways (for a layer that scrolls). */
	static BufferedImage clouds(int y0, int y1, int lit, int shade, long seed, double amount) {
		return CapeAnimated.each(W, H, (x, y) -> {
			if (y < y0 - 12 || y > y1 + 12) return 0;
			double band = ss(y0 - 12, y0 + 6, y) * ss(y1 + 12, y1 - 6, y);
			double n = CapeAnimated.tfbm(x, y * 2.4, W, H, 5, 16, (int) seed, 5);
			double a = ss(0.52 - amount * 0.1, 0.72, n) * band;
			if (a < 0.01) return 0;
			// lit from above, darker underneath
			double under = CapeAnimated.tfbm(x, y * 2.4 + 6, W, H, 5, 16, (int) seed, 5);
			int c = mix(lit, shade, clamp((under - n) * 6 + 0.4));
			return rgb(c, a * 0.9);
		});
	}

	/** One bump of opacity centred at time c (fractions of the day), half-width w, as opacity keys. */
	static double[] bump(double c, double w) {
		double a = c - w, b = c + w;
		// keys must run forward from 0 to 1; shift the bump so it is in range and wrap round if need be
		List<double[]> pts = new ArrayList<>();
		pts.add(new double[] {a, 0});
		pts.add(new double[] {c, 1});
		pts.add(new double[] {b, 0});
		for (double[] p : pts) p[0] = p[0] - Math.floor(p[0]);
		pts.sort((p, q) -> Double.compare(p[0], q[0]));
		double[] out = new double[pts.size() * 2];
		for (int i = 0; i < pts.size(); i++) {
			out[i * 2] = pts.get(i)[0];
			out[i * 2 + 1] = pts.get(i)[1];
		}
		return out;
	}

	// The day: when each sky is on (fractions of the day; the sun rises at 0 and sets at 0.5).
	static final double[] DAWN = k(0, 1, 0.15, 1, 0.16, 0, 0.84, 0, 0.93, 1);
	static final double[] NOON = k(0.06, 0, 0.15, 1, 0.47, 1, 0.48, 0);
	static final double[] DUSK = k(0.38, 0, 0.47, 1, 0.56, 1, 0.66, 0);
	/** Night things: on from late dusk to before dawn. */
	static final double[] NIGHT = k(0.55, 0, 0.66, 1, 0.86, 1, 0.95, 0);
	/** The low red sun near both horizons, and the white sun high up. */
	static final double[] LOW_SUN = k(0, 1, 0.1, 0, 0.4, 0, 0.5, 1);
	static final double[] HIGH_SUN = k(0, 0, 0.1, 1, 0.4, 1, 0.5, 0);

	static CapeAnimated.L keyed(CapeAnimated.L l, double[] keys) {
		return l.keys(DAY, keys);
	}

	/** The sky layers, sun and moon, stars and clouds, for a horizon at horizonY with the sun arcing at radius arc. */
	static void skies(CapeAnimated.A a, int horizonY, int arc, long seed) {
		int sx = 80, sy = horizonY;
		a.add("sky_night", sky(horizonY, new int[] {0x040818, 0x0A1330, 0x16234C, 0x24305E}, 80, 0x2A3A70, 0.3, 3));
		a.add("stars", stars(horizonY - 10, seed)).blend("add").keys(DAY, NIGHT);
		Random rnd = new Random(seed + 1);
		List<double[]> tw = new ArrayList<>();
		for (int i = 0; i < 18; i++) tw.add(new double[] {rnd.nextInt(W), rnd.nextInt(Math.max(10, horizonY - 50)), 2 + rnd.nextInt(3), rnd.nextInt(3) == 0 ? 0xC8DCFF : 0xFFFFFF});
		a.add("twinkle", CapeAnimated.twinkle(tw, 8, seed + 2)).blend("add").frames(8, 0.4, true).keys(DAY, NIGHT);
		keyed(a.add("sky_dawn", sky(horizonY, new int[] {0x23306A, 0x5A4C8E, 0xC27A9A, 0xFFB78A}, 10, 0xFFD9A0, 0.75, 5)), DAWN);
		keyed(a.add("sky_noon", sky(horizonY, new int[] {0x2C74D4, 0x4F98E8, 0x86C2F4, 0xD3ECFB}, 80, 0xFFFFFF, 0.15, 7)), NOON);
		keyed(a.add("sky_dusk", sky(horizonY, new int[] {0x1E1F58, 0x6A3A7E, 0xD8606A, 0xFFA552}, 150, 0xFFD070, 0.8, 9)), DUSK);
		// the sun and moon, turning once a day round the middle of the horizon
		double v = SUN_W / DAY;
		int radius = arc + 30;
		a.add("sun_glow", sunMoon(arc, radius, 0xFFD890, true, true)).blend("add").scroll(v, 0).polar(sx, sy, radius, 1, 0).opacity(0.9);
		keyed(a.add("sun_low", sunMoon(arc, radius, 0xFF6A2A, false, true)).scroll(v, 0).polar(sx, sy, radius, 1, 0), LOW_SUN);
		keyed(a.add("sun_high", sunMoon(arc, radius, 0xFFE9A0, false, false)).scroll(v, 0).polar(sx, sy, radius, 1, 0), HIGH_SUN);
		// clouds: white ones by day, pink and gold ones at dawn and dusk, both drifting slowly
		keyed(a.add("clouds_day", clouds(horizonY - 110, horizonY - 70, 0xFFFFFF, 0xB8CCE4, seed + 3, 1)).scroll(2.2, 0), k(0.08, 0, 0.18, 1, 0.38, 1, 0.48, 0));
		keyed(a.add("clouds_dusk", clouds(horizonY - 96, horizonY - 60, 0xFFC08A, 0x8A4A78, seed + 4, 1.2)).scroll(2.2, 0), k(0, 0.9, 0.1, 0, 0.38, 0, 0.48, 1, 0.58, 0, 0.88, 0));
		a.add("clouds_night", clouds(horizonY - 104, horizonY - 66, 0x3A4878, 0x141C38, seed + 3, 1)).scroll(2.2, 0).keys(DAY, NIGHT).opacity(0.7);
	}

	// ---------------------------------------------------------------- the city

	/** A building: row 0 at the back, 1 in front; x0..x1 across, its roof at top; style picks a crown. */
	record B(int row, int x0, int x1, int top, int style, int seed) {
	}

	/** The middle of the tall tower with the spire. */
	static final int TOWER = 126;

	static List<B> buildings() {
		List<B> out = new ArrayList<>();
		Random r = new Random(41);
		// the back row: taller, thinner, lost in haze
		int x = -4;
		while (x < W) {
			int w = 10 + r.nextInt(13);
			int top = (x > 40 && x < 116 ? 152 : 128) + r.nextInt(x > 40 && x < 116 ? 24 : 44);
			out.add(new B(0, x, x + w, top, r.nextInt(4), r.nextInt()));
			x += w + r.nextInt(3);
		}
		// one tall tower with a spire in the back row, a little right of middle
		out.add(new B(0, TOWER - 8, TOWER + 8, 108, 9, 7));
		// the front row: lower, wider, darker
		x = -6;
		while (x < W) {
			int w = 14 + r.nextInt(16);
			int top = 166 + r.nextInt(38);
			out.add(new B(1, x, x + w, top, r.nextInt(5), r.nextInt()));
			x += w + r.nextInt(2);
		}
		return out;
	}

	/** The street at the bottom starts here. */
	static final int STREET = 236;

	/** Whether the building covers this pixel (the crowns too). */
	static boolean in(B b, int x, int y) {
		if (x < b.x0 || x >= b.x1 || y >= STREET) return false;
		if (y >= b.top) return true;
		int mid = (b.x0 + b.x1) / 2, w = b.x1 - b.x0;
		switch (b.style) {
			case 1: // a stepped crown
				return y >= b.top - 5 && x >= b.x0 + 2 && x < b.x1 - 2 || y >= b.top - 9 && x >= b.x0 + 4 && x < b.x1 - 4;
			case 2: // a pitched roof
				return y >= b.top - (w / 2 - Math.abs(x - mid)) * 0.6;
			case 3: // a mast
				return x == mid && y >= b.top - 10;
			case 4: // a water tower on legs
				return (y >= b.top - 9 && y < b.top - 4 && x >= mid - 3 && x <= mid + 2) || (y >= b.top - 4 && (x == mid - 3 || x == mid + 2));
			case 9: // the tall tower: a tapering top and a long spire
				return y >= b.top - 8 && x >= b.x0 + (b.top - y) / 2 && x < b.x1 - (b.top - y) / 2 || x >= mid - 1 && x <= mid && y >= b.top - 26;
			default:
				return false;
		}
	}

	/** Each window's own random value: which ones light up and when. */
	static double win(B b, int col, int row) {
		return CapeScenes.hash(col * 7 + b.seed, row * 13 + b.row, 99);
	}

	/** Whether x, y is a window of b (2 x 2 panes on a 4 x 5 grid inside the walls), giving {col, row}. */
	static int[] window(B b, int x, int y) {
		if (y < b.top + 3 || y >= STREET - 3) return null;
		int ix = x - b.x0 - 2, iy = y - b.top - 3;
		if (ix < 0 || x >= b.x1 - 2) return null;
		int px = b.row == 0 ? 3 : 4, py = b.row == 0 ? 4 : 5;
		if (ix % px >= 2 || iy % py >= 2 + (b.row == 1 ? 1 : 0)) return null;
		return new int[] {ix / px, iy / py};
	}

	/** Colours of the city at one time of day. */
	record Look(int back, int front, int edge, int windowDim, int windowShine, int street, double haze, int hazeColour, double sunSide) {
	}

	/** The city painted in one light, with see-through sky. */
	static BufferedImage cityPicture(List<B> bs, Look l) {
		BufferedImage img = CapeAnimated.img();
		for (int y = 0; y < H; y++)
			for (int x = 0; x < W; x++) {
				int c = 0;
				boolean found = false;
				for (int row = 1; row >= 0 && !found; row--) {
					for (B b : bs) {
						if (b.row != row || !in(b, x, y)) continue;
						found = true;
						int base = row == 0 ? l.back : l.front;
						// lighter higher up, a lit edge on the side the sun is on
						base = CapeAnimated.mix(base, l.edge, 0.12 * clamp((STREET - y) / 120.0));
						boolean lit = l.sunSide < 0 ? x < b.x0 + 2 : x >= b.x1 - 2;
						if (lit && y >= b.top) base = mix(base, l.edge, 0.55);
						if (y == b.top && b.style != 3) base = mix(base, l.edge, 0.35);
						int[] w = window(b, x, y);
						if (w != null) {
							double h = win(b, w[0], w[1]);
							base = mix(l.windowDim, l.windowShine, clamp(h * 1.4 - 0.2) * (row == 0 ? 0.6 : 1));
						}
						// vertical seams on the wider front buildings
						if (row == 1 && (x - b.x0) % 9 == 8 && y > b.top + 2) base = CapeScenes.mix(base, 0x000000, 0.2);
						if (row == 0) base = mix(base, l.hazeColour, l.haze);
						c = base;
						break;
					}
				}
				if (!found && y >= STREET) {
					c = mix(l.street, 0x000000, (y - STREET) / 40.0);
					found = true;
				}
				if (found) img.setRGB(x, y, 0xFF000000 | c);
			}
		return img;
	}

	/** Lit windows (warm, a few cool ones) for windows whose value is under share, in front of what covers them. */
	static BufferedImage lights(List<B> bs, double from, double to, long seed) {
		BufferedImage img = CapeAnimated.img();
		for (int y = 0; y < H; y++)
			for (int x = 0; x < W; x++) {
				B hit = null;
				for (int row = 1; row >= 0 && hit == null; row--) for (B b : bs) if (b.row == row && in(b, x, y)) {
					hit = b;
					break;
				}
				if (hit == null) continue;
				int[] w = window(hit, x, y);
				if (w == null) continue;
				double h = CapeScenes.hash(w[0] * 31 + hit.seed, w[1] * 17 + hit.row, 7);
				if (h < from || h >= to) continue;
				double tint = CapeScenes.hash(w[0] + hit.seed, w[1], 8);
				int c = tint < 0.12 ? 0xA8D4FF : tint < 0.3 ? 0xFFF0C0 : 0xFFC968;
				img.setRGB(x, y, rgb(c, hit.row == 0 ? 0.75 : 1));
			}
		return img;
	}

	static CapeAnimated.A city() {
		CapeAnimated.A a = new CapeAnimated.A("city_skyline");
		int horizon = 214, arc = 78;
		skies(a, horizon, arc, 11);
		List<B> bs = buildings();
		// the city in each light: night first, so the others fade over it on the same keys as the skies
		a.add("city_night", cityPicture(bs, new Look(0x141A36, 0x0A0D1E, 0x2A3460, 0x10142A, 0x1C2446, 0x0A0C16, 0.25, 0x18204A, 1)));
		keyed(a.add("city_dawn", cityPicture(bs, new Look(0x5A4A7E, 0x2A2446, 0xFFB48A, 0x2E2A4C, 0xE8A090, 0x1E1A2C, 0.35, 0xB07A9E, -1))), DAWN);
		keyed(a.add("city_noon", cityPicture(bs, new Look(0x8EA4C4, 0x4C5E7C, 0xE8F2FF, 0x3A4A66, 0xBCD8F2, 0x2E3442, 0.35, 0xA8C8EC, -1))), NOON);
		keyed(a.add("city_dusk", cityPicture(bs, new Look(0x7A4266, 0x30203E, 0xFFA060, 0x2A1E38, 0xFFB070, 0x1C1424, 0.3, 0xC0607A, 1))), DUSK);
		// windows coming on as the sun goes down, a few at a time, and going off again by dawn
		a.add("lights_early", lights(bs, 0, 0.22, 1)).keys(DAY, k(0.0, 0.6, 0.06, 0, 0.42, 0, 0.5, 1, 0.9, 1));
		a.add("lights_mid", lights(bs, 0.22, 0.42, 2)).keys(DAY, k(0.0, 0.3, 0.04, 0, 0.5, 0, 0.58, 1, 0.88, 1, 0.96, 0.5));
		a.add("lights_late", lights(bs, 0.42, 0.56, 3)).keys(DAY, k(0.56, 0, 0.64, 1, 0.8, 1, 0.9, 0));
		// a few windows flicking on and off through the night
		BufferedImage flick = CapeAnimated.img(W, H * 6);
		BufferedImage pool = lights(bs, 0.56, 0.68, 4);
		for (int y = 0; y < H; y++)
			for (int x = 0; x < W; x++) {
				int p = pool.getRGB(x, y);
				if (p >>> 24 == 0) continue;
				int f = (int) (CapeScenes.hash(x / 2, y / 3, 12) * 6);
				for (int i = 0; i < 6; i++) if (i != f && i != (f + 1) % 6) flick.setRGB(x, y + i * H, p);
			}
		a.add("lights_flicker", flick).frames(6, 1.7, false).keys(DAY, NIGHT);
		// street lamps and the traffic below, and the warning light on the spire
		BufferedImage street = CapeAnimated.img();
		for (int x = 4; x < W; x += 14) {
			CapeAnimated.dot(street, x, STREET + 1, 5, 0xFFC070, 0.55);
			street.setRGB(x, STREET + 1, 0xFFFFF0C0);
		}
		for (int x = 0; x < W; x += 3) {
			if (CapeScenes.hash(x, 0, 21) < 0.45) street.setRGB(x, STREET + 8, rgb(0xFFF4D0, 0.9));
			if (CapeScenes.hash(x, 1, 21) < 0.45) street.setRGB(x, STREET + 11, rgb(0xFF4030, 0.9));
		}
		a.add("street", street).blend("add").keys(DAY, k(0.04, 0, 0.46, 0, 0.56, 1, 0.94, 1));
		BufferedImage beacon = CapeAnimated.img(W, H * 4);
		CapeAnimated.dot(beacon, TOWER - 0.5, 108 - 25.5, 4, 0xFF3030, 0.9);
		CapeAnimated.dot(beacon, TOWER - 0.5, 108 - 25.5, 1.5, 0xFFB0B0, 1);
		a.add("beacon", beacon).blend("add").frames(4, 0.5, false);
		a.still = DAY * 0.47;
		return a;
	}

	// ---------------------------------------------------------------- the ocean

	/** The sea in one light, opaque below the horizon, with lines of swell getting finer towards it. */
	static BufferedImage sea(int horizon, int near, int far, int sheen, long seed) {
		return CapeAnimated.each(W, H, (x, y) -> {
			if (y < horizon) return 0;
			double d = (y - horizon) / (double) (H - horizon); // 0 at the horizon, 1 at the bottom
			int c = mix(far, near, Math.pow(d, 0.7));
			// swell: noise stretched sideways, squashed more the further away it is
			double n = CapeAnimated.tfbm(x * (0.6 + d), (y - horizon) / (0.25 + d * 0.9) * 3, W, H, 6, 40, (int) seed, 4);
			c = mix(c, sheen, ss(0.55, 0.8, n) * (0.35 - 0.2 * d));
			c = mix(c, 0x000000, ss(0.45, 0.2, n) * 0.18);
			if (y == horizon) c = mix(c, sheen, 0.5);
			return 0xFF000000 | c;
		});
	}

	/** Glittering sunlight on the water under x: short bright dashes in a column widening towards you. */
	static BufferedImage glitter(int horizon, double cx, int colour, long seed, int frames) {
		BufferedImage img = CapeAnimated.img(W, H * frames);
		Random r = new Random(seed);
		for (int i = 0; i < 420; i++) {
			double d = Math.pow(r.nextDouble(), 0.8);
			int y = horizon + 1 + (int) (d * (H - horizon - 2));
			double spread = 5 + d * 34;
			double x = cx + r.nextGaussian() * spread * 0.55;
			int len = 1 + (int) (d * 5 * r.nextDouble()) + 1;
			double b = (0.5 + 0.5 * r.nextDouble()) * (1 - 0.4 * Math.abs(x - cx) / (spread * 1.4));
			int on = r.nextInt(frames), dur = 1 + r.nextInt(frames / 2);
			for (int f = 0; f < frames; f++) {
				int age = Math.floorMod(f - on, frames);
				if (age >= dur) continue;
				double fade = age == 0 || age == dur - 1 ? 0.6 : 1;
				for (int k = 0; k < len; k++) {
					int px = (int) Math.round(x) + k;
					if (px < 0 || px >= W) continue;
					CapeAnimated.over(img, px, y + f * H, colour, b * fade * (k == 0 || k == len - 1 ? 0.6 : 1));
				}
			}
		}
		return img;
	}

	static CapeAnimated.A ocean() {
		CapeAnimated.A a = new CapeAnimated.A("ocean_horizon");
		int horizon = 150, arc = 74;
		skies(a, horizon, arc, 23);
		// a far headland on the right, dark against the sky
		BufferedImage land = CapeAnimated.each(W, H, (x, y) -> {
			double top = horizon - 9 * ss(96, 130, x) * (0.75 + 0.25 * CapeScenes.fbm(x * 0.15, 2, 4, 3)) - 4 * ss(134, 150, x);
			if (x < 96 || y >= horizon || y < top) return 0;
			return 0xFF000000 | mix(0x101428, 0x1C2240, (y - top) / 10.0);
		});
		a.add("land", land).opacity(0.85);
		a.add("sea_night", sea(horizon, 0x050A1C, 0x1C2850, 0x5060A0, 5));
		keyed(a.add("sea_dawn", sea(horizon, 0x1C2A5A, 0xC88AA0, 0xFFC0A0, 5)), DAWN);
		keyed(a.add("sea_noon", sea(horizon, 0x0C3E78, 0x5CA8E0, 0xD8F0FF, 5)), NOON);
		keyed(a.add("sea_dusk", sea(horizon, 0x1E1440, 0xE07A60, 0xFFC080, 5)), DUSK);
		// the sun's path on the water, following it across the sky: one column for each stretch of the day
		int n = 7;
		for (int i = 0; i < n; i++) {
			double f = 0.03 + 0.44 * i / (n - 1);
			double ang = Math.PI + f * 2 * Math.PI; // the sun's angle round the horizon point (left = pi)
			double sx = 80 + Math.cos(ang) * arc;
			double low = Math.abs(Math.sin(ang));
			int col = mix(0xFF8A40, 0xFFF4D8, ss(0.1, 0.6, low));
			a.add("glint" + i, glitter(horizon, sx, col, 100 + i, 6)).blend("add").frames(6, 0.22, true).keys(DAY, bump(f, 0.44 / (n - 1) * 1.15));
		}
		// and the moon's, silver, through the night
		for (int i = 0; i < 4; i++) {
			double f = 0.56 + 0.38 * i / 3;
			double sx = 80 + Math.cos(Math.PI + (f - 0.5) * 2 * Math.PI) * arc;
			a.add("moonglint" + i, glitter(horizon, sx, 0xC8D8FF, 200 + i, 6)).blend("add").frames(6, 0.3, true).keys(DAY, bump(f, 0.38 / 3 * 1.15)).opacity(0.75);
		}
		// the swell rolling in: pale crests sliding sideways
		BufferedImage crests = CapeAnimated.each(W, H, (x, y) -> {
			if (y <= horizon + 2) return 0;
			double d = (y - horizon) / (double) (H - horizon);
			double n2 = CapeAnimated.tfbm(x * (0.5 + d), y * 6.0, W, H, 4, 60, 77, 3);
			double a2 = ss(0.66, 0.78, n2) * (0.25 + 0.55 * d);
			return a2 < 0.02 ? 0 : rgb(0xFFFFFF, a2);
		});
		a.add("crests", crests).blend("screen").scroll(-3, 0).wave(1.5, 30, 0.12).opacity(0.4).keys(DAY, k(0.04, 0.3, 0.2, 1, 0.42, 1, 0.56, 0.3, 0.7, 0.15, 0.9, 0.15));
		// a lighthouse on the headland, its beam sweeping round at night
		BufferedImage house = CapeAnimated.img();
		for (int y = horizon - 22; y < horizon - 8; y++)
			for (int x = 122; x < 127; x++) house.setRGB(x, y, 0xFF000000 | (((y - (horizon - 22)) / 3) % 2 == 0 ? 0xE8E4DA : 0xB03030));
		for (int x = 121; x < 128; x++) house.setRGB(x, horizon - 23, 0xFF20202A);
		a.add("lighthouse", house);
		BufferedImage beam = CapeAnimated.img(W, H * 8);
		for (int f = 0; f < 8; f++) {
			double ang = f / 8.0 * Math.PI * 2;
			double reach = Math.cos(ang); // the beam swings towards you and away
			for (int y = 0; y < H; y++)
				for (int x = 0; x < W; x++) {
					double dx = x - 124.5, dy = y - (horizon - 24);
					double dir = Math.sin(ang) * 70;
					double along = dx * Math.signum(dir == 0 ? 1 : dir);
					if (along < 0) continue;
					double off = Math.abs(dy + along * 0.04);
					double a3 = Math.exp(-off / (1 + along * 0.06)) * Math.exp(-along / (30 + 50 * Math.abs(Math.sin(ang)))) * (0.4 + 0.6 * (1 - reach) / 2);
					if (Math.hypot(dx, dy) < 2.2) a3 = 1;
					if (a3 > 0.02) CapeAnimated.over(beam, x, y + f * H, 0xFFF0C0, a3);
				}
		}
		a.add("beam", beam).blend("add").frames(8, 0.35, true).keys(DAY, k(0.04, 0, 0.48, 0, 0.6, 1, 0.9, 1));
		a.still = DAY * 0.47;
		return a;
	}
}
