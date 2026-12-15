package com.stellarclient.practice;

import com.stellarclient.StellarClient;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * The Stellar Practice world: Combat Hub, with Turtle Dojo built in (see the dojo package).
 *
 * Stellar ships the map; the first time you practice it is unpacked into your saves folder,
 * then reopened every time after, so kit edits and bot settings stay.
 */
public final class PracticeWorld {
	public static final String LEVEL_ID = "Stellar Combat Hub";
	private static final String MAP = "/assets/stellar/practice/combat-hub.zip";
	/** Turtle Dojo's marker: a world with this file runs Combat Hub. */
	private static final String MARKER = "combat_hub.txt";

	private PracticeWorld() {
	}

	public static boolean inPracticeWorld(Minecraft mc) {
		MinecraftServer server = mc.getSingleplayerServer();
		return server != null && mc.player != null && Files.isRegularFile(server.getWorldPath(LevelResource.ROOT).resolve(MARKER));
	}

	private static Path folder(Minecraft mc) {
		return mc.getLevelSource().getBaseDir().resolve(LEVEL_ID);
	}

	public static boolean installed(Minecraft mc) {
		return Files.isRegularFile(folder(mc).resolve(MARKER));
	}

	/** Unpacks the bundled map into the saves folder. */
	static void install(Minecraft mc) throws IOException {
		Path dir = folder(mc);
		Files.createDirectories(dir);
		try (InputStream in = PracticeWorld.class.getResourceAsStream(MAP)) {
			if (in == null) throw new IOException("Combat Hub map missing from the mod");
			try (ZipInputStream zip = new ZipInputStream(in)) {
				for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
					Path out = dir.resolve(e.getName()).normalize();
					if (!out.startsWith(dir)) continue; // never write outside the world folder
					if (e.isDirectory()) {
						Files.createDirectories(out);
					} else {
						Files.createDirectories(out.getParent());
						Files.copy(zip, out, StandardCopyOption.REPLACE_EXISTING);
					}
				}
			}
		}
	}

	/** Moves the current copy aside (kept as a backup) and unpacks a fresh one. Returns the backup's name. */
	public static String reset(Minecraft mc) throws IOException {
		String backup = null;
		Path dir = folder(mc);
		if (Files.exists(dir)) {
			backup = LEVEL_ID + " backup " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm"));
			Files.move(dir, dir.resolveSibling(backup));
		}
		install(mc);
		return backup;
	}

	/** Opens Combat Hub, unpacking it first if needed. Leaves the current world. */
	public static void open(Minecraft mc) {
		if (inPracticeWorld(mc)) return;
		if (mc.level != null) mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
		try {
			if (!installed(mc)) install(mc);
		} catch (IOException e) {
			StellarClient.LOGGER.error("Couldn't unpack Combat Hub", e);
			mc.gui.setScreen(new TitleScreen());
			return;
		}
		TitleScreen title = new TitleScreen();
		mc.createWorldOpenFlows().openWorld(LEVEL_ID, () -> mc.gui.setScreen(title));
	}

	/** Runs a Combat Hub command (like "kits" or "arena forest") as you, in the practice world. */
	public static void command(Minecraft mc, String command) {
		if (mc.player != null && inPracticeWorld(mc)) mc.player.connection.sendCommand(command);
	}
}
