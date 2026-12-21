import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * The earned capes (Stellar Tester, First 100, Supporter, Discord Linked) from their 320 x 512 pixel-art pictures:
 * the still cape face (160 x 256, halved) and an animation that plays over it (see CapeAnimations): a shine that
 * sweeps across the logo, twinkling sparks in the dark, and one effect of each cape's own.
 * <p>
 * Run from the repo root: {@code java tools/capes/CapeEarned.java <folder with tester.png first_100.png supporter.png discord.png>}
 * <p>
 * When the hand-made animation frames arrive, they replace these layers as a flipbook ("frames").
 */
public class CapeEarned {
	static final String DIR = "src/main/resources/assets/stellar/textures/cosmetics/capes/";
	static final int W = 160, H = 256;

	public static void main(String[] args) throws IOException {
		File in = new File(args[0]);
		make(in, "tester.png", "stellar_tester", 0x7FFFE8, "glitch");
		make(in, "first_100.png", "first_100", 0xFFD966, "gold");
		make(in, "supporter.png", "supporter", 0xD9C2FF, "ring");
		make(in, "discord.png", "discord_linked", 0xB8C4FF, "online");
	}

	static void make(File in, String file, String art, int sparkColor, String extra) throws IOException {
		BufferedImage src = ImageIO.read(new File(in, file));
		if (src.getWidth() != W * 2 || src.getHeight() != H * 2) throw new IllegalArgumentException(file + " must be 320 x 512");
		BufferedImage still = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) still.setRGB(x, y, 0xFF000000 | src.getRGB(x * 2 + 1, y * 2 + 1));
		ImageIO.write(still, "png", new File(DIR + art + ".png"));

		String anim = DIR + "anim/" + art;
		// The shine only crosses the bright logo, crown and trim.
		BufferedImage bright = mask(still, (r, g, b) -> lum(r, g, b) > 150);
		ImageIO.write(bright, "png", new File(anim + "_bright.png"));
		ImageIO.write(sheen(), "png", new File(anim + "_sheen.png"));
		ImageIO.write(sparks(still, sparkColor, art.hashCode()), "png", new File(anim + "_sparks.png"));

		StringBuilder layers = new StringBuilder();
		layers.append("    {\"image\": \"@art\"},\n");
		switch (extra) {
			case "glitch" -> {
				// Now and then the logo jolts sideways and flickers, like a bad signal.
				layers.append("    {\"image\": \"@art\", \"wave\": [3, 7, 9], \"mask\": \"" + art + "_bright\", \"period\": 4, \"keys\": [0, 0, 0.30, 0, 0.31, 0.9, 0.34, 0, 0.70, 0, 0.71, 0.8, 0.72, 0, 0.74, 0.9, 0.76, 0, 1, 0]},\n");
				ImageIO.write(mask(still, (r, g, b) -> b > 170 && g > 120 && r < 150), "png", new File(anim + "_current.png"));
				// Electricity running up the circuits.
				layers.append("    {\"image\": \"" + art + "_sheen\", \"blend\": \"add\", \"scroll\": [0, -90], \"mask\": \"" + art + "_current\", \"opacity\": 0.9},\n");
			}
			case "gold" -> layers.append("    {\"image\": \"@art\", \"blend\": \"add\", \"mask\": \"" + art + "_bright\", \"opacity\": 0.35, \"period\": 4, \"keys\": [0, 0, 0.5, 1, 1, 0]},\n");
			case "ring" -> {
				ImageIO.write(mask(still, (r, g, b) -> b > 190 && g > 110 && r < 170), "png", new File(anim + "_ring.png"));
				layers.append("    {\"image\": \"" + art + "_sheen\", \"blend\": \"add\", \"scroll\": [-70, 0], \"mask\": \"" + art + "_ring\"},\n");
			}
			case "online" -> {
				ImageIO.write(mask(still, (r, g, b) -> g > r + 50 && g > b + 10), "png", new File(anim + "_online.png"));
				// The online dot pulses.
				layers.append("    {\"image\": \"@art\", \"blend\": \"add\", \"mask\": \"" + art + "_online\", \"period\": 1.6, \"keys\": [0, 0, 0.5, 0.9, 1, 0]},\n");
			}
			default -> throw new IllegalArgumentException(extra);
		}
		layers.append("    {\"image\": \"" + art + "_sheen\", \"blend\": \"add\", \"scroll\": [55, 0], \"mask\": \"" + art + "_bright\", \"opacity\": 0.8},\n");
		layers.append("    {\"image\": \"" + art + "_sparks\", \"blend\": \"add\", \"frames\": 8, \"frameTime\": 0.45, \"crossfade\": true}\n");
		Files.writeString(new File(anim + ".json").toPath(), "{\n  \"fps\": 20,\n  \"layers\": [\n" + layers + "  ]\n}\n");
		System.out.println(art + " done");
	}

	interface Pick {
		boolean test(int r, int g, int b);
	}

	static int lum(int r, int g, int b) {
		return (r * 3 + g * 6 + b) / 10;
	}

	/** White where the cape's pixel passes the test, clear elsewhere (CapeAnimations reads the alpha). */
	static BufferedImage mask(BufferedImage still, Pick pick) {
		BufferedImage m = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
			int c = still.getRGB(x, y);
			if (pick.test(c >> 16 & 255, c >> 8 & 255, c & 255)) m.setRGB(x, y, 0xFFFFFFFF);
		}
		return m;
	}

	/** A soft diagonal band of light that repeats across the cape's width. */
	static BufferedImage sheen() {
		BufferedImage s = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
			double d = Math.floorMod((int) Math.round(x + y * 0.45), W) - W / 2.0;
			double v = Math.max(0, 1 - Math.abs(d) / 10.0);
			v = v * v * (3 - 2 * v);
			int a = (int) Math.round(v * 170);
			if (a > 0) s.setRGB(x, y, a << 24 | 0xFFFFFF);
		}
		return s;
	}

	/** Eight frames, stacked, of small four-point sparks on the dark parts of the cape. */
	static BufferedImage sparks(BufferedImage still, int color, int seed) {
		BufferedImage s = new BufferedImage(W, H * 8, BufferedImage.TYPE_INT_ARGB);
		Random rnd = new Random(seed);
		for (int f = 0; f < 8; f++) {
			int placed = 0;
			for (int tries = 0; placed < 5 && tries < 400; tries++) {
				int x = 6 + rnd.nextInt(W - 12), y = 6 + rnd.nextInt(H - 12);
				if (!dark(still, x, y, 4)) continue;
				int arm = 2 + rnd.nextInt(3);
				dot(s, x, f * H + y, 0xFF << 24 | 0xFFFFFF);
				for (int i = 1; i <= arm; i++) {
					int a = 255 * (arm + 1 - i) / (arm + 1);
					int c = a << 24 | color;
					dot(s, x + i, f * H + y, c);
					dot(s, x - i, f * H + y, c);
					dot(s, x, f * H + y + i, c);
					dot(s, x, f * H + y - i, c);
				}
				placed++;
			}
		}
		return s;
	}

	static boolean dark(BufferedImage still, int cx, int cy, int r) {
		for (int y = cy - r; y <= cy + r; y++) for (int x = cx - r; x <= cx + r; x++) {
			int c = still.getRGB(x, y);
			if (lum(c >> 16 & 255, c >> 8 & 255, c & 255) > 90) return false;
		}
		return true;
	}

	static void dot(BufferedImage s, int x, int y, int c) {
		if (x >= 0 && x < W && y >= 0 && y < s.getHeight()) s.setRGB(x, y, c);
	}
}
