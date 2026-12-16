import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Draws the Stellar badge icons into one font strip, 16 x 16 per glyph (the font shows them 8 GUI pixels tall,
 * so they are pixel-sharp at GUI scale 2 and keep twice the detail of the old 8 x 8 icons).
 * Each glyph is painted 8x larger with anti-aliasing, then scaled down with an area filter.
 * Run from the repo root: java tools/badges/BadgeFont.java
 * The order here must match Badges.Badge (glyphs U+E000, U+E001, ...).
 */
public class BadgeFont {
	static final int G = 16;
	static final int SS = 8; // supersampling
	static final int N = 10;

	public static void main(String[] args) throws Exception {
		BufferedImage out = new BufferedImage(G * N, G, BufferedImage.TYPE_INT_ARGB);
		for (int i = 0; i < N; i++) {
			BufferedImage big = new BufferedImage(G * SS, G * SS, BufferedImage.TYPE_INT_ARGB);
			Graphics2D g = big.createGraphics();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			g.scale(SS, SS);
			switch (i) {
				case 0 -> stellar(g);
				case 1 -> founder(g);
				case 2 -> developer(g);
				case 3 -> tester(g);
				case 4 -> creator(g);
				case 5 -> bugHunter(g);
				case 6 -> contributor(g);
				case 7 -> champion(g);
				case 8 -> staff(g);
				default -> og(g);
			}
			g.dispose();
			downsample(big, out, i * G);
		}
		File file = new File("src/main/resources/assets/stellar/textures/font/badges.png");
		file.getParentFile().mkdirs();
		ImageIO.write(out, "png", file);
		System.out.println("Wrote " + N + " badges to " + file);
	}

	/** Box-filters the supersampled glyph down to G x G, with premultiplied alpha so edges don't darken. */
	static void downsample(BufferedImage big, BufferedImage out, int ox) {
		for (int y = 0; y < G; y++) {
			for (int x = 0; x < G; x++) {
				double a = 0, r = 0, gr = 0, b = 0;
				for (int dy = 0; dy < SS; dy++) {
					for (int dx = 0; dx < SS; dx++) {
						int p = big.getRGB(x * SS + dx, y * SS + dy);
						double pa = (p >>> 24) / 255.0;
						a += pa;
						r += ((p >> 16) & 255) * pa;
						gr += ((p >> 8) & 255) * pa;
						b += (p & 255) * pa;
					}
				}
				if (a <= 0.0001) continue;
				int ia = (int) Math.round(a / (SS * SS) * 255);
				if (ia < 10) continue;
				int ir = (int) Math.round(r / a), ig = (int) Math.round(gr / a), ib = (int) Math.round(b / a);
				out.setRGB(ox + x, y, ia << 24 | ir << 16 | ig << 8 | ib);
			}
		}
	}

	/** A four-point sparkle with concave sides, centred on (cx, cy). */
	static Shape sparkle(double cx, double cy, double r, double pinch) {
		Path2D p = new Path2D.Double();
		double k = r * pinch;
		p.moveTo(cx, cy - r);
		p.quadTo(cx + k, cy - k, cx + r, cy);
		p.quadTo(cx + k, cy + k, cx, cy + r);
		p.quadTo(cx - k, cy + k, cx - r, cy);
		p.quadTo(cx - k, cy - k, cx, cy - r);
		p.closePath();
		return p;
	}

	static void fillOutlined(Graphics2D g, Shape s, java.awt.Paint fill, Color outline, float width) {
		g.setPaint(outline);
		g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(s);
		g.setPaint(fill);
		g.fill(s);
	}

	static Color c(int rgb) {
		return new Color(rgb);
	}

	/**
	 * STELLAR: the client's star. Drawn in white and light greys, because the game tints it with the
	 * player's rank colour: the shading and the darker rim survive the tint and give the star depth.
	 */
	static void stellar(Graphics2D g) {
		Shape star = sparkle(7.2, 8.7, 6.7, 0.14);
		// rim (tinted into a darker shade of the rank colour)
		g.setPaint(c(0x5C5C68));
		g.setStroke(new BasicStroke(1.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(star);
		// body: bright at the top left, a little darker bottom right
		g.setPaint(new GradientPaint(2, 3, c(0xFFFFFF), 12, 14, c(0xC9C9D2)));
		g.fill(star);
		// a lit facet on the upper left so it reads as a gem-cut star
		Path2D facet = new Path2D.Double();
		facet.moveTo(7.3, 1.9);
		facet.lineTo(7.3, 8.6);
		facet.lineTo(0.6, 8.6);
		facet.quadTo(6.0, 7.4, 7.3, 1.9);
		g.setPaint(c(0xFFFFFF));
		g.fill(facet);
		// soft core
		g.setPaint(new Color(255, 255, 255, 255));
		g.fill(new Ellipse2D.Double(6.0, 7.3, 2.6, 2.6));
		// small companion sparkle top right
		Shape small = sparkle(13.3, 2.9, 2.4, 0.18);
		g.setPaint(c(0x5C5C68));
		g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(small);
		g.setPaint(c(0xFFFFFF));
		g.fill(small);
	}

	/** FOUNDER: a gold crown with a ruby. */
	static void founder(Graphics2D g) {
		Path2D p = new Path2D.Double();
		p.moveTo(1.2, 5.0);
		p.lineTo(4.4, 8.6);
		p.lineTo(8.0, 3.2);
		p.lineTo(11.6, 8.6);
		p.lineTo(14.8, 5.0);
		p.lineTo(13.6, 13.0);
		p.lineTo(2.4, 13.0);
		p.closePath();
		fillOutlined(g, p, new GradientPaint(0, 3, c(0xFFE98A), 0, 13, c(0xE0A116)), c(0x7A4A06), 1.2f);
		g.setPaint(c(0xB97A0C));
		g.fill(new RoundRectangle2D.Double(2.4, 11.0, 11.2, 2.0, 1, 1));
		g.setPaint(c(0xFF4D6D));
		g.fill(new Ellipse2D.Double(6.6, 8.6, 2.8, 2.8));
		g.setPaint(c(0xFFC2CF));
		g.fill(new Ellipse2D.Double(7.1, 9.0, 1.0, 1.0));
		for (double[] tip : new double[][] {{1.2, 5.0}, {8.0, 3.2}, {14.8, 5.0}}) {
			g.setPaint(c(0xFFF6C8));
			g.fill(new Ellipse2D.Double(tip[0] - 1.2, tip[1] - 1.4, 2.4, 2.4));
		}
	}

	/** DEVELOPER: a terminal window with a prompt. */
	static void developer(Graphics2D g) {
		RoundRectangle2D win = new RoundRectangle2D.Double(1, 2, 14, 12, 3, 3);
		fillOutlined(g, win, c(0x10202A), c(0x2BB8C8), 1.4f);
		g.setPaint(c(0x2BB8C8));
		g.fill(new RoundRectangle2D.Double(1, 2, 14, 2.6, 3, 3));
		g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.setPaint(c(0x7CF5FF));
		Path2D chevron = new Path2D.Double();
		chevron.moveTo(3.8, 7.0);
		chevron.lineTo(6.4, 9.0);
		chevron.lineTo(3.8, 11.0);
		g.draw(chevron);
		g.setPaint(c(0xFFFFFF));
		g.fill(new RoundRectangle2D.Double(7.6, 10.4, 4.6, 1.4, 1, 1));
	}

	/** TESTER: a flask of green liquid. */
	static void tester(Graphics2D g) {
		Path2D flask = new Path2D.Double();
		flask.moveTo(6.0, 1.5);
		flask.lineTo(10.0, 1.5);
		flask.lineTo(10.0, 6.0);
		flask.lineTo(14.2, 13.0);
		flask.quadTo(14.6, 14.6, 13.0, 14.6);
		flask.lineTo(3.0, 14.6);
		flask.quadTo(1.4, 14.6, 1.8, 13.0);
		flask.lineTo(6.0, 6.0);
		flask.closePath();
		fillOutlined(g, flask, new Color(220, 240, 255, 90), c(0xE8F0F8), 1.2f);
		Path2D liquid = new Path2D.Double();
		liquid.moveTo(4.4, 9.6);
		liquid.lineTo(11.6, 9.6);
		liquid.lineTo(13.4, 12.9);
		liquid.quadTo(13.6, 13.8, 12.6, 13.8);
		liquid.lineTo(3.4, 13.8);
		liquid.quadTo(2.4, 13.8, 2.6, 12.9);
		liquid.closePath();
		g.setPaint(new GradientPaint(0, 9, c(0x8CFF9E), 0, 14, c(0x22B04A)));
		g.fill(liquid);
		g.setPaint(c(0xFFFFFF));
		g.fill(new Ellipse2D.Double(6.0, 11.0, 1.4, 1.4));
		g.fill(new Ellipse2D.Double(8.8, 10.2, 1.0, 1.0));
	}

	/** CREATOR: a rounded play button. */
	static void creator(Graphics2D g) {
		RoundRectangle2D box = new RoundRectangle2D.Double(0.8, 2.6, 14.4, 10.8, 5, 5);
		fillOutlined(g, box, new GradientPaint(0, 2, c(0xF08BFF), 0, 14, c(0xB23ED6)), c(0x5E1673), 1.2f);
		Path2D play = new Path2D.Double();
		play.moveTo(6.2, 5.4);
		play.lineTo(11.2, 8.0);
		play.lineTo(6.2, 10.6);
		play.closePath();
		g.setPaint(c(0xFFFFFF));
		g.fill(play);
	}

	/** BUG_HUNTER: a green beetle. */
	static void bugHunter(Graphics2D g) {
		g.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.setPaint(c(0x2E7A3E));
		for (int s = -1; s <= 1; s += 2) {
			g.draw(new java.awt.geom.Line2D.Double(8 + s * 3.5, 7, 8 + s * 6.8, 5.2));
			g.draw(new java.awt.geom.Line2D.Double(8 + s * 4.2, 10, 8 + s * 7.2, 10.2));
			g.draw(new java.awt.geom.Line2D.Double(8 + s * 3.5, 13, 8 + s * 6.4, 15.0));
			g.draw(new java.awt.geom.Line2D.Double(8 + s * 1.2, 3.2, 8 + s * 3.0, 0.8));
		}
		fillOutlined(g, new Ellipse2D.Double(5.4, 2.2, 5.2, 4.0), c(0x2E7A3E), c(0x1B4D27), 1f);
		Ellipse2D shell = new Ellipse2D.Double(3.6, 5.0, 8.8, 10.2);
		fillOutlined(g, shell, new GradientPaint(4, 5, c(0x8CF29A), 12, 15, c(0x2E9A48)), c(0x1B4D27), 1.1f);
		g.setPaint(c(0x1B4D27));
		g.setStroke(new BasicStroke(0.8f));
		g.draw(new java.awt.geom.Line2D.Double(8, 5.4, 8, 14.8));
		g.setPaint(c(0xD8FFE0));
		g.fill(new Ellipse2D.Double(5.2, 7.0, 1.6, 1.6));
	}

	/** CONTRIBUTOR: a heart. */
	static void contributor(Graphics2D g) {
		Path2D heart = new Path2D.Double();
		heart.moveTo(8, 14.2);
		heart.curveTo(2.0, 10.0, 0.6, 7.4, 1.2, 4.8);
		heart.curveTo(2.0, 1.4, 6.4, 1.2, 8, 4.6);
		heart.curveTo(9.6, 1.2, 14.0, 1.4, 14.8, 4.8);
		heart.curveTo(15.4, 7.4, 14.0, 10.0, 8, 14.2);
		heart.closePath();
		fillOutlined(g, heart, new GradientPaint(0, 2, c(0xFF9DB9), 0, 14, c(0xE83A6A)), c(0x7A1530), 1.2f);
		g.setPaint(new Color(255, 255, 255, 220));
		g.fill(new Ellipse2D.Double(3.4, 4.0, 2.6, 2.0));
	}

	/** CHAMPION: a gold trophy. */
	static void champion(Graphics2D g) {
		g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.setPaint(c(0xC98A10));
		g.draw(new java.awt.geom.Arc2D.Double(0.6, 3.0, 5.2, 5.2, 90, 180, java.awt.geom.Arc2D.OPEN));
		g.draw(new java.awt.geom.Arc2D.Double(10.2, 3.0, 5.2, 5.2, 270, 180, java.awt.geom.Arc2D.OPEN));
		Path2D cup = new Path2D.Double();
		cup.moveTo(3.4, 1.6);
		cup.lineTo(12.6, 1.6);
		cup.lineTo(12.2, 5.6);
		cup.quadTo(11.6, 9.6, 8, 10.2);
		cup.quadTo(4.4, 9.6, 3.8, 5.6);
		cup.closePath();
		fillOutlined(g, cup, new GradientPaint(3, 0, c(0xFFF0A0), 13, 10, c(0xE0A116)), c(0x7A4A06), 1.1f);
		g.setPaint(c(0xD99A12));
		g.fill(new java.awt.geom.Rectangle2D.Double(7.0, 10.0, 2.0, 2.4));
		fillOutlined(g, new RoundRectangle2D.Double(4.2, 12.2, 7.6, 2.6, 1.2, 1.2), c(0xB97A0C), c(0x5A3604), 1f);
		g.setPaint(c(0xFFFFFF));
		g.fill(sparkle(6.4, 4.6, 1.6, 0.2));
	}

	/** STAFF: a blue shield. */
	static void staff(Graphics2D g) {
		Path2D shield = new Path2D.Double();
		shield.moveTo(8, 1.0);
		shield.lineTo(14.2, 3.2);
		shield.quadTo(14.4, 11.0, 8, 15.0);
		shield.quadTo(1.6, 11.0, 1.8, 3.2);
		shield.closePath();
		fillOutlined(g, shield, new GradientPaint(0, 1, c(0x8FB2FF), 0, 15, c(0x3A62E0)), c(0x182C70), 1.2f);
		Path2D half = new Path2D.Double();
		half.moveTo(8, 1.0);
		half.lineTo(8, 15.0);
		half.quadTo(1.6, 11.0, 1.8, 3.2);
		half.closePath();
		g.setPaint(new Color(255, 255, 255, 50));
		g.fill(half);
		g.setPaint(c(0xFFFFFF));
		g.fill(sparkle(8, 7.6, 3.6, 0.2));
	}

	/** OG: a cut aqua gem. */
	static void og(Graphics2D g) {
		Path2D gem = new Path2D.Double();
		gem.moveTo(4.2, 2.4);
		gem.lineTo(11.8, 2.4);
		gem.lineTo(15.0, 6.0);
		gem.lineTo(8.0, 14.6);
		gem.lineTo(1.0, 6.0);
		gem.closePath();
		fillOutlined(g, gem, c(0x3FD8E8), c(0x0F5A66), 1.1f);
		Path2D top = new Path2D.Double();
		top.moveTo(4.2, 2.4);
		top.lineTo(11.8, 2.4);
		top.lineTo(15.0, 6.0);
		top.lineTo(1.0, 6.0);
		top.closePath();
		g.setPaint(c(0x9FF6FF));
		g.fill(top);
		Path2D left = new Path2D.Double();
		left.moveTo(1.0, 6.0);
		left.lineTo(5.6, 6.0);
		left.lineTo(8.0, 14.6);
		left.closePath();
		g.setPaint(c(0x7CECF7));
		g.fill(left);
		Path2D right = new Path2D.Double();
		right.moveTo(10.4, 6.0);
		right.lineTo(15.0, 6.0);
		right.lineTo(8.0, 14.6);
		right.closePath();
		g.setPaint(c(0x1FA8BA));
		g.fill(right);
		g.setPaint(c(0xFFFFFF));
		g.fill(new Ellipse2D.Double(5.0, 3.2, 1.6, 1.6));
	}
}
