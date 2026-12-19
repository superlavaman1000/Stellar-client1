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
 * marks its own copy with stellar_practice.txt, which also says which layout of the hub it has ("layout 2":
 * the compact Orbit Hall). A copy with an older layout is moved aside as a dated backup (never deleted) and
 * a fresh one unpacked in its place; chat says so when you arrive.
 */
public final class PracticeWorld {
	public static final String LEVEL_ID = "Stellar Orbit Hub";
	private static final String MAP = "/assets/stellar/practice/orbit-hub.zip";
	/** The dojo's marker: a world with this file runs Combat Hub. */
	private static final String MARKER = "combat_hub.txt";
	/** Written into the copy Stellar unpacks, so it only ever opens (or resets) its own. */
	private static final String OURS = "stellar_practice.txt";
	/** The hub layout the bundled map has. Copies whose marker has no "layout N" line are layout 1. */
	public static final int LAYOUT = 2;
	/** Told in chat when you next arrive in the hub (an older copy was moved aside). */
	private static String notice;

	private PracticeWorld() {
	}

	public static boolean inPracticeWorld(Minecraft mc) {
		MinecraftServer server = mc.getSingleplayerServer();
		return server != null && mc.player != null && Files.isRegularFile(server.getWorldPath(LevelResource.ROOT).resolve(MARKER));
	}

	/** In a Stellar Orbit map (its courses, supplies and builder mode work here). */
	public static boolean inOrbit(Minecraft mc) {
		MinecraftServer server = mc.getSingleplayerServer();
		Path dir = inPracticeWorld(mc) ? server.getWorldPath(LevelResource.ROOT) : null;
		return dir != null && (Files.isRegularFile(dir.resolve("orbit_hub.txt")) || Files.isRegularFile(dir.resolve("summit.txt")));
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
		Files.writeString(part.resolve(OURS), "Stellar Orbit, unpacked by Stellar Client. Practice opens this world.\nlayout " + LAYOUT + "\n");
		Files.move(part, dir);
	}

	private static void deleteTree(Path dir) throws IOException {
		try (var walk = Files.walk(dir)) {
			for (Path p : walk.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
		}
	}

	/** Moves Stellar's copy aside (kept as a backup) and unpacks a fresh one. Returns the backup's name. */
	public static String reset(Minecraft mc) throws IOException {
		return reset(folder(mc));
	}

	static String reset(Path dir) throws IOException {
		String backup = null;
		if (Files.exists(dir)) {
			String name = dir.getFileName() + " backup " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm"));
			backup = name;
			for (int i = 2; Files.exists(dir.resolveSibling(backup)); i++) backup = name + " (" + i + ")";
			Files.move(dir, dir.resolveSibling(backup));
		}
		install(dir);
		return backup;
	}

	/** The hub layout of Stellar's copy in dir: the "layout N" line of its marker, 1 when there is none. */
	static int layout(Path dir) {
		try {
			for (String line : Files.readAllLines(dir.resolve(OURS))) {
				if (line.startsWith("layout ")) return Integer.parseInt(line.substring(7).trim());
			}
		} catch (IOException | NumberFormatException e) {
			// An unreadable marker counts as the first layout.
		}
		return 1;
	}

	/**
	 * Unpacks the hub into dir if it isn't there yet. Stellar's copy with an older layout is moved aside as a
	 * dated backup first. Returns the backup's name, or null.
	 */
	static String prepare(Path dir) throws IOException {
		if (!Files.exists(dir)) {
			install(dir);
			return null;
		}
		if (Files.isRegularFile(dir.resolve(OURS)) && layout(dir) < LAYOUT) return reset(dir);
		return null;
	}

	/** Shows the pending chat note once you are in the hub. Called every client tick (PracticeModule). */
	static void tick(Minecraft mc) {
		if (notice == null || mc.player == null || mc.gui.screen() != null || !inPracticeWorld(mc)) return;
		mc.gui.hud.getChat().addClientSystemMessage(net.minecraft.network.chat.Component.literal(notice).withStyle(net.minecraft.ChatFormatting.AQUA));
		notice = null;
	}

	/**
	 * Can this Stellar build open the Practice Hub? The one place a Minecraft family (docs/MULTIVERSION.md) turns
	 * practice off, for example while its own map isn't ready; the title screen button, the Practice screen and
	 * the launcher's Practice button all go through open(). Every family runs it today.
	 */
	public static boolean available() {
		return true;
	}

	/** Opens the hub, unpacking it first if needed. Leaves the current world. */
	public static void open(Minecraft mc) {
		if (inPracticeWorld(mc)) return;
		if (!available()) {
			StellarClient.LOGGER.info("The Practice Hub isn't available in this Stellar build");
			return;
		}
		if (mc.level != null) mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
		Path dir = folder(mc);
		try {
			String backup = prepare(dir);
			if (backup != null) {
				notice = "Stellar Orbit has a new, compact hub. Your old copy is kept as the world \"" + backup + "\" in Singleplayer.";
				StellarClient.LOGGER.info("Practice hub updated to layout {}; the old copy is now {}", LAYOUT, backup);
			}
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
