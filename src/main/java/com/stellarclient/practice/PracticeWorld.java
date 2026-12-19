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
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * The Stellar Practice world: Stellar Orbit, the Combat Hub map (the dojo package runs it).
 *
 * Stellar ships the map; the first time you practice it is unpacked into your saves folder, then reopened
 * every time after, so kit edits, supply switches, bot settings and best times stay.
 *
 * The folder is "Stellar Orbit Hub". It never reuses a save Stellar didn't unpack itself: older practice
 * maps ("Stellar Combat Hub") and a "Stellar Orbit" you installed by hand stay as they are, and if some
 * other world already has the name, the hub goes in "Stellar Orbit Hub 2" (and so on) instead. Stellar
 * marks its own copy with stellar_practice.txt.
 */
public final class PracticeWorld {
	public static final String LEVEL_ID = "Stellar Orbit Hub";
	private static final String MAP = "/assets/stellar/practice/orbit-hub.zip";
	/** The dojo's marker: a world with this file runs Combat Hub. */
	private static final String MARKER = "combat_hub.txt";
	/** Written into the copy Stellar unpacks, so it only ever opens (or resets) its own. */
	private static final String OURS = "stellar_practice.txt";

	private PracticeWorld() {
	}

	public static boolean inPracticeWorld(Minecraft mc) {
		MinecraftServer server = mc.getSingleplayerServer();
		return server != null && mc.player != null && Files.isRegularFile(server.getWorldPath(LevelResource.ROOT).resolve(MARKER));
	}

	/** In a Stellar Orbit map (its courses, supplies and builder mode work here). */
	public static boolean inOrbit(Minecraft mc) {
		MinecraftServer server = mc.getSingleplayerServer();
		return inPracticeWorld(mc) && Files.isRegularFile(server.getWorldPath(LevelResource.ROOT).resolve("summit.txt"));
	}

	/** Advancement and recipe pop-ups: equipping kits in the practice world would set off dozens. */
	public static boolean hidesToast(net.minecraft.client.gui.components.toasts.Toast toast) {
		return (toast instanceof net.minecraft.client.gui.components.toasts.AdvancementToast
			|| toast instanceof net.minecraft.client.gui.components.toasts.RecipeToast) && inPracticeWorld(Minecraft.getInstance());
	}

	/** Stellar's own copy of the hub, or the free folder it will go in. */
	static Path folder(Path saves) {
		for (int i = 1; i < 100; i++) {
			Path dir = saves.resolve(i == 1 ? LEVEL_ID : LEVEL_ID + " " + i);
			if (Files.isRegularFile(dir.resolve(OURS)) || !Files.exists(dir)) return dir;
		}
		return saves.resolve(LEVEL_ID + " " + System.currentTimeMillis());
	}

	private static Path folder(Minecraft mc) {
		return folder(mc.getLevelSource().getBaseDir());
	}

	public static boolean installed(Minecraft mc) {
		Path dir = folder(mc);
		return Files.isRegularFile(dir.resolve(OURS)) && Files.isRegularFile(dir.resolve(MARKER));
	}

	/** Unpacks the bundled map into a folder that doesn't exist yet. */
	static void install(Path dir) throws IOException {
		if (Files.exists(dir)) throw new IOException(dir.getFileName() + " already exists");
		Path part = dir.resolveSibling(dir.getFileName() + ".unpacking");
		if (Files.exists(part)) deleteTree(part);
		Files.createDirectories(part);
		try (InputStream in = PracticeWorld.class.getResourceAsStream(MAP)) {
			if (in == null) throw new IOException("Combat Hub map missing from the mod");
			try (ZipInputStream zip = new ZipInputStream(in)) {
				for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
					Path out = part.resolve(e.getName()).normalize();
					if (!out.startsWith(part)) continue; // never write outside the world folder
					if (e.isDirectory()) {
						Files.createDirectories(out);
					} else {
						Files.createDirectories(out.getParent());
						Files.copy(zip, out, StandardCopyOption.REPLACE_EXISTING);
					}
				}
			}
		}
		// The world list shows the folder's name, so two hubs never look the same.
		Path level = part.resolve("level.dat");
		var tag = NbtIo.readCompressed(level, NbtAccounter.unlimitedHeap());
		tag.getCompoundOrEmpty("Data").putString("LevelName", dir.getFileName().toString());
		NbtIo.writeCompressed(tag, level);
		Files.writeString(part.resolve(OURS), "Stellar Orbit, unpacked by Stellar Client. Practice opens this world.\n");
		Files.move(part, dir);
	}

	private static void deleteTree(Path dir) throws IOException {
		try (var walk = Files.walk(dir)) {
			for (Path p : walk.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
		}
	}

	/** Moves Stellar's copy aside (kept as a backup) and unpacks a fresh one. Returns the backup's name. */
	public static String reset(Minecraft mc) throws IOException {
		String backup = null;
		Path dir = folder(mc);
		if (Files.exists(dir)) {
			backup = dir.getFileName() + " backup " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm"));
			Files.move(dir, dir.resolveSibling(backup));
		}
		install(dir);
		return backup;
	}

	/** Opens the hub, unpacking it first if needed. Leaves the current world. */
	public static void open(Minecraft mc) {
		if (inPracticeWorld(mc)) return;
		if (mc.level != null) mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
		Path dir = folder(mc);
		try {
			if (!Files.exists(dir)) install(dir);
		} catch (IOException e) {
			StellarClient.LOGGER.error("Couldn't unpack Combat Hub", e);
			mc.gui.setScreen(new TitleScreen());
			return;
		}
		TitleScreen title = new TitleScreen();
		mc.createWorldOpenFlows().openWorld(dir.getFileName().toString(), () -> mc.gui.setScreen(title));
	}

	/** Runs a Combat Hub command (like "kits" or "arena forest") as you, in the practice world. */
	public static void command(Minecraft mc, String command) {
		if (mc.player != null && inPracticeWorld(mc)) mc.player.connection.sendCommand(command);
	}
}
