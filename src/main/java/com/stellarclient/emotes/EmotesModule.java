package com.stellarclient.emotes;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.input.Keybind;
import com.stellarclient.input.Keybind.Mode;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Emotes: the emote wheel key plays an emote on your player, and other Stellar players' emotes show on
 * theirs. Which emotes are on the wheel is chosen in the Wardrobe.
 */
public class EmotesModule extends Module {
	public final BooleanSetting showOthers = add(new BooleanSetting("show_others", "Show other players' emotes", true));
	public final BooleanSetting thirdPerson = add(new BooleanSetting("third_person_on", "Switch to third person while you emote", true));
	// (Saved as "third_person_on": the old "third_person" was off by default, so everyone starts with it on once.)
	/** How loud emotes' sounds are (yours and other players'); 0 turns them off. */
	public final NumberSetting soundVolume = add(new NumberSetting("sound_volume", "Emote sounds", 60, 0, 100, 5, "%"));

	/** The emote wheel key, shared with Minecraft's Controls screen. */
	public final KeyMapping key = Keybinds.controls("key.stellar.emotes", InputConstants.KEY_B);

	public EmotesModule() {
		super("emotes", "Emotes", "Wave, clap, sit, dance and more from the emote wheel.", Category.COSMETICS, true);
	}

	@Override
	protected Keybind createBind() {
		return new Keybind(key, true, m -> m == Mode.HOLD ? "let go to play" : "press, then click to play", Mode.HOLD, Mode.TOGGLE);
	}

	@Override
	public boolean handlesOwnKey() {
		return true;
	}

	/** True when the wheel is held open and letting go plays; false when it is pressed open and clicked. */
	public boolean holdMode() {
		return bind().is(Mode.HOLD);
	}

	/** How to open the wheel, with the key that is really bound: "Hold B" or "Press B"; null when no key is set. */
	public String keyHint() {
		String k = boundKey(key);
		return k == null ? null : (holdMode() ? "Hold " : "Press ") + k;
	}

	@Override
	public String description() {
		String hint = keyHint();
		if (hint == null) return "No emote wheel key set (Controls). Pick the emotes on your wheel in the Wardrobe.";
		return hint + " for the emote wheel, point at an emote and " + (holdMode() ? "let go" : "click")
			+ ". Pick the eight on your wheel in the Wardrobe. Moving, attacking or taking damage stops an emote; rides go along with you as you walk.";
	}

	@Override
	public void tick(Minecraft mc) {
		int presses = 0;
		while (key.consumeClick()) presses++;
		if (presses > 0 && enabled && mc.player != null && mc.gui.screen() == null) mc.gui.setScreen(new EmoteWheelScreen());
		Emotes.tick(mc);
	}

	@Override
	protected void onDisable() {
		Emotes.stop();
	}
}
