import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.*;
import javax.imageio.ImageIO;

/**
 * Builds the textures of the built-in Stellar PvP resource pack (src/main/resources/resourcepacks/stellar_pvp)
 * from the vanilla ones. Run: java tools/StellarPvpPack.java <vanilla textures dir> <pack textures dir>
 */
public class StellarPvpPack {
	public static void main(String[] a) throws Exception {
		Path in = Path.of(a[0]), out = Path.of(a[1]);
		for (String n : new String[] {"fire_0", "fire_1", "soul_fire_0", "soul_fire_1"}) {
			Path src = in.resolve("block/" + n + ".png");
			Path dst = out.resolve("block/" + n + ".png");
			Files.createDirectories(dst.getParent());
			ImageIO.write(lowFire(ImageIO.read(src.toFile())), "png", dst.toFile());
			Files.copy(in.resolve("block/" + n + ".png.mcmeta"), out.resolve("block/" + n + ".png.mcmeta"), StandardCopyOption.REPLACE_EXISTING);
		}
		Path hud = out.resolve("gui/sprites/hud");
		Files.createDirectories(hud);
		ImageIO.write(bar(16, 4, 0.32f), "png", hud.resolve("crosshair_attack_indicator_background.png").toFile());
		ImageIO.write(bar(16, 4, 0.92f), "png", hud.resolve("crosshair_attack_indicator_progress.png").toFile());
		ImageIO.write(fullRing(), "png", hud.resolve("crosshair_attack_indicator_full.png").toFile());
		ImageIO.write(hotbar(false), "png", hud.resolve("hotbar_attack_indicator_background.png").toFile());
		ImageIO.write(hotbar(true), "png", hud.resolve("hotbar_attack_indicator_progress.png").toFile());
	}

	/**
	 * Low fire: every frame keeps all its pixels but is squashed into the bottom three quarters. Frames are
	 * made four times as large (16x16 becomes 64x64) so the squash drops nothing: each source row becomes
	 * three rows, each source column four.
	 */
	static BufferedImage lowFire(BufferedImage src) {
		int w = src.getWidth(), frames = src.getHeight() / w;
		int W = w * 4, rows = 3;
		BufferedImage o = new BufferedImage(W, W * frames, BufferedImage.TYPE_INT_ARGB);
		for (int f = 0; f < frames; f++)
			for (int y = 0; y < w; y++)
				for (int x = 0; x < w; x++) {
					int p = src.getRGB(x, f * w + y);
					for (int r = 0; r < rows; r++) {
						int oy = f * W + W - w * rows + y * rows + r;
						for (int c = 0; c < 4; c++) o.setRGB(x * 4 + c, oy, p);
					}
				}
		return o;
	}

	/** For the crosshair's invert blend: strength is the grey level (alpha only cuts the pixel out). */
	static int inv(float strength) {
		int v = Math.max(0, Math.min(255, Math.round(strength * 255)));
		return v == 0 ? 0 : 0xFF000000 | v << 16 | v << 8 | v;
	}

	static int white(float alpha) {
		int al = Math.max(0, Math.min(255, Math.round(alpha * 255)));
		return (al << 24) | 0xFFFFFF;
	}

	/** A 2px-tall bar with rounded ends, the shape of the charge track in Stellar's indicator. */
	static BufferedImage bar(int w, int h, float alpha) {
		BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		for (int x = 0; x < w; x++) {
			float edge = (x == 0 || x == w - 1) ? 0.45f : 1f;
			o.setRGB(x, 1, inv(alpha * edge));
			o.setRGB(x, 2, inv(alpha * edge));
		}
		return o;
	}

	/** Anti-aliased ring coverage at a pixel, by 4x4 supersampling. */
	static float ring(int px, int py, double cx, double cy, double r, double t) {
		int hit = 0;
		for (int sy = 0; sy < 4; sy++)
			for (int sx = 0; sx < 4; sx++) {
				double dx = px + (sx + 0.5) / 4 - cx, dy = py + (sy + 0.5) / 4 - cy;
				double d = Math.sqrt(dx * dx + dy * dy);
				if (d >= r - t / 2 && d <= r + t / 2) hit++;
			}
		return hit / 16f;
	}

	/** Full charge: the closed ring of Stellar's indicator, just under the crosshair. */
	static BufferedImage fullRing() {
		BufferedImage o = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < 16; y++)
			for (int x = 0; x < 16; x++) {
				float c = ring(x, y, 8, 5, 4.0, 1.6);
				if (c > 0) o.setRGB(x, y, inv(0.95f * c));
			}
		return o;
	}

	static int blend(int under, int over) {
		float oa = (over >>> 24) / 255f, ua = (under >>> 24) / 255f;
		float a = oa + ua * (1 - oa);
		if (a <= 0) return 0;
		int r = Math.round((((over >> 16) & 255) * oa + ((under >> 16) & 255) * ua * (1 - oa)) / a);
		int g = Math.round((((over >> 8) & 255) * oa + ((under >> 8) & 255) * ua * (1 - oa)) / a);
		int b = Math.round(((over & 255) * oa + (under & 255) * ua * (1 - oa)) / a);
		return (Math.round(a * 255) << 24) | (r << 16) | (g << 8) | b;
	}

	/**
	 * Hotbar indicator: a dark rounded tile with the ring track (background); the bright ring fills
	 * from the bottom as the attack charges (progress).
	 */
	static BufferedImage hotbar(boolean progress) {
		BufferedImage o = new BufferedImage(18, 18, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < 18; y++)
			for (int x = 0; x < 18; x++) {
				int px = 0;
				if (!progress) {
					// rounded tile, corner radius 3, Stellar panel colour
					double cx = Math.max(3, Math.min(15, x + 0.5)), cy = Math.max(3, Math.min(15, y + 0.5));
					double d = Math.hypot(x + 0.5 - cx, y + 0.5 - cy);
					float cover = (float) Math.max(0, Math.min(1, 3.5 - d));
					if (cover > 0) px = (Math.round(0.62f * cover * 255) << 24) | 0x10101A;
					float t = ring(x, y, 9, 9, 5.5, 2.0);
					if (t > 0) px = blend(px, white(0.28f * t));
				} else {
					float t = ring(x, y, 9, 9, 5.5, 2.0);
					if (t > 0) px = white(0.95f * t);
				}
				o.setRGB(x, y, px);
			}
		return o;
	}
}
