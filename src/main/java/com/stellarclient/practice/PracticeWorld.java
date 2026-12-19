package com.stellarclient.practice;

import com.stellarclient.StellarClient;
import com.stellarclient.practice.hub.HubBuilder;
import com.stellarclient.practice.hub.HubVersions;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * The Stellar Practice world: Stellar Orbit, the Combat Hub map (the dojo package runs it).
 *
 * Stellar ships the map as version-independent data (assets/stellar/practice/orbit-hub.hub, see
 * docs/MULTIVERSION-HUB.md); the first time you practice it is built into your saves folder for the Minecraft
 * version you are running (HubBuilder, a minute or so behind a progress screen), then reopened every time
 * after, so kit edits, supply switches, bot settings and best times stay.
 *
 * Each Minecraft version has its own copy (its marker says which), so switching versions never opens a hub
 * saved by a newer game. The folder is "Stellar Orbit Hub". It never reuses a save Stellar didn't unpack itself: older practice
 * maps ("Stellar Combat Hub") and a "Stellar Orbit" you installed by hand stay as they are, and if some
 * other world already has the name, the hub goes in "Stellar Orbit Hub 2" (and so on) instead. Stellar
 * marks its own copy with stellar_practice.txt, which also says which layout of the hub it has ("layout 2":
 * the compact Orbit Hall). A copy with an older layout is moved aside as a dated backup (never deleted) and
 * a fresh one built in its place; chat says so when you arrive. A build that stopped halfway (hub_build.json
 * still in the folder) continues the next time.
 */
public final class PracticeWorld {
	public static final String LEVEL_ID = "Stellar Orbit Hub";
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

	/**
	 * Stellar's own copy of the hub for the Minecraft version you are running, or the free folder it will go in.
	 * Each version gets its own copy: a world can't be opened in an older version than it was saved in, and the
	 * hub is built for the version's own blocks and items. So a 26.3 hub stays as it is when you play 1.21.11,
	 * and 1.21.11 builds its own (in "Stellar Orbit Hub 2" if the 26.3 one has the plain name).
	 */
	static Path folder(Path saves) {
		return folder(saves, HubVersions.target());
	}

	static Path folder(Path saves, String version) {
		for (int i = 1; i < 100; i++) {
			Path dir = saves.resolve(name(i));
			if (Files.isRegularFile(dir.resolve(OURS)) && version.equals(builtFor(dir))) return dir;
		}
		for (int i = 1; i < 100; i++) {
			Path dir = saves.resolve(name(i));
			if (!Files.exists(dir)) return dir;
		}
		return saves.resolve(LEVEL_ID + " " + System.currentTimeMillis());
	}

	private static String name(int i) {
		return i == 1 ? LEVEL_ID : LEVEL_ID + " " + i;
	}

	private static final java.util.regex.Pattern BUILT_FOR = java.util.regex.Pattern.compile("for Minecraft (\\S+?)\\.(?:\\s|$)");

	/**
	 * The Minecraft version Stellar's copy in dir was made for, from its marker. Copies from before there were
	 * versions ("unpacked by Stellar Client") were always 26.3.
	 */
	static String builtFor(Path dir) {
		try {
			java.util.regex.Matcher m = BUILT_FOR.matcher(Files.readString(dir.resolve(OURS)));
			return m.find() ? m.group(1) : "26.3";
		} catch (IOException e) {
			return "26.3";
		}
	}

	private static Path folder(Minecraft mc) {
		return folder(mc.getLevelSource().getBaseDir());
	}

	public static boolean installed(Minecraft mc) {
		Path dir = folder(mc);
		return Files.isRegularFile(dir.resolve(OURS)) && Files.isRegularFile(dir.resolve(MARKER));
	}

	/**
	 * Stellar's mark in a hub folder (written before the build starts, so the folder stays Stellar's own even if
	 * the build is interrupted). The hub only counts as installed once combat_hub.txt is there too.
	 */
	static void mark(Path dir) throws IOException {
		Files.createDirectories(dir);
		Files.writeString(dir.resolve(OURS), "Stellar Orbit, built by Stellar Client for Minecraft " + HubVersions.target()
			+ ". Practice opens this world.\nlayout " + LAYOUT + "\n");
	}

	/** Starts building the hub into dir (a folder that doesn't exist yet, or an unfinished build). Public for the game test. */
	public static boolean build(Minecraft mc, Path dir) {
		try {
			mark(dir);
		} catch (IOException e) {
			StellarClient.LOGGER.error("Couldn't prepare the Combat Hub folder", e);
			return false;
		}
		HubBuilder.post = com.stellarclient.practice.dojo.OrbitHubFilter::apply;
		return HubBuilder.start(mc, dir, (folder, session) -> {
			// The world list shows the folder's name, so two hubs never look the same (HubBuilder set it in level.dat).
			mark(folder);
			String missing = HubBuilder.summary(session);
			if (missing != null) notice = notice == null ? missing : notice + " " + missing;
		}, notice);
	}

	/** Moves Stellar's copy aside (kept as a backup); the next Practice builds a fresh one. Returns the backup's name. */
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
	 * Stellar's copy with an older layout is moved aside as a dated backup, so a fresh one gets built. Returns
	 * the backup's name, or null.
	 */
	static String prepare(Path dir) throws IOException {
		if (Files.exists(dir) && Files.isRegularFile(dir.resolve(OURS)) && layout(dir) < LAYOUT && !HubBuilder.pending(dir)) return reset(dir);
		return null;
	}

	/** Shows chat text the next time you arrive in the hub. */
	public static void notice(String text) {
		notice = text;
	}

	/** Shows the pending chat note once you are in the hub. Called every client tick (PracticeModule). */
	static void tick(Minecraft mc) {
		HubBuilder.clientTick(mc);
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

	/** Opens the hub, building it first if needed. Leaves the current world. */
	public static void open(Minecraft mc) {
		if (inPracticeWorld(mc) || HubBuilder.building()) return;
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
			StellarClient.LOGGER.error("Couldn't move the old Combat Hub aside", e);
			mc.gui.setScreen(new TitleScreen());
			return;
		}
		if (!Files.exists(dir) || HubBuilder.pending(dir) || !Files.isRegularFile(dir.resolve("level.dat"))) {
			if (!build(mc, dir)) mc.gui.setScreen(new TitleScreen());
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
