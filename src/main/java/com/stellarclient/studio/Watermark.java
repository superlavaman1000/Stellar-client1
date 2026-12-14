package com.stellarclient.studio;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;

/** Stamps the Stellar logo into the corner of a screenshot file. */
public final class Watermark {
	private static final String LOGO = "/assets/stellar/icon.png";
	private static final float OPACITY = 0.8f;

	private Watermark() {
	}

	/** Adds the watermark to the file in place. Runs on a background thread. */
	public static boolean apply(File file) {
		try (InputStream logoIn = Watermark.class.getResourceAsStream(LOGO)) {
			if (logoIn == null) return false;
			try (NativeImage logo = NativeImage.read(logoIn); InputStream in = Files.newInputStream(file.toPath()); NativeImage shot = NativeImage.read(in)) {
				stamp(shot, logo);
				shot.writeToFile(file);
				return true;
			}
		} catch (Exception e) {
			StellarClient.LOGGER.warn("Couldn't watermark {}", file.getName(), e);
			return false;
		}
	}

	/** Blends the logo, scaled to a tenth of the image height, into the bottom-right corner. */
	public static void stamp(NativeImage shot, NativeImage logo) {
		int size = Math.max(16, shot.getHeight() / 10);
		int margin = Math.max(4, shot.getHeight() / 40);
		int ox = shot.getWidth() - size - margin, oy = shot.getHeight() - size - margin;
		if (ox < 0 || oy < 0) return;
		double step = logo.getWidth() / (double) size;
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				// Average the logo pixels this one covers, so the shrunken logo stays smooth.
				int x0 = (int) (x * step), y0 = (int) (y * step), x1 = Math.max(x0 + 1, (int) ((x + 1) * step)), y1 = Math.max(y0 + 1, (int) ((y + 1) * step));
				double a = 0, r = 0, g = 0, b = 0;
				int n = 0;
				for (int ly = y0; ly < y1 && ly < logo.getHeight(); ly++) {
					for (int lx = x0; lx < x1 && lx < logo.getWidth(); lx++) {
						int c = logo.getPixel(lx, ly);
						double ca = (c >>> 24) / 255.0;
						a += ca;
						r += (c >> 16 & 0xFF) * ca;
						g += (c >> 8 & 0xFF) * ca;
						b += (c & 0xFF) * ca;
						n++;
					}
				}
				if (n == 0 || a <= 0) continue;
				double alpha = a / n * OPACITY;
				int under = shot.getPixel(ox + x, oy + y);
				int nr = (int) Math.round(r / a * alpha + (under >> 16 & 0xFF) * (1 - alpha));
				int ng = (int) Math.round(g / a * alpha + (under >> 8 & 0xFF) * (1 - alpha));
				int nb = (int) Math.round(b / a * alpha + (under & 0xFF) * (1 - alpha));
				shot.setPixel(ox + x, oy + y, 0xFF000000 | nr << 16 | ng << 8 | nb);
			}
		}
	}
}
