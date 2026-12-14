package com.stellarclient.module;

import com.stellarclient.hud.StellarHud;
import com.stellarclient.movement.ToggleKeyModule;
import com.stellarclient.pvp.CrosshairModule;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Every module in Stellar Client, in menu order. New feature modules get added here. */
public final class Modules {
	public static final CrosshairModule CROSSHAIR = new CrosshairModule();
	public static final ToggleKeyModule TOGGLE_SPRINT = new ToggleKeyModule("toggle_sprint", "Toggle Sprint",
		"Tap sprint once to keep sprinting; tap again to stop.", o -> o.keySprint);
	public static final ToggleKeyModule TOGGLE_SNEAK = new ToggleKeyModule("toggle_sneak", "Toggle Sneak",
		"Tap sneak once to keep sneaking; tap again to stop.", o -> o.keyShift);

	private static final List<Module> ALL = new ArrayList<>();

	static {
		ALL.add(CROSSHAIR);
		ALL.addAll(StellarHud.MODULES);
		ALL.add(TOGGLE_SPRINT);
		ALL.add(TOGGLE_SNEAK);
	}

	private Modules() {
	}

	public static List<Module> all() {
		return Collections.unmodifiableList(ALL);
	}

	public static Module byId(String id) {
		for (Module m : ALL) {
			if (m.id().equals(id)) return m;
		}
		return null;
	}
}
