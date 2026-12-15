import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Turns a picture into a Stellar cape face: 160 x 256 pixels (the cape's 10 x 16 face at 16x detail).
 *
 * Usage (JDK 25, no build needed):
 *   java tools/capes/CapeFace.java in.png out.png            center-crops to the cape shape (5:8)
 *   java tools/capes/CapeFace.java in.png out.png x y w h    crops that rectangle first
 *
 * Put the result in src/main/resources/assets/stellar/textures/cosmetics/capes/<name>.png and add the
 * cape to Cosmetic.java. Shrinking averages every source pixel, so photos and pixel art stay clean.
 */
public class CapeFace {
	static final int W = 160, H = 256;

	public static void main(String[] args) throws Exception {
		BufferedImage src = ImageIO.read(new File(args[0]));
		int x, y, w, h;
		if (args.length >= 6) {
			x = Integer.parseInt(args[2]);
			y = Integer.parseInt(args[3]);
			w = Integer.parseInt(args[4]);
			h = Integer.parseInt(args[5]);
		} else {
			// Largest 5:8 rectangle in the middle of the picture.
			w = src.getWidth();
			h = src.getHeight();
			if (w * 8 > h * 5) {
				w = h * 5 / 8;
			} else {
				h = w * 8 / 5;
			}
			x = (src.getWidth() - w) / 2;
			y = (src.getHeight() - h) / 2;
		}
		BufferedImage out = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
		for (int oy = 0; oy < H; oy++) {
			for (int ox = 0; ox < W; ox++) {
				// The source area this output pixel covers, averaged with partial-pixel weights.
				double sx0 = x + ox * (double) w / W, sx1 = x + (ox + 1) * (double) w / W;
				double sy0 = y + oy * (double) h / H, sy1 = y + (oy + 1) * (double) h / H;
				double r = 0, g = 0, b = 0, total = 0;
				for (int sy = (int) sy0; sy < Math.ceil(sy1); sy++) {
					double wy = Math.min(sy + 1, sy1) - Math.max(sy, sy0);
					for (int sx = (int) sx0; sx < Math.ceil(sx1); sx++) {
						double wx = Math.min(sx + 1, sx1) - Math.max(sx, sx0);
						int c = src.getRGB(Math.min(sx, src.getWidth() - 1), Math.min(sy, src.getHeight() - 1));
						double k = wx * wy;
						r += ((c >> 16) & 255) * k;
						g += ((c >> 8) & 255) * k;
						b += (c & 255) * k;
						total += k;
					}
				}
				int rgb = (int) Math.round(r / total) << 16 | (int) Math.round(g / total) << 8 | (int) Math.round(b / total);
				out.setRGB(ox, oy, 0xFF000000 | rgb);
			}
		}
		File target = new File(args[1]);
		if (target.getParentFile() != null) target.getParentFile().mkdirs();
		ImageIO.write(out, "png", target);
	}
}
