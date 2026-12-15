package com.stellarclient.module;

import com.stellarclient.setting.Setting;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A Stellar feature that can be switched on and off and configured from the Right Shift menu. */
public abstract class Module {
	/** No keybind. */
	public static final int NO_KEY = -1;

	private final String id;
	private final String name;
	private final String description;
	private final Category category;
	private final boolean enabledByDefault;
	private final List<Setting<?>> settings = new ArrayList<>();

	public boolean enabled;
	public boolean favorite;
	/** Key that toggles this module in game (an InputConstants key code), or NO_KEY. */
	public int keybind = NO_KEY;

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

	public String id() {
		return id;
	}

	public String name() {
		return name;
	}

	public String description() {
		return description;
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

	/** Restores this module's defaults. Favorites and keybinds are kept. */
	public void resetToDefaults() {
		setEnabled(enabledByDefault);
		settings.forEach(Setting::reset);
	}
}
