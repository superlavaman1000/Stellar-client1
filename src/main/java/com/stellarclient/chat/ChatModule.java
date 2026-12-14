package com.stellarclient.chat;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;

/** Stellar Chat: timestamps, stacking, mentions, clickable coordinates and emoji shortcodes. */
public class ChatModule extends Module {
	public final BooleanSetting timestamps = add(new BooleanSetting("timestamps", "Timestamps", true));
	public final BooleanSetting twelveHour = add(new BooleanSetting("twelve_hour", "12-hour timestamps", false));
	public final BooleanSetting stack = add(new BooleanSetting("stack", "Stack repeated messages", true));
	public final BooleanSetting mentions = add(new BooleanSetting("mentions", "Highlight mentions of your name", true));
	public final BooleanSetting mentionSound = add(new BooleanSetting("mention_sound", "Sound on mention", true));
	public final BooleanSetting messageSound = add(new BooleanSetting("message_sound", "Sound on private message", true));
	public final BooleanSetting coordinates = add(new BooleanSetting("coordinates", "Clickable coordinates (make a waypoint)", true));
	public final BooleanSetting emoji = add(new BooleanSetting("emoji", "Emoji shortcodes like :heart:", true));
	public final BooleanSetting hideJoinLeave = add(new BooleanSetting("hide_join_leave", "Hide join and leave messages", false));

	public ChatModule() {
		super("chat", "Stellar Chat", "Timestamps, stacked repeats, mention alerts, clickable coordinates and :emoji: shortcodes.", Category.CHAT, true);
	}
}
