package com.stellarclient.module;

import com.stellarclient.cosmetics.CosmeticsModule;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.focus.FocusModule;
import com.stellarclient.movement.ToggleKeyModule;
import com.stellarclient.streamer.StreamerModule;
import com.stellarclient.performance.BoostModule;
import com.stellarclient.pvp.CrosshairModule;
import com.stellarclient.settings.StellarSettingsModule;
import com.stellarclient.social.SocialModule;
import com.stellarclient.visual.FullbrightModule;
import com.stellarclient.visual.ItemViewModule;
import com.stellarclient.visual.OverlaysModule;
import com.stellarclient.visual.ZoomModule;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Every module in Stellar Client, in menu order. New feature modules get added here. */
public final class Modules {
	public static final StellarSettingsModule SETTINGS = new StellarSettingsModule();
	public static final CrosshairModule CROSSHAIR = new CrosshairModule();
	public static final ZoomModule ZOOM = new ZoomModule();
	public static final FullbrightModule FULLBRIGHT = new FullbrightModule();
	public static final OverlaysModule OVERLAYS = new OverlaysModule();
	public static final ItemViewModule ITEM_VIEW = new ItemViewModule();
	public static final ToggleKeyModule TOGGLE_SPRINT = new ToggleKeyModule("toggle_sprint", "Toggle Sprint",
		"Tap sprint once to keep sprinting; tap again to stop.", o -> o.keySprint);
	public static final ToggleKeyModule TOGGLE_SNEAK = new ToggleKeyModule("toggle_sneak", "Toggle Sneak",
		"Tap sneak once to keep sneaking; tap again to stop.", o -> o.keyShift);

	public static final CosmeticsModule COSMETICS = new CosmeticsModule();
	public static final SocialModule SOCIAL = new SocialModule();
	public static final BoostModule BOOST = new BoostModule();
	public static final StreamerModule STREAMER = new StreamerModule();
	public static final FocusModule FOCUS = new FocusModule();
	public static final com.stellarclient.chat.ChatModule CHAT = new com.stellarclient.chat.ChatModule();

	private static final List<Module> ALL = new ArrayList<>();

	static {
		ALL.add(BOOST);
		ALL.add(FOCUS);
		ALL.add(CROSSHAIR);
		ALL.add(ZOOM);
		ALL.add(FULLBRIGHT);
		ALL.add(OVERLAYS);
		ALL.add(ITEM_VIEW);
		ALL.addAll(StellarHud.MODULES);
		ALL.add(TOGGLE_SPRINT);
		ALL.add(TOGGLE_SNEAK);
		ALL.add(COSMETICS);
		ALL.add(CHAT);
		ALL.add(SOCIAL);
		ALL.add(STREAMER);
		ALL.add(SETTINGS);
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
