import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Paints a set of still capes (160 x 256) into src/main/resources/assets/stellar/textures/cosmetics/capes.
 * Run from the repo root: java tools/capes/CapeGallery.java [name ...]
 * Uses the helpers in CapeScenes.java and CapeAnimated.java next to it.
 */
public class CapeGallery {
	static final int W = 160, H = 256;

	interface Painter {
		void paint(Graphics2D g, BufferedImage img);
	}

	public static void main(String[] args) throws Exception {
		java.util.LinkedHashMap<String, Painter> capes = new java.util.LinkedHashMap<>();
		capes.put("rose_window", CapeGallery::roseWindow);
		capes.put("royal_standard", CapeGallery::royalStandard);
		capes.put("eclipse", CapeGallery::eclipse);
		capes.put("dragonscale", CapeGallery::dragonscale);
		capes.put("dune_sea", CapeGallery::duneSea);
		capes.put("mainframe", CapeGallery::mainframe);
		capes.put("misty_pines", CapeGallery::mistyPines);
		java.util.List<String> only = java.util.List.of(args);
		for (var e : capes.entrySet()) {
			if (!only.isEmpty() && !only.contains(e.getKey())) continue;
			BufferedImage img = CapeAnimated.paint(e.getValue()::paint);
			File out = new File(CapeAnimated.DIR + e.getKey() + ".png");
			ImageIO.write(img, "png", out);
			System.out.println("Wrote " + out);
		}
	}

	static int mix(int a, int b, double t) {
		return CapeScenes.mix(a, b, t);
	}

	static double clamp(double v) {
		return Math.max(0, Math.min(1, v));
	}

	static Color col(int rgb, double a) {
		return CapeAnimated.col(rgb, a);
	}

	/** Stained glass: a rose of petals and rings over tall panes, every piece its own jewel colour between dark leads. */
	static void roseWindow(Graphics2D g, BufferedImage img) {
		int[] jewels = {0xC8102E, 0x1F4FD8, 0xE8A317, 0x0E9F6E, 0x7B2FBE, 0xE0561B, 0x12A5C8, 0xD9306F};
		double cx = 80, cy = 92;
		for (int y = 0; y < H; y++)
			for (int x = 0; x < W; x++) {
				double dx = x + 0.5 - cx, dy = y + 0.5 - cy, d = Math.hypot(dx, dy), ang = Math.atan2(dy, dx);
				int cell;
				double lead; // distance to the nearest lead line
				if (d < 70) {
					double[] rings = {0, 11, 30, 52, 70};
					int[] parts = {1, 8, 12, 24};
					int ring = d < 11 ? 0 : d < 30 ? 1 : d < 52 ? 2 : 3;
					double turn = (ang / (Math.PI * 2) + 0.5 + (ring % 2) * 0.5 / parts[ring]) * parts[ring];
					int part = (int) Math.floor(turn);
					double frac = turn - part;
					// petals: the middle rings' pieces are pointed arches, not plain wedges
					double side = Math.min(frac, 1 - frac) * d * Math.PI * 2 / parts[ring];
					double ringEdge = Math.min(d - rings[ring], rings[ring + 1] - d);
					if (ring == 2) {
						double petal = rings[ring + 1] - 9 * Math.pow(Math.abs(frac - 0.5) * 2, 2.2) - d;
						if (petal < 0) {
							cell = 900 + part / 1;
							lead = Math.min(-petal, Math.min(rings[ring + 1] - d, side + 2));
						} else {
							cell = ring * 100 + part;
							lead = Math.min(petal, Math.min(side, d - rings[ring]));
						}
					} else {
						cell = ring * 100 + part;
						lead = ring == 0 ? rings[1] - d : Math.min(side, ringEdge);
					}
				} else if (d < 75) {
					cell = -1;
					lead = 0;
				} else {
					// panes: diamonds below the rose, small squares in the corners above it
					double u = (x + y) / 15.0, v = (x - y) / 15.0;
					cell = 2000 + (int) Math.floor(u) * 31 + (int) Math.floor(v);
					double fu = u - Math.floor(u), fv = v - Math.floor(v);
					lead = Math.min(Math.min(fu, 1 - fu), Math.min(fv, 1 - fv)) * 10.5;
					lead = Math.min(lead, d - 75);
				}
				int c;
				if (cell < 0) c = 0x15110E;
				else {
					int base = cell >= 2000 ? new int[] {0x23408F, 0x2C55B8, 0x7A1F2E, 0x1B6F6A}[(int) (CapeScenes.hash(cell, 1, 9) * 4)]
						: cell >= 900 ? 0x1A2F7A : cell == 0 ? 0xF4C430 : jewels[(int) (CapeScenes.hash(cell, 3, 5) * jewels.length)];
					// light through the glass: brighter towards the middle of each piece, streaky like hand-made glass
					double streak = CapeScenes.fbm(x * 0.09 + cell, y * 0.3, 4, 3), glow = clamp(lead / 7);
					c = mix(mix(base, 0x0A0612, 0.45), mix(base, 0xFFFFFF, 0.38), clamp(glow * 0.75 + streak * 0.45 - 0.1));
					c = mix(c, 0xFFF3C8, clamp(0.5 - Math.hypot(x - 80, y - 92) / 150.0) * 0.35);
				}
				c = mix(0x120E0C, c, clamp((lead - 0.7) / 1.0));
				img.setRGB(x, y, 0xFF000000 | c);
			}
		g.setStroke(new BasicStroke(2.4f));
		g.setPaint(new Color(0x2A211A));
		g.draw(new Ellipse2D.Double(cx - 72.5, cy - 72.5, 145, 145));
		CapeScenes.vignette(img, 0.35f);
	}

	static void royalStandard(Graphics2D g, BufferedImage img) {
		// crimson damask: a woven pattern that only shows as a change of sheen
		for (int y = 0; y < H; y++)
			for (int x = 0; x < W; x++) {
				double u = (x - 80) / 20.0, v = y / 26.0;
				double fu = Math.abs(u - Math.round(u) + (Math.round(v) % 2 == 0 ? 0 : 0)), fv = Math.abs(v - Math.round(v));
				double motif = Math.cos(u * Math.PI * 2) * Math.cos(v * Math.PI * 2) + 0.5 * Math.cos(u * Math.PI * 4 + v * Math.PI * 2);
				double weave = 0.5 + 0.5 * Math.sin((x + y) * 1.9) * 0.15 + CapeScenes.fbm(x * 0.04, y * 0.015, 3, 3) * 0.5;
				int c = mix(0x5A0612, 0x9E1322, clamp(weave * 0.7 + (motif > 0.35 ? 0.3 : 0) + fu * 0 + fv * 0));
				img.setRGB(x, y, 0xFF000000 | c);
			}
		BufferedImage flat = CapeAnimated.draw(W, H, q -> {
			q.setPaint(Color.WHITE);
			q.setStroke(new BasicStroke(3f));
			q.draw(new Rectangle2D.Double(6.5, 6.5, W - 13, H - 13));
			q.setStroke(new BasicStroke(0.9f));
			q.draw(new Rectangle2D.Double(12, 12, W - 24, H - 24));
			for (int[] c : new int[][] {{12, 12}, {W - 12, 12}, {12, H - 12}, {W - 12, H - 12}}) q.fill(CapeAnimated.star4(c[0], c[1], 7, 0.4));
			// the sword
			Path2D blade = new Path2D.Double();
			blade.moveTo(80, 226);
			blade.lineTo(74.5, 212);
			blade.lineTo(74.5, 112);
			blade.lineTo(85.5, 112);
			blade.lineTo(85.5, 212);
			blade.closePath();
			q.fill(blade);
			q.fill(new RoundRectangle2D.Double(52, 104, 56, 8, 6, 6));
			q.fill(new Ellipse2D.Double(47, 102, 12, 12));
			q.fill(new Ellipse2D.Double(101, 102, 12, 12));
			q.fill(new Rectangle2D.Double(76, 82, 8, 24));
			q.fill(new Ellipse2D.Double(73, 71, 14, 14));
			// the crown above it
			Path2D crown = new Path2D.Double();
			crown.moveTo(52, 62);
			crown.lineTo(48, 34);
			crown.lineTo(63, 48);
			crown.lineTo(80, 26);
			crown.lineTo(97, 48);
			crown.lineTo(112, 34);
			crown.lineTo(108, 62);
			crown.closePath();
			q.fill(crown);
			for (int[] c : new int[][] {{48, 32}, {80, 24}, {112, 32}}) q.fill(new Ellipse2D.Double(c[0] - 3.5, c[1] - 3.5, 7, 7));
			// laurel sprigs either side of the blade
			for (int side = -1; side <= 1; side += 2)
				for (int i = 0; i < 7; i++) {
					AffineTransform t = AffineTransform.getTranslateInstance(80 + side * (16 + i * 4.2), 206 - i * 13 + i * i * 0.5);
					t.rotate(side * 0.5 - Math.PI / 2 + side * i * 0.05);
					Path2D leaf = new Path2D.Double();
					leaf.moveTo(0, 0);
					leaf.quadTo(6, -4.4, 14, 0);
					leaf.quadTo(6, 4.4, 0, 0);
					q.fill(t.createTransformedShape(leaf));
				}
		});
		BufferedImage shadow = CapeAnimated.blur(CapeAnimated.each(W, H, (x, y) -> CapeAnimated.rgb(0x200004, (flat.getRGB(x, y) >>> 24) / 255.0 * 0.85)), 2, false);
		g.drawImage(shadow, 1, 2, null);
		for (int y = 0; y < H; y++)
			for (int x = 0; x < W; x++) {
				int al = flat.getRGB(x, y) >>> 24;
				if (al == 0) continue;
				double band = 0.5 + 0.5 * Math.sin(y * 0.1 + x * 0.06 + CapeScenes.fbm(x * 0.05, y * 0.05, 2, 3) * 3);
				int ul = x > 0 && y > 0 ? flat.getRGB(x - 1, y - 1) >>> 24 : 0, dr = x < W - 1 && y < H - 1 ? flat.getRGB(x + 1, y + 1) >>> 24 : 0;
				// the blade's two bevels: lighter left of its ridge, darker right
				double ridge = x > 74 && x < 86 && y > 112 && y < 226 ? (x < 80 ? 0.15 : -0.2) : 0;
				int c = CapeAnimated.ramp(clamp(band * 0.75 + 0.12 + (dr - ul) / 255.0 * 0.45 + ridge), 0x5E3F0C, 0x9A701C, 0xD4A83A, 0xF6DC84, 0xFFF4C4);
				CapeScenes.blend(img, x, y, c, al / 255.0);
			}
		// jewels on the crown and the pommel
		for (int[] j : new int[][] {{80, 54, 0x2FB8FF}, {64, 56, 0x30D07A}, {96, 56, 0x30D07A}, {80, 78, 0xE0304A}}) {
			g.setPaint(new RadialGradientPaint(j[0] - 1, j[1] - 1, 4, new float[] {0f, 1f}, new Color[] {new Color(mix(j[2], 0xFFFFFF, 0.7)), new Color(mix(j[2], 0x000000, 0.4))}));
			g.fill(new Ellipse2D.Double(j[0] - 3, j[1] - 3, 6, 6));
		}
		CapeScenes.vignette(img, 0.3f);
	}

	static void eclipse(Graphics2D g, BufferedImage img) {
		double cx = 80, cy = 104, r = 31;
		for (int y = 0; y < H; y++)
			for (int x = 0; x < W; x++) {
				double dx = x + 0.5 - cx, dy = y + 0.5 - cy, d = Math.hypot(dx, dy), ang = Math.atan2(dy, dx);
				int c = mix(0x02030A, 0x0A1024, clamp(1 - d / 200));
				// streamers: the corona reaches further where the sun's field combs it out
				double a = ang / (Math.PI * 2) + 0.5;
				double reach = 0.35 + 1.5 * Math.pow(CapeAnimated.tnoise(a * 9, 0.5, 9, 1, 4), 2) + 0.5 * CapeAnimated.tnoise(a * 28, 0.5, 28, 1, 6);
				double fine = 0.6 + 0.8 * CapeAnimated.tnoise(a * 120, d * 0.05, 120, 64, 8);
				double out = Math.max(0, d - r);
				double i = Math.exp(-out / (9 * reach)) * fine * 0.95 + Math.exp(-out / 3.0) * 0.9 + Math.exp(-out / 60.0) * 0.12;
				c = mix(c, CapeAnimated.ramp(clamp(i), 0x16204A, 0x6C8AD8, 0xDCE8FF, 0xFFFFFF), clamp(i));
				if (d < r) c = mix(0x010103, 0x05060C, clamp((d - r + 3) / 3)); // the moon
				img.setRGB(x, y, 0xFF000000 | c);
			}
		CapeScenes.stars(img, new Random(3), 120, H, 0.5f);
		for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) if (Math.hypot(x + 0.5 - cx, y + 0.5 - cy) < r - 0.5) img.setRGB(x, y, 0xFF020205);
		// red prominences on the rim, and the first bead of sunlight coming back
		for (double[] p : new double[][] {{2.3, 4}, {4.0, 3}, {5.4, 2.5}})
			for (int k = 0; k < 14; k++) CapeScenes.add(img, (int) (cx + Math.cos(p[0] + k * 0.012) * (r + k * p[1] / 14)), (int) (cy + Math.sin(p[0] + k * 0.012) * (r + k * p[1] / 14)), 0xFF4A6A, 0.8 - k * 0.04);
		double ba = -0.75;
		CapeScenes.glow(g, (float) (cx + Math.cos(ba) * r), (float) (cy + Math.sin(ba) * r), 16, new Color(255, 255, 255, 235));
		CapeScenes.glow(g, (float) (cx + Math.cos(ba) * r), (float) (cy + Math.sin(ba) * r), 34, new Color(200, 220, 255, 90));
		CapeScenes.sparkle(img, (int) (cx + Math.cos(ba) * (r + 1)), (int) (cy + Math.sin(ba) * (r + 1)), 22, 0xFFFFFF);
		g.setPaint(new Color(0x020205));
		g.fill(new Ellipse2D.Double(cx - r + 1, cy - r + 1, r * 2 - 2, r * 2 - 2));
	}

	static void dragonscale(Graphics2D g, BufferedImage img) {
		g.setPaint(new Color(0x03140E));
		g.fillRect(0, 0, W, H);
		double sw = 22, sh = 15, r = 13.5;
		int rows = (int) (H / sh) + 3;
		for (int row = rows - 1; row >= 0; row--) { // bottom rows first: each row lies over the one below it
			double y = row * sh - 12;
			for (int k = -1; k <= W / sw + 1; k++) {
				double x = k * sw + (row % 2) * sw / 2;
				double tone = CapeScenes.hash(k, row, 7), sheen = CapeScenes.fbm(x * 0.012, y * 0.01, 5, 3);
				int deep = mix(0x04301F, 0x0A4A34, tone), bright = mix(mix(0x18B878, 0x34E0B0, tone), 0x2FA8D8, clamp(sheen * 1.6 - 0.55));
				java.awt.Shape scale = new Ellipse2D.Double(x - sw / 2 - 0.6, y - r, sw + 1.2, r * 2);
				g.setPaint(new GradientPaint(0, (float) (y - r * 0.2), new Color(deep), 0, (float) (y + r), new Color(bright)));
				g.fill(scale);
				// a ridge down the middle and a rim of gold on the free edge
				g.setStroke(new BasicStroke(0.8f));
				g.setPaint(col(0xC8FFE8, 0.22));
				g.draw(new Line2D.Double(x, y + 1, x, y + r - 2));
				g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				g.setPaint(new Color(mix(0xB8862B, 0xFFE08A, tone)));
				g.draw(new Arc2D.Double(x - sw / 2 - 0.6, y - r, sw + 1.2, r * 2, 200, 140, Arc2D.OPEN));
				g.setStroke(new BasicStroke(0.7f));
				g.setPaint(col(0x01100A, 0.8));
				g.draw(new Arc2D.Double(x - sw / 2 - 1.6, y - r - 1, sw + 3.2, r * 2 + 2.2, 200, 140, Arc2D.OPEN));
			}
		}
		// light falling across the hide
		for (int y = 0; y < H; y++)
			for (int x = 0; x < W; x++) {
				double band = Math.exp(-Math.pow((x * 0.6 + y - 150) / 46.0, 2));
				CapeScenes.add(img, x, y, 0x9FFFD8, band * 0.16);
			}
		CapeScenes.vignette(img, 0.45f);
	}

	static void duneSea(Graphics2D g, BufferedImage img) {
		CapeScenes.vgrad(g, 0, 150, new float[] {0f, 0.4f, 0.75f, 1f}, new Color[] {new Color(0x2A1B4A), new Color(0x8A3A62), new Color(0xE8724A), new Color(0xFFC46A)});
		CapeScenes.stars(img, new Random(8), 50, 50, 0.5f);
		CapeScenes.glow(g, 104, 118, 80, new Color(0xFF, 0xE0, 0x9A, 110));
		g.setPaint(new GradientPaint(0, 90, new Color(0xFFF6D8), 0, 146, new Color(0xFFC85A)));
		g.fill(new Ellipse2D.Double(76, 90, 56, 56));
		// dunes, far to near: each a long crest with a sunlit face and a face in shadow
		double[][] dunes = {{132, 10, 0.021, 0.5}, {146, 16, 0.017, 2.4}, {166, 22, 0.013, 4.1}, {192, 28, 0.011, 0.9}, {226, 30, 0.009, 3.0}};
		int[][] tones = {{0xE89A5A, 0xB8603E}, {0xE08A48, 0xA04E32}, {0xD87A3A, 0x8A3E28}, {0xC86A2E, 0x70301F}, {0xB05A26, 0x4E2016}};
		for (int k = 0; k < dunes.length; k++) {
			double[] d = dunes[k];
			for (int x = 0; x < W; x++) {
				double crest = d[0] - d[1] * (Math.sin(x * d[2] * Math.PI + d[3]) * 0.7 + Math.sin(x * d[2] * 2.3 * Math.PI + d[3] * 2) * 0.3);
				// the slope tells which way the sand faces: rising to the right catches the low sun
				double slope = Math.cos(x * d[2] * Math.PI + d[3]) * 0.7 + Math.cos(x * d[2] * 2.3 * Math.PI + d[3] * 2) * 0.69;
				double lit = clamp(0.5 - slope * 0.9);
				for (int y = (int) crest; y < H; y++) {
					double depth = (y - crest) / 60.0;
					double ripple = 0.5 + 0.5 * Math.sin((y - crest) * 1.3 + Math.sin(x * 0.08 + k) * 3);
					int c = mix(tones[k][1], tones[k][0], clamp(lit * (1 - depth * 0.5) + ripple * 0.06 * k));
					c = mix(c, 0xFFE0A0, clamp(1 - (y - crest) / 1.6) * 0.5 * lit);
					img.setRGB(x, y, 0xFF000000 | c);
				}
			}
			if (k < 3) for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) CapeScenes.blend(img, x, y, 0xFFB070, clamp((y - 110) / 40.0) * clamp((175 - y) / 30.0) * 0.07);
		}
		// a caravan on the middle crest
		g.setPaint(new Color(0x2A120C));
		for (int i = 0; i < 4; i++) {
			double x = 22 + i * 11, y = 160 - 22 * (Math.sin(x * 0.013 * Math.PI + 4.1) * 0.7 + Math.sin(x * 0.013 * 2.3 * Math.PI + 8.2) * 0.3) + 6;
			g.fill(new Ellipse2D.Double(x, y - 5, 6, 3.4));
			g.fill(new Rectangle2D.Double(x + 0.8, y - 3, 0.9, 4));
			g.fill(new Rectangle2D.Double(x + 4.2, y - 3, 0.9, 4));
			g.fill(new Rectangle2D.Double(x + 5.4, y - 8, 1, 4));
			g.fill(new Ellipse2D.Double(x + 5.2, y - 9, 2.4, 1.6));
		}
		CapeScenes.vignette(img, 0.3f);
	}

	static void mainframe(Graphics2D g, BufferedImage img) {
		for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) img.setRGB(x, y, 0xFF000000 | mix(0x04120F, 0x0A2420, CapeScenes.fbm(x * 0.03, y * 0.03, 2, 3)));
		Random rnd = new Random(64);
		BufferedImage traces = CapeAnimated.draw(W, H, q -> {
			// the chip in the middle, and traces fanning out from its pins in straight runs and 45 degree turns
			int cx = 80, cy = 118, half = 24;
			for (int side = 0; side < 4; side++)
				for (int i = 0; i < 9; i++) {
					double off = -20 + i * 5;
					double x = side == 0 ? cx - half : side == 1 ? cx + half : cx + off, y = side == 2 ? cy - half : side == 3 ? cy + half : cy + off;
					int dx = side == 0 ? -1 : side == 1 ? 1 : 0, dy = side == 2 ? -1 : side == 3 ? 1 : 0;
					Path2D p = new Path2D.Double();
					p.moveTo(x, y);
					double len = 6 + rnd.nextInt(14);
					x += dx * len;
					y += dy * len;
					p.lineTo(x, y);
					for (int turn = 0; turn < 3; turn++) {
						int bend = rnd.nextBoolean() ? 1 : -1;
						double diag = 4 + rnd.nextInt(16);
						x += (dx != 0 ? dx : bend) * diag;
						y += (dy != 0 ? dy : bend) * diag;
						p.lineTo(x, y);
						len = 8 + rnd.nextInt(40);
						x += dx * len;
						y += dy * len;
						p.lineTo(x, y);
					}
					boolean hot = rnd.nextInt(3) == 0;
					q.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
					q.setPaint(new Color(hot ? 0x5FFFE0 : 0x1FA890));
					q.draw(p);
					q.fill(new Ellipse2D.Double(x - 2.2, y - 2.2, 4.4, 4.4));
				}
		});
		g.drawImage(CapeAnimated.blur(traces, 3, false), 0, 0, null);
		g.drawImage(traces, 0, 0, null);
		// via holes
		for (int i = 0; i < 26; i++) {
			double x = rnd.nextInt(W), y = rnd.nextInt(H);
			if (Math.abs(x - 80) < 30 && Math.abs(y - 118) < 30) continue;
			g.setPaint(new Color(0xC8A040));
			g.fill(new Ellipse2D.Double(x - 2, y - 2, 4, 4));
			g.setPaint(new Color(0x04120F));
			g.fill(new Ellipse2D.Double(x - 0.9, y - 0.9, 1.8, 1.8));
		}
		// the chip
		g.setPaint(new Color(0xB8B8C0));
		for (int i = 0; i < 9; i++) {
			double o = -20 + i * 5 - 1;
			g.fill(new Rectangle2D.Double(80 - 27, 118 + o, 54, 2));
			g.fill(new Rectangle2D.Double(80 + o, 118 - 27, 2, 54));
		}
		g.setPaint(new GradientPaint(56, 94, new Color(0x1C2028), 104, 142, new Color(0x0A0C12)));
		g.fill(new RoundRectangle2D.Double(57, 95, 46, 46, 5, 5));
		g.setStroke(new BasicStroke(0.8f));
		g.setPaint(new Color(0x3A4250));
		g.draw(new RoundRectangle2D.Double(57, 95, 46, 46, 5, 5));
		CapeScenes.glow(g, 80, 118, 20, new Color(0x5F, 0xFF, 0xE0, 120));
		g.setPaint(new Color(0x9FFFF0));
		g.fill(CapeAnimated.star4(80, 118, 11, 0.3));
		g.setPaint(new Color(0x5FFFE0));
		g.fill(new Ellipse2D.Double(61, 99, 2.4, 2.4));
		CapeScenes.vignette(img, 0.4f);
	}

	static void mistyPines(Graphics2D g, BufferedImage img) {
		CapeScenes.vgrad(g, 0, H, new float[] {0f, 0.5f, 1f}, new Color[] {new Color(0xDCE8E4), new Color(0xC2D6D2), new Color(0x9DB8B4)});
		CapeScenes.glow(g, 108, 62, 60, new Color(255, 250, 230, 150));
		g.setPaint(new Color(0xFFFBEA));
		g.fill(new Ellipse2D.Double(96, 50, 24, 24));
		Random rnd = new Random(31);
		// rows of pines from far (pale, lost in the mist) to near (dark), with mist settling between the rows
		int[] tones = {0xA9C2BE, 0x86A8A2, 0x5E8A82, 0x3A6A60, 0x1E463E, 0x0C2A24};
		for (int k = 0; k < tones.length; k++) {
			double base = 120 + k * 27, size = 26 + k * 13;
			int count = 15 - k * 2;
			for (int i = 0; i < count; i++) {
				double x = (i + rnd.nextDouble()) * W / (double) count, h = size * (0.7 + rnd.nextDouble() * 0.6);
				CapeScenes.pine(g, x, base + rnd.nextDouble() * 10 + 8, h, new Color(tones[k]), null);
			}
			g.setPaint(new Color(tones[k]));
			g.fill(new Rectangle2D.Double(0, base + 14, W, H));
			if (k < tones.length - 1) {
				g.setPaint(new GradientPaint(0, (float) (base - 6), new Color(0xDC, 0xE8, 0xE4, 0), 0, (float) (base + 22), new Color(0xDC, 0xE8, 0xE4, 150 - k * 18)));
				g.fill(new Rectangle2D.Double(0, base - 6, W, 40));
			}
		}
		// three birds
		g.setStroke(new BasicStroke(0.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.setPaint(new Color(0x3A5650));
		for (double[] b : new double[][] {{40, 44, 5}, {52, 36, 4}, {62, 48, 3.5}}) {
			Path2D p = new Path2D.Double();
			p.moveTo(b[0] - b[2], b[1] - 1);
			p.quadTo(b[0] - b[2] / 2, b[1] - b[2] / 2, b[0], b[1]);
			p.quadTo(b[0] + b[2] / 2, b[1] - b[2] / 2, b[0] + b[2], b[1] - 1);
			g.draw(p);
		}
		CapeScenes.vignette(img, 0.18f);
	}
}
