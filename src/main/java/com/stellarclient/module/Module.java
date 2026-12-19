package com.stellarclient.module;

import com.stellarclient.input.Keybind;
import com.stellarclient.input.Keybind.Mode;
import com.stellarclient.input.Keybinds;
import com.stellarclient.setting.Setting;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A Stellar feature that can be switched on and off and configured from the Right Shift menu. */
public abstract class Module {
	private final String id;
	private final String name;
	private final String description;
	private final Category category;
	private final boolean enabledByDefault;
	private final List<Setting<?>> settings = new ArrayList<>();

	public boolean enabled;
	public boolean favorite;
	private Keybind bind;

	protected Module(String id, String name, String description, Category category, boolean enabledByDefault) {
		this.id = id;
		this.name = name;
		this.description = description;
		this.category = category;
		this.enabledByDefault = enabledByDefault;
		this.enabled = enabledByDefault;
	}

	protected <S extends Setting<?>> S add(S setting) {
		settings.add(setting);
		return setting;
	}

	/** Adds a setting under its own heading on the settings page (and, optionally, a tooltip for its row). */
	protected <S extends Setting<?>> S add(String section, S setting) {
		setting.setSection(section);
		return add(setting);
	}

	protected <S extends Setting<?>> S add(String section, S setting, String hint) {
		setting.setHint(hint);
		return add(section, setting);
	}

	/**
	 * The settings its page lists, in order. Usually {@link #settings()}; a page that gathers options from
	 * several modules (Customize) adds theirs here. Each setting is still saved by the module that owns it.
	 */
	public List<Setting<?>> pageSettings() {
		return settings();
	}

	public String id() {
		return id;
	}

	public String name() {
		return name;
	}

	public String description() {
		return description;
	}

	/** This module's key. Created on first use, after the subclass is built. */
	public final Keybind bind() {
		if (bind == null) bind = createBind();
		return bind;
	}

	/** Toggle modules switch on and off (or stay on while held); others open their page. */
	protected Keybind createBind() {
		if (hasToggle()) {
			return new Keybind(Keybinds.moduleMapping(id), false,
				m -> m == Mode.HOLD ? "on only while held" : "press to turn on or off", Mode.TOGGLE, Mode.HOLD);
		}
		return new Keybind(Keybinds.moduleMapping(id), false, m -> "opens it", Mode.PRESS);
	}

	/** True for modules that read their own key (Zoom, Freelook) instead of being switched by it. */
	public boolean handlesOwnKey() {
		return false;
	}

	/** The key a player has bound to this mapping in Controls, or null when it is unbound. */
	protected static String boundKey(KeyMapping key) {
		if (key == null || key.isUnbound()) return null;
		return key.getTranslatedKeyMessage().getString();
	}

	public Category category() {
		return category;
	}

	public List<Setting<?>> settings() {
		return Collections.unmodifiableList(settings);
	}

	public void toggle() {
		setEnabled(!enabled);
	}

	/** Sets the state without running enable/disable hooks (used when loading a config). */
	public void setEnabledQuietly(boolean on) {
		enabled = on;
	}

	public void setEnabled(boolean on) {
		if (on == enabled) return;
		if (on && com.stellarclient.data.ServerRules.blockEnable(this)) return; // this server's rules forbid it
		enabled = on;
		if (on) onEnable();
		else onDisable();
	}

	protected void onEnable() {
	}

	protected void onDisable() {
	}

	/** False for always-on modules such as Stellar Settings: the menu shows no on/off switch. */
	/** A screen of its own that opens instead of the settings page, or null. */
	public net.minecraft.client.gui.screens.Screen screen(net.minecraft.client.gui.screens.Screen parent) {
		return null;
	}

	public boolean hasToggle() {
		return true;
	}

	/** Called every client tick, whether or not the module is enabled. */
	public void tick(Minecraft mc) {
	}

	/** Height of the live preview drawn at the top of this module's settings page, or 0 for none. */
	public int previewHeight() {
		return 0;
	}

	/** Draws the settings-page preview inside the given box. */
	public void drawPreview(GuiGraphicsExtractor g, Minecraft mc, int x, int y, int w, int h) {
	}

	/**
	 * Called after this module's settings were read from a saved config or profile, with the saved settings:
	 * the place to carry over a value that was saved under an older name.
	 */
	public void migrate(com.google.gson.JsonObject savedSettings) {
	}

	/** Restores this module's defaults. Favorites and keybinds are kept. */
	public void resetToDefaults() {
		setEnabled(enabledByDefault);
		settings.forEach(Setting::reset);
	}
}
