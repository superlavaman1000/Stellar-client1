package com.stellarclient.pvp;

import com.stellarclient.data.ServerRules;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.Modal;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Asks before a preset, profile or shared config switches the Crystal Optimizer on: some servers forbid it. */
public final class CrystalPrompt extends UiScreen {
	private final Screen parent;
	private final Consumer<Boolean> answer;
	private boolean on;

	CrystalPrompt(Screen parent, Consumer<Boolean> answer) {
		super(Component.literal("Crystal Optimizer"));
		this.parent = parent;
		this.answer = answer;
		this.sounds = false;
	}

	@Override
	protected void layout(int width, int height) {
	}

	@Override
	protected void onOpened() {
		String here = ServerRules.allows("crystal_optimizer") ? "" : " " + ServerRules.currentName() + " is one of them, so it stays off there either way.";
		Modal m = new Modal("Turn on the Crystal Optimizer?", "This setup wants to turn it on. It removes an End Crystal from your screen the moment you hit it, "
			+ "before the server confirms it broke. Some servers forbid that and may ban you for it, so check the rules of the server you play on."
			+ here + " Stellar only asks this once; you can change it any time in Stellar PvP Engine.");
		m.width(250);
		m.dismissOnOutside = false;
		m.button(Button.secondary("Leave it off", m::close).back());
		m.button(Button.primary("Turn it on", () -> {
			on = true;
			m.close();
		}));
		m.onClose(() -> {
			answer.accept(on);
			minecraft.gui.setScreen(parent);
		});
		root.open(m);
	}

	/** Esc without the dialog (it closes the dialog first) counts as no. */
	@Override
	public void onClose() {
		answer.accept(on);
		minecraft.gui.setScreen(parent);
	}
}
