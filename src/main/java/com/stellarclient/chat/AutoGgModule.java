package com.stellarclient.chat;

import com.stellarclient.StellarClient;
import com.stellarclient.data.ServerRules;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.setting.Setting;
import com.stellarclient.setting.StringListSetting;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Auto GG: when a server says the game is over ("1st Killer - ...", "Winner: ...", "You won!", "VICTORY!"),
 * sends "gg" (or your own text) once. Only server messages count, never a player's chat line, and a
 * cooldown keeps one game from sending it twice. Servers whose rules forbid it switch it off
 * (module id {@code auto_gg}).
 */
public class AutoGgModule extends Module {
	/** End-of-game lines from Hypixel and other minigame servers (regular expressions, case-insensitive). */
	public static final List<String> DEFAULT_PATTERNS = List.of(
		"^1st Killer\\s*-",
		"^1st Place\\s*-",
		"^Winners?\\s*[:\\-!]",
		"^You (won|win)\\b(?!\\s*\\d)",
		"^VICTORY!?$",
		"^GAME OVER!?$");

	public final Text message = add(new Text("message", "Message", "gg"));
	public final NumberSetting delay = add(new NumberSetting("delay", "Delay before sending", 0.5, 0, 5, 0.5, "s"));
	public final NumberSetting cooldown = add(new NumberSetting("cooldown", "Cooldown", 15, 5, 120, 5, "s"));
	public final StringListSetting patterns = add(new StringListSetting("patterns", "End-of-game lines", DEFAULT_PATTERNS));

	private List<Pattern> compiled = List.of();
	private List<String> compiledFrom = List.of();
	private long lastSent = -1;
	/** When the pending "gg" goes out, or -1. */
	private long sendAt = -1;

	public AutoGgModule() {
		super("auto_gg", "Auto GG", "Says gg once when a game ends, spotted by the server's winner, \"1st Killer\", \"You won\" or VICTORY lines. Edit the message and the lines it looks for.",
			Category.CHAT, false);
	}

	@Override
	public Screen screen(Screen parent) {
		return new AutoGgScreen(parent);
	}

	/** True when this server line ends a game (by the patterns). */
	public boolean endsGame(String line) {
		String text = line.strip();
		if (text.isEmpty()) return false;
		for (Pattern p : compiled()) if (p.matcher(text).find()) return true;
		return false;
	}

	/** Whether a pattern compiles (the editor marks the ones that don't). */
	public static boolean valid(String pattern) {
		try {
			Pattern.compile(pattern);
			return !pattern.isBlank();
		} catch (PatternSyntaxException e) {
			return false;
		}
	}

	private List<Pattern> compiled() {
		List<String> now = patterns.get();
		if (!now.equals(compiledFrom)) {
			List<Pattern> out = new ArrayList<>();
			for (String s : now) {
				if (!valid(s)) continue;
				out.add(Pattern.compile(s, Pattern.CASE_INSENSITIVE));
			}
			compiled = out;
			compiledFrom = List.copyOf(now);
		}
		return compiled;
	}

	/** A server (system) chat line arrived. */
	void onSystemMessage(String line) {
		if (!enabled || !ServerRules.allows(id()) || sendAt >= 0) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !endsGame(line)) return;
		// Servers that relay player chat as system lines: "<Name> VICTORY" or "Name: you won" is a player talking.
		String sender = StellarChat.sender(line.strip());
		if (sender != null && mc.getConnection() != null && mc.getConnection().getPlayerInfo(sender) != null) return;
		long now = System.currentTimeMillis();
		if (lastSent >= 0 && now - lastSent < Math.round(cooldown.get() * 1000)) return;
		sendAt = now + Math.round(delay.get() * 1000);
		lastSent = now; // the cooldown starts now, so more end lines from the same game are ignored
	}

	@Override
	public void tick(Minecraft mc) {
		if (sendAt < 0 || System.currentTimeMillis() < sendAt) return;
		sendAt = -1;
		if (!enabled || !ServerRules.allows(id())) return;
		String text = ChatMacros.clean(message.get());
		if (!ChatMacros.send(mc, text.isEmpty() ? "gg" : text)) StellarClient.LOGGER.debug("Auto GG: not in a game any more");
	}

	@Override
	protected void onDisable() {
		sendAt = -1;
	}

	/** For the game test: forget the cooldown. */
	public void resetCooldown() {
		lastSent = -1;
		sendAt = -1;
	}

	/** A line of text (Auto GG's message). Edited on the module's own screen. */
	public static final class Text extends Setting<String> {
		Text(String id, String name, String defaultValue) {
			super(id, name, defaultValue);
		}

		@Override
		public void set(String v) {
			super.set(v == null ? "" : v);
		}

		@Override
		public JsonElement toJson() {
			return new JsonPrimitive(get());
		}

		@Override
		public void fromJson(JsonElement json) {
			if (json.isJsonPrimitive()) set(ChatMacros.clean(json.getAsString()));
		}
	}
}
