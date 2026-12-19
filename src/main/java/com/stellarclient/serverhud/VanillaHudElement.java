package com.stellarclient.serverhud;

import com.stellarclient.hud.HudModule;
import com.stellarclient.module.Category;
import com.stellarclient.setting.Setting;
import java.util.List;
import net.minecraft.client.Minecraft;

/**
 * A vanilla, server-driven HUD element (scoreboard, boss bar) that the HUD editor can move and resize.
 *
 * <p>Until it is moved it sits exactly where Minecraft puts it, and follows the window when it is resized.
 * That "vanilla place" is stored as an off-screen y ({@link #VANILLA}), so the editor's undo, Reset, saved
 * layouts and the config all keep it without a setting of their own. Turning the module off hides the
 * element, so its key (Toggle or Hold) shows and hides it.
 */
public abstract class VanillaHudElement extends HudModule {
	/** y at or past this means "where Minecraft puts it". No screen is this tall. */
	public static final int VANILLA = 9999;

	protected VanillaHudElement(String id, String name, String description) {
		super(id, name, description, Category.HUD, true, 0, VANILLA, false, false);
	}

	/** True until the player moves it in the HUD editor. */
	public boolean atVanillaPlace() {
		return y >= VANILLA;
	}

	/** Where Minecraft would put the element's top-left corner, for its scaled size w x h. */
	protected abstract int vanillaLeft(Minecraft mc, int screenW, int w);

	protected abstract int vanillaTop(Minecraft mc, int screenH, int h);

	@Override
	public int screenLeft(Minecraft mc, int screenW) {
		if (!atVanillaPlace()) return super.screenLeft(mc, screenW);
		int w = screenWidth(mc);
		return Math.max(0, Math.min(screenW - w, vanillaLeft(mc, screenW, w)));
	}

	@Override
	public int screenTop(Minecraft mc, int screenH) {
		if (!atVanillaPlace()) return super.screenTop(mc, screenH);
		int h = screenHeight(mc);
		return Math.max(0, Math.min(screenH - h, vanillaTop(mc, screenH, h)));
	}

	@Override
	public void moveTo(Minecraft mc, int left, int top, int screenW, int screenH) {
		// A click without a drag leaves it in the vanilla place (and following the window).
		if (atVanillaPlace() && left == screenLeft(mc, screenW) && top == screenTop(mc, screenH)) return;
		super.moveTo(mc, left, top, screenW, screenH);
	}

	@Override
	protected void onEnable() {
		// Showing it again never moves it (other HUD elements look for a free spot here).
	}

	/** The text and accent colours belong to the server, so they are not offered. */
	@Override
	public List<Setting<?>> settings() {
		// ...and the element draws Minecraft's own sprites, so the HUD style's panel options don't apply either.
		return super.settings().stream().filter(s -> s != textColor && s != accentColor && s != backgroundColor && s != border
			&& s != cornerRadius && s != textShadow && s != ownStyle).toList();
	}
}
