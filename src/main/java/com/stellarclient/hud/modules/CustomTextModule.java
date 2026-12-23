package com.stellarclient.hud.modules;

import com.stellarclient.data.ServerRules;
import com.stellarclient.hud.TextModule;
import com.stellarclient.module.Category;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.ActionSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.Setting;
import com.stellarclient.setting.StringSetting;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;

/** One line of your own text on the HUD, with {placeholders} for live values. */
public class CustomTextModule extends TextModule {
	public static final int MAX_LENGTH = 128;
	/** Every placeholder, in the order the editor offers them. */
	public static final List<String> PLACEHOLDERS = List.of("{fps}", "{ping}", "{x}", "{y}", "{z}", "{server}", "{time}");

	public final StringSetting text = add(new StringSetting("text", "Text", "{fps} FPS | {ping} ms"));
	public final ModeSetting timeFormat = add(new ModeSetting("time_format", "{time} as", "24-hour", "24-hour", "12-hour"));

	private final ActionSetting edit = new ActionSetting("edit_text", "Your text", () -> "Edit text",
		() -> Minecraft.getInstance().gui.setScreen(new CustomTextScreen(Minecraft.getInstance().gui.screen(), this)));

	public CustomTextModule() {
		super("custom_text", "Custom Text", "Your own line of text, with live values: {fps}, {ping}, {x}, {y}, {z}, {server} and {time}.",
			Category.HUD, 120, 73, false); // under the stopwatch, next to the keystrokes
		edit.setHint("Write the line shown on your HUD. Streamer Mode hides the coordinates and the server address in it too.");
	}

	@Override
	public List<Setting<?>> pageSettings() {
		List<Setting<?>> out = new ArrayList<>();
		out.add(edit);
		out.addAll(settings());
		return out;
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return mc.player != null && !text.get().isBlank();
	}

	@Override
	protected String value(Minecraft mc) {
		String line = fill(mc, text.get());
		return Modules.STREAMER.rewrites() ? Modules.STREAMER.clean(line) : line;
	}

	@Override
	protected String label(Minecraft mc) {
		return "";
	}

	/** The text with every known {placeholder} replaced; anything else in braces stays as typed. */
	private String fill(Minecraft mc, String template) {
		int open = template.indexOf('{');
		if (open < 0) return template;
		StringBuilder out = new StringBuilder();
		int from = 0;
		while (open >= 0) {
			int close = template.indexOf('}', open);
			if (close < 0) break;
			String value = placeholder(mc, template.substring(open + 1, close).toLowerCase(Locale.ROOT));
			if (value == null) {
				out.append(template, from, open + 1);
				from = open + 1;
			} else {
				out.append(template, from, open).append(value);
				from = close + 1;
			}
			open = template.indexOf('{', from);
		}
		return out.append(template, from, template.length()).toString();
	}

	/** One placeholder's value, or null when there is none by that name. */
	private String placeholder(Minecraft mc, String name) {
		return switch (name) {
			case "fps" -> Integer.toString(mc.getFps());
			case "ping" -> Integer.toString(ping(mc));
			case "x" -> coordinate(mc, mc.player.getX());
			case "y" -> coordinate(mc, mc.player.getY());
			case "z" -> coordinate(mc, mc.player.getZ());
			case "server" -> server(mc);
			case "time" -> LocalTime.now().format(DateTimeFormatter.ofPattern(timeFormat.is("24-hour") ? "HH:mm" : "h:mm a", Locale.ROOT));
			default -> null;
		};
	}

	/** Hidden where the Coordinates display hides them: the server's reduced debug info, and Streamer Mode. */
	private static String coordinate(Minecraft mc, double at) {
		if (ServerRules.hidesCoordinates(mc) || Modules.STREAMER.hidesCoords()) return "?";
		return Integer.toString((int) Math.floor(at));
	}

	private static int ping(Minecraft mc) {
		if (mc.getConnection() == null) return 0;
		PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
		return info == null ? 0 : info.getLatency();
	}

	/** As the Server Display says it. */
	private static String server(Minecraft mc) {
		ServerData data = mc.getCurrentServer();
		if (data == null) return mc.isLocalServer() ? "Singleplayer" : "Offline";
		if (Modules.STREAMER.hidesServer()) return data.name.equalsIgnoreCase(data.ip) ? "Multiplayer" : data.name;
		return data.ip;
	}
}
