import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Draws the Stellar badge icons into one 8x8-per-glyph font strip.
 * Run from the repo root: java tools/badges/BadgeFont.java
 * The order here must match Badges.Badge (glyphs U+E000, U+E001, ...).
 */
public class BadgeFont {
	static final Map<Character, Integer> COLORS = Map.ofEntries(
		Map.entry('W', 0xFFFFFFFF), // white (the star is tinted with the rank colour in game)
		Map.entry('L', 0xFFD0D0D8), // light grey
		Map.entry('Y', 0xFFFFD54A), // gold
		Map.entry('O', 0xFFD99A12), // dark gold
		Map.entry('R', 0xFFFF4D6D), // red
		Map.entry('C', 0xFF4FE3F0), // cyan
		Map.entry('G', 0xFF5BE37A), // green
		Map.entry('D', 0xFF2E9A48), // dark green
		Map.entry('P', 0xFFE36BFF), // pink purple
		Map.entry('B', 0xFF5B8CFF), // blue
		Map.entry('A', 0xFF55F2FF), // aqua
		Map.entry('H', 0xFFFF8FB3)); // heart pink

	static final String[][] GLYPHS = {
		{ // STELLAR: four-point star
			"...W...",
			"...W...",
			"..LWL..",
			"WWWWWWW",
			"..LWL..",
			"...W...",
			"...W..." },
		{ // FOUNDER: crown
			".......",
			"Y..Y..Y",
			"YY.Y.YY",
			"YYYRYYY",
			"YYYYYYY",
			"OOOOOOO",
			"......." },
		{ // DEVELOPER: terminal
			"CCCCCCC",
			"C.....C",
			"C.W...C",
			"C..W..C",
			"C.W.WWC",
			"C.....C",
			"CCCCCCC" },
		{ // TESTER: flask
			"..WWW..",
			"...Y...",
			"...Y...",
			"..Y.Y..",
			".YGGGY.",
			"YGGGGGY",
			".YYYYY." },
		{ // CREATOR: play button
			".PPPPP.",
			"PPWPPPP",
			"PPWWPPP",
			"PPWWWPP",
			"PPWWPPP",
			"PPWPPPP",
			".PPPPP." },
		{ // BUG_HUNTER: bug
			"G.....G",
			".G.D.G.",
			"..DDD..",
			"GDDDDDG",
			"..DDD..",
			"GDDDDDG",
			".D...D." },
		{ // CONTRIBUTOR: heart
			".......",
			".HH.HH.",
			"HHHHHHH",
			"HHHHHHH",
			".HHHHH.",
			"..HHH..",
			"...H..." },
		{ // CHAMPION: trophy
			"YYYYYYY",
			"YYYYYYY",
			".YYYYY.",
			"..YYY..",
			"...O...",
			"..OOO..",
			".OOOOO." },
		{ // STAFF: shield
			"BBBBBBB",
			"BBBWBBB",
			"BBWWWBB",
			"BBBWBBB",
			".BBBBB.",
			"..BBB..",
			"...B..." },
		{ // OG: gem
			".......",
			"..AAA..",
			".AWAAA.",
			"AAAAAAA",
			".AAAAA.",
			"..AAA..",
			"...A..." },
	};

	public static void main(String[] args) throws Exception {
		BufferedImage img = new BufferedImage(8 * GLYPHS.length, 8, BufferedImage.TYPE_INT_ARGB);
		for (int i = 0; i < GLYPHS.length; i++) {
			for (int y = 0; y < GLYPHS[i].length; y++) {
				String row = GLYPHS[i][y];
				for (int x = 0; x < row.length(); x++) {
					Integer c = COLORS.get(row.charAt(x));
					if (c != null) img.setRGB(i * 8 + x, y, c);
				}
			}
		}
		File out = new File("src/main/resources/assets/stellar/textures/font/badges.png");
		out.getParentFile().mkdirs();
		ImageIO.write(img, "png", out);
		System.out.println("Wrote " + GLYPHS.length + " badges to " + out);
	}
}
