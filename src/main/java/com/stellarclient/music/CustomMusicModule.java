package com.stellarclient.music;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.setting.StringSetting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Custom Music: plays the player's own .ogg, .mp3 and .wav files from "stellar/music" in the game folder in
 * place of Minecraft's background music. Off by default. Nothing is downloaded or streamed.
 */
public class CustomMusicModule extends Module {
	public static final String[] ORDERS = {"Shuffle", "In order", "Repeat one"};

	/** Unbound until the player picks keys (Controls, or the Custom Music screen). */
	public static final KeyMapping PLAY_PAUSE = Keybinds.controls("key.stellar.music_play_pause", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping NEXT = Keybinds.controls("key.stellar.music_next", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping PREVIOUS = Keybinds.controls("key.stellar.music_previous", InputConstants.UNKNOWN.getValue());

	public final NumberSetting volume = add(new NumberSetting("volume", "Music volume", 60, 0, 100, 5, "%"));
	public final ModeSetting order = add(new ModeSetting("order", "Play order", "Shuffle", ORDERS));
	public final NumberSetting crossfade = add(new NumberSetting("crossfade", "Crossfade", 3, 0, 10, 0.5, "s"));
	public final BooleanSetting menuMusic = add(new BooleanSetting("menu_music", "Replace menu music", true));
	public final BooleanSetting gameMusic = add(new BooleanSetting("game_music", "Replace in-game music", true));
	public final BooleanSetting pauseWithGame = add(new BooleanSetting("pause_with_game", "Pause when the game is paused", false));
	public final BooleanSetting toast = add(new BooleanSetting("toast", "Announce each track", true));
	/** Which subfolder plays where; "" is every track. */
	public final StringSetting menuPlaylist = add(new StringSetting("menu_playlist", "Playlist in menus", ""));
	public final StringSetting singleplayerPlaylist = add(new StringSetting("singleplayer_playlist", "Playlist in singleplayer", ""));
	public final StringSetting multiplayerPlaylist = add(new StringSetting("multiplayer_playlist", "Playlist on servers", ""));

	public CustomMusicModule() {
		super("custom_music", "Custom Music", "Plays your own music files (.ogg, .mp3, .wav) in place of Minecraft's background music.",
			Category.WORLD, false);
	}

	public boolean replaces(CustomMusic.Place place) {
		return place == CustomMusic.Place.MENU ? menuMusic.get() : gameMusic.get();
	}

	public StringSetting playlistSetting(CustomMusic.Place place) {
		return switch (place) {
			case MENU -> menuPlaylist;
			case SINGLEPLAYER -> singleplayerPlaylist;
			case MULTIPLAYER -> multiplayerPlaylist;
		};
	}

	public String playlistFor(CustomMusic.Place place) {
		return playlistSetting(place).get();
	}

	@Override
	public void tick(Minecraft mc) {
		CustomMusic.tick(mc);
	}

	@Override
	public Screen screen(Screen parent) {
		return new MusicScreen(parent);
	}
}
