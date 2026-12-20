package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.stellarclient.practice.PracticeWorld;
import com.stellarclient.practice.dojo.OrbitHub;
import com.stellarclient.practice.dojo.OrbitMaps;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * Pictures of the fight maps (OrbitMaps) for STELLAR_GAMETEST_ONLY=orbitmaps: opens Practice (building the hub
 * the first time), travels to each map (building it), checks the arrival, the bot and a reset, and takes
 * pictures from the spawn, the ground and above. STELLAR_MAPS=city,oasis,dojo picks maps; STELLAR_MAPS_REBUILD=1
 * builds them again even when the test world has them. Pictures: maps-&lt;map&gt;-NN-&lt;view&gt;.
 */
final class OrbitMapShots {
	private static final String[] NAMES = {"city", "oasis", "dojo"};
	private static final int[] RADIUS = {64, 72, 60};
	private static int failed;
	private static volatile boolean noSign;

	private OrbitMapShots() {
	}

	static void run(ClientGameTestContext ctx) {
		ctx.getInput().resizeWindow(1280, 720);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.options.renderDistance().set(14);
			mc.resizeGui();
		});
		ctx.runOnClient(PracticeWorld::open);
		boolean in = waitFor(ctx, () -> {
			Minecraft mc = Minecraft.getInstance();
			return mc.player != null && mc.level != null && mc.gui.screen() == null && PracticeWorld.inPracticeWorld(mc);
		}, 12000);
		check("practice opens", in, "");
		if (!in) return;
		ctx.waitTicks(60);
		String only = System.getenv("STELLAR_MAPS");
		boolean again = "1".equals(System.getenv("STELLAR_MAPS_REBUILD"));
		if (only == null || only.isBlank() || only.contains("hub")) {
			// The hub's south wall with the map buttons.
			act(ctx, p -> go(p, 0.5, 65, 6.5, 0, 5));
			ctx.waitTicks(30);
			clean(ctx);
			ctx.takeScreenshot("maps-hub-01-south-wall");
			act(ctx, p -> go(p, 0.5, 66, -11.5, 0, 8));
			ctx.waitTicks(20);
			clean(ctx);
			ctx.takeScreenshot("maps-hub-02-south-wide");
			act(ctx, p -> go(p, -6.5, 66, 0.5, 90, 8));
			ctx.waitTicks(20);
			clean(ctx);
			ctx.takeScreenshot("maps-hub-03-west");
			act(ctx, p -> go(p, 6.5, 66, 0.5, -90, 8));
			ctx.waitTicks(20);
			clean(ctx);
			ctx.takeScreenshot("maps-hub-04-east");
		}
		for (int i = 0; i < NAMES.length; i++) {
			String name = NAMES[i];
			String area = " " + (4 + i);
			if (only != null && !only.isBlank() && !List.of(only.split(",")).contains(name)) continue;
			if (again) OrbitMaps.REBUILD.add(name);
			long start = System.currentTimeMillis();
			if (i == 0) {
				// City by its sign on the hub's PLAY wall (the others by command)
				act(ctx, p -> go(p, 2.0, 65, 7.5, 0, -22));
				ctx.waitTicks(10);
				clean(ctx);
				ctx.takeScreenshot("maps-hub-05-map-signs");
				act(ctx, p -> {
					var pos = com.stellarclient.practice.dojo.OrbitMaps.sign(p.level(), 0);
					if (pos == null) {
						System.out.println("[MAPS] FAIL no City sign on the PLAY wall");
						StringBuilder wall = new StringBuilder();
						for (int y = 64; y <= 70; y++) for (int z = 12; z <= 14; z++)
							wall.append(y).append('/').append(z).append('=').append(p.level().getBlockState(new net.minecraft.core.BlockPos(2, y, z)).getBlock()).append(' ');
						System.out.println("[MAPS] wall at x 2: " + wall);
						noSign = true;
						return;
					} else System.out.println("[MAPS] PASS City sign at " + pos.toShortString());
					p.gameMode.useItemOn(p, p.level(), net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND,
						new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.NORTH, pos, false));
				});
				ctx.waitTicks(5);
				if (noSign) run(ctx, "arena " + name, 5);
			} else run(ctx, "arena " + name, 5);
			boolean arrived = waitFor(ctx, () -> {
				MinecraftServer s = Minecraft.getInstance().getSingleplayerServer();
				return s != null && !OrbitMaps.busy(s) && OrbitHub.state(s).endsWith(area);
			}, 3000);
			check(name + ": built and arrived", arrived, (System.currentTimeMillis() - start) + " ms, state " + state(ctx));
			if (!arrived) continue;
			ctx.waitTicks(80);
			clean(ctx);
			ctx.takeScreenshot("maps-" + name + "-01-spawn");
			String where = server(ctx, p -> p.blockPosition().toShortString() + " " + (p.isCreative() || p.isSpectator() ? "OTHER" : "SURVIVAL"));
			check(name + ": standing at the blue pad in survival", where.endsWith("SURVIVAL"), where);
			run(ctx, "spawnbot", 30);
			clean(ctx);
			ctx.takeScreenshot("maps-" + name + "-02-bot");
			String reset = server(ctx, p -> {
				ServerLevel w = (ServerLevel) p.level();
				var pos = p.blockPosition().below().offset(2, 0, -3);
				var before = w.getBlockState(pos);
				w.destroyBlock(pos, false, p);
				boolean gone = w.getBlockState(pos) != before;
				command(p, "resetarena");
				return gone + " " + (w.getBlockState(pos) == before);
			});
			check(name + ": a broken block comes back with /resetarena", reset.equals("true true"), reset);
			int r = RADIUS[i];
			int cx = 768 + 1536 * (4 + i), cz = 768;
			// Fly around as a spectator for the pictures.
			act(ctx, p -> p.setGameMode(GameType.SPECTATOR));
			view(ctx, name, "03-behind-spawn", cx + 0.5, 70, cz + 24.5, 180, 12);
			view(ctx, name, "04-overview-south", cx + 0.5, 128, cz + r + 34, 180, 42);
			view(ctx, name, "05-overview-corner", cx + r + 26, 118, cz + r + 26, 135, 36);
			view(ctx, name, "06-overview-north", cx + 0.5, 128, cz - r - 34, 0, 42);
			view(ctx, name, "07-top-down", cx + 0.5, 215, cz + 0.5, 0, 90);
			view(ctx, name, "08-ground-east", cx + r * 0.6, -1, cz + 0.5, 90, 4);
			view(ctx, name, "09-ground-west", cx - r * 0.6, -1, cz + 0.5, -90, 4);
			view(ctx, name, "10-ground-ne", cx + r * 0.45, -1, cz - r * 0.45, 135, 2);
			view(ctx, name, "11-ground-sw", cx - r * 0.45, -1, cz + r * 0.45, -45, 2);
			if (i == 0) view(ctx, name, "13-station-hall", cx - 48.5, 65, cz - 2.5, -90, 6);
			view(ctx, name, "12-high-east", cx + r * 0.3, 92, cz + r * 0.3, 135, 25);
			run(ctx, "hub", 20);
		}
		System.out.println("[MAPS] DONE, " + failed + " failed");
		run(ctx, "hub", 10);
		ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
		waitFor(ctx, () -> Minecraft.getInstance().getSingleplayerServer() == null, 600);
		ctx.waitTicks(20);
	}

	private static void view(ClientGameTestContext ctx, String map, String what, double x, double y, double z, float yaw, float pitch) {
		act(ctx, p -> {
			if (y >= 0) { go(p, x, y, z, yaw, pitch); return; }
			// on the ground: the surface there, stepping toward the centre while it's a roof
			ServerLevel w = (ServerLevel) p.level();
			double cx = 768 + 1536 * Math.round((x - 768) / 1536), cz = 768, gx = x, gz = z;
			int top = 0;
			for (int step = 0; step < 40; step++) {
				w.getChunk((int) Math.floor(gx) >> 4, (int) Math.floor(gz) >> 4);
				top = w.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(gx), (int) Math.floor(gz));
				if (top <= 72) break;
				double d = Math.hypot(cx - gx, cz - gz);
				gx += (cx - gx) / d * 2; gz += (cz - gz) / d * 2;
			}
			go(p, gx, top + 0.1, gz, yaw, pitch);
		});
		ctx.runOnClient(mc -> {
			mc.player.setYRot(yaw);
			mc.player.setXRot(pitch);
			mc.player.setYHeadRot(yaw);
		});
		ctx.waitTicks(70);
		clean(ctx);
		ctx.takeScreenshot("maps-" + map + "-" + what);
	}

	private static void check(String name, boolean ok, String detail) {
		System.out.println("[MAPS] " + (ok ? "PASS " : "FAIL ") + name + ": " + detail);
		if (!ok) failed++;
	}

	private static boolean waitFor(ClientGameTestContext ctx, BooleanSupplier condition, int tries) {
		for (int i = 0; i < tries; i++) {
			if (ctx.computeOnClient(mc -> condition.getAsBoolean())) return true;
			ctx.waitTick();
		}
		return false;
	}

	private static <T> T server(ClientGameTestContext ctx, Function<ServerPlayer, T> f) {
		MinecraftServer server = ctx.computeOnClient(mc -> mc.getSingleplayerServer());
		UUID id = ctx.computeOnClient(mc -> mc.player.getUUID());
		CompletableFuture<T> done = server.submit(() -> f.apply(server.getPlayerList().getPlayer(id)));
		for (int i = 0; i < 400 && !done.isDone(); i++) ctx.waitTick();
		return done.join();
	}

	private static void act(ClientGameTestContext ctx, java.util.function.Consumer<ServerPlayer> f) {
		server(ctx, p -> {
			f.accept(p);
			return null;
		});
	}

	private static String state(ClientGameTestContext ctx) {
		return server(ctx, p -> OrbitHub.state(p.level().getServer()));
	}

	private static void command(ServerPlayer p, String cmd) {
		p.level().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack(), cmd);
	}

	private static void run(ClientGameTestContext ctx, String cmd, int ticks) {
		act(ctx, p -> command(p, cmd));
		ctx.waitTicks(ticks);
	}

	private static void go(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
		ServerLevel w = (ServerLevel) p.level();
		w.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
		p.teleportTo(w, x, y, z, Set.of(), yaw, pitch, true);
		p.resetFallDistance();
	}

	private static void clean(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		ctx.waitTicks(2);
	}
}
//?}
