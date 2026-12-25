package com.stellarclient.gui.title;

import com.stellarclient.StellarClient;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * Buttons that other mods put on Minecraft's title screen and pause menu (Replay Mod's Replay Viewer, Flashback's
 * replays and recording controls, Mod Menu's Mods...). Stellar shows its own screens instead of those two, so
 * it builds Minecraft's one out of sight, takes every button that isn't Minecraft's own, and shows them on the
 * Stellar screen; pressing one presses the mod's button.
 *
 * <p>While a replay plays (Replay Mod or Flashback) the pause menu stays Minecraft's own, because both mods
 * change it there (Exit Replay and the like).
 */
public final class ModButtons {
	/** A mod's button: its text, and pressing it. */
	public record Entry(String label, Runnable press) {
	}

	/** Translation keys of Minecraft's own buttons on the two screens. */
	private static final String[] VANILLA_KEYS = {"menu.", "gui.", "narrator.", "options.", "title.", "accessibility.", "mco.", "realms"};

	private ModButtons() {
	}

	public static List<Entry> fromTitle() {
		return collect(new TitleScreen());
	}

	public static List<Entry> fromPause() {
		return collect(new PauseScreen(true));
	}

	/** True while Replay Mod or Flashback plays a replay. */
	public static boolean inReplay() {
		FabricLoader fl = FabricLoader.getInstance();
		if (fl.isModLoaded("flashback")) {
			try {
				if ((Boolean) Class.forName("com.moulberry.flashback.Flashback").getMethod("isInReplay").invoke(null)) return true;
			} catch (Throwable ignored) {
				// another Flashback version: treat it as not in a replay
			}
		}
		if (fl.isModLoaded("replaymod")) {
			try {
				Class<?> c = Class.forName("com.replaymod.replay.ReplayModReplay");
				Object mod = c.getField("instance").get(null);
				if (mod != null && c.getMethod("getReplayHandler").invoke(mod) != null) return true;
			} catch (Throwable ignored) {
				// another Replay Mod version
			}
		}
		return false;
	}

	/** An icon for a mod's button on the title screen's top bar. */
	public static String iconFor(String label) {
		String l = label.toLowerCase(java.util.Locale.ROOT);
		if (l.contains("replay") || l.contains("record")) return "video-camera";
		return "puzzle-piece";
	}

	private static List<Entry> collect(Screen screen) {
		Map<String, Entry> out = new LinkedHashMap<>();
		Minecraft mc = Minecraft.getInstance();
		try {
			int w = mc.getWindow().getGuiScaledWidth();
			int h = mc.getWindow().getGuiScaledHeight();
			//? if >=1.21.11 {
			screen.init(w, h);
			//?} else
			/*screen.init(mc, w, h);*/
			for (AbstractWidget wd : new ArrayList<>(Screens.getWidgets(screen))) {
				//? if >=26.4 {
				/*boolean shown = wd.isVisible();
				*///?} else
				boolean shown = wd.visible;
				if (!(wd instanceof AbstractButton b) || !shown || wd instanceof PlainTextButton) continue;
				if (wd.getClass().getName().startsWith("com.stellarclient.")) continue;
				Component msg = wd.getMessage();
				String label = msg.getString().trim();
				if (label.isEmpty() || label.startsWith("Stellar") || isVanilla(msg)) continue;
				out.putIfAbsent(label, new Entry(label, () -> press(b)));
			}
		} catch (Throwable t) {
			StellarClient.LOGGER.warn("Couldn't read other mods' buttons from {}", screen.getClass().getSimpleName(), t);
		}
		return new ArrayList<>(out.values());
	}

	private static boolean isVanilla(Component msg) {
		if (!(msg.getContents() instanceof TranslatableContents t)) return false;
		for (String k : VANILLA_KEYS) if (t.getKey().startsWith(k)) return true;
		return false;
	}

	private static void press(AbstractButton b) {
		try {
			//? if >=26.4 {
			/*b.onPress(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0, false));
			*///?} elif >=1.21.9 {
			b.onPress(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
			//?} else
			/*b.onPress();*/
		} catch (Throwable t) {
			StellarClient.LOGGER.warn("A mod's button failed: {}", b.getMessage().getString(), t);
		}
	}
}
