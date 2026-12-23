package com.stellarclient.chat;

import com.stellarclient.module.Modules;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.sounds.SoundEvents;

/** The logic behind Stellar Chat; the ChatComponent mixin calls in here for every message. */
public final class StellarChat {
	private static final DateTimeFormatter H24 = DateTimeFormatter.ofPattern("HH:mm");
	private static final DateTimeFormatter H12 = DateTimeFormatter.ofPattern("h:mm");
	private static final Pattern COORDS = Pattern.compile("(?<![\\w.])(-?\\d{1,8})(?:\\s*,\\s*|\\s+)(-?\\d{1,3})(?:\\s*,\\s*|\\s+)(-?\\d{1,8})(?![\\w.])");
	private static final Pattern WHISPER = Pattern.compile("(?i)(whispers to you|->\\s*me\\]|^from \\w{3,16}:)");

	/** Shortcode -> symbol, using characters Minecraft's font can draw. */
	public static final Map<String, String> EMOJI = new LinkedHashMap<>();

	static {
		String[][] pairs = {
			{"heart", "❤"}, {"star", "★"}, {"skull", "☠"}, {"sun", "☀"}, {"cloud", "☁"}, {"umbrella", "☂"}, {"snowman", "☃"},
			{"check", "✔"}, {"x", "✘"}, {"note", "♪"}, {"swords", "⚔"}, {"smile", "☺"}, {"frown", "☹"}, {"arrow", "➜"},
			{"infinity", "∞"}, {"crown", "♛"}, {"flag", "⚑"}, {"warning", "⚠"}, {"bolt", "⚡"}, {"sparkle", "✦"}, {"shrug", "¯\\_(ツ)_/¯"},
			{"tableflip", "(╯°□°)╯︵ ┻━┻"}, {"gg", "ɢɢ"}, {"diamond", "◆"}, {"music", "♫"}, {"peace", "☮"}, {"yinyang", "☯"},
		};
		for (String[] p : pairs) EMOJI.put(":" + p[0] + ":", p[1]);
	}

	/** How many messages Minecraft's chat keeps. */
	static final int VANILLA_HISTORY = 100;

	private static String lastText;
	private static int repeats;
	private static long lastAt;

	private StellarChat() {
	}

	public static void register() {
		ClientSendMessageEvents.MODIFY_CHAT.register(message -> {
			if (!Modules.CHAT.enabled || !Modules.CHAT.emoji.get() || message.indexOf(':') < 0) return message;
			String out = message;
			for (Map.Entry<String, String> e : EMOJI.entrySet()) out = out.replace(e.getKey(), e.getValue());
			return out;
		});
		ClientReceiveMessageEvents.CHAT.register((message, signed, sender, bound, received) -> {
			if (bound != null && bound.chatType().is(ChatType.MSG_COMMAND_INCOMING)) privateMessageSound();
			//? if >=1.21.9
			ChatHeads.sent(message, sender, bound);
		});
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay && WHISPER.matcher(message.getString()).find()) privateMessageSound();
		});
	}

	/** The notification sounds you can pick for mentions and private messages. */
	public static final String[] SOUNDS = {"Orb", "Pling", "Bell", "Chime", "Amethyst", "Click"};
	/** When the last message arrived, for the smooth chat animation. */
	public static long lastMessageAt;

	/** Plays one of {@link #SOUNDS} for a chat notification. */
	public static void play(String sound) {
		com.stellarclient.sound.StellarAudio.Kind kind = com.stellarclient.sound.StellarAudio.Kind.NOTIFICATIONS;
		switch (sound) {
			case "Pling" -> com.stellarclient.sound.StellarAudio.play(kind, SoundEvents.NOTE_BLOCK_PLING.value(), 1.6f, 0.25f);
			case "Bell" -> com.stellarclient.sound.StellarAudio.play(kind, SoundEvents.NOTE_BLOCK_BELL.value(), 1.2f, 0.25f);
			case "Chime" -> com.stellarclient.sound.StellarAudio.play(kind, SoundEvents.NOTE_BLOCK_CHIME.value(), 1.4f, 0.25f);
			case "Amethyst" -> com.stellarclient.sound.StellarAudio.play(kind, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 1.0f);
			case "Click" -> com.stellarclient.sound.StellarAudio.play(kind, SoundEvents.UI_BUTTON_CLICK.value(), 1.6f, 0.25f);
			default -> com.stellarclient.sound.StellarAudio.play(kind, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2f, 0.25f);
		}
	}

	/** How far (in chat pixels) the chat is still sliding up after a new message. */
	public static float slideOffset() {
		if (!Modules.CHAT.enabled || !Modules.CHAT.smooth.get()) return 0;
		float t = (System.currentTimeMillis() - lastMessageAt) / 150f;
		if (t >= 1 || t < 0) return 0;
		float ease = 1 - (1 - t) * (1 - t) * (1 - t);
		return 9 * (1 - ease);
	}

	/** A private message, in the common "X whispers to you" / "[X -> me]" / "From X:" formats. */
	public static boolean isWhisper(String text) {
		return WHISPER.matcher(text).find();
	}

	private static void privateMessageSound() {
		if (Modules.CHAT.enabled && Modules.CHAT.messageSound.get()) {
			play(Modules.CHAT.messageSoundType.get());
		}
	}

	/** How many messages and lines chat keeps ("Chat history length"). */
	public static int historyLength() {
		return Modules.CHAT.enabled ? Modules.CHAT.historyLength.get().intValue() : VANILLA_HISTORY;
	}

	/** Whether a message should be dropped entirely. playerChat: it came from a player, not the server. */
	public static boolean hide(Component message, boolean playerChat) {
		if (!Modules.CHAT.enabled) return false;
		if (ChatFilter.filtered(message.getString(), playerChat)) return true;
		if (!Modules.CHAT.hideJoinLeave.get()) return false;
		return message.getContents() instanceof TranslatableContents t
			&& (t.getKey().equals("multiplayer.player.joined") || t.getKey().equals("multiplayer.player.left")
				|| t.getKey().equals("multiplayer.player.joined.renamed"));
	}

	/**
	 * Returns how many times this exact text has now arrived in a row (1 for a new message),
	 * so the caller can replace the previous copy with "(x2)", "(x3)"...
	 */
	public static int repeatCount(Component message) {
		String text = message.getString();
		long now = System.currentTimeMillis();
		if (Modules.CHAT.enabled && Modules.CHAT.stack.get() && text.equals(lastText) && now - lastAt < 60_000) {
			repeats++;
		} else {
			repeats = 1;
		}
		lastText = text;
		lastAt = now;
		return repeats;
	}

	/** Adds the timestamp, mention highlight, player head, waypoint button and repeat count. */
	public static Component decorate(Component message, int repeat) {
		if (!Modules.CHAT.enabled) return message;
		ChatModule chat = Modules.CHAT;
		MutableComponent out = Component.empty();
		String plain = message.getString();
		// Shift-click anywhere puts the text in the chat box, like vanilla does for names.
		out.withStyle(s -> s.withInsertion(plain));
		if (chat.timestamps.get()) {
			String time = LocalTime.now().format(chat.twelveHour.get() ? H12 : H24);
			Style style = Style.EMPTY.withColor(chat.timestampColor.get() & 0xFFFFFF);
			if (chat.copy.get()) {
				style = style.withClickEvent(new ClickEvent.CopyToClipboard(plain))
					.withHoverEvent(new HoverEvent.ShowText(Component.literal("Click to copy this message")));
			}
			out.append(Component.literal(time + " ").withStyle(style));
		}
		if (chat.friendHighlight.get()) {
			String sender = sender(plain);
			if (sender != null && com.stellarclient.social.SocialClient.friendByName(sender) != null) {
				out.append(Component.literal("★ ").withStyle(Style.EMPTY.withColor(chat.friendColor.get() & 0xFFFFFF)
					.withHoverEvent(new HoverEvent.ShowText(Component.literal(sender + " is your Stellar friend")))));
			}
		}
		boolean mentioned = chat.mentions.get() && mentionsMe(message.getString());
		if (mentioned) {
			out.append(Component.literal("@ ").withStyle(Style.EMPTY.withColor(chat.mentionColor.get() & 0xFFFFFF).withBold(true)));
			if (chat.mentionSound.get()) {
				play(chat.mentionSoundType.get());
			}
		}
		//? if >=1.21.9 {
		Component head = ChatHeads.head(plain);
		if (head != null) out.append(head);
		//?}
		out.append(message);
		if (chat.coordinates.get()) {
			Matcher m = COORDS.matcher(message.getString());
			if (m.find()) {
				String x = m.group(1), y = m.group(2), z = m.group(3);
				Style style = Style.EMPTY.withColor(ChatFormatting.AQUA)
					.withClickEvent(new ClickEvent.RunCommand("/stellar waypoint at " + x + " " + y + " " + z))
					.withHoverEvent(new HoverEvent.ShowText(Component.literal("Add a waypoint at " + x + ", " + y + ", " + z)));
				out.append(Component.literal(" [⚑]").withStyle(style));
			}
		}
		if (repeat > 1) out.append(Component.literal(" (x" + repeat + ")").withStyle(ChatFormatting.GRAY));
		return out;
	}

	private static final Pattern SENDER = Pattern.compile("^(?:\\[[^\\]]{1,24}\\] ?)*<?([A-Za-z0-9_]{3,16})>?(?::| »|>) ");

	/** The player who sent a chat line, from formats like "<Name> hi", "Name: hi" or "[Rank] Name » hi". */
	public static String sender(String text) {
		Matcher m = SENDER.matcher(text);
		return m.find() ? m.group(1) : null;
	}

	// ---- history for chat search ----

	/** One line of chat as it was shown. */
	public record Line(long at, Component text) {
	}

	public static final java.util.Deque<Line> HISTORY = new java.util.ArrayDeque<>();

	public static void remember(Component shown) {
		HISTORY.addFirst(new Line(System.currentTimeMillis(), shown));
		while (HISTORY.size() > 1000) HISTORY.removeLast();
	}

	/** The signed-in player's name, or "" before sign-in. */
	static String myName() {
		Minecraft mc = Minecraft.getInstance();
		return mc.getUser() == null ? "" : mc.getUser().getName();
	}

	private static final Pattern SENDER_PART = Pattern.compile("^(.{0,40}?)(?:> |: | » )");
	/** Finds your name in a message; made once per name. */
	private static Pattern myNamePattern;
	private static String myNamePatternFor;

	/** Your name appears in the message body, not just as the sender. */
	static boolean mentionsMe(String text) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getUser() == null) return false;
		String name = mc.getUser().getName();
		if (!name.equals(myNamePatternFor)) {
			myNamePattern = Pattern.compile("(?i)(?<![A-Za-z0-9_])@?" + Pattern.quote(name) + "(?![A-Za-z0-9_])");
			myNamePatternFor = name;
		}
		Pattern word = myNamePattern;
		// Skip the sender part, like "<Name> ", "Name: " or "[Rank] Name » ".
		String body = text;
		Matcher sep = SENDER_PART.matcher(text);
		if (sep.find() && word.matcher(sep.group(1)).find()) body = text.substring(sep.end());
		return word.matcher(body).find();
	}
}
