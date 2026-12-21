package com.stellarclient.practice;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

/** Stellar Practice: the Combat Hub map, with 32 kits, a sparring bot and four arenas. */
public class PracticeModule extends Module {
	/** The launcher's Practice button starts the game with -Dstellar.practice=true. */
	private boolean launchHandled = !Boolean.getBoolean("stellar.practice");

	public PracticeModule() {
		super("practice", "Stellar Practice", "Combat Hub: 32 kits, a sparring bot and four arenas in your own world.", Category.PRACTICE, true);
	}

	@Override
	public boolean hasToggle() {
		return false;
	}

	@Override
	public Screen screen(Screen parent) {
		return new PracticeScreen(parent);
	}

	@Override
	public void tick(Minecraft mc) {
		PracticeWorld.tick(mc);
		PingPractice.tick(mc);
		if (!launchHandled && (mc.gui.screen() instanceof TitleScreen || mc.gui.screen() instanceof com.stellarclient.gui.StellarTitleScreen)) {
			launchHandled = true;
			PracticeWorld.open(mc);
		}
	}
}
