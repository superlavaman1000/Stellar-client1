package com.stellarclient.music;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.ActionSetting;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.setting.Setting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Custom Music: your own OGG, MP3 and WAV files (config/stellar/music) play instead of Minecraft's music, in the menus,
 * in game, or both. Where it is off (or the folder is empty) Minecraft's music plays as usual. The volume is
 * Minecraft's Music slider times the volume here. See {@link CustomMusic}.
 */
public class CustomMusicModule extends Module {
	/** Skips to the next track. Unbound until the player sets it in Controls. */
	public static final KeyMapping SKIP = com.stellarclient.input.Keybinds.controls("key.stellar.music_skip",
		com.mojang.blaze3d.platform.InputConstants.UNKNOWN.getValue());

	public final BooleanSetting inMenus = add("Where", new BooleanSetting("in_menus", "In the menus", true),
		"The title screen and other menus outside a world.");
	public final BooleanSetting inGame = add("Where", new BooleanSetting("in_game", "In game", true),
		"While you are in a world or on a server.");
	public final BooleanSetting shuffle = add("Playback", new BooleanSetting("shuffle", "Shuffle", true),
		"Plays the folder in a random order (no track twice in a row). Off: A to Z.");
	public final NumberSetting volume = add("Playback", new NumberSetting("volume", "Volume", 100, 0, 100, 5, "%"),
		"On top of Minecraft's Music slider (Options, Music & Sounds).");
	public final NumberSetting gap = add("Playback", new NumberSetting("gap", "Pause between tracks", 2, 0, 60, 1, " s"));
	public final BooleanSetting toast = add("Playback", new BooleanSetting("toast", "\"Now playing\" toast", true));

	private final ActionSetting skip = action("skip", "Skip to the next track", () -> {
		String key = boundKey(SKIP);
		return key == null ? "Skip" : "Skip (" + key + ")";
	}, CustomMusic::skip, null);
	private final ActionSetting folder = action("folder", "Music folder", () -> "Open folder", CustomMusic::openFolder,
		"Put .ogg, .mp3 or .wav files here (config/stellar/music). New files are found within a few seconds.");

	public CustomMusicModule() {
		super("custom_music", "Custom Music",
			"Your own music instead of Minecraft's: OGG, MP3 and WAV files from your music folder, in the menus and in game, with shuffle and a skip key.",
			Category.SETTINGS, false);
	}

	private static ActionSetting action(String id, String name, java.util.function.Supplier<String> label, Runnable run, String hint) {
		ActionSetting a = new ActionSetting(id, name, label, run);
		a.setSection("Your music");
		a.setHint(hint);
		return a;
	}

	@Override
	public List<Setting<?>> pageSettings() {
		List<Setting<?>> out = new ArrayList<>();
		out.add(folder);
		out.add(skip);
		out.addAll(settings());
		return out;
	}

	/** The skip key's hint for the settings page: the key the player bound, or how to bind one. */
	public String skipHint() {
		String key = boundKey(SKIP);
		return key == null ? "No skip key yet: set \"Skip music track\" in Options > Controls > Stellar Client." : "Press " + key + " to skip a track.";
	}

	@Override
	public void tick(Minecraft mc) {
		skip.setHint(skipHint());
		CustomMusic.tick(mc, this);
	}

	@Override
	protected void onDisable() {
		CustomMusic.stop(Minecraft.getInstance());
	}
}
