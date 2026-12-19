package com.stellarclient.streamer;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Streamer Mode: hides your server, coordinates, messages and names so they never end up on stream. */
public class StreamerModule extends Module {
	public final BooleanSetting hideServer = add(new BooleanSetting("hide_server", "Hide server address", true));
	public final BooleanSetting hideCoords = add(new BooleanSetting("hide_coords", "Hide coordinates", true));
	public final BooleanSetting hideMessages = add(new BooleanSetting("hide_messages", "Hide private messages", true));
	public final BooleanSetting maskSensitive = add(new BooleanSetting("mask_sensitive", "Mask IPs and emails in chat", true));
	public final BooleanSetting hideAlerts = add(new BooleanSetting("hide_alerts", "Hide friend notifications", true));
	public final ModeSetting names = add(new ModeSetting("names", "Replace player names", "Only mine", "Off", "Only mine", "Everyone"));
	public final BooleanSetting hideAccount = add(new BooleanSetting("hide_account", "Hide account name in Stellar menus", true));

	public static final String MY_ALIAS = "You";
	public static final String OTHER_ALIAS = "Player";

	private static final Pattern IPV4 = Pattern.compile("\\b(?:\\d{1,3}\\.){3}\\d{1,3}(?::\\d{1,5})?\\b");
	private static final Pattern EMAIL = Pattern.compile("\\b[\\w.+-]+@[\\w-]+\\.[\\w.-]+\\b");
	private static final Pattern WHISPER = Pattern.compile("(?i)(whispers to you|you whisper to|->\\s*me\\]|\\[me\\s*->|^from \\w{3,16}:|^to \\w{3,16}:)");

	public StreamerModule() {
		super("streamer", "Streamer Mode", "Hide your server, coordinates, private messages and names while you stream or record.", Category.RECORDING, false);
	}

	public boolean hidesServer() {
		return enabled && hideServer.get();
	}

	public boolean hidesCoords() {
		return enabled && hideCoords.get();
	}

	public boolean hidesAlerts() {
		return enabled && hideAlerts.get();
	}

	public boolean hidesMessages() {
		return enabled && hideMessages.get();
	}

	public boolean hidesAccount() {
		return enabled && hideAccount.get();
	}

	/** Account name to show in Stellar's own screens. */
	public String accountName(String real) {
		return hidesAccount() ? MY_ALIAS : real;
	}

	public boolean looksLikeWhisper(Component message) {
		return WHISPER.matcher(message.getString()).find();
	}

	/** Whether chat text needs rewriting at all (names or sensitive data). */
	public boolean rewrites() {
		return enabled && (maskSensitive.get() || !names.is("Off"));
	}

	/** The text with IPs, emails, the server address and player names replaced. */
	public String clean(String text) {
		if (!enabled) return text;
		Minecraft mc = Minecraft.getInstance();
		String out = text;
		if (maskSensitive.get()) {
			out = IPV4.matcher(out).replaceAll("***.***.***.***");
			out = EMAIL.matcher(out).replaceAll("hidden@email");
			ServerData server = mc.getCurrentServer();
			if (server != null && server.ip != null && server.ip.length() > 3) out = replaceIgnoreCase(out, server.ip, "hidden server");
		}
		if (!names.is("Off") && mc.getUser() != null) {
			out = replaceWord(out, mc.getUser().getName(), MY_ALIAS);
			if (names.is("Everyone") && mc.getConnection() != null) {
				for (var info : mc.getConnection().getOnlinePlayers()) {
					String name = info.getProfile().name();
					if (!name.equalsIgnoreCase(mc.getUser().getName())) out = replaceWord(out, name, OTHER_ALIAS);
				}
			}
		}
		return out;
	}

	/** Rebuilds a component piece by piece, keeping each piece's style (colors, click events). */
	public static Component rewrite(Component message, UnaryOperator<String> fn) {
		MutableComponent out = Component.empty();
		//? if >=26.4 {
		/*message.visitUnbounded((Style style, String piece) -> {
		*///?} else
		message.visit((Style style, String piece) -> {
			out.append(Component.literal(fn.apply(piece)).withStyle(style));
			return java.util.Optional.empty();
		}, Style.EMPTY);
		return out;
	}

	public Component clean(Component message) {
		if (!rewrites()) return message;
		String before = message.getString();
		if (clean(before).equals(before)) return message;
		// Names can span pieces rarely; replacing per piece keeps styles, which matters more.
		return rewrite(message, this::clean);
	}

	private static String replaceWord(String text, String word, String with) {
		if (word == null || word.isEmpty()) return text;
		return Pattern.compile("(?i)(?<![A-Za-z0-9_])" + Pattern.quote(word) + "(?![A-Za-z0-9_])").matcher(text).replaceAll(with);
	}

	private static String replaceIgnoreCase(String text, String find, String with) {
		return Pattern.compile(Pattern.quote(find), Pattern.CASE_INSENSITIVE).matcher(text).replaceAll(with);
	}
}
