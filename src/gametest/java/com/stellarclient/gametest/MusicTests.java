package com.stellarclient.gametest;

import com.stellarclient.module.Modules;
import com.stellarclient.music.CustomMusic;
import com.stellarclient.music.CustomMusicModule;
import com.stellarclient.music.MusicLibrary;
import com.stellarclient.music.MusicScreen;
import com.stellarclient.music.Track;
import com.stellarclient.sound.SoundsScreen;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * STELLAR_GAMETEST_ONLY=music: Custom Music and the Sounds page. The test writes its own tone files (WAV), copies
 * one of Minecraft's own sounds as the OGG, and (when STELLAR_TEST_MP3 names a file) an MP3; then checks the folder
 * scan, that Minecraft's music is held back, next / previous, pause, the volume mapping, and takes screenshots.
 * Results go to build/run/clientGameTest/music-report.txt.
 */
final class MusicTests {
	private static final List<String> LOG = new ArrayList<>();
	private static int failed;

	private MusicTests() {
	}

	static void run(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			try {
				Path dir = MusicLibrary.folder();
				Files.createDirectories(dir.resolve("pvp"));
				Files.write(dir.resolve("Alpha.wav"), tone(330, 8, 2, 16));
				Files.write(dir.resolve("Beta.wav"), tone(440, 8, 1, 8));
				Files.write(dir.resolve("pvp").resolve("Gamma_fight.wav"), tone(550, 8, 2, 24));
				Files.write(dir.resolve("notes.flac"), new byte[] {1, 2, 3});
				Files.write(dir.resolve("readme.txt"), new byte[] {1});
				try (InputStream in = mc.getResourceManager().open(Identifier.withDefaultNamespace("sounds/random/levelup.ogg"))) {
					Files.write(dir.resolve("Delta.ogg"), in.readAllBytes());
				}
				String mp3 = System.getenv("STELLAR_TEST_MP3");
				if (mp3 != null && Files.isRegularFile(Path.of(mp3))) Files.copy(Path.of(mp3), dir.resolve("Echo.mp3"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException e) {
				throw new AssertionError(e);
			}
			CustomMusicModule m = Modules.CUSTOM_MUSIC;
			m.resetToDefaults();
			Modules.SOUNDS.resetToDefaults();
			m.crossfade.set(0.0);
			m.order.set("In order");
			check("off by default", !m.enabled);
			check("vanilla music not held back while off", !CustomMusic.suppressesVanilla());
			m.setEnabled(true);
		});
		ctx.waitTicks(30);
		ctx.runOnClient(mc -> {
			List<Track> all = MusicLibrary.tracks();
			boolean mp3 = all.stream().anyMatch(t -> t.title().equals("Echo"));
			check("scan finds the playable files: " + all.stream().map(Track::title).toList(), all.size() == (mp3 ? 5 : 4));
			check("subfolder is a playlist: " + MusicLibrary.playlists(), MusicLibrary.playlists().equals(List.of("pvp")));
			check("flac counted as left out, txt ignored: " + MusicLibrary.skipped() + " " + MusicLibrary.skippedTypes(),
				MusicLibrary.skipped() == 1 && MusicLibrary.skippedTypes().equals(".flac"));
			check("underscore in a file name shows as a space", all.stream().anyMatch(t -> t.title().equals("Gamma fight")));
			check("vanilla music held back in the menu", CustomMusic.suppressesVanilla());
			check("no vanilla track playing: " + mc.getMusicManager().getCurrentMusicTranslationKey(), mc.getMusicManager().getCurrentMusicTranslationKey() == null);
			check("first track playing (in order): " + title(), "Alpha".equals(title()));
			check("time moves: " + CustomMusic.elapsed(), CustomMusic.elapsed() > 0.5f);
			check("wav length read: " + CustomMusic.duration(), Math.abs(CustomMusic.duration() - 8f) < 0.05f);
			// volume: Custom Music volume x Stellar volume
			Modules.CUSTOM_MUSIC.volume.set(50.0);
			Modules.SOUNDS.master.set(50.0);
			check("level = 50% x 50%: " + CustomMusic.level(), Math.abs(CustomMusic.level() - 0.25f) < 0.001f);
			Modules.SOUNDS.master.set(100.0);
			check("level = 50% x 100%: " + CustomMusic.level(), Math.abs(CustomMusic.level() - 0.5f) < 0.001f);
			Modules.CUSTOM_MUSIC.volume.set(60.0);
			CustomMusic.next();
			check("next: " + title(), "Beta".equals(title()));
			CustomMusic.next();
			check("next again: " + title(), "Delta".equals(title()));
			CustomMusic.previous();
			check("previous: " + title(), "Beta".equals(title()));
		});
		ctx.waitTicks(30);
		ctx.runOnClient(mc -> {
			check("8-bit mono wav plays: " + CustomMusic.elapsed(), "Beta".equals(title()) && CustomMusic.elapsed() > 0.5f && !broken("Beta"));
			CustomMusic.togglePause();
		});
		ctx.waitTicks(5);
		float[] at = {ctx.computeOnClient(mc -> CustomMusic.elapsed())};
		ctx.waitTicks(20);
		ctx.runOnClient(mc -> {
			check("paused: time stands still", CustomMusic.paused() && CustomMusic.elapsed() == at[0]);
			check("paused: vanilla music still held back", CustomMusic.suppressesVanilla() && mc.getMusicManager().getCurrentMusicTranslationKey() == null);
			CustomMusic.togglePause();
			play("Delta");
		});
		ctx.waitTicks(25);
		ctx.runOnClient(mc -> {
			check("ogg plays, length " + CustomMusic.duration(), "Delta".equals(title()) && !broken("Delta") && CustomMusic.duration() > 0.2f);
			play("Gamma fight");
		});
		ctx.waitTicks(25);
		ctx.runOnClient(mc -> {
			check("24-bit wav in a playlist plays", "Gamma fight".equals(title()) && !broken("Gamma fight") && CustomMusic.elapsed() > 0.5f);
			if (MusicLibrary.tracks().stream().anyMatch(t -> t.title().equals("Echo"))) play("Echo");
		});
		ctx.waitTicks(25);
		ctx.runOnClient(mc -> {
			if (MusicLibrary.tracks().stream().anyMatch(t -> t.title().equals("Echo"))) {
				check("mp3 plays, length " + CustomMusic.duration(), "Echo".equals(title()) && !broken("Echo") && CustomMusic.duration() > 1f && CustomMusic.elapsed() > 0.5f);
			} else {
				LOG.add("SKIP mp3 in game (no STELLAR_TEST_MP3 file)");
			}
			// a broken file is skipped, not looped on
			try {
				Files.write(MusicLibrary.folder().resolve("Broken.mp3"), new byte[4000]);
			} catch (IOException e) {
				throw new AssertionError(e);
			}
			CustomMusic.rescan();
			play("Broken");
		});
		ctx.waitTicks(30);
		ctx.runOnClient(mc -> {
			check("broken file marked and skipped, now: " + title(), broken("Broken") && title() != null && !"Broken".equals(title()));
			// menu rule: only the pvp playlist
			Modules.CUSTOM_MUSIC.menuPlaylist.set("pvp");
		});
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> {
			check("playlist rule switches to the pvp folder: " + title(), "Gamma fight".equals(title()));
			Modules.CUSTOM_MUSIC.menuMusic.set(false);
		});
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> {
			check("replace menu music off: nothing of ours plays, vanilla allowed", title() == null && !CustomMusic.suppressesVanilla());
			Modules.CUSTOM_MUSIC.menuMusic.set(true);
			Modules.CUSTOM_MUSIC.menuPlaylist.set("");
			Modules.CUSTOM_MUSIC.toast.set(false);
		});
		ctx.waitTicks(10);

		// screens on the title backdrop
		ctx.runOnClient(mc -> mc.gui.setScreen(new SoundsScreen(null)));
		ctx.waitTicks(20);
		ctx.takeScreenshot("music-sounds-page");
		ctx.runOnClient(mc -> mc.gui.setScreen(new MusicScreen(null)));
		ctx.waitTicks(20);
		ctx.takeScreenshot("music-screen");
		ctx.runOnClient(mc -> mc.gui.setScreen(null));

		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			ctx.waitTicks(60);
			ctx.runOnClient(mc -> {
				check("in a world: vanilla music held back, ours playing: " + title(), CustomMusic.suppressesVanilla() && title() != null
					&& mc.getMusicManager().getCurrentMusicTranslationKey() == null);
				Modules.byId("now_playing").setEnabledQuietly(true);
				Modules.CUSTOM_MUSIC.toast.set(true);
				CustomMusic.next();
			});
			ctx.waitTicks(30);
			ctx.takeScreenshot("music-hud-and-toast");
			ctx.runOnClient(mc -> mc.gui.setScreen(new SoundsScreen(null)));
			ctx.waitTicks(20);
			ctx.takeScreenshot("music-sounds-page-world");
			ctx.runOnClient(mc -> {
				if (mc.gui.screen() instanceof SoundsScreen s) scrollToEnd(s);
			});
			ctx.waitTicks(10);
			ctx.takeScreenshot("music-sounds-page-world-end");
			ctx.runOnClient(mc -> mc.gui.setScreen(new MusicScreen(null)));
			ctx.waitTicks(20);
			ctx.takeScreenshot("music-screen-world");
			ctx.runOnClient(mc -> {
				if (mc.gui.screen() instanceof MusicScreen s) scrollToEnd(s);
			});
			ctx.waitTicks(10);
			ctx.takeScreenshot("music-screen-world-end");
			ctx.runOnClient(mc -> {
				mc.gui.setScreen(null);
				Modules.CUSTOM_MUSIC.gameMusic.set(false);
			});
			ctx.waitTicks(10);
			ctx.runOnClient(mc -> {
				check("replace in-game music off: vanilla allowed in the world", !CustomMusic.suppressesVanilla() && title() == null);
				Modules.CUSTOM_MUSIC.setEnabled(false);
			});
			ctx.waitTicks(5);
		}
		ctx.runOnClient(mc -> {
			check("off again: nothing playing, vanilla allowed", title() == null && !CustomMusic.suppressesVanilla());
			Modules.CUSTOM_MUSIC.resetToDefaults();
			Modules.SOUNDS.resetToDefaults();
			Modules.byId("now_playing").setEnabledQuietly(false);
			try {
				Path dir = MusicLibrary.folder();
				for (String f : List.of("Alpha.wav", "Beta.wav", "pvp/Gamma_fight.wav", "notes.flac", "readme.txt", "Delta.ogg", "Echo.mp3", "Broken.mp3", "pvp")) {
					Files.deleteIfExists(dir.resolve(f));
				}
				LOG.add(failed == 0 ? "ALL PASSED" : failed + " FAILED");
				Files.write(mc.gameDirectory.toPath().resolve("music-report.txt"), LOG);
			} catch (IOException e) {
				throw new AssertionError(e);
			}
		});
		for (String l : LOG) System.out.println("[music] " + l);
		if (failed > 0) throw new AssertionError("Custom Music checks failed, see music-report.txt: " + LOG);
	}

	private static void scrollToEnd(com.stellarclient.ui.core.UiScreen s) {
		s.mouseScrolled(s.width / 2.0, s.height / 2.0, 0, -200);
	}

	private static void check(String what, boolean ok) {
		LOG.add((ok ? "PASS " : "FAIL ") + what);
		if (!ok) failed++;
	}

	private static String title() {
		Track t = CustomMusic.nowPlaying();
		return t == null ? null : t.title();
	}

	private static boolean broken(String title) {
		for (Track t : MusicLibrary.tracks()) if (t.title().equals(title)) return CustomMusic.isBroken(t);
		return false;
	}

	private static void play(String title) {
		for (Track t : MusicLibrary.tracks()) {
			if (t.title().equals(title)) {
				CustomMusic.play(t);
				return;
			}
		}
		check("track " + title + " is in the library", false);
	}

	/** A quiet sine tone as a WAV file, made here so no audio file ships with the tests. */
	private static byte[] tone(double hz, int seconds, int channels, int bits) {
		int rate = 44100;
		int bytes = bits / 8;
		int frames = rate * seconds;
		ByteBuffer b = ByteBuffer.allocate(44 + frames * channels * bytes).order(ByteOrder.LITTLE_ENDIAN);
		b.put("RIFF".getBytes()).putInt(36 + frames * channels * bytes).put("WAVE".getBytes());
		b.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) channels).putInt(rate)
			.putInt(rate * channels * bytes).putShort((short) (channels * bytes)).putShort((short) bits);
		b.put("data".getBytes()).putInt(frames * channels * bytes);
		for (int i = 0; i < frames; i++) {
			double env = Math.min(1, Math.min(i, frames - i) / 2000.0);
			double v = Math.sin(2 * Math.PI * hz * i / rate) * 0.2 * env;
			for (int c = 0; c < channels; c++) {
				if (bits == 8) b.put((byte) (128 + Math.round(v * 127)));
				else if (bits == 16) b.putShort((short) Math.round(v * 32767));
				else {
					int s = (int) Math.round(v * 8388607);
					b.put((byte) s).put((byte) (s >> 8)).put((byte) (s >> 16));
				}
			}
		}
		return b.array();
	}
}
