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
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.ButtonBlock;

/**
 * The Concourse and the themed courses for STELLAR_GAMETEST_ONLY=orbitcourses: the Hall's Concourse sign, the
 * Concourse (built on first visit) with pictures and a station press, then each course: built and started, a
 * checkpoint, a fall back to it, the launch pads, the finish and the best time, and pictures from the start, the
 * air and the ground. STELLAR_COURSES=concourse,starfall,space,rooftops,ancient,sakura,summit picks; pictures are
 * courses-&lt;name&gt;-NN-&lt;view&gt;.
 */
final class OrbitCourseShots {
	private static int failed;

	private OrbitCourseShots() {
	}

	static void run(ClientGameTestContext ctx) {
		ctx.getInput().resizeWindow(1280, 720);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.options.renderDistance().set(16);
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
		String only = System.getenv("STELLAR_COURSES");
		List<String> pick = only == null || only.isBlank() ? null : List.of(only.split(","));
		if (pick == null || pick.contains("concourse")) concourse(ctx);
		for (String id : OrbitHub.courses()) {
			if (pick != null && !pick.contains(id)) continue;
			course(ctx, id);
		}
		System.out.println("[COURSES] DONE, " + failed + " failed");
		run(ctx, "hub", 10);
		ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
		waitFor(ctx, () -> Minecraft.getInstance().getSingleplayerServer() == null, 600);
		ctx.waitTicks(20);
	}

	private static void concourse(ClientGameTestContext ctx) {
		double[] cc = OrbitHub.concourse();
		double cx = cc[0], cz = cc[1];
		// The Hall's PLAY wall with the Concourse signs
		act(ctx, p -> go(p, -0.5, 65, 7.5, 0, -18));
		ctx.waitTicks(30);
		clean(ctx);
		ctx.takeScreenshot("courses-concourse-00-hall-signs");
		long start = System.currentTimeMillis();
		act(ctx, p -> {
			var pos = new BlockPos(0, 68, 12);
			System.out.println("[COURSES] hall sign block: " + p.level().getBlockState(pos).getBlock());
			p.gameMode.useItemOn(p, p.level(), net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND,
				new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.NORTH, pos, false));
		});
		boolean arrived = waitFor(ctx, () -> {
			MinecraftServer s = Minecraft.getInstance().getSingleplayerServer();
			var pl = Minecraft.getInstance().player;
			return s != null && !OrbitMaps.busy(s) && pl != null && Math.abs(pl.getX() - cc[2]) < 1.5 && Math.abs(pl.getZ() - cc[4]) < 1.5;
		}, 4000);
		check("concourse: the Hall sign builds it and takes you there", arrived, (System.currentTimeMillis() - start) + " ms, at " + where(ctx));
		if (!arrived) return;
		ctx.waitTicks(80);
		clean(ctx);
		ctx.takeScreenshot("courses-concourse-01-arrival");
		// a station: the Starfall Classic button starts that course
		String pressed = server(ctx, p -> {
			BlockPos b = OrbitHub.station("parkour classic");
			var w = (ServerLevel) p.level();
			var st = w.getBlockState(b);
			if (!(st.getBlock() instanceof ButtonBlock)) return "no button at " + b.toShortString() + ": " + st;
			w.setBlock(b, st.setValue(ButtonBlock.POWERED, true), 3);
			return "ok";
		});
		ctx.waitTicks(10);
		String state = state(ctx);
		check("concourse: a station button starts its course", pressed.equals("ok") && state.startsWith("2 "), pressed + ", state " + state);
		run(ctx, "concourse", 30);
		// a station sign works the same
		server(ctx, p -> {
			BlockPos b = OrbitHub.station("ice").above();
			p.gameMode.useItemOn(p, p.level(), net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND,
				new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(b), net.minecraft.core.Direction.SOUTH, b, false));
			return null;
		});
		ctx.waitTicks(10);
		state = state(ctx);
		check("concourse: a station sign starts its course", state.startsWith("1 "), state);
		run(ctx, "concourse", 30);
		// the portal back to the Hall
		act(ctx, p -> go(p, cx - 51.5, 66, cz + 0.5, 90, 0));
		ctx.waitTicks(10);
		String back = where(ctx);
		String near = server(ctx, p -> Math.abs(p.getX()) < 20 && Math.abs(p.getZ()) < 20 ? "yes" : "no");
		check("concourse: the portal goes back to the Hall", near.equals("yes"), back);
		run(ctx, "concourse", 30);
		// builder mode: the Concourse's bounds stand aside for the pictures from outside
		run(ctx, "builder on", 5);
		act(ctx, p -> p.setGameMode(GameType.SPECTATOR));
		view(ctx, "concourse", "02-plaza", cx + 0.5, 66, cz + 13.5, 180, 4);
		view(ctx, "concourse", "03-north-arenas", cx + 0.5, 66, cz - 40.5, 180, 2);
		view(ctx, "concourse", "04-east-drills", cx + 40.5, 66, cz + 0.5, -90, 2);
		view(ctx, "concourse", "05-south-courses", cx + 0.5, 66, cz + 40.5, 0, 2);
		view(ctx, "concourse", "06-west-tools", cx - 40.5, 66, cz + 0.5, 90, 2);
		view(ctx, "concourse", "07-bays-close", cx + 0.5, 66.5, cz - 46.5, 180, 4);
		view(ctx, "concourse", "08-overview-south", cx + 0.5, 112, cz + 100, 180, 28);
		view(ctx, "concourse", "09-overview-corner", cx + 78, 104, cz + 78, 135, 26);
		view(ctx, "concourse", "10-top-down", cx + 0.5, 190, cz + 0.5, 0, 90);
		view(ctx, "concourse", "11-garden", cx + 22, 67, cz - 22, 135, 6);
		view(ctx, "concourse", "12-underside", cx + 90, 30, cz + 0.5, 90, -8);
		view(ctx, "concourse", "13-fountain-up", cx + 9.5, 65.5, cz + 0.5, 90, -30);
		run(ctx, "builder off", 10);
		run(ctx, "hub", 20);
	}

	private static void course(ClientGameTestContext ctx, String id) {
		int[] info = OrbitHub.courseInfo(id);
		int[][] pts = OrbitHub.coursePoints(id);
		boolean boat = info[3] == 1;
		long start = System.currentTimeMillis();
		run(ctx, "course " + id, 5);
		boolean arrived = waitFor(ctx, () -> {
			MinecraftServer s = Minecraft.getInstance().getSingleplayerServer();
			return s != null && !OrbitMaps.busy(s) && id.equals(OrbitHub.course(s));
		}, 5000);
		check(id + ": built and started", arrived, (System.currentTimeMillis() - start) + " ms, state " + state(ctx) + ", at " + where(ctx));
		if (!arrived) return;
		ctx.waitTicks(80);
		clean(ctx);
		ctx.takeScreenshot("courses-" + id + "-01-start");
		String at = server(ctx, p -> {
			int[] q = pts[0];
			return (Math.abs(p.getX() - q[0] - .5) < 1 && Math.abs(p.getZ() - q[2] - .5) < 1 && Math.abs(p.getY() - q[1]) < 1.2) + " "
				+ (boat == (p.getVehicle() != null)) + " " + p.blockPosition().toShortString();
		});
		check(id + ": at the start" + (boat ? " in a boat" : ""), at.startsWith("true true"), at + " vs " + pts[0][0] + "," + pts[0][1] + "," + pts[0][2]);
		// first checkpoint or gate
		reach(ctx, pts[1], boat);
		ctx.waitTicks(5);
		String st = state(ctx);
		check(id + ": checkpoint 1 counts", st.startsWith("3 1 "), st);
		// a fall puts you back there
		if (!boat) {
			act(ctx, p -> go(p, p.getX(), pts[1][4] - 2, p.getZ(), p.getYRot(), 0));
			ctx.waitTicks(4);
			String back = server(ctx, p -> (Math.abs(p.getX() - pts[1][0] - .5) < 1 && Math.abs(p.getZ() - pts[1][2] - .5) < 1) + " " + p.blockPosition().toShortString());
			check(id + ": a fall goes back to the checkpoint", back.startsWith("true"), back);
		}
		// launch pads: stand on one and see where you land
		int[][] lifts = OrbitHub.courseLifts(id);
		for (int[] l : lifts) {
			act(ctx, p -> go(p, l[0] + .5, l[1] + 1, l[2] + .5, 0, 0));
			StringBuilder path = new StringBuilder();
			for (int k = 0; k < 12; k++) {
				ctx.waitTicks(5);
				String spot = server(ctx, p -> p.blockPosition().toShortString());
				path.append(spot).append(" / ");
			}
			System.out.println("[COURSES] " + id + " lift path: " + path);
			String landed = server(ctx, p -> p.onGround() + " " + p.blockPosition().toShortString() + " v " + String.format(java.util.Locale.ROOT, "%.2f", p.getDeltaMovement().y));
			int[] land = null;
			for (int[] q : pts) if (q[1] > l[1] + 2 && (land == null || Math.hypot(q[0] - l[0], q[2] - l[2]) < Math.hypot(land[0] - l[0], land[2] - l[2]))) land = q;
			System.out.println("[COURSES] " + id + " lift at " + l[0] + "," + l[1] + "," + l[2] + " -> " + landed + " (landing " + (land == null ? "?" : land[0] + "," + land[1] + "," + land[2]) + ")");
			int[] ln = land;
			String ok = server(ctx, p -> ln != null && Math.abs(p.getX() - ln[0] - .5) < 2.5 && Math.abs(p.getZ() - ln[2] - .5) < 2.5 && Math.abs(p.getY() - ln[1]) < .6 ? "yes" : "no");
			check(id + ": a launch pad lands on its platform", ok.equals("yes"), landed);
		}
		// every remaining checkpoint in order, then the finish
		for (int i = 2; i < pts.length; i++) {
			reach(ctx, pts[i], boat);
			ctx.waitTicks(boat ? 2 : 4);
		}
		ctx.waitTicks(10);
		st = state(ctx);
		int best = server(ctx, p -> OrbitHub.courseBest(p.level().getServer(), id));
		check(id + ": finish and best time saved", st.split(" ").length > 4 && st.split(" ")[4].equals("true") && best > 0, st + ", best " + best);
		// pictures: the start from the player's eyes, then overviews and the ground
		run(ctx, "retry", 60);
		clean(ctx);
		ctx.takeScreenshot("courses-" + id + "-02-retry");
		int cx = info[0], cz = info[1], r = info[2];
		int top = 0;
		for (int[] q : pts) top = Math.max(top, q[1]);
		if (id.equals("ancient")) top += 60; // the hill over the cavern
		run(ctx, "builder on", 5);
		act(ctx, p -> p.setGameMode(GameType.SPECTATOR));
		int[] mid = pts[pts.length / 2], end = pts[pts.length - 1];
		view(ctx, id, "03-overview-south", cx + 0.5, top + 30, cz + r + 40, 180, 28);
		view(ctx, id, "04-overview-corner", cx + r + 30, top + 26, cz + r + 30, 135, 26);
		view(ctx, id, "05-overview-north", cx + 0.5, top + 30, cz - r - 40, 0, 28);
		view(ctx, id, "06-top-down", cx + 0.5, top + 90, cz + 0.5, 0, 90);
		view(ctx, id, "07-mid", mid[0] + .5, mid[1] + 1.2, mid[2] + .5, mid[3], 12);
		view(ctx, id, "08-finish", end[0] + .5, end[1] + 1.2, end[2] + .5, end[3] + 180, 15);
		int[] early = pts[Math.min(1, pts.length - 1)];
		view(ctx, id, "09-early", early[0] + .5, early[1] + 1.2, early[2] + .5, early[3], 10);
		view(ctx, id, "10-low-side", cx + r * 0.9, Math.max(pts[0][1] - 4, 50), cz + 0.5, 90, -12);
		view(ctx, id, "11-side-close", cx + 0.5, mid[1] + 6, cz + r + 8, 180, 8);
		run(ctx, "builder off", 10);
		run(ctx, "hub", 20);
	}

	/** On a checkpoint: standing on it (parkour), or the boat moved onto the gate (a race). */
	private static void reach(ClientGameTestContext ctx, int[] q, boolean boat) {
		act(ctx, p -> {
			ServerLevel w = (ServerLevel) p.level();
			w.getChunk(q[0] >> 4, q[2] >> 4);
			if (boat && p.getVehicle() != null) {
				var v = p.getVehicle();
				v.teleportTo(w, q[0] + .5, q[1] + .04, q[2] + .5, Set.of(), q[3], 0, true);
			} else go(p, q[0] + .5, q[1], q[2] + .5, q[3], 0);
		});
	}

	private static void view(ClientGameTestContext ctx, String map, String what, double x, double y, double z, float yaw, float pitch) {
		act(ctx, p -> go(p, x, y, z, yaw, pitch));
		ctx.runOnClient(mc -> {
			mc.player.setYRot(yaw);
			mc.player.setXRot(pitch);
			mc.player.setYHeadRot(yaw);
		});
		ctx.waitTicks(70);
		clean(ctx);
		ctx.takeScreenshot("courses-" + map + "-" + what);
	}

	private static void check(String name, boolean ok, String detail) {
		System.out.println("[COURSES] " + (ok ? "PASS " : "FAIL ") + name + ": " + detail);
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

	private static String where(ClientGameTestContext ctx) {
		return server(ctx, p -> p.blockPosition().toShortString());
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
