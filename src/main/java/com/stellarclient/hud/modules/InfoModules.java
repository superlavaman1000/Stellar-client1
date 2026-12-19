package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.SimpleText;
import com.stellarclient.hud.Stats;
import com.stellarclient.hud.TextModule;
import com.stellarclient.module.Category;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;

/** Small text readouts: ping, speed, clock, memory and friends. All start disabled. */
public final class InfoModules {
	private InfoModules() {
	}

	/** Right-hand column, one row per module, so enabling several never stacks them on one spot. */
	private static int row(int i) {
		return 4 + i * 17;
	}

	public static List<HudModule> create() {
		return List.of(
			new SimpleText("ping", "Ping", "Your latency to the server in milliseconds.", Category.HUD, 4, row(0), true,
				mc -> Integer.toString(ping(mc)), mc -> "ms", mc -> true),
			new SimpleText("speed", "Speedometer", "Horizontal speed in blocks per second.", Category.HUD, 4, row(1), true,
				mc -> String.format(Locale.ROOT, "%.2f", Stats.speed()), mc -> "b/s", mc -> true),
			clock(row(2)),
			new SimpleText("session", "Session Timer", "How long this game has been open.", Category.HUD, 4, row(3), true,
				mc -> Stats.duration(System.currentTimeMillis() - Stats.SESSION_START), mc -> "session", mc -> true),
			new SimpleText("biome", "Biome", "The biome you're standing in.", Category.HUD, 4, row(4), true,
				InfoModules::biome, mc -> "", mc -> mc.level != null),
			new SimpleText("memory", "Memory Usage", "Java memory in use out of the maximum.", Category.PERFORMANCE, 4, row(5), true,
				mc -> memory(), mc -> "RAM", mc -> true),
			new SimpleText("cpu", "CPU Usage", "How much processor time Minecraft is using.", Category.PERFORMANCE, 4, row(6), true,
				mc -> Stats.cpu() < 0 ? "?" : Math.round(Stats.cpu() * 100) + "%", mc -> "CPU", mc -> true),
			server(row(7)),
			new SimpleText("players", "Player Count", "Players online on this server.", Category.MULTIPLAYER, 4, row(8), true,
				mc -> Integer.toString(mc.getConnection() == null ? 1 : mc.getConnection().getOnlinePlayers().size()), mc -> "online", mc -> true),
			new SimpleText("day", "Day Counter", "Days passed in this world.", Category.WORLD, 4, row(9), true,
				mc -> "Day " + (mc.level.getOverworldClockTime() / 24000L + 1), mc -> "", mc -> mc.level != null),
			new SimpleText("xp", "XP Display", "Your level and progress to the next one.", Category.HUD, 4, row(10), true,
				mc -> "Lv " + mc.player.experienceLevel, mc -> Math.round(mc.player.experienceProgress * 100) + "%", mc -> true),
			new SimpleText("nether_coords", "Nether Coordinates", "Where you'd be in the other dimension: Nether coordinates in the Overworld, and back.",
				Category.WORLD, 4, row(11), true, InfoModules::otherDimension,
				mc -> mc.level.dimension() == net.minecraft.world.level.Level.NETHER ? "Overworld" : "Nether",
				mc -> mc.level != null && mc.level.dimension() != net.minecraft.world.level.Level.END),
			new SimpleText("light_level", "Light Level", "Block light where you stand; mobs can spawn at 0.", Category.WORLD, 4, row(12), false,
				InfoModules::light, mc -> "light", mc -> mc.level != null),
			new SimpleText("tps", "Server TPS", "Estimated server ticks per second (20 is full speed), from its time updates.", Category.MULTIPLAYER, 4, row(13), true,
				mc -> String.format(java.util.Locale.ROOT, "%.1f", com.stellarclient.hud.TpsTracker.tps()), mc -> "TPS",
				mc -> mc.level != null && com.stellarclient.hud.TpsTracker.tps() >= 0),
			new SimpleText("resource_packs", "Resource Pack Display", "The resource packs you have turned on.", Category.HUD, 4, row(14), true,
				InfoModules::packs, mc -> "Packs", mc -> InfoModules.packs(mc) != null),
			new SimpleText("music", "Music Display", "The name of the music track that's playing.", Category.HUD, 4, row(15), true,
				InfoModules::music, mc -> "♪", mc -> mc.getMusicManager().getCurrentMusicTranslationKey() != null || customTrack() != null),
			connection(row(16))
		);
	}

	/** Nether coordinates are an eighth of the Overworld's on X and Z. */
	private static String otherDimension(Minecraft mc) {
		if (com.stellarclient.data.ServerRules.hidesCoordinates(mc)) return "Hidden by server";
		if (com.stellarclient.module.Modules.STREAMER.hidesCoords()) return "Hidden";
		boolean nether = mc.level.dimension() == net.minecraft.world.level.Level.NETHER;
		double f = nether ? 8 : 1 / 8.0;
		return (int) Math.floor(mc.player.getX() * f) + ", " + (int) Math.floor(mc.player.getZ() * f);
	}

	/** Block light at your feet, with sky light alongside; a warning sign where mobs can spawn. */
	private static String light(Minecraft mc) {
		net.minecraft.core.BlockPos pos = mc.player.blockPosition();
		int block = mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos);
		int sky = mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos);
		return block + (block == 0 ? " ⚠" : "") + " · sky " + sky;
	}

	private static int ping(Minecraft mc) {
		if (mc.getConnection() == null || mc.player == null) return 0;
		PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
		return info == null ? 0 : info.getLatency();
	}

	private static String biome(Minecraft mc) {
		if (com.stellarclient.data.ServerRules.hidesCoordinates(mc)) return "Hidden by server";
		return mc.level.getBiome(mc.player.blockPosition()).unwrapKey()
			.map(key -> titleCase(key.identifier().getPath()))
			.orElse("Unknown");
	}

	static String titleCase(String path) {
		StringBuilder sb = new StringBuilder();
		for (String word : path.split("_")) {
			if (word.isEmpty()) continue;
			if (!sb.isEmpty()) sb.append(' ');
			sb.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
		}
		return sb.toString();
	}

	private static String memory() {
		Runtime rt = Runtime.getRuntime();
		long used = rt.totalMemory() - rt.freeMemory();
		long max = rt.maxMemory();
		return Math.round(used * 100.0 / max) + "% " + (used >> 20) + "/" + (max >> 20) + "MB";
	}

	private static TextModule clock(int y) {
		return new TextModule("clock", "Clock", "Real-world time.", Category.HUD, 4, y, true) {
			private final ModeSetting format = add(new ModeSetting("format", "Format", "24-hour", "24-hour", "12-hour"));
			private final BooleanSetting seconds = add(new BooleanSetting("seconds", "Show seconds", false));

			@Override
			protected String value(Minecraft mc) {
				String pattern = (format.is("24-hour") ? "HH:mm" : "h:mm") + (seconds.get() ? ":ss" : "") + (format.is("12-hour") ? " a" : "");
				return LocalTime.now().format(DateTimeFormatter.ofPattern(pattern, Locale.ROOT));
			}

			@Override
			protected String label(Minecraft mc) {
				return "";
			}
		};
	}

	/** Ping measured every second, jitter, and lag spikes when the server goes quiet. */
	private static TextModule connection(int y) {
		return new TextModule("connection", "Connection",
			"Live ping measured every second, jitter (how much it swings) and lag spikes when the server stops sending.",
			Category.MULTIPLAYER, 4, y, true) {
			private final BooleanSetting showJitter = add(new BooleanSetting("show_jitter", "Show jitter", true));
			private final BooleanSetting showSpikes = add(new BooleanSetting("show_spikes", "Show lag spikes in the last minute", true));

			@Override
			public void tick(Minecraft mc) {
				if (enabled) com.stellarclient.hud.ConnectionMonitor.tick(mc);
			}

			@Override
			protected String value(Minecraft mc) {
				if (com.stellarclient.hud.ConnectionMonitor.lagging()) {
					return String.format(Locale.ROOT, "Lag spike %.1fs", com.stellarclient.hud.ConnectionMonitor.silenceMs() / 1000.0);
				}
				int ping = com.stellarclient.hud.ConnectionMonitor.ping();
				return (ping < 0 ? ping(mc) : ping) + " ms";
			}

			@Override
			protected String label(Minecraft mc) {
				if (com.stellarclient.hud.ConnectionMonitor.lagging()) return "";
				StringBuilder sb = new StringBuilder();
				int jitter = com.stellarclient.hud.ConnectionMonitor.jitter();
				if (showJitter.get() && jitter >= 0) sb.append("±").append(jitter);
				int spikes = com.stellarclient.hud.ConnectionMonitor.spikesLastMinute();
				if (showSpikes.get() && spikes > 0) sb.append(sb.isEmpty() ? "" : " · ").append(spikes).append(spikes == 1 ? " spike" : " spikes");
				return sb.toString();
			}
		};
	}

	private static TextModule server(int y) {
		return new TextModule("server", "Server Display", "The server you're playing on.", Category.MULTIPLAYER, 4, y, true) {
			private final BooleanSetting showAddress = add(new BooleanSetting("show_address", "Show address", true));

			@Override
			protected String value(Minecraft mc) {
				ServerData data = mc.getCurrentServer();
				if (data == null) return mc.isLocalServer() ? "Singleplayer" : "Offline";
				if (com.stellarclient.module.Modules.STREAMER.hidesServer()) return data.name.equalsIgnoreCase(data.ip) ? "Multiplayer" : data.name;
				return showAddress.get() ? data.ip : data.name;
			}

			@Override
			protected String label(Minecraft mc) {
				return "";
			}
		};
	}

	/** Names of the selected packs from the resourcepacks folder or the server, or null when there are none. */
	static String packs(Minecraft mc) {
		java.util.List<String> names = new java.util.ArrayList<>();
		for (net.minecraft.server.packs.repository.Pack pack : mc.getResourcePackRepository().getSelectedPacks()) {
			String id = pack.getId();
			// Built-in and mod packs are always on, so only the folder's ("file/...") and the server's count.
			if (!id.startsWith("file/") && pack.getPackSource() != net.minecraft.server.packs.repository.PackSource.SERVER) continue;
			names.add(pack.getTitle().getString());
		}
		if (names.isEmpty()) return null;
		String text = String.join(", ", names);
		return text.length() > 48 ? text.substring(0, 47) + "…" : text;
	}

	/** The Custom Music track that's playing, if that mod is on. */
	private static String customTrack() {
		com.stellarclient.music.Track t = com.stellarclient.module.Modules.CUSTOM_MUSIC.enabled ? com.stellarclient.music.CustomMusic.nowPlaying() : null;
		if (t == null) return null;
		return t.title().length() > 40 ? t.title().substring(0, 39) + "…" : t.title();
	}

	/** The playing track's name, as the "Now playing" toast shows it. */
	static String music(Minecraft mc) {
		String custom = customTrack();
		if (custom != null) return custom;
		String key = mc.getMusicManager().getCurrentMusicTranslationKey();
		return key == null ? "" : net.minecraft.network.chat.Component.translatable(key.replace("/", ".")).getString();
	}
}
