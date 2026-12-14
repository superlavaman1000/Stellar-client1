package com.stellarclient.module;

import com.stellarclient.hud.StellarHud;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Every module in Stellar Client, in menu order. New feature modules get added here. */
public final class Modules {
	private static final List<Module> ALL = new ArrayList<>();

	static {
		ALL.addAll(StellarHud.MODULES);
	}

	private Modules() {
	}

	public static List<Module> all() {
		return Collections.unmodifiableList(ALL);
	}
}
