package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.stellarclient.connection.ServerVersionScreen;
import com.stellarclient.connection.ServerVersions;
import com.stellarclient.module.Modules;
import com.stellarclient.practice.PracticeWorld;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

/**
 * Server Version for STELLAR_GAMETEST_ONLY=versions. Runs either way:
 * <ul>
 * <li>with ViaFabricPlus (pass its jar with JAVA_TOOL_OPTIONS="-Dfabric.addMods=&lt;folder&gt;"; the run folder's
 *   mods aren't picked up): the version list, the Version buttons (and ViaFabricPlus's own hidden), a server's
 *   choice saved in servers.dat, and joins to two small fake servers on this PC that record the protocol number
 *   the game says hello with: a forced version, Auto from the server list ping, and the default. Then the
 *   Stellar menu, the practice world and the HUD with ViaFabricPlus loaded;</li>
 * <li>without it: no Version buttons, the picker says where to get ViaFabricPlus, and joining still works.</li>
 * </ul>
 * Screenshots: versions-*. Every check prints "[VERSIONS] PASS" or "FAIL".
 */
final class VersionsTests {
	private static final List<String> FAILED = new ArrayList<>();
	private static final List<String> EXPECTED = List.of("Auto", "26.3", "26.2", "26.1-26.1.2", "1.21.11", "1.21.9-1.21.10",
		"1.21.7-1.21.8", "1.21.6", "1.21.5", "1.21.4", "1.21.2-1.21.3", "1.21-1.21.1");

	private VersionsTests() {
	}

	static void run(ClientGameTestContext ctx) {
		boolean vfp = ServerVersions.installed();
		System.out.println("[VERSIONS] ViaFabricPlus loaded: " + vfp);
		// 1.21.4 (769) answers the ping; the other one reports 1.21.5 but is forced to it anyway.
		try (FakeServer auto = new FakeServer("1.21.4", 769); FakeServer forced = new FakeServer("1.21.5", 770)) {
			if (vfp) withVia(ctx, auto, forced);
			else withoutVia(ctx, auto);
		} catch (IOException e) {
			fail("fake servers", e.toString());
		}
		section("stellar works", () -> stellarWorks(ctx, vfp ? "versions" : "versions-novia"));
		System.out.println("[VERSIONS] DONE, " + FAILED.size() + " failed: " + FAILED);
		if (!FAILED.isEmpty()) throw new AssertionError("Server version failures: " + FAILED);
	}

	// ------------------------------------------------------------------ with ViaFabricPlus

	private static void withVia(ClientGameTestContext ctx, FakeServer auto, FakeServer forced) {
		section("list", () -> {
			boolean ready = waitFor(ctx, ServerVersions::available, 400);
			check("ViaFabricPlus's API answers", ready, ServerVersions.unavailableReason());
			List<String> choices = ctx.computeOnClient(mc -> ServerVersions.choices());
			check("the picker lists Auto and 1.21 to " + SharedConstants.getCurrentVersion().name(), choices.equals(EXPECTED), choices);
			check("the default starts on Auto", ServerVersions.AUTO.equals(ctx.computeOnClient(mc -> ServerVersions.defaultChoice())),
				ctx.computeOnClient(mc -> ServerVersions.defaultChoice()));
		});

		String autoIp = "127.0.0.1:" + auto.port();
		String forcedIp = "127.0.0.1:" + forced.port();
		section("saved per server", () -> {
			ctx.runOnClient(mc -> {
				ServerList list = new ServerList(mc);
				list.load();
				while (list.size() > 0) list.remove(list.get(0));
				ServerData a = new ServerData("Auto test server", autoIp, ServerData.Type.OTHER);
				ServerData f = new ServerData("Forced test server", forcedIp, ServerData.Type.OTHER);
				ServerVersions.setChoice(f, "1.21.5");
				list.add(a, false);
				list.add(f, false);
				list.save();
			});
			List<String> saved = ctx.computeOnClient(mc -> {
				ServerList list = new ServerList(mc);
				list.load();
				List<String> out = new ArrayList<>();
				for (int i = 0; i < list.size(); i++) out.add(list.get(i).name + "=" + ServerVersions.choiceFor(list.get(i)));
				return out;
			});
			check("a server's version is kept in servers.dat", saved.equals(List.of("Auto test server=Auto", "Forced test server=1.21.5")), saved);
		});

		section("multiplayer screen", () -> {
			ctx.setScreen(() -> new JoinMultiplayerScreen(new TitleScreen()));
			boolean pinged = waitFor(ctx, () -> {
				if (!(Minecraft.getInstance().gui.screen() instanceof JoinMultiplayerScreen s)) return false;
				ServerList l = s.getServers();
				return l.size() == 2 && l.get(0).state() == ServerData.State.SUCCESSFUL && l.get(1).state() == ServerData.State.SUCCESSFUL;
			}, 600);
			check("both test servers answer the ping (Auto's 1.21.4 isn't called incompatible)", pinged,
				ctx.computeOnClient(mc -> mc.gui.screen() instanceof JoinMultiplayerScreen s ? s.getServers().get(0).state() + "/" + s.getServers().get(1).state() : "no screen"));
			List<String> labels = ctx.computeOnClient(mc -> {
				List<String> out = new ArrayList<>();
				if (mc.gui.screen() instanceof JoinMultiplayerScreen s) for (int i = 0; i < s.getServers().size(); i++) out.add(ServerVersions.rowLabel(s.getServers().get(i)));
				return out;
			});
			check("the rows show the version Stellar joins with", labels.equals(List.of("Auto · 1.21.4", "1.21.5")), labels);
			List<String> buttons = ctx.computeOnClient(mc -> buttonTexts(mc.gui.screen()));
			check("the multiplayer screen has Stellar's Version button", buttons.contains("Version: Auto"), buttons);
			check("ViaFabricPlus's own button is hidden", buttons.stream().noneMatch(b -> b.contains("ViaFabricPlus")), buttons);
			ctx.waitTicks(10);
			ctx.takeScreenshot("versions-01-multiplayer");
		});

		section("edit server", () -> {
			ctx.setScreen(() -> {
				JoinMultiplayerScreen parent = new JoinMultiplayerScreen(new TitleScreen());
				ServerData copy = new ServerData("Forced test server", forcedIp, ServerData.Type.OTHER);
				ServerVersions.setChoice(copy, "1.21.5");
				//? if >=1.21.9 {
				return new ManageServerScreen(parent, Component.translatable("manageServer.edit.title"), b -> {
				}, copy);
				//?} else {
				/*return new ManageServerScreen(parent, b -> {
				}, copy);
				*///?}
			});
			ctx.waitTicks(5);
			List<String> buttons = ctx.computeOnClient(mc -> buttonTexts(mc.gui.screen()));
			check("Edit Server has the Server Version button", buttons.contains("Server Version: 1.21.5"), buttons);
			check("Edit Server has one version button (ViaFabricPlus's is hidden)", buttons.stream().filter(b -> b.toLowerCase().contains("version")).count() == 1, buttons);
			ctx.takeScreenshot("versions-02-edit-server");
		});

		section("picker", () -> {
			ServerData copy = ctx.computeOnClient(mc -> {
				ServerData d = new ServerData("Forced test server", forcedIp, ServerData.Type.OTHER);
				ServerVersions.setChoice(d, "1.21.5");
				return d;
			});
			ctx.setScreen(() -> new ServerVersionScreen(new TitleScreen(), copy));
			ctx.waitTicks(10);
			ctx.takeScreenshot("versions-03-picker-server");
			List<String> listed = ctx.computeOnClient(mc -> ((ServerVersionScreen) mc.gui.screen()).testChoices());
			check("the picker shows every version", listed.equals(EXPECTED), listed);
			ctx.runOnClient(mc -> ((ServerVersionScreen) mc.gui.screen()).testPick("1.21.6"));
			check("picking sets the server's version", "1.21.6".equals(ctx.computeOnClient(mc -> ServerVersions.choiceFor(copy))), ServerVersions.choiceFor(copy));
			ctx.runOnClient(mc -> ServerVersions.setChoice(copy, ServerVersions.AUTO));
			check("Auto clears it", ServerVersions.AUTO.equals(ctx.computeOnClient(mc -> ServerVersions.choiceFor(copy))), ServerVersions.choiceFor(copy));
			ctx.setScreen(() -> new ServerVersionScreen(new TitleScreen(), null));
			ctx.waitTicks(10);
			ctx.takeScreenshot("versions-04-picker-default");
		});

		section("join forced", () -> {
			forced.logins.clear();
			join(ctx, 1);
			boolean hello = waitFor(ctx, () -> !forced.logins.isEmpty(), 600);
			check("a server set to 1.21.5 is joined as 1.21.5 (protocol 770)", hello && forced.logins.get(0) == 770, forced.logins);
			leave(ctx);
			check("ViaFabricPlus goes back to the default afterwards", ServerVersions.AUTO.equals(ctx.computeOnClient(mc -> ServerVersions.targetName())),
				ctx.computeOnClient(mc -> ServerVersions.targetName()));
		});

		section("join auto", () -> {
			auto.logins.clear();
			join(ctx, 0);
			boolean hello = waitFor(ctx, () -> !auto.logins.isEmpty(), 600);
			check("Auto joins the 1.21.4 server as 1.21.4 (protocol 769)", hello && auto.logins.get(0) == 769, auto.logins);
			leave(ctx);
		});

		section("join with the default", () -> {
			ctx.runOnClient(mc -> ServerVersions.setDefaultChoice("1.21.6"));
			check("the default is handed to ViaFabricPlus", "1.21.6".equals(ctx.computeOnClient(mc -> ServerVersions.targetName())),
				ctx.computeOnClient(mc -> ServerVersions.targetName()));
			auto.logins.clear();
			ctx.runOnClient(mc -> ConnectScreen.startConnecting(new JoinMultiplayerScreen(new TitleScreen()), mc, ServerAddress.parseString(autoIp),
				new ServerData("Direct", autoIp, ServerData.Type.OTHER), false, null));
			boolean hello = waitFor(ctx, () -> !auto.logins.isEmpty(), 600);
			check("a server on Auto uses a default of 1.21.6 (protocol 771)", hello && auto.logins.get(0) == 771, auto.logins);
			leave(ctx);
			ctx.runOnClient(mc -> ServerVersions.setDefaultChoice(ServerVersions.AUTO));
			check("the default goes back to Auto", ServerVersions.AUTO.equals(ctx.computeOnClient(mc -> ServerVersions.targetName())),
				ctx.computeOnClient(mc -> ServerVersions.targetName()));
			check("the Stellar setting saved Auto", ServerVersions.AUTO.equals(Modules.SERVER_VERSION.version.get()), Modules.SERVER_VERSION.version.get());
		});
	}

	// ------------------------------------------------------------------ without ViaFabricPlus

	private static void withoutVia(ClientGameTestContext ctx, FakeServer server) {
		section("without ViaFabricPlus", () -> {
			check("the picker is off", !ServerVersions.available() && ServerVersions.versions().isEmpty(), ServerVersions.choices());
			check("it says where ViaFabricPlus comes from", String.valueOf(ServerVersions.unavailableReason()).contains("Stellar Launcher"), ServerVersions.unavailableReason());
			String ip = "127.0.0.1:" + server.port();
			ctx.runOnClient(mc -> {
				ServerList list = new ServerList(mc);
				list.load();
				while (list.size() > 0) list.remove(list.get(0));
				list.add(new ServerData("Test server", ip, ServerData.Type.OTHER), false);
				list.save();
			});
			ctx.setScreen(() -> new JoinMultiplayerScreen(new TitleScreen()));
			waitFor(ctx, () -> Minecraft.getInstance().gui.screen() instanceof JoinMultiplayerScreen s && s.getServers().size() == 1
				&& s.getServers().get(0).state() != ServerData.State.PINGING && s.getServers().get(0).state() != ServerData.State.INITIAL, 400);
			List<String> buttons = ctx.computeOnClient(mc -> buttonTexts(mc.gui.screen()));
			check("no Version button on the multiplayer screen", buttons.stream().noneMatch(b -> b.startsWith("Version")), buttons);
			check("no row tags", ctx.computeOnClient(mc -> mc.gui.screen() instanceof JoinMultiplayerScreen s ? ServerVersions.rowLabel(s.getServers().get(0)) : "?") == null, "rowLabel");
			ctx.waitTicks(10);
			ctx.takeScreenshot("versions-novia-01-multiplayer");
			ctx.setScreen(() -> Modules.SERVER_VERSION.screen(new TitleScreen()));
			ctx.waitTicks(10);
			ctx.takeScreenshot("versions-novia-02-picker");
			ctx.runOnClient(mc -> ((ServerVersionScreen) mc.gui.screen()).testPick("1.21.4"));
			check("picking does nothing without ViaFabricPlus", ServerVersions.AUTO.equals(Modules.SERVER_VERSION.version.get()), Modules.SERVER_VERSION.version.get());
			server.logins.clear();
			join(ctx, 0);
			boolean hello = waitFor(ctx, () -> !server.logins.isEmpty(), 600);
			int own = SharedConstants.getProtocolVersion();
			check("joining still works, with the game's own version", hello && server.logins.get(0) == own, server.logins + " (own " + own + ")");
			leave(ctx);
		});
	}

	// ------------------------------------------------------------------ Stellar with or without it

	private static void stellarWorks(ClientGameTestContext ctx, String tag) {
		ctx.setScreen(() -> new com.stellarclient.gui.StellarMenuScreen(null));
		ctx.waitTicks(20);
		ctx.takeScreenshot(tag + "-05-menu");
		check("the Stellar menu opens", ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.gui.StellarMenuScreen), "menu");
		// Typing on the grid searches: the Server Version card.
		ctx.getInput().typeChars("server version");
		ctx.waitTicks(20);
		ctx.takeScreenshot(tag + "-05b-menu-search");
		ctx.setScreen(() -> new TitleScreen());
		ctx.runOnClient(PracticeWorld::open);
		boolean in = waitFor(ctx, () -> {
			Minecraft mc = Minecraft.getInstance();
			return mc.player != null && mc.level != null && mc.gui.screen() == null && PracticeWorld.inPracticeWorld(mc);
		}, 1600);
		check("the practice world opens", in, in);
		if (!in) return;
		ctx.waitTicks(60);
		ctx.takeScreenshot(tag + "-06-practice-hud");
		ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
		waitFor(ctx, () -> Minecraft.getInstance().getSingleplayerServer() == null, 600);
		ctx.waitTicks(20);
	}

	// ------------------------------------------------------------------ helpers

	/** Joins row i of a fresh multiplayer screen, after its ping. */
	private static void join(ClientGameTestContext ctx, int row) {
		ctx.setScreen(() -> new JoinMultiplayerScreen(new TitleScreen()));
		waitFor(ctx, () -> Minecraft.getInstance().gui.screen() instanceof JoinMultiplayerScreen s && s.getServers().size() > row
			&& s.getServers().get(row).state() != ServerData.State.PINGING && s.getServers().get(row).state() != ServerData.State.INITIAL, 400);
		ctx.runOnClient(mc -> {
			JoinMultiplayerScreen s = (JoinMultiplayerScreen) mc.gui.screen();
			ServerData d = s.getServers().get(row);
			ConnectScreen.startConnecting(s, mc, ServerAddress.parseString(d.ip), d, false, null);
		});
	}

	/** Waits for the fake server to drop the connection (or gives up), then goes back to the title screen. */
	private static void leave(ClientGameTestContext ctx) {
		waitFor(ctx, () -> !(Minecraft.getInstance().gui.screen() instanceof ConnectScreen) && Minecraft.getInstance().getConnection() == null, 400);
		ctx.waitTicks(5);
		ctx.setScreen(() -> new TitleScreen());
		ctx.waitTicks(5);
	}

	private static List<String> buttonTexts(Screen s) {
		List<String> out = new ArrayList<>();
		if (s == null) return out;
		for (AbstractWidget w : Screens.getWidgets(s)) out.add(w.getMessage().getString());
		return out;
	}

	private static void section(String name, Runnable body) {
		System.out.println("[VERSIONS] ===== " + name);
		try {
			body.run();
		} catch (Throwable t) {
			fail(name + " (section aborted)", t.toString());
			t.printStackTrace();
		}
	}

	private static void check(String name, boolean ok, Object detail) {
		if (ok) System.out.println("[VERSIONS] PASS " + name + ": " + detail);
		else fail(name, String.valueOf(detail));
	}

	private static void fail(String name, String detail) {
		System.out.println("[VERSIONS] FAIL " + name + ": " + detail);
		FAILED.add(name);
	}

	private static boolean waitFor(ClientGameTestContext ctx, BooleanSupplier condition, int tries) {
		for (int i = 0; i < tries; i++) {
			if (ctx.computeOnClient(mc -> condition.getAsBoolean())) return true;
			ctx.waitTick();
		}
		return false;
	}

	/**
	 * A tiny Minecraft server on 127.0.0.1 that answers the server list ping as a given version and records the
	 * protocol number of every login handshake, then hangs up. Enough to see which version the game joins with.
	 */
	static final class FakeServer implements AutoCloseable {
		final List<Integer> logins = new CopyOnWriteArrayList<>();
		private final ServerSocket socket;
		private final String versionName;
		private final int protocol;

		FakeServer(String versionName, int protocol) throws IOException {
			this.versionName = versionName;
			this.protocol = protocol;
			socket = new ServerSocket(0, 16, InetAddress.getLoopbackAddress());
			Thread t = new Thread(this::accept, "stellar-test-server-" + versionName);
			t.setDaemon(true);
			t.start();
		}

		int port() {
			return socket.getLocalPort();
		}

		private void accept() {
			while (!socket.isClosed()) {
				try {
					Socket s = socket.accept();
					Thread t = new Thread(() -> serve(s), "stellar-test-conn");
					t.setDaemon(true);
					t.start();
				} catch (IOException e) {
					return;
				}
			}
		}

		private void serve(Socket s) {
			try (s) {
				s.setSoTimeout(15000);
				DataInputStream in = new DataInputStream(s.getInputStream());
				OutputStream out = s.getOutputStream();
				byte[] hello = packet(in);
				int[] at = {0};
				if (varInt(hello, at) != 0) return;
				int proto = varInt(hello, at);
				int len = varInt(hello, at);
				at[0] += len + 2; // address and port
				int intent = varInt(hello, at);
				if (intent != 1) {
					logins.add(proto);
					Thread.sleep(300);
					return; // hang up: the game shows "connection lost"
				}
				packet(in); // status request
				String json = "{\"version\":{\"name\":\"" + versionName + "\",\"protocol\":" + protocol + "},"
					+ "\"players\":{\"max\":20,\"online\":3},\"description\":{\"text\":\"Stellar version test server (" + versionName + ")\"}}";
				byte[] text = json.getBytes(StandardCharsets.UTF_8);
				java.io.ByteArrayOutputStream body = new java.io.ByteArrayOutputStream();
				writeVarInt(body, 0);
				writeVarInt(body, text.length);
				body.write(text);
				send(out, body.toByteArray());
				byte[] ping = packet(in);
				send(out, ping); // pong: the same packet back
			} catch (EOFException | java.net.SocketException | java.net.SocketTimeoutException ignored) {
				// the game closed it
			} catch (Exception e) {
				System.out.println("[VERSIONS] fake server: " + e);
			}
		}

		private static byte[] packet(DataInputStream in) throws IOException {
			int len = readVarInt(in);
			byte[] b = new byte[len];
			in.readFully(b);
			return b;
		}

		private static void send(OutputStream out, byte[] body) throws IOException {
			java.io.ByteArrayOutputStream framed = new java.io.ByteArrayOutputStream();
			writeVarInt(framed, body.length);
			framed.write(body);
			out.write(framed.toByteArray());
			out.flush();
		}

		private static int readVarInt(InputStream in) throws IOException {
			int value = 0;
			for (int i = 0; i < 5; i++) {
				int b = in.read();
				if (b < 0) throw new EOFException();
				value |= (b & 0x7F) << (7 * i);
				if ((b & 0x80) == 0) return value;
			}
			throw new IOException("VarInt too long");
		}

		private static int varInt(byte[] b, int[] at) {
			int value = 0;
			for (int i = 0; i < 5; i++) {
				int x = b[at[0]++] & 0xFF;
				value |= (x & 0x7F) << (7 * i);
				if ((x & 0x80) == 0) return value;
			}
			return value;
		}

		private static void writeVarInt(java.io.ByteArrayOutputStream out, int v) {
			while ((v & ~0x7F) != 0) {
				out.write((v & 0x7F) | 0x80);
				v >>>= 7;
			}
			out.write(v);
		}

		@Override
		public void close() throws IOException {
			socket.close();
		}
	}
}
//?}
