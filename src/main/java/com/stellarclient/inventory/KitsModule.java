package com.stellarclient.inventory;

import com.stellarclient.data.ServerRules;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.social.Notifications;
import com.stellarclient.ui.Tokens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Kits for creative mode: save your inventory under a name and load it again later, from the Kits screen or
 * with a key of its own per kit. Loading works in creative mode and in singleplayer worlds with cheats (see
 * {@link Kits}); elsewhere a key press only says so. The kit keys work while the module is on.
 */
public class KitsModule extends Module {
	/** The shortest time between two loads by key. */
	private static final long COOLDOWN_MS = 500;
	private long lastLoad;

	public KitsModule() {
		super("kits", "Kits", "Save your inventory (hotbar, backpack, armor and offhand) as a named kit and load it again in creative mode, or in a singleplayer world with cheats. Each kit can have its own key.",
			Category.INVENTORY, false);
	}

	@Override
	public Screen screen(Screen parent) {
		return new KitsScreen(parent);
	}

	@Override
	public void tick(Minecraft mc) {
		boolean allowed = enabled && ServerRules.allows(id()) && mc.player != null && mc.gui.screen() == null;
		long now = System.currentTimeMillis();
		for (Kits.Kit kit : Kits.list()) {
			if (kit.unbound()) continue;
			KeyMapping k = kit.mapping();
			boolean clicked = false;
			while (k.consumeClick()) clicked = true;
			boolean down = k.isDown();
			// A new press only: key-repeat clicks while it is held don't count.
			boolean fresh = (clicked || down) && !kit.wasDown;
			kit.wasDown = down;
			if (!fresh || !allowed || now - lastLoad < COOLDOWN_MS) continue;
			lastLoad = now;
			Kits.Result r = Kits.apply(mc, kit);
			Notifications.toast(r.title(), r.message(), r.ok() ? Tokens.SUCCESS : Tokens.WARNING);
		}
	}
}
