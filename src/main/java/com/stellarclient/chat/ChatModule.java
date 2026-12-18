package com.stellarclient.chat;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.ModeSetting;

/** Stellar Chat: timestamps, stacking, mentions, clickable coordinates and emoji shortcodes. */
public class ChatModule extends Module {
	public final BooleanSetting timestamps = add(new BooleanSetting("timestamps", "Timestamps", false));
	public final BooleanSetting twelveHour = add(new BooleanSetting("twelve_hour", "12-hour timestamps", false));
	public final BooleanSetting stack = add(new BooleanSetting("stack", "Stack repeated messages", true));
	public final BooleanSetting mentions = add(new BooleanSetting("mentions", "Highlight mentions of your name", true));
	public final BooleanSetting mentionSound = add(new BooleanSetting("mention_sound", "Sound on mention", true));
	public final ModeSetting mentionSoundType = add(new ModeSetting("mention_sound_type", "Mention sound", "Orb", StellarChat.SOUNDS));
	public final BooleanSetting messageSound = add(new BooleanSetting("message_sound", "Sound on private message", true));
	public final ModeSetting messageSoundType = add(new ModeSetting("message_sound_type", "Private message sound", "Pling", StellarChat.SOUNDS));
	public final BooleanSetting smooth = add(new BooleanSetting("smooth", "Smooth chat animation", true));
	public final BooleanSetting coordinates = add(new BooleanSetting("coordinates", "Clickable coordinates (make a waypoint)", true));
	public final BooleanSetting emoji = add(new BooleanSetting("emoji", "Emoji shortcodes like :heart:", true));
	public final BooleanSetting friendHighlight = add(new BooleanSetting("friend_highlight", "Star messages from Stellar friends", true));
	public final BooleanSetting copy = add(new BooleanSetting("copy", "Click a timestamp to copy the message", true));
	public final BooleanSetting tabs = add(new BooleanSetting("tabs", "Chat tabs (All, Chat, Private, System)", true));
	public final BooleanSetting spamFilter = add(new BooleanSetting("spam_filter", "Spam filter for player chat (floods and repeated letters)", false));
	public final ColorSetting timestampColor = add(new ColorSetting("timestamp_color", "Timestamp color", 0xFFA1A1AA));
	public final ColorSetting mentionColor = add(new ColorSetting("mention_color", "Mention color", 0xFFFACC15));
	public final ColorSetting friendColor = add(new ColorSetting("friend_color", "Friend star color", 0xFF22D3EE));
	public final BooleanSetting hideJoinLeave = add(new BooleanSetting("hide_join_leave", "Hide join and leave messages", false));

	public ChatModule() {
		super("chat", "Stellar Chat", "Tabs, timestamps, stacking, mentions, friend highlights, copying, search (Ctrl+F in chat), a spam filter and blocked words (/stellar chat block), clickable coordinates and :emoji:.", Category.CHAT, true);
	}
}
