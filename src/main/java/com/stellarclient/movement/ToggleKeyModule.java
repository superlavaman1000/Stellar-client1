package com.stellarclient.movement;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

/**
 * Turns a hold key (sprint, sneak) into a toggle: tap once to start, tap again to stop.
 * Works like vanilla's own toggle option, but per key and switchable from the Stellar menu.
 */
public class ToggleKeyModule extends Module {
	private final java.util.function.Function<Options, KeyMapping> key;
	private boolean toggled;

	public ToggleKeyModule(String id, String name, String description, java.util.function.Function<Options, KeyMapping> key) {
		super(id, name, description, Category.MOVEMENT, false);
		this.key = key;
	}

	public boolean isToggled() {
		return enabled && toggled;
	}

	@Override
	protected void onDisable() {
		if (toggled) {
			toggled = false;
			Minecraft mc = Minecraft.getInstance();
			if (mc.options != null) key.apply(mc.options).setDown(false);
		}
	}

	@Override
	public void tick(Minecraft mc) {
		if (!enabled || mc.player == null) {
			if (toggled && mc.options != null) key.apply(mc.options).setDown(false);
			toggled = false;
			return;
		}
		KeyMapping mapping = key.apply(mc.options);
		boolean pressed = false;
		while (mapping.consumeClick()) pressed = true;
		if (pressed && mc.gui.screen() == null) {
			toggled = !toggled;
			if (!toggled) mapping.setDown(false);
		}
		if (toggled && mc.gui.screen() == null) mapping.setDown(true);
	}
}
