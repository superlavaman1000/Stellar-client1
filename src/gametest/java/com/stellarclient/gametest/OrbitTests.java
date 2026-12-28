package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.stellarclient.practice.PracticeScreen;
import com.stellarclient.practice.PracticeWorld;
import com.stellarclient.practice.dojo.Arena;
import com.stellarclient.practice.dojo.OrbitHub;
import com.stellarclient.practice.dojo.OrbitHubFilter;
import com.stellarclient.practice.hub.HubBuilder;
import com.stellarclient.practice.hub.HubData;
import com.stellarclient.practice.hub.HubExport;
import com.stellarclient.practice.hub.HubItems;
import com.stellarclient.practice.hub.HubVersions;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.zip.ZipFile;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

/**
 * Stellar Orbit, the built-in Combat Hub, for STELLAR_GAMETEST_ONLY=orbit: the handover's checks (32 kits, the
 * kit room and its buttons, the kit editor, restocking chests, builder mode, the four arenas with digging to
 * deepslate and the bot, the pearl reload, the ice lap through eight gates, parkour checkpoints and best.txt,
 * /exportmap) plus the save folder rules and a chest kept through an arena reset. Screenshots: orbit-*.
 *
 * STELLAR_GAMETEST_ONLY=orbitcompat runs with the four Orbit add-on jars loaded (the run folder's mods isn't
 * picked up: pass them with JAVA_TOOL_OPTIONS="-Dfabric.addMods=<folder of the jars>"): the bundled Orbit Hall
 * (orbit_hub.txt) must still run Stellar's own code, and an add-on era "Stellar Orbit" (summit.txt) the add-ons'.
 * Both modes also open a copy of that add-on era map when the release ZIP is there (STELLAR_ORBIT_RELEASE, by
 * default Downloads/Stellar Orbit - 26.3.zip, only read): without the add-ons Stellar runs it on the old layout.
 * Every check prints "[ORBIT] PASS", "FAIL" or "SKIP".
 */
final class OrbitTests {
	private static final List<String> FAILED = new ArrayList<>();
	private static final String[] ARENAS = {"netherite", "mushroom", "sand", "forest"};
	/** The ZIP /exportmap wrote, opened again at the end as its own world. */
	private static Path exported;
	/** The Orbit Hall's places (OrbitGallery.HALL): kit 1's button, /kitroom's z, the first and the new supply chests. */
	private static final BlockPos KIT1_BUTTON = new BlockPos(-11, 65, -15), SUPPLY1 = new BlockPos(-15, 65, -12), SUPPLY2 = new BlockPos(-15, 67, -12),
		SUPPLY16 = new BlockPos(-15, 65, 5), SUPPLY24 = new BlockPos(-15, 69, 12);
	private static final double GALLERY_Z = -10.5;

	private OrbitTests() {
	}

	static void run(ClientGameTestContext ctx, boolean compat) {
		String tag = compat ? "orbitcompat" : "orbit";
		Path saves = ctx.computeOnClient(mc -> mc.getLevelSource().getBaseDir());
		section("folders", () -> prepareSaves(saves));
		ctx.runOnClient(PracticeWorld::open);
		boolean in = waitFor(ctx, () -> {
			Minecraft mc = Minecraft.getInstance();
			return mc.player != null && mc.level != null && mc.gui.screen() == null && PracticeWorld.inPracticeWorld(mc);
		}, 12000);
		check("Practice opens the hub (built from the hub data the first time)", in, in);
		if (!in) {
			finish();
			return;
		}
		ctx.waitTicks(40);
		ctx.takeScreenshot(tag + "-01-arrival");
		section("folders", () -> checkSaves(ctx, saves));
		section("hub data", () -> hubData(ctx));
		if (compat) {
			section("compat", () -> compat(ctx));
		} else {
			section("kits", () -> kits(ctx));
			section("restock", () -> restock(ctx));
			section("builder", () -> builder(ctx));
			section("arenas", () -> arenas(ctx));
			section("pearl", () -> pearl(ctx));
			section("ice", () -> ice(ctx));
			section("parkour", () -> parkour(ctx));
			section("screens", () -> screens(ctx));
			section("export", () -> export(ctx));
			section("older version", () -> olderVersion(ctx, saves));
		}
		section("add-on era map", () -> legacy(ctx, saves, compat));
		act(ctx, p -> command(p, "hub"));
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
		waitFor(ctx, () -> Minecraft.getInstance().getSingleplayerServer() == null, 600);
		ctx.waitTicks(20);
		section("folders after", () -> {
			check("the live Stellar Orbit save is untouched", Files.isRegularFile(saves.resolve("Stellar Orbit").resolve("live.txt"))
				&& !Files.exists(saves.resolve("Stellar Orbit").resolve("stellar_practice.txt")), saves.resolve("Stellar Orbit"));
			check("the old Stellar Combat Hub save is untouched", Files.isRegularFile(saves.resolve("Stellar Combat Hub").resolve("live.txt"))
				&& !Files.exists(saves.resolve("Stellar Combat Hub").resolve("stellar_practice.txt")), saves.resolve("Stellar Combat Hub"));
		});
		if (exported != null) section("export opens", () -> reopen(ctx, saves));
		finish();
	}

	private static void finish() {
		System.out.println("[ORBIT] DONE, " + FAILED.size() + " failed: " + FAILED);
		if (!FAILED.isEmpty()) throw new AssertionError("Orbit failures: " + FAILED);
	}

	// ------------------------------------------------------------------ helpers

	private static void section(String name, Runnable body) {
		System.out.println("[ORBIT] ===== " + name);
		try {
			body.run();
		} catch (Throwable t) {
			fail(name + " (section aborted)", t.toString());
			t.printStackTrace();
		}
	}

	private static void check(String name, boolean ok, Object detail) {
		if (ok) System.out.println("[ORBIT] PASS " + name + ": " + detail);
		else fail(name, String.valueOf(detail));
	}

	private static void fail(String name, String detail) {
		System.out.println("[ORBIT] FAIL " + name + ": " + detail);
		FAILED.add(name);
	}

	private static boolean waitFor(ClientGameTestContext ctx, BooleanSupplier condition, int tries) {
		for (int i = 0; i < tries; i++) {
			if (ctx.computeOnClient(mc -> condition.getAsBoolean())) return true;
			ctx.waitTick();
		}
		return false;
	}

	/** Runs f on the server thread with your server player, letting the game tick until it's done. */
	private static <T> T server(ClientGameTestContext ctx, Function<ServerPlayer, T> f) {
		return server(ctx, f, 400);
	}

	private static <T> T server(ClientGameTestContext ctx, Function<ServerPlayer, T> f, int ticks) {
		MinecraftServer server = ctx.computeOnClient(mc -> mc.getSingleplayerServer());
		UUID id = ctx.computeOnClient(mc -> mc.player.getUUID());
		CompletableFuture<T> done = server.submit(() -> f.apply(server.getPlayerList().getPlayer(id)));
		for (int i = 0; i < ticks && !done.isDone(); i++) ctx.waitTick();
		return done.join();
	}

	private static void act(ClientGameTestContext ctx, Consumer<ServerPlayer> f) {
		server(ctx, p -> {
			f.accept(p);
			return null;
		});
	}

	private static void command(ServerPlayer p, String cmd) {
		p.level().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack(), cmd);
	}

	/** Runs a command as you and waits. */
	private static void run(ClientGameTestContext ctx, String cmd, int ticks) {
		act(ctx, p -> command(p, cmd));
		ctx.waitTicks(ticks);
	}

	private static String state(ClientGameTestContext ctx) {
		return server(ctx, p -> OrbitHub.state(p.level().getServer()));
	}

	private static int count(ServerPlayer p, Item item) {
		return p.getInventory().countItem(item);
	}

	private static void click(ServerPlayer p, int slot, int button) {
		p.containerMenu.clicked(slot, button, ContainerInput.PICKUP, p);
	}

	private static ChestBlockEntity chest(ServerPlayer p, int x, int y, int z) {
		return p.level().getBlockEntity(new BlockPos(x, y, z)) instanceof ChestBlockEntity c ? c : null;
	}

	private static void go(ServerPlayer p, double x, double y, double z) {
		ServerLevel w = (ServerLevel) p.level();
		w.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
		p.teleportTo(w, x, y, z, Set.of(), p.getYRot(), 0, true);
		p.setOnGround(true);
		p.resetFallDistance();
	}

	private static void look(ClientGameTestContext ctx, float yaw, float pitch) {
		ctx.runOnClient(mc -> {
			mc.player.setYRot(yaw);
			mc.player.setXRot(pitch);
			mc.player.setYHeadRot(yaw);
		});
		ctx.waitTicks(3);
	}

	/** Clears chat so a screenshot shows the map, not the messages. */
	private static void clean(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		ctx.waitTicks(2);
	}

	/** Stands you three blocks in front of the bot, looking at it. */
	private static void faceBot(ClientGameTestContext ctx) {
		act(ctx, p -> {
			var bot = p.level().getEntitiesOfClass(com.stellarclient.practice.dojo.Rival.class, p.getBoundingBox().inflate(96)).stream().findFirst().orElse(null);
			if (bot == null) return;
			Vec3 away = p.position().subtract(bot.position()).multiply(1, 0, 1);
			Vec3 at = away.lengthSqr() < 1e-4 ? bot.position().add(0, 0, 3) : bot.position().add(away.normalize().scale(3.2));
			go(p, at.x, bot.getY(), at.z);
		});
		ctx.waitTicks(10);
		lookAtBot(ctx);
		clean(ctx);
	}

	/** Lets screens that animate on the wall clock settle. */
	private static void settle(ClientGameTestContext ctx, int ms) {
		long end = System.currentTimeMillis() + ms;
		while (System.currentTimeMillis() < end) {
			ctx.waitTick();
			try {
				Thread.sleep(15);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return;
			}
		}
	}

	// ------------------------------------------------------------------ save folders

	/**
	 * A test run folder only: removes earlier hubs, then stands in a live "Stellar Orbit" (the add-on version),
	 * an old "Stellar Combat Hub" and someone else's "Stellar Orbit Hub". Practice must leave all three alone.
	 */
	private static void prepareSaves(Path saves) {
		String where = saves.toAbsolutePath().normalize().toString().replace('\\', '/');
		if (!where.contains("/build/run/")) throw new IllegalStateException("Not a test run folder: " + where);
		try {
			Files.createDirectories(saves);
			try (var list = Files.list(saves)) {
				for (Path dir : list.toList()) {
					String name = dir.getFileName().toString();
					if (name.startsWith("Stellar Orbit") || name.startsWith("Stellar Combat Hub")) delete(dir);
				}
			}
			for (String name : new String[] {"Stellar Orbit", "Stellar Combat Hub", "Stellar Orbit Hub"}) {
				Files.createDirectories(saves.resolve(name));
				Files.writeString(saves.resolve(name).resolve("live.txt"), "stand-in for a save that isn't Stellar's own\n");
			}
			// Stellar's own copy of the first, spread-out hub (marker without a layout line): it gets replaced.
			Path old = saves.resolve("Stellar Orbit Hub 2");
			Files.createDirectories(old);
			Files.writeString(old.resolve("stellar_practice.txt"), "Stellar Orbit, built by Stellar Client for Minecraft " + com.stellarclient.practice.hub.HubVersions.target()
				+ ". Practice opens this world.\n");
			Files.writeString(old.resolve("combat_hub.txt"), "combat hub\n");
			Files.writeString(old.resolve("summit.txt"), "summit\n");
			Files.writeString(old.resolve("old-layout.txt"), "the first hub\n");
			// Stellar's own hub for another Minecraft version: opening it here could be a downgrade, so it stays put.
			Path other = saves.resolve("Stellar Orbit Hub 3");
			Files.createDirectories(other);
			Files.writeString(other.resolve("stellar_practice.txt"), "Stellar Orbit, built by Stellar Client for Minecraft 99.1. Practice opens this world.\nlayout 2\n");
			Files.writeString(other.resolve("combat_hub.txt"), "combat hub\n");
			Files.writeString(other.resolve("other-version.txt"), "a hub for another version\n");
		} catch (IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	private static String read(Path file) {
		try {
			return Files.readString(file);
		} catch (IOException e) {
			return "";
		}
	}

	private static void delete(Path dir) throws IOException {
		try (var walk = Files.walk(dir)) {
			for (Path p : walk.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
		}
	}

	private static void checkSaves(ClientGameTestContext ctx, Path saves) {
		String opened = ctx.computeOnClient(mc -> mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString());
		check("the hub went into a free folder", opened.equals("Stellar Orbit Hub 2"), opened);
		check("someone else's Stellar Orbit Hub is untouched", Files.isRegularFile(saves.resolve("Stellar Orbit Hub").resolve("live.txt"))
			&& !Files.exists(saves.resolve("Stellar Orbit Hub").resolve("level.dat")), saves.resolve("Stellar Orbit Hub"));
		check("Stellar marked its own copy", Files.isRegularFile(saves.resolve("Stellar Orbit Hub 2").resolve("stellar_practice.txt")), "stellar_practice.txt");
		Path hub = saves.resolve("Stellar Orbit Hub 2");
		String marker = read(hub.resolve("stellar_practice.txt"));
		check("the hub is the Orbit Hall (layout 2, its own marker, no add-on marker)", marker.contains("layout 2") && Files.isRegularFile(hub.resolve("orbit_hub.txt"))
			&& !Files.exists(hub.resolve("summit.txt")) && !Files.exists(hub.resolve("old-layout.txt")), marker.trim().replace('\n', '/'));
		List<String> backups = new ArrayList<>();
		try (var list = Files.list(saves)) {
			for (Path d : list.toList()) if (d.getFileName().toString().startsWith("Stellar Orbit Hub 2 backup ")) backups.add(d.getFileName().toString());
		} catch (IOException e) {
			fail("list saves", e.toString());
		}
		check("the old-layout copy was kept as a dated backup", backups.size() == 1 && Files.isRegularFile(saves.resolve(backups.get(0)).resolve("old-layout.txt")), backups);
		Path other = saves.resolve("Stellar Orbit Hub 3");
		check("another version's hub is untouched", Files.isRegularFile(other.resolve("other-version.txt")) && !Files.exists(other.resolve("level.dat"))
			&& read(other.resolve("stellar_practice.txt")).contains("99.1"), other);
		boolean orbit = ctx.computeOnClient(PracticeWorld::inOrbit);
		check("the bundled map is Stellar Orbit", orbit, orbit);
	}

	// ------------------------------------------------------------------ the add-on jars present

	private static void compat(ClientGameTestContext ctx) {
		for (String id : new String[] {"fixzy_summit", "fixzy_hearts", "fixzy_deep", "fixzy_orbit"}) {
			check("add-on " + id + " loaded", FabricLoader.getInstance().isModLoaded(id), id);
		}
		boolean active = server(ctx, p -> OrbitHub.active(p.level().getServer()));
		check("Stellar's own Orbit runs the bundled hall, add-ons or not", active, active);
		for (int i = 1; i <= 32; i++) {
			int k = i;
			boolean ok = server(ctx, p -> {
				command(p, "kit " + k);
				return p.entityTags().contains("dojo.kit." + k);
			});
			if (!ok || i == 32) check("kit " + i + " (add-on)", ok, ok);
		}
		run(ctx, "kit tnt", 4);
		int tnt = server(ctx, p -> count(p, Items.TNT));
		check("/kit tnt gives 128 TNT (add-on)", tnt == 128, tnt);
		run(ctx, "kitroom", 6);
		double z = server(ctx, p -> p.getZ());
		check("/kitroom goes to the hall's gallery (Stellar's)", z == GALLERY_Z, z);
		String button = pressKit1(ctx);
		check("the hall's kit 1 button (Stellar's)", button.equals("true"), button);
		String stock = server(ctx, p -> {
			command(p, "restock");
			int full = 0;
			for (int i = 0; i < 45; i++) if (!p.containerMenu.getSlot(i).getItem().isEmpty()) full++;
			p.closeContainer();
			return full + "";
		});
		check("/restock lists the hall's 24 supply chests (Stellar's)", stock.equals("24"), stock);
		run(ctx, "hub", 6);
		run(ctx, "arena mushroom", 20);
		String deep = server(ctx, p -> {
			var w = p.level();
			BlockPos q = new BlockPos(768 + 1536 + 4, 64, 768).below(80);
			return w.getBlockState(q).getBlock() + " " + p.gameMode.destroyBlock(q);
		});
		check("deepslate digging (add-on)", deep.endsWith(" true"), deep);
		run(ctx, "spawnbot", 40);
		String bot = ctx.computeOnClient(mc -> mc.level.players().stream().filter(p -> p != mc.player).map(p -> p.getGameProfile().name()).findFirst().orElse("none"));
		check("bot spawns (add-on)", bot.equals("FixzyTheBot"), bot);
		faceBot(ctx);
		ctx.takeScreenshot("orbitcompat-02-arena-bot");
		run(ctx, "removebot", 4);
		run(ctx, "resetarena", 10);
		run(ctx, "ice", 20);
		String boat = server(ctx, p -> (p.getVehicle() != null) + "");
		check("/ice puts you in a boat (Stellar's course)", boat.equals("true"), boat);
		ctx.takeScreenshot("orbitcompat-03-ice");
		run(ctx, "hub", 10);
		run(ctx, "parkour classic", 10);
		double y = server(ctx, p -> p.getY());
		check("/parkour classic (Stellar's)", y == 67, y);
		run(ctx, "hub", 10);
		clean(ctx);
		ctx.takeScreenshot("orbitcompat-04-hub");
	}

	// ------------------------------------------------------------------ kits, kit room, editor

	private static void kits(ClientGameTestContext ctx) {
		boolean active = server(ctx, p -> OrbitHub.active(p.level().getServer()));
		check("Stellar runs Orbit itself", active, active);
		double hubZ = server(ctx, p -> p.getZ());
		check("you arrive at the hub", hubZ == 0.5, hubZ);
		ctx.waitTicks(80);
		clean(ctx);
		ctx.takeScreenshot("orbit-02-hub-north");
		look(ctx, 0, 5);
		ctx.waitTicks(10);
		ctx.takeScreenshot("orbit-03-hub-south");
		look(ctx, 180, 0);
		List<Integer> missing = new ArrayList<>();
		for (int i = 1; i <= 32; i++) {
			int k = i;
			boolean ok = server(ctx, p -> {
				command(p, "kit " + k);
				return p.entityTags().contains("dojo.kit." + k);
			});
			if (!ok) missing.add(i);
		}
		// Older versions leave out kits that need a newer Minecraft (the build report names them): those may not load.
		Path world = ctx.computeOnClient(mc -> mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT));
		List<Integer> newer = new ArrayList<>();
		for (String line : readLines(world.resolve(HubBuilder.REPORT))) {
			var m = java.util.regex.Pattern.compile("^kit ([0-9]+) .*needs ").matcher(line);
			if (m.find()) newer.add(Integer.parseInt(m.group(1)));
		}
		missing.removeAll(newer);
		check("kits 1-32", missing.isEmpty(), missing.isEmpty() ? (newer.isEmpty() ? "all 32" : "all but " + newer + ", which need a newer Minecraft") : missing);
		int tnt = server(ctx, p -> count(p, Items.TNT));
		check("kit 32 has 128 TNT", tnt == 128, tnt);
		run(ctx, "kit 1", 2);
		run(ctx, "kit tnt", 4);
		String tntKit = server(ctx, p -> count(p, Items.TNT) + " " + p.getInventory().getItem(0).is(Items.NETHERITE_SWORD) + " " + count(p, Items.FLINT_AND_STEEL)
			+ " " + p.entityTags().contains("dojo.kit.32"));
		check("/kit tnt loads TNT PvP", tntKit.equals("128 true 1 true"), tntKit);
		// The kit menu.
		ctx.runOnClient(mc -> mc.player.connection.sendCommand("kits"));
		ctx.waitTicks(15);
		ctx.takeScreenshot("orbit-04-kit-menu");
		boolean menu = ctx.computeOnClient(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen);
		check("/kits opens the kit menu", menu, menu);
		ctx.runOnClient(mc -> mc.player.closeContainer());
		ctx.waitTicks(4);
		// The kit room and a station button.
		run(ctx, "kitroom", 6);
		double z = server(ctx, p -> p.getZ());
		check("/kitroom", z == GALLERY_Z, z);
		ctx.waitTicks(30);
		clean(ctx);
		ctx.takeScreenshot("orbit-05-gallery");
		look(ctx, 90, 10);
		ctx.waitTicks(10);
		ctx.takeScreenshot("orbit-06-gallery-west");
		look(ctx, 180, 0);
		String pressed = pressKit1(ctx);
		check("the kit 1 button equips kit 1", pressed.equals("true"), pressed);
		boolean editor = server(ctx, p -> {
			command(p, "editkit 1");
			// MCTiers' Crystal layout: the sword in the first hotbar slot.
			boolean sword = p.containerMenu.getSlot(0).getItem().is(Items.NETHERITE_SWORD);
			return sword;
		});
		ctx.waitTicks(10);
		ctx.takeScreenshot("orbit-07-kit-editor");
		act(ctx, p -> p.closeContainer());
		check("/editkit 1 opens kit 1's chest", editor, editor);
		run(ctx, "hub", 4);
	}

	/** Clears your kit, presses kit 1's button on the gallery wall and says whether kit 1 is now yours. */
	private static String pressKit1(ClientGameTestContext ctx) {
		String found = server(ctx, p -> {
			command(p, "kit 2");
			var w = p.level();
			var s = w.getBlockState(KIT1_BUTTON);
			if (!(s.getBlock() instanceof ButtonBlock button)) return "no button at " + KIT1_BUTTON.toShortString() + ": " + s;
			button.press(s, w, KIT1_BUTTON, p);
			return "pressed";
		});
		if (!found.equals("pressed")) return found;
		ctx.waitTicks(4);
		return server(ctx, p -> p.entityTags().contains("dojo.kit.1") + "");
	}

	// ------------------------------------------------------------------ restocking chests

	private static void restock(ClientGameTestContext ctx) {
		String stock = server(ctx, p -> {
			command(p, "restock");
			int full = 0;
			for (int i = 0; i < 45; i++) if (!p.containerMenu.getSlot(i).getItem().isEmpty()) full++;
			return full + "";
		});
		int supplies = 24 - leftOut(ctx, "supply ").size();
		check("/restock lists the hall's " + supplies + " supply chests", stock.equals(supplies + ""), stock);
		ctx.waitTicks(10);
		ctx.takeScreenshot("orbit-08-restock-menu");
		boolean toggled = server(ctx, p -> {
			click(p, 1, 1);
			return p.containerMenu.getSlot(1).getItem().is(Items.CHEST);
		});
		check("right click pauses a supply chest", toggled, toggled);
		act(ctx, p -> {
			click(p, 0, 0);
			p.containerMenu.getSlot(0).set(new ItemStack(Items.EMERALD, 14));
			p.closeContainer();
		});
		ctx.waitTicks(2);
		run(ctx, "supplies", 10);
		ctx.waitTicks(20);
		clean(ctx);
		ctx.takeScreenshot("orbit-09-supplies");
		String refill = server(ctx, p -> {
			BlockPos pos = SUPPLY1;
			boolean west = chest(p, SUPPLY24.getX(), SUPPLY24.getY(), SUPPLY24.getZ()) != null;
			boolean opened = Arena.openChest(p, pos);
			p.getInventory().clearContent();
			click(p, 0, 0);
			click(p, 0, 1);
			int got = count(p, Items.EMERALD), left = chest(p, pos.getX(), pos.getY(), pos.getZ()).getItem(0).getCount();
			p.closeContainer();
			boolean paused = !Arena.openChest(p, SUPPLY2);
			return west + " " + opened + " " + got + " " + left + " " + paused;
		});
		check("supplies: left takes a stack, right one, the chest keeps its template, paused chests open normally", refill.equals("true true 15 14 true"), refill);
		// Two of the nine new chests: supply 16 (swords and axes) and supply 24 (shields and armor sets).
		for (BlockPos pos : new BlockPos[] {SUPPLY16, SUPPLY24}) {
			String take = server(ctx, p -> {
				p.closeContainer();
				var c = chest(p, pos.getX(), pos.getY(), pos.getZ());
				if (c == null) return "no chest";
				ItemStack first = c.getItem(0).copy();
				p.getInventory().clearContent();
				boolean opened = Arena.openChest(p, pos);
				click(p, 0, 0);
				int stack = count(p, first.getItem());
				p.getInventory().clearContent();
				click(p, 0, 1);
				int one = count(p, first.getItem());
				p.closeContainer();
				boolean kept = ItemStack.matches(first, chest(p, pos.getX(), pos.getY(), pos.getZ()).getItem(0));
				p.getInventory().clearContent();
				return opened + " " + (stack == first.getCount()) + " " + one + " " + kept + " " + first.getHoverName().getString();
			});
			check("new supply chest at " + pos.toShortString() + ": stack, one, template kept", take.startsWith("true true 1 true"), take);
		}
		// Put the paused chest back on, as the map ships.
		act(ctx, p -> {
			command(p, "restock all");
			p.getInventory().clearContent();
		});
		run(ctx, "hub", 4);
	}

	// ------------------------------------------------------------------ builder mode

	private static void builder(ClientGameTestContext ctx) {
		String lobby = server(ctx, p -> {
			BlockPos q = new BlockPos(2, 64, 0);
			var orig = p.level().getBlockState(q);
			boolean protectedBefore = !p.gameMode.destroyBlock(q);
			command(p, "builder on");
			boolean creative = p.isCreative();
			boolean breaks = p.gameMode.destroyBlock(q);
			p.level().setBlock(q, orig, 3);
			command(p, "builder off");
			boolean back = !p.isCreative() && !p.gameMode.destroyBlock(q);
			return protectedBefore + " " + creative + " " + breaks + " " + back;
		});
		check("the hub is protected, builder mode lets you change it", lobby.equals("true true true true"), lobby);
		ctx.waitTicks(6);
		// Builder: link a new chest as a supply chest.
		run(ctx, "builder on", 4);
		act(ctx, p -> {
			BlockPos add = new BlockPos(0, 66, -3);
			p.level().setBlock(add, Blocks.CHEST.defaultBlockState(), 3);
			chest(p, 0, 66, -3).setItem(0, new ItemStack(Items.ECHO_SHARD, 8));
		});
		look(ctx, 180, 0);
		ctx.waitTicks(4);
		run(ctx, "restock add", 2);
		run(ctx, "builder off", 6);
		look(ctx, 180, 0);
		String extra = server(ctx, p -> {
			boolean opened = Arena.openChest(p, new BlockPos(0, 66, -3));
			click(p, 0, 0);
			int got = count(p, Items.ECHO_SHARD);
			p.closeContainer();
			return opened + " " + got;
		});
		check("/restock add links a chest you placed", extra.equals("true 8"), extra);
		// Tidy up: unlink it and take it away again.
		run(ctx, "builder on", 4);
		look(ctx, 180, 0);
		ctx.waitTicks(4);
		run(ctx, "restock remove", 2);
		act(ctx, p -> {
			p.level().setBlock(new BlockPos(0, 66, -3), Blocks.AIR.defaultBlockState(), 3);
			p.getInventory().clearContent();
		});
		run(ctx, "builder off", 6);
		String removed = server(ctx, p -> Arena.openChest(p, SUPPLY1) + "");
		act(ctx, p -> p.closeContainer());
		check("built-in supply chests still work after /restock remove", removed.equals("true"), removed);
	}

	// ------------------------------------------------------------------ arenas, digging, bot, journal

	private static void arenas(ClientGameTestContext ctx) {
		for (int i = 0; i < 4; i++) {
			int a = i, x = 768 + i * 1536;
			run(ctx, "arena " + ARENAS[i], 20);
			String enter = server(ctx, p -> p.getX() + " " + p.gameMode.getGameModeForPlayer());
			check("arena " + ARENAS[a], enter.startsWith((x + .5) + " "), enter);
			if (i == 1) {
				clean(ctx);
				ctx.takeScreenshot("orbit-10-arena-mushroom");
			}
			String dig = server(ctx, p -> {
				var w = p.level();
				BlockPos q = new BlockPos(x + 4, 64, 768);
				var ground = w.getBlockState(q);
				boolean mined = p.gameMode.destroyBlock(q);
				String deep = "-";
				if (a > 0) {
					BlockPos d = q.below(80);
					deep = w.getBlockState(d).is(Blocks.DEEPSLATE) + "/" + p.gameMode.destroyBlock(d);
				}
				command(p, "resetarena");
				return mined + " " + deep + " " + (w.getBlockState(q) == ground);
			});
			check("arena " + ARENAS[a] + ": mining " + (a > 0 ? "allowed down to deepslate" : "blocked") + ", reset restores", dig.equals(a > 0 ? "true true/true true" : "false - true"), dig);
			run(ctx, "spawnbot", 30);
			String bot = ctx.computeOnClient(mc -> mc.level.players().stream().filter(p -> p != mc.player).map(p -> p.getGameProfile().name()).findFirst().orElse("none"));
			check("arena " + ARENAS[a] + ": the bot", bot.equals("FixzyTheBot"), bot);
			if (i == 1 || i == 3) {
				ctx.waitTicks(30);
				faceBot(ctx);
				ctx.takeScreenshot("orbit-11-bot-" + ARENAS[i]);
				String skin = ctx.computeOnClient(mc -> {
					var bot2 = mc.level.players().stream().filter(p -> p != mc.player).findFirst().orElse(null);
					if (bot2 == null || mc.getConnection().getPlayerInfo(bot2.getUUID()) == null) return "no bot";
					var mine = mc.player.getSkin().body().texturePath();
					var its = mc.getConnection().getPlayerInfo(bot2.getUUID()).getSkin().body().texturePath();
					return its.equals(mine) + " " + its;
				});
				check("the bot wears your skin", skin.startsWith("true"), skin);
			}
			run(ctx, "removebot", 4);
			if (i == 0) {
				var original = server(ctx, p -> p.level().getBlockState(new BlockPos(x + 4, 64, 768)));
				String court = server(ctx, p -> {
					var w = p.level();
					BlockPos q = new BlockPos(x + 4, 64, 768);
					command(p, "builder");
					boolean breaks = p.gameMode.destroyBlock(q);
					w.setBlock(q, Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
					command(p, "builder off");
					command(p, "resetarena");
					return breaks + " " + w.getBlockState(q).is(Blocks.DIAMOND_BLOCK);
				});
				check("builder changes to an arena stay", court.equals("true true"), court);
				// Put the netherite platform back as it was.
				act(ctx, p -> {
					command(p, "builder on");
					p.level().setBlock(new BlockPos(x + 4, 64, 768), original, 3);
					command(p, "builder off");
				});
				ctx.waitTicks(10);
			}
			if (i == 2) {
				// A chest that is part of the arena keeps its contents when you break it and reset.
				BlockPos c = new BlockPos(x + 6, 65, 768);
				act(ctx, p -> {
					command(p, "builder on");
					p.level().setBlock(c, Blocks.CHEST.defaultBlockState(), 3);
					chest(p, c.getX(), c.getY(), c.getZ()).setItem(4, new ItemStack(Items.DIAMOND, 5));
					command(p, "builder off");
				});
				ctx.waitTicks(10);
				String kept = server(ctx, p -> {
					var w = p.level();
					boolean broke = p.gameMode.destroyBlock(c);
					boolean gone = !w.getBlockState(c).is(Blocks.CHEST);
					command(p, "resetarena");
					var back = chest(p, c.getX(), c.getY(), c.getZ());
					return broke + " " + gone + " " + (back != null && back.getItem(4).is(Items.DIAMOND) ? back.getItem(4).getCount() : -1);
				});
				check("a broken arena chest comes back with its contents", kept.equals("true true 5"), kept);
				// The drops from breaking it, and the chest itself, go again.
				act(ctx, p -> {
					var w = p.level();
					for (var e : w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(c).inflate(8))) e.discard();
					command(p, "builder on");
					w.setBlock(c, Blocks.AIR.defaultBlockState(), 3);
					command(p, "builder off");
				});
				ctx.waitTicks(10);
			}
		}
	}

	private static void lookAtBot(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			Player bot = mc.level.players().stream().filter(p -> p != mc.player).findFirst().orElse(null);
			if (bot == null) return;
			Vec3 d = bot.getEyePosition().subtract(mc.player.getEyePosition());
			float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
			float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
			mc.player.setYRot(yaw);
			mc.player.setXRot(pitch);
			mc.player.setYHeadRot(yaw);
		});
		ctx.waitTicks(3);
	}

	// ------------------------------------------------------------------ pearl reload

	private static void pearl(ClientGameTestContext ctx) {
		run(ctx, "arena forest", 20);
		run(ctx, "kit 1", 2);
		look(ctx, 0, -65);
		ctx.waitTicks(4);
		int crystals = server(ctx, p -> {
			p.getInventory().clearContent();
			p.getInventory().setItem(0, new ItemStack(Items.ENDER_PEARL));
			p.getInventory().setSelectedSlot(0);
			p.setXRot(-65);
			p.gameMode.useItem(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
			return 0;
		});
		ctx.waitTicks(4);
		crystals = server(ctx, p -> count(p, Items.END_CRYSTAL));
		check("a pearl in an arena reloads the kit", crystals > 0, crystals + " crystals");
		ctx.waitTicks(40);
		run(ctx, "hub", 6);
	}

	// ------------------------------------------------------------------ ice lap

	private static void ice(ClientGameTestContext ctx) {
		run(ctx, "ice", 20);
		boolean boat = waitFor(ctx, () -> Minecraft.getInstance().player.getVehicle() != null, 100);
		check("/ice puts you in a boat", boat, server(ctx, p -> p.position().toString()));
		if (!boat) return;
		ctx.waitTicks(20);
		clean(ctx);
		ctx.takeScreenshot("orbit-12-ice-start");
		// Drive the lap: the boat follows the track's centre line in small steps, as a driver would.
		List<double[]> path = lap(OrbitHub.track(), 1.2);
		int maxGate = 0;
		boolean finished = false;
		for (int i = 0; i < path.size(); i++) {
			double[] q = path.get(i);
			boolean mounted = ctx.computeOnClient(mc -> {
				var v = mc.player.getVehicle();
				if (v == null) return false;
				v.setPos(q[0], v.getY(), q[1]);
				v.setDeltaMovement(Vec3.ZERO);
				v.setYRot((float) q[2]);
				mc.player.setYRot((float) q[2]);
				mc.player.setXRot(12);
				return true;
			});
			ctx.waitTick();
			if (i % 10 == 0 || !mounted) {
				String[] s = state(ctx).split(" ");
				maxGate = Math.max(maxGate, Integer.parseInt(s[1]));
				finished = s[4].equals("true");
				if (finished) break;
				if (!mounted) {
					fail("ice lap", "lost the boat at " + (int) q[0] + "," + (int) q[1] + " state " + String.join(" ", s));
					return;
				}
			}
			if (i == path.size() / 3) ctx.takeScreenshot("orbit-13-ice-lap");
		}
		for (int i = 0; i < 20 && !finished; i++) {
			ctx.waitTick();
			finished = state(ctx).split(" ")[4].equals("true");
		}
		String s = state(ctx);
		check("ice lap: eight gates, then the finish", finished && maxGate == 8, "gates " + maxGate + " state " + s);
		ctx.waitTicks(10);
		ctx.takeScreenshot("orbit-14-ice-finish");
		boolean best = server(ctx, p -> {
			try {
				var f = p.level().getServer().getWorldPath(LevelResource.ROOT).resolve("best.txt");
				return Files.isRegularFile(f) && Integer.parseInt(Files.readAllLines(f).get(0).trim()) > 0;
			} catch (Exception e) {
				return false;
			}
		});
		check("the lap time is saved in best.txt", best, best);
		run(ctx, "retry", 20);
		boolean again = server(ctx, p -> p.getVehicle() != null);
		check("/retry gives a new boat", again, again);
		run(ctx, "hub", 10);
		boolean off = server(ctx, p -> p.getVehicle() == null);
		check("/hub leaves the boat", off, off);
	}

	/** Points every step blocks along a closed Catmull-Rom curve through the centre points, with the heading. */
	private static List<double[]> lap(int[][] track, double step) {
		List<double[]> out = new ArrayList<>();
		int n = track.length;
		for (int i = 0; i < n; i++) {
			int[] a = track[(i - 1 + n) % n], b = track[i], c = track[(i + 1) % n], d = track[(i + 2) % n];
			double len = Math.hypot(c[0] - b[0], c[1] - b[1]);
			int parts = Math.max(1, (int) Math.ceil(len / step));
			for (int k = 0; k < parts; k++) {
				double t = k / (double) parts;
				double x = spline(a[0], b[0], c[0], d[0], t) + .5, z = spline(a[1], b[1], c[1], d[1], t) + .5;
				out.add(new double[] {x, z, 0});
			}
		}
		out.add(new double[] {track[0][0] + .5, track[0][1] + .5, 0});
		for (int i = 0; i < out.size(); i++) {
			double[] p = out.get(i), q = out.get(Math.min(out.size() - 1, i + 1));
			if (q == p) q = out.get(0);
			p[2] = Math.toDegrees(Math.atan2(q[1] - p[1], q[0] - p[0])) - 90;
		}
		// A few extra steps past the start, so the finish line is crossed.
		for (int k = 1; k <= 12; k++) {
			double[] p = out.get(k);
			out.add(new double[] {p[0], p[1], p[2]});
		}
		return out;
	}

	private static double spline(double p0, double p1, double p2, double p3, double t) {
		return 0.5 * (2 * p1 + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (-p0 + 3 * p1 - 3 * p2 + p3) * t * t * t);
	}

	// ------------------------------------------------------------------ parkour

	private static void parkour(ClientGameTestContext ctx) {
		run(ctx, "parkour classic", 10);
		double start = server(ctx, p -> p.getY());
		check("/parkour classic", start == 67, start);
		look(ctx, 0, 15);
		ctx.waitTicks(20);
		clean(ctx);
		ctx.takeScreenshot("orbit-15-parkour");
		for (int i = 1; i <= 6; i++) {
			int x = i % 2 == 1 ? -13 : -14, z = 48 + 20 * i, y = 67 + i * 3;
			act(ctx, p -> go(p, x + .5, y, z + .5));
			ctx.waitTicks(6);
			String s = state(ctx);
			double at = server(ctx, p -> p.getY());
			boolean ok = i < 6 ? s.split(" ")[1].equals("" + 6 * i) : s.split(" ")[4].equals("true");
			check("parkour checkpoint " + i, ok && (i == 6 || Math.abs(at - y) < .01), "y " + at + " state " + s);
			if (i == 3) {
				look(ctx, 0, 15);
				ctx.takeScreenshot("orbit-16-parkour-checkpoint");
			}
			if (i == 1) {
				act(ctx, p -> go(p, x + .5, 58, z + 2.5));
				ctx.waitTicks(8);
				double back = server(ctx, p -> p.getY());
				check("a fall puts you back on the checkpoint", Math.abs(back - y) < .01, back);
			}
		}
		boolean best = server(ctx, p -> {
			try {
				var f = p.level().getServer().getWorldPath(LevelResource.ROOT).resolve("best.txt");
				return Integer.parseInt(Files.readAllLines(f).get(1).trim()) > 0;
			} catch (Exception e) {
				return false;
			}
		});
		check("the parkour time is saved in best.txt", best, best);
		ctx.waitTicks(10);
		ctx.takeScreenshot("orbit-17-parkour-finish");
		run(ctx, "hub", 6);
	}

	// ------------------------------------------------------------------ the guide and the Practice screen

	private static void screens(ClientGameTestContext ctx) {
		look(ctx, 180, 0);
		clean(ctx);
		ctx.runOnClient(mc -> mc.player.connection.sendCommand("orbit"));
		ctx.waitTicks(10);
		ctx.takeScreenshot("orbit-18-guide");
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.ChatScreen("", false));
		ctx.waitTicks(5);
		ctx.takeScreenshot("orbit-19-guide-chat");
		ctx.setScreen(() -> null);
		ctx.setScreen(() -> new PracticeScreen(null));
		settle(ctx, 600);
		ctx.takeScreenshot("orbit-20-practice-screen");
		ctx.setScreen(() -> null);
		ctx.waitTicks(4);
	}

	// ------------------------------------------------------------------ /exportmap

	private static void export(ClientGameTestContext ctx) {
		Path exports = FabricLoader.getInstance().getGameDir().resolve("exports");
		long before = count(exports);
		run(ctx, "exportmap", 10);
		Path zip = null;
		try (var list = Files.exists(exports) ? Files.list(exports) : java.util.stream.Stream.<Path>empty()) {
			zip = list.filter(p -> p.getFileName().toString().startsWith("Stellar Orbit ") && p.toString().endsWith(".zip"))
				.max(java.util.Comparator.comparingLong(p -> p.toFile().lastModified())).orElse(null);
		} catch (IOException e) {
			fail("exportmap", e.toString());
		}
		check("/exportmap writes a ZIP", zip != null && count(exports) > before, zip);
		if (zip == null) return;
		exported = zip;
		try (ZipFile z = new ZipFile(zip.toFile())) {
			List<String> names = z.stream().map(e -> e.getName()).toList();
			boolean jars = names.stream().anyMatch(n -> n.endsWith(".jar"));
			boolean personal = names.stream().anyMatch(n -> n.contains("playerdata") || n.contains("stats/") || n.endsWith("best.txt")
				|| n.endsWith("arena_changes.bin") || n.endsWith("arena_blocks.bin") || n.endsWith("stellar_practice.txt"));
			boolean world = names.contains("saves/Stellar Orbit/level.dat") && names.contains("saves/Stellar Orbit/orbit_hub.txt")
				&& names.contains("READ ME.txt") && names.stream().anyMatch(n -> n.endsWith(".mca"));
			check("the export holds the world, no jars and nothing personal", world && !jars && !personal, names.size() + " files, jars " + jars + ", personal " + personal);
		} catch (IOException e) {
			fail("exportmap zip", e.toString());
		}
	}

	/** Unpacks the exported ZIP as its own save (as someone you shared it with would) and plays it briefly. */
	private static void reopen(ClientGameTestContext ctx, Path saves) {
		Path dir = saves.resolve("Stellar Orbit Export Check");
		try {
			if (Files.exists(dir)) delete(dir);
			try (ZipFile z = new ZipFile(exported.toFile())) {
				for (var e : java.util.Collections.list(z.entries())) {
					if (e.isDirectory() || !e.getName().startsWith("saves/Stellar Orbit/")) continue;
					Path out = dir.resolve(e.getName().substring("saves/Stellar Orbit/".length())).normalize();
					if (!out.startsWith(dir)) continue;
					Files.createDirectories(out.getParent());
					try (var in = z.getInputStream(e)) {
						Files.copy(in, out);
					}
				}
			}
		} catch (IOException e) {
			fail("unpack the export", e.toString());
			return;
		}
		ctx.runOnClient(mc -> mc.createWorldOpenFlows().openWorld(dir.getFileName().toString(), () -> mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen())));
		boolean in = waitFor(ctx, () -> {
			Minecraft mc = Minecraft.getInstance();
			return mc.player != null && mc.level != null && mc.gui.screen() == null && PracticeWorld.inOrbit(mc);
		}, 1600);
		check("the exported map opens as a world", in, in);
		if (!in) return;
		ctx.waitTicks(40);
		boolean active = server(ctx, p -> OrbitHub.active(p.level().getServer()));
		String kit = server(ctx, p -> {
			command(p, "kit tnt");
			return p.getZ() + " " + count(p, Items.TNT);
		});
		check("the exported map runs Orbit: hub spawn and kits", active && kit.equals("0.5 128"), active + " " + kit);
		clean(ctx);
		ctx.takeScreenshot("orbit-21-export-reopened");
		ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
		waitFor(ctx, () -> Minecraft.getInstance().getSingleplayerServer() == null, 600);
		ctx.waitTicks(20);
	}

	// ------------------------------------------------------------------ the add-on era map

	/**
	 * A copy of the add-on era "Stellar Orbit" (summit.txt, the old layout) from the release ZIP: the add-on jars
	 * run it when they are loaded, Stellar's own Orbit (old coordinates) when they are not.
	 */
	private static void legacy(ClientGameTestContext ctx, Path saves, boolean compat) {
		//? if <26.3 {
		/*if (true) {
			System.out.println("[ORBIT] SKIP add-on era map: it is a 26.3 world, an older Minecraft can't open it");
			return;
		}
		*///?}
		Path release = Path.of(System.getenv().getOrDefault("STELLAR_ORBIT_RELEASE", System.getProperty("user.home") + "/Downloads/Stellar Orbit - 26.3.zip"));
		if (!Files.isRegularFile(release)) {
			System.out.println("[ORBIT] SKIP add-on era map: no release ZIP at " + release);
			return;
		}
		act(ctx, p -> command(p, "hub"));
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
		waitFor(ctx, () -> Minecraft.getInstance().getSingleplayerServer() == null, 600);
		ctx.waitTicks(20);
		Path dir = saves.resolve("Stellar Orbit Legacy Check");
		try {
			if (Files.exists(dir)) delete(dir);
			try (ZipFile z = new ZipFile(release.toFile())) {
				for (var e : java.util.Collections.list(z.entries())) {
					if (e.isDirectory() || !e.getName().startsWith("saves/Stellar Orbit/")) continue;
					Path out = dir.resolve(e.getName().substring("saves/Stellar Orbit/".length())).normalize();
					if (!out.startsWith(dir)) continue;
					Files.createDirectories(out.getParent());
					try (var in = z.getInputStream(e)) {
						Files.copy(in, out);
					}
				}
			}
		} catch (IOException e) {
			fail("unpack the add-on era map", e.toString());
			return;
		}
		ctx.runOnClient(mc -> mc.createWorldOpenFlows().openWorld(dir.getFileName().toString(), () -> mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen())));
		boolean in = waitFor(ctx, () -> {
			Minecraft mc = Minecraft.getInstance();
			return mc.player != null && mc.level != null && mc.gui.screen() == null && PracticeWorld.inOrbit(mc);
		}, 1600);
		check("the add-on era map opens", in, in);
		if (!in) return;
		ctx.waitTicks(40);
		boolean active = server(ctx, p -> OrbitHub.active(p.level().getServer()));
		check(compat ? "the add-on runs the add-on era map, not Stellar" : "without the add-ons Stellar runs the add-on era map", active != compat, active);
		String kit = server(ctx, p -> {
			command(p, "kit 1");
			return count(p, Items.END_CRYSTAL) + " " + p.entityTags().contains("dojo.kit.1");
		});
		check("add-on era map: kit 1 from its old chest", kit.endsWith(" true") && !kit.startsWith("0 "), kit);
		run(ctx, "kitroom", 6);
		double z = server(ctx, p -> p.getZ());
		check("add-on era map: /kitroom goes to its old gallery", z == -17.5, z);
		run(ctx, "hub", 6);
		run(ctx, "ice", 20);
		boolean boat = server(ctx, p -> p.getVehicle() != null);
		check("add-on era map: /ice", boat, boat);
		run(ctx, "hub", 10);
		clean(ctx);
		ctx.takeScreenshot((compat ? "orbitcompat" : "orbit") + "-30-addon-era-map");
		ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
		waitFor(ctx, () -> Minecraft.getInstance().getSingleplayerServer() == null, 600);
		ctx.waitTicks(20);
		// Back to the hall for the rest.
		ctx.runOnClient(PracticeWorld::open);
		waitFor(ctx, () -> {
			Minecraft mc = Minecraft.getInstance();
			return mc.player != null && mc.level != null && mc.gui.screen() == null && PracticeWorld.inPracticeWorld(mc);
		}, 1600);
		ctx.waitTicks(40);
	}

	// ------------------------------------------------------------------ the hub data and the builder

	/** The hub Practice just built: every chunk (blocks, biomes, chests, signs) matches the bundled data. */
	private static void hubData(ClientGameTestContext ctx) {
		HubData data;
		try {
			data = HubData.bundled();
		} catch (IOException e) {
			fail("read the bundled hub data", e.toString());
			return;
		}
		check("the mod ships the hub data", data != null, data == null ? "missing" : data.chunks.size() + " chunks, " + data.header.get("minecraft").getAsString());
		if (data == null) return;
		// The PLAY wall's map signs (OrbitMaps.hubSigns) and Concourse signs (OrbitConcourse.hall) go up whenever you reach
		// the hub, on top of the data: take them down to compare, then back up with /hub.
		server(ctx, p -> {
			for (int x = -3; x <= 3; x++) for (int y = 68; y <= 69; y++) {
				var pos = new net.minecraft.core.BlockPos(x, y, 12);
				if (p.level().getBlockState(pos).getBlock() instanceof net.minecraft.world.level.block.WallSignBlock)
					p.level().setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
			}
			return null;
		}, 400);
		List<String> diff = server(ctx, p -> HubExport.verify((ServerLevel) p.level(), data, 10), 4000);
		// The MCTiers kit chests are rewritten on the first visit (OrbitHub.updateKits): only their contents may differ.
		var kitChunks = com.stellarclient.practice.dojo.OrbitHub.kitChunks();
		diff = new ArrayList<>(diff);
		diff.removeIf(d -> d.contains("block entities differ") && kitChunks.contains(d.replaceFirst("^chunk (-?\\d+,-?\\d+):.*$", "$1")));
		// 1.21.11 and newer have everything the hub holds; older versions list what they left out, each with the version it needs.
		run(ctx, "hub", 10);
		boolean complete = HubVersions.compare(HubVersions.running(), "1.21.11") >= 0;
		Path dir = ctx.computeOnClient(mc -> mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT));
		List<String> report = readLines(dir.resolve(HubBuilder.REPORT));
		if (complete) {
			check("the built hub is identical to the data, chunk by chunk", diff.isEmpty(), diff.isEmpty() ? data.chunks.size() + " chunks" : diff);
		} else {
			// Leaving newer things out changes chests and signs (block entities); the blocks and biomes must still match.
			// A block the version doesn't have is built as its stand-in (the report says which): a chunk whose first
			// difference is such a block counts as matching (only the first difference of a chunk is listed).
			List<String> standIns = report.stream().filter(l -> l.startsWith("left out: block ")).map(l -> l.substring(16).split(" ")[0]).toList();
			List<String> blocks = diff.stream().filter(d -> !d.contains("block entities differ"))
				.filter(d -> standIns.stream().noneMatch(b -> d.contains("wanted " + b + "[") || d.contains("wanted " + b + ",") || d.contains("wanted " + b + ")"))).toList();
			check("the built hub has the data's blocks and biomes, chunk by chunk", blocks.isEmpty(), blocks.isEmpty() ? data.chunks.size() + " chunks, " + diff.size() + " with changed chests or signs"
				+ (standIns.isEmpty() ? "" : ", stand-ins for " + standIns) : blocks);
		}
		check(complete ? "built for this version with nothing left out" : "built for this version, leaving out only newer things",
			!Files.exists(dir.resolve(HubBuilder.MARKER)) && !report.isEmpty() && report.get(0).contains(HubVersions.running())
			&& (complete ? report.size() == 1 : report.stream().skip(1).allMatch(l -> l.contains("needs ") || l.startsWith("game rule"))), report.size() > 12 ? report.subList(0, 12) + " ..." : report);
		String rules = server(ctx, p -> {
			return p.gameMode.getGameModeForPlayer() + " " + p.level().getServer().getWorldData().getGameType() + " " + (p.level().getOverworldClockTime() % 24000 >= 5000);
		});
		check("the build world became the hub: adventure, noon", rules.startsWith("ADVENTURE ADVENTURE true"), rules);
	}

	/** The kit or supply numbers the hub's build report says this version left out ("kit 26 Spear Mace needs 1.21.11"). */
	private static List<Integer> leftOut(ClientGameTestContext ctx, String what) {
		Path dir = ctx.computeOnClient(mc -> mc.getSingleplayerServer() == null ? null : mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT));
		List<Integer> out = new ArrayList<>();
		if (dir == null) return out;
		for (String line : readLines(dir.resolve(HubBuilder.REPORT))) {
			if (!line.startsWith(what) || !line.contains("needs ")) continue;
			String n = line.substring(what.length()).split(" ", 2)[0];
			if (n.chars().allMatch(Character::isDigit) && !n.isEmpty()) out.add(Integer.parseInt(n));
		}
		return out;
	}

	private static List<String> readLines(Path f) {
		try {
			return Files.readAllLines(f);
		} catch (IOException e) {
			return List.of();
		}
	}

	/**
	 * Pretends to be Minecraft 1.21.10 (no spears yet) and builds a second hub: no spear or Lunge anywhere, Spear
	 * Mace (kit 26) and the Spears supply chest say "Needs 1.21.11+", TNT PvP keeps everything but its spear,
	 * copper (1.21.9) stays. Then checks the filter alone for 1.21: nothing newer than 1.21 is left in any chest.
	 */
	private static void olderVersion(ClientGameTestContext ctx, Path saves) {
		Path dir = saves.resolve("Stellar Orbit Hub 1.21.10 check");
		try {
			if (Files.exists(dir)) delete(dir);
		} catch (IOException e) {
			fail("clear the 1.21.10 check", e.toString());
			return;
		}
		act(ctx, p -> command(p, "hub"));
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
		waitFor(ctx, () -> Minecraft.getInstance().getSingleplayerServer() == null, 600);
		ctx.waitTicks(20);
		HubVersions.pretend = "1.21.10";
		try {
			boolean started = ctx.computeOnClient(mc -> PracticeWorld.build(mc, dir));
			boolean in = started && waitFor(ctx, () -> {
				Minecraft mc = Minecraft.getInstance();
				return mc.player != null && mc.level != null && mc.gui.screen() == null && PracticeWorld.inPracticeWorld(mc);
			}, 12000);
			check("a hub builds for 1.21.10", in, dir.getFileName());
			if (!in) return;
			ctx.waitTicks(40);
			HubData data = HubData.bundled();
			String spears = server(ctx, p -> {
				List<String> found = new ArrayList<>();
				for (var e : data.blockEntities) {
					var a = e.getAsJsonObject().getAsJsonArray("pos");
					BlockPos pos = new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
					if (!(p.level().getBlockEntity(pos) instanceof net.minecraft.world.Container c)) continue;
					for (int i = 0; i < c.getContainerSize(); i++) newer(c.getItem(i), pos.toShortString() + " " + i, found);
				}
				return found.isEmpty() ? "none" : found.toString();
			}, 4000);
			check("1.21.10: no spear and no Lunge in any chest", spears.equals("none"), spears);
			String kits = server(ctx, p -> {
				List<BlockPos> k26 = OrbitHubFilter.station(true, 26), s18 = OrbitHubFilter.station(false, 18), s16 = OrbitHubFilter.station(false, 16);
				boolean kitEmpty = empty(p, k26), supplyEmpty = empty(p, s18);
				String sign = signLine(p, k26.get(0).above(), 2), supplySign = signLine(p, s18.get(0).above(), 3);
				command(p, "kit 26");
				boolean equipped26 = p.entityTags().contains("dojo.kit.26");
				command(p, "kit 32");
				boolean tnt = p.entityTags().contains("dojo.kit.32") && count(p, Items.TNT) > 0 && /*? if >=1.21.11 {*/count(p, Items.NETHERITE_SPEAR) == 0/*?} else {*//*true*//*?}*/;
				boolean copper = false;
				for (BlockPos pos : s16) {
					if (p.level().getBlockEntity(pos) instanceof net.minecraft.world.Container c) {
						for (int i = 0; i < c.getContainerSize(); i++) copper |= c.getItem(i).is(Items.COPPER_SWORD);
					}
				}
				return kitEmpty + " " + sign + " | " + equipped26 + " " + tnt + " | " + supplyEmpty + " " + supplySign + " | " + copper;
			}, 400);
			check("1.21.10: Spear Mace and the Spears chest say Needs 1.21.11+, TNT PvP and copper stay",
				kits.equals("true Needs 1.21.11+ | false true | true Needs 1.21.11+ | true"), kits);
			List<String> report = readLines(dir.resolve(HubBuilder.REPORT));
			check("1.21.10: hub_version.txt names both", report.contains("kit 26 Spear Mace needs 1.21.11") && report.contains("supply 18 Spears needs 1.21.11"),
				report.stream().filter(l -> !l.startsWith("left out")).toList());
			act(ctx, p -> {
				command(p, "hub");
				BlockPos k = OrbitHubFilter.station(true, 26).get(0);
				go(p, k.getX() - 3.5, 65, k.getZ() + 0.5);
				p.setYRot(270);
			});
			look(ctx, 270, 10);
			ctx.waitTicks(30);
			clean(ctx);
			ctx.takeScreenshot("orbit-22-older-version-kit26");
			// The filter alone, for 1.21: nothing newer than 1.21 survives in any chest of the data.
			HubVersions.pretend = "1.21";
			String filtered = server(ctx, p -> {
				List<HubItems.Removed> removed = new ArrayList<>();
				List<String> found = new ArrayList<>();
				for (var e : data.blockEntities) {
					var o = e.getAsJsonObject();
					if (!o.has("items")) continue;
					for (var it : o.getAsJsonArray("items")) {
						var stack = HubItems.read(it.getAsJsonObject().getAsJsonObject("item"), p.level().registryAccess(), "x", removed);
						newer(stack, o.get("pos").toString(), found);
					}
				}
				return found.isEmpty() ? "none, " + removed.size() + " removed" : found.toString();
			}, 400);
			check("1.21: the filter leaves nothing newer than 1.21", filtered.startsWith("none"), filtered);
		} catch (IOException e) {
			fail("older version", e.toString());
		} finally {
			HubVersions.pretend = null;
		}
		ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
		waitFor(ctx, () -> Minecraft.getInstance().getSingleplayerServer() == null, 600);
		ctx.waitTicks(20);
		ctx.runOnClient(PracticeWorld::open);
		waitFor(ctx, () -> {
			Minecraft mc = Minecraft.getInstance();
			return mc.player != null && mc.level != null && mc.gui.screen() == null && PracticeWorld.inPracticeWorld(mc);
		}, 1600);
		ctx.waitTicks(40);
	}

	private static boolean empty(ServerPlayer p, List<BlockPos> chests) {
		for (BlockPos pos : chests) {
			if (!(p.level().getBlockEntity(pos) instanceof net.minecraft.world.Container c) || !c.isEmpty()) return false;
		}
		return true;
	}

	private static String signLine(ServerPlayer p, BlockPos pos, int line) {
		return p.level().getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.SignBlockEntity s
			? com.stellarclient.compat.Signs.lines(com.stellarclient.compat.Signs.get(s, true), false).get(line).getString() : "no sign at " + pos.toShortString();
	}

	/** Adds the stack (and what a shulker box holds) to found when the table says it is newer than the target. */
	private static void newer(ItemStack s, String where, List<String> found) {
		if (s.isEmpty()) return;
		String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
		if (!HubVersions.allowed("item", id)) found.add(where + " " + id);
		for (var e : s.getEnchantments().keySet()) {
			String en = e.unwrapKey().map(k -> k.identifier().toString()).orElse("?");
			if (!HubVersions.allowed("enchantment", en)) found.add(where + " " + id + " " + en);
		}
		var stored = s.get(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS);
		if (stored != null) for (var e : stored.keySet()) {
			String en = e.unwrapKey().map(k -> k.identifier().toString()).orElse("?");
			if (!HubVersions.allowed("enchantment", en)) found.add(where + " book " + en);
		}
		var box = s.get(net.minecraft.core.component.DataComponents.CONTAINER);
		if (box != null) box.nonEmptyItemCopyStream().forEach(x -> newer(x, where + " box", found));
	}

	private static long count(Path dir) {
		if (!Files.isDirectory(dir)) return 0;
		try (var list = Files.list(dir)) {
			return list.count();
		} catch (IOException e) {
			return 0;
		}
	}
}
//?}
