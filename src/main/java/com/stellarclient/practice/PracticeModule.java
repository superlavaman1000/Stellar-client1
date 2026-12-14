package com.stellarclient.practice;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

/** Stellar Practice: fight a bot in your own practice world, with kits, arenas and difficulties. */
public class PracticeModule extends Module {
	public final ModeSetting kit = add(new ModeSetting("kit", "Kit", PracticeKit.SWORD.displayName,
		Arrays.stream(PracticeKit.values()).map(k -> k.displayName).toArray(String[]::new)));
	public final ModeSetting arena = add(new ModeSetting("arena", "Arena", PracticeArena.PLATFORM.displayName,
		Arrays.stream(PracticeArena.values()).map(a -> a.displayName).toArray(String[]::new)));
	public final ModeSetting difficulty = add(new ModeSetting("difficulty", "Bot", BotDifficulty.NORMAL.displayName,
		Arrays.stream(BotDifficulty.values()).map(d -> d.displayName).toArray(String[]::new)));
	public final BooleanSetting infiniteTotems = add(new BooleanSetting("infinite_totems", "Bot has infinite totems", false));
	public final BooleanSetting autoRestart = add(new BooleanSetting("auto_restart", "Start the next round automatically", true));

	/** The launcher's Practice button starts the game with -Dstellar.practice=true. */
	private boolean launchHandled = !Boolean.getBoolean("stellar.practice");

	public PracticeModule() {
		super("practice", "Stellar Practice", "Fight a practice bot with real kits in your own arena world.", Category.PRACTICE, true);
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
		if (!launchHandled && mc.gui.screen() instanceof TitleScreen) {
			launchHandled = true;
			PracticeWorld.open(mc);
		}
		PracticeWorld.tick(mc);
	}
}
