import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Draws Tier Tagger's tier icons into one font strip, 16 x 16 texels per glyph (the font shows them 8 GUI
 * pixels tall, the height of a line of text).
 *
 * Each icon is a small crest with the tier's number. Everything sits on a 2 x 2 texel grid, so one block
 * is one GUI pixel, like the letters next to it: the number stays readable on a far-away nametag, and only
 * the corners use single texels to round the outline at larger GUI scales.
 *
 * Tier 1 is gold, 2 silver, 3 bronze, 4 amethyst and 5 stone. A HIGH tier is a bright crest with a dark
 * number; a LOW tier is a dark crest with a bright number. Retired tiers are round ice-blue tiles.
 *
 * Run from the repo root: java tools/tiers/TierFont.java [preview.png]
 * Glyph order (U+E100 onwards) must match TierTaggerModule.glyph: active HT1, LT1, HT2 ... LT5, then the
 * same ten retired.
 */
public class TierFont {
	static final int G = 16;
	static final int N = 20;
	/** Body width in GUI pixels (the glyph's advance is this plus one). */
	static final int W = 7;

	/** {top, bottom, ink, rim} for the bright (high) crest and {body, number, rim} shades for the dark (low) one. */
	static final int[][] HIGH = {
		{0xFFE27A, 0xE9A81C, 0x4A2E00, 0x8A5A06}, // gold
		{0xF1F6FC, 0xA9B8CC, 0x232B36, 0x5C6878}, // silver
		{0xFFB67C, 0xD8712B, 0x44200A, 0x7E3D12}, // bronze
		{0xD2B0FF, 0x8B5CDD, 0x23104A, 0x4B2C8E}, // amethyst
		{0xB4ABA0, 0x7B7167, 0x201B16, 0x4A433C}, // stone
	};
	static final int[][] LOW = {
		{0x3B2A07, 0xFFD75A, 0xC8962A},
		{0x272E38, 0xE3EBF5, 0x8E9BAD},
		{0x3A1E0D, 0xFFA868, 0xB86A34},
		{0x22153D, 0xC9A2FF, 0x7C58C0},
		{0x25211C, 0xBDB4A8, 0x6F665C},
	};
	static final int[] RETIRED_HIGH = {0xD3ECFF, 0x86BFEA, 0x0F2F49, 0x3C7DAA};
	static final int[] RETIRED_LOW = {0x11283A, 0xA2D6FF, 0x5E9CC8};

	/** 3 x 5 numbers, one string per row. */
	static final String[][] DIGITS = {
		{".#.", "##.", ".#.", ".#.", "###"},
		{"###", "..#", "###", "#..", "###"},
		{"###", "..#", ".##", "..#", "###"},
		{"#.#", "#.#", "###", "..#", "..#"},
		{"###", "#..", "###", "..#", "###"},
	};

	public static void main(String[] args) throws Exception {
		BufferedImage out = new BufferedImage(G * N, G, BufferedImage.TYPE_INT_ARGB);
		for (int i = 0; i < N; i++) {
			boolean retired = i >= 10;
			int tier = (i % 10) / 2;
			boolean high = i % 2 == 0;
			glyph(out, i * G, tier, high, retired);
		}
		File file = new File("src/main/resources/assets/stellar/textures/font/tiers.png");
		file.getParentFile().mkdirs();
		ImageIO.write(out, "png", file);
		System.out.println("Wrote " + N + " tier icons to " + file);
		if (args.length > 0) preview(out, new File(args[0]));
	}

	/** True where the crest covers this texel (x 0..13, y 0..15). */
	static boolean body(int x, int y, boolean retired) {
		int w = W * 2;
		if (x < 0 || x >= w || y < 0 || y >= G) return false;
		int inset;
		if (retired) {
			// A rounded tile: two-texel corners.
			int edge = Math.min(y, G - 1 - y);
			inset = edge == 0 ? 2 : edge == 1 ? 1 : 0;
		} else {
			// A crest: rounded shoulders, straight sides, then a point.
			inset = switch (y) {
				case 0 -> 1;
				case 12 -> 1;
				case 13 -> 2;
				case 14 -> 4;
				case 15 -> 6;
				default -> 0;
			};
		}
		return x >= inset && x < w - inset;
	}

	static void glyph(BufferedImage out, int ox, int tier, boolean high, boolean retired) {
		int[] hi = retired ? RETIRED_HIGH : HIGH[tier];
		int[] lo = retired ? RETIRED_LOW : LOW[tier];
		for (int y = 0; y < G; y++) {
			for (int x = 0; x < W * 2; x++) {
				if (!body(x, y, retired)) continue;
				boolean rim = !body(x - 1, y, retired) || !body(x + 1, y, retired) || !body(x, y - 1, retired) || !body(x, y + 1, retired);
				int c;
				if (high) {
					c = rim ? hi[3] : mix(hi[0], hi[1], y / 15f);
					// A lit top edge just inside the rim.
					if (!rim && y == 1) c = mix(hi[0], 0xFFFFFF, 0.55f);
				} else {
					c = rim ? lo[2] : lo[0];
				}
				out.setRGB(ox + x, y, 0xFF000000 | c);
			}
		}
		// The number: GUI pixels 2..4 across and 1..5 down, each one a 2 x 2 block.
		String[] d = DIGITS[tier];
		for (int r = 0; r < 5; r++) {
			for (int col = 0; col < 3; col++) {
				if (d[r].charAt(col) != '#') continue;
				int px = (2 + col) * 2, py = (1 + r) * 2;
				int c = high ? hi[2] : lo[1];
				for (int dy = 0; dy < 2; dy++) for (int dx = 0; dx < 2; dx++) out.setRGB(ox + px + dx, py + dy, 0xFF000000 | c);
			}
		}
	}

	static int mix(int a, int b, float t) {
		int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
		int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
		int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
		return r << 16 | g << 8 | bl;
	}

	/** The strip at 8x and at nametag size (1 texel per pixel, and every other texel), on a dark and a light ground. */
	static void preview(BufferedImage strip, File file) throws Exception {
		int z = 8;
		BufferedImage p = new BufferedImage(G * N * z / 2 + 20, G * z * 2 + 100, BufferedImage.TYPE_INT_ARGB);
		java.awt.Graphics2D g = p.createGraphics();
		g.setColor(new java.awt.Color(0x30343C));
		g.fillRect(0, 0, p.getWidth(), p.getHeight());
		g.setColor(new java.awt.Color(0x9FB7D9));
		g.fillRect(0, G * z * 2 + 50, p.getWidth(), 50);
		for (int i = 0; i < N; i++) {
			int row = i / 10, col = i % 10;
			for (int y = 0; y < G; y++) for (int x = 0; x < G; x++) {
				int c = strip.getRGB(i * G + x, y);
				if ((c >>> 24) == 0) continue;
				g.setColor(new java.awt.Color(c, true));
				g.fillRect(10 + col * G * z + x * z, row * G * z + y * z, z, z);
				// real size at GUI scale 2, on both grounds
				p.setRGB(10 + i * 20 + x, G * z * 2 + 8 + y, c);
				p.setRGB(10 + i * 20 + x, G * z * 2 + 58 + y, c);
				// GUI scale 1 (every other texel)
				if (x % 2 == 0 && y % 2 == 0) {
					p.setRGB(10 + i * 12 + x / 2, G * z * 2 + 32 + y / 2, c);
					p.setRGB(10 + i * 12 + x / 2, G * z * 2 + 82 + y / 2, c);
				}
			}
		}
		g.dispose();
		ImageIO.write(p, "png", file);
	}
}
