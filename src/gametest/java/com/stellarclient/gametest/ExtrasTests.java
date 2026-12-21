package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.stellarclient.accessibility.VisualAudioModule;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.gui.title.BackgroundPickerScreen;
import com.stellarclient.gui.title.CustomBackgrounds;
import com.stellarclient.module.Modules;
import com.stellarclient.music.CustomMusic;
import com.stellarclient.settings.CustomizeModule;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.phys.Vec3;

/**
 * STELLAR_GAMETEST_ONLY=extras: the player's own title-screen picture (sharp, blurred and darkened, the picker,
 * and a broken file falling back to the scenes), Custom Music (a quiet test tone in the music folder plays in
 * place of Minecraft's music and shows its "Now playing" toast), and Visual Sounds (cues around the crosshair and
 * at the screen edge, and a real explosion sound picked up through the sound engine). Pictures: extras-*.png.
 */
final class ExtrasTests {
	private ExtrasTests() {
	}

	static void run(ClientGameTestContext ctx) {
		titlePicture(ctx);
		music(ctx);
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			ctx.waitTicks(40);
			sounds(ctx, world);
		}
	}

	// ---------- the title-screen picture ----------

	private static void titlePicture(ClientGameTestContext ctx) {
		Path dir = CustomBackgrounds.folder();
		try {
			Files.write(dir.resolve("aurora-test.png"), picture(1920, 1080, new Color(0x0B1E3F), new Color(0x2ED3A2), new Color(0xF5C542)));
			Files.write(dir.resolve("sunset-test.jpg"), jpeg(1600, 900, new Color(0x3A0D45), new Color(0xFF7A45), new Color(0xFFE6A8)));
			Files.write(dir.resolve("broken-test.png"), "not a picture".getBytes());
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
		CustomizeModule c = Modules.CUSTOMIZE;
		ctx.runOnClient(mc -> {
			com.stellarclient.gui.title.MenuTransitions.vanillaForTests = false;
			CustomBackgrounds.rescan();
			c.titleBackground.set(CustomizeModule.BG_CUSTOM);
			c.titleCustomImage.set("aurora-test.png");
			c.titleCustomBlur.set(0.0);
			c.titleCustomDim.set(15.0);
		});
		check(ctx.computeOnClient(mc -> CustomBackgrounds.list().size()) == 3, "the backgrounds folder lists three files");
		restCursor(ctx);
		ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
		waitFor(ctx, () -> ctx.computeOnClient(mc -> CustomBackgrounds.get("aurora-test.png").ready()), 200, "the picture loads");
		animate(ctx, 2000);
		check("aurora-test.png".equals(ctx.computeOnClient(mc -> com.stellarclient.ui.Backdrop.shared().pictureForTest())), "the title screen draws the picked picture");
		ctx.takeScreenshot("extras-title-picture");

		ctx.runOnClient(mc -> {
			c.titleCustomBlur.set(70.0);
			c.titleCustomDim.set(45.0);
		});
		animate(ctx, 400);
		ctx.takeScreenshot("extras-title-blur-dim");

		// A file that isn't a picture: marked broken, and the scenes draw instead.
		ctx.runOnClient(mc -> {
			c.titleCustomBlur.set(0.0);
			c.titleCustomDim.set(15.0);
			c.titleCustomImage.set("broken-test.png");
		});
		waitFor(ctx, () -> ctx.computeOnClient(mc -> CustomBackgrounds.get("broken-test.png").broken()), 200, "the broken file is marked broken");
		animate(ctx, 1200);
		String shown = ctx.computeOnClient(mc -> com.stellarclient.ui.Backdrop.shared().pictureForTest());
		check(shown == null, "a broken file shows the default scenes, was " + shown);
		ctx.takeScreenshot("extras-title-broken-falls-back");

		// The picker: thumbnails of the folder, the chosen one ringed.
		ctx.runOnClient(mc -> c.titleCustomImage.set("sunset-test.jpg"));
		ctx.setScreen(() -> new BackgroundPickerScreen(null));
		waitFor(ctx, () -> ctx.computeOnClient(mc -> CustomBackgrounds.peek("aurora-test.png") != null && CustomBackgrounds.thumb("sunset-test.jpg").ready()), 200, "the thumbnails load");
		animate(ctx, 800);
		ctx.takeScreenshot("extras-picker");
		ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
		waitFor(ctx, () -> ctx.computeOnClient(mc -> CustomBackgrounds.get("sunset-test.jpg").ready()), 200, "the JPEG loads");
		animate(ctx, 1500);
		ctx.takeScreenshot("extras-title-jpeg");
		ctx.runOnClient(mc -> {
			c.titleBackground.set(CustomizeModule.BG_ROTATE);
			StellarConfig.save();
		});
	}

	// ---------- custom music ----------

	private static void music(ClientGameTestContext ctx) {
		try {
			Files.write(CustomMusic.folder().resolve("Test Tone.wav"), tone(4.0));
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
		ctx.runOnClient(mc -> {
			CustomMusic.lastToast = null;
			CustomMusic.rescan();
			Modules.CUSTOM_MUSIC.toast.set(true);
			Modules.CUSTOM_MUSIC.setEnabled(true);
		});
		waitFor(ctx, () -> ctx.computeOnClient(mc -> CustomMusic.lastToast != null), 400, "the track starts and says so");
		animate(ctx, 600);
		ctx.takeScreenshot("extras-music-toast");
		String playing = ctx.computeOnClient(mc -> CustomMusic.playing());
		check("Test Tone".equals(playing), "Now playing is the test tone, was " + playing);
		check(ctx.computeOnClient(mc -> CustomMusic.replacing()), "custom music replaces Minecraft's in the menus");
		ctx.runOnClient(mc -> {
			Modules.CUSTOM_MUSIC.setEnabled(false);
			StellarConfig.save();
		});
		ctx.waitTicks(10);
		check(ctx.computeOnClient(mc -> CustomMusic.playing() == null && !CustomMusic.replacing()), "turned off: nothing of ours plays and vanilla music is back");
	}

	// ---------- visual sounds ----------

	private static void sounds(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("time set noon");
		world.getServer().runCommand("weather clear");
		VisualAudioModule va = Modules.VISUAL_AUDIO;
		ctx.runOnClient(mc -> {
			va.style.set(VisualAudioModule.AROUND);
			va.distance.set(true);
			va.setEnabled(true);
			mc.player.setYRot(0);
			mc.player.setXRot(0);
		});
		ctx.waitTicks(5);
		cues(ctx, va);
		ctx.waitTicks(3);
		ctx.takeScreenshot("extras-sounds-crosshair");
		ctx.runOnClient(mc -> va.style.set(VisualAudioModule.EDGE));
		cues(ctx, va);
		ctx.waitTicks(3);
		ctx.takeScreenshot("extras-sounds-edge");

		// A real sound through the game's sound engine: an explosion six blocks away is picked up.
		ctx.waitTicks(60);
		check(!ctx.computeOnClient(mc -> va.showsForTest(VisualAudioModule.Kind.EXPLOSIONS)), "old cues fade out");
		Vec3 at = ctx.computeOnClient(mc -> mc.player.position());
		world.getServer().runCommand(String.format(java.util.Locale.ROOT, "playsound minecraft:entity.generic.explode block @a %.1f %.1f %.1f 0.05", at.x + 6, at.y, at.z + 2));
		waitFor(ctx, () -> ctx.computeOnClient(mc -> va.showsForTest(VisualAudioModule.Kind.EXPLOSIONS)), 60, "a real explosion sound shows a cue");
		ctx.takeScreenshot("extras-sounds-real");
		ctx.runOnClient(mc -> {
			va.setEnabled(false);
			va.style.set(VisualAudioModule.AROUND);
			va.distance.set(false);
			StellarConfig.save();
		});
	}

	/** One of each kind, from around the player: behind, ahead, both sides, above. */
	private static void cues(ClientGameTestContext ctx, VisualAudioModule va) {
		ctx.runOnClient(mc -> {
			Vec3 p = mc.player.position();
			va.hearForTest("entity.player.step", "Footsteps", p.add(-3, 0, -6));
			va.hearForTest("entity.player.attack.strong", "Player attacks", p.add(4, 0, 5));
			va.hearForTest("entity.generic.explode", "Explosion", p.add(-14, 0, 10));
			va.hearForTest("entity.ender_pearl.throw", "Ender Pearl flies", p.add(-9, 1, 1));
			va.hearForTest("block.chest.open", "Chest opens", p.add(1, 6, 3));
			va.hearForTest("entity.arrow.shoot", "Arrow fired", p.add(11, 0, -2));
		});
	}

	// ---------- made-up files ----------

	/** A soft three-colour picture with a few circles, as PNG bytes. */
	private static byte[] picture(int w, int h, Color a, Color b, Color glow) throws Exception {
		return encode(draw(w, h, a, b, glow), "png");
	}

	private static byte[] jpeg(int w, int h, Color a, Color b, Color glow) throws Exception {
		return encode(draw(w, h, a, b, glow), "jpg");
	}

	private static BufferedImage draw(int w, int h, Color a, Color b, Color glow) {
		BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = img.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setPaint(new GradientPaint(0, 0, a, w, h, b));
		g.fillRect(0, 0, w, h);
		g.setColor(new Color(glow.getRed(), glow.getGreen(), glow.getBlue(), 150));
		g.fillOval(w * 6 / 10, h / 8, h / 2, h / 2);
		g.setColor(new Color(255, 255, 255, 40));
		for (int i = 0; i < 6; i++) g.fillOval(w * i / 6, h * 7 / 10 - (i % 2) * h / 12, w / 4, h / 2);
		g.dispose();
		return img;
	}

	private static byte[] encode(BufferedImage img, String format) throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(img, format, out);
		return out.toByteArray();
	}

	/** A quiet two-note tone, 16-bit mono WAV (quiet: the test client has real speakers). */
	private static byte[] tone(double seconds) {
		int rate = 22050;
		int n = (int) (rate * seconds);
		ByteBuffer b = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN);
		b.put("RIFF".getBytes()).putInt(36 + n * 2).put("WAVE".getBytes());
		b.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1).putInt(rate).putInt(rate * 2).putShort((short) 2).putShort((short) 16);
		b.put("data".getBytes()).putInt(n * 2);
		for (int i = 0; i < n; i++) {
			double t = (double) i / rate;
			double f = t % 1.0 < 0.5 ? 440 : 660;
			double fade = Math.min(1, Math.min(t * 8, (seconds - t) * 8));
			b.putShort((short) (Math.sin(2 * Math.PI * f * t) * 900 * fade));
		}
		return b.array();
	}

	// ---------- helpers ----------

	private static void waitFor(ClientGameTestContext ctx, BooleanSupplier done, int ticks, String what) {
		for (int i = 0; i < ticks; i++) {
			if (done.getAsBoolean()) return;
			ctx.waitTick();
		}
		throw new AssertionError("Timed out: " + what);
	}

	/** Lets wall-clock time pass on the client thread, a frame every 50 ms, so animations settle. */
	private static void animate(ClientGameTestContext ctx, long ms) {
		for (long t = 0; t < ms; t += 50) {
			ctx.runOnClient(mc -> {
				try {
					Thread.sleep(50);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			});
			ctx.waitTick();
		}
	}

	private static void restCursor(ClientGameTestContext ctx) {
		double[] at = ctx.computeOnClient(mc -> new double[] {mc.getWindow().getScreenWidth() * 0.25, mc.getWindow().getScreenHeight() * 0.45});
		ctx.getInput().setCursorPos(at[0], at[1]);
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}
}
//?}
