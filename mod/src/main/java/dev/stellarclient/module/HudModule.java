package dev.stellarclient.module;

import dev.stellarclient.core.ModuleConfig;
import dev.stellarclient.core.WidgetLayout;
import dev.stellarclient.ui.Theme;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * A HUD module: stable id, category, description, defaults, settings schema and lifecycle hooks.
 *
 * <p>Rendering happens in two steps each frame: {@link #measure} prepares content and returns its size (or
 * null when there is nothing to show, which hides the widget), then {@link #render} draws it at the origin.
 * The renderer handles position and scale.
 */
public abstract class HudModule {
	public final String id;
	public final String name;
	public final String description;
	public final Category category;
	public final String monogram;

	private final List<Setting> settings = new ArrayList<>();
	private ModuleConfig config = new ModuleConfig();
	private boolean showingSample;

	protected HudModule(String id, String name, String description, Category category, String monogram) {
		this.id = id;
		this.name = name;
		this.description = description;
		this.category = category;
		this.monogram = monogram;
		add(Setting.bool("background", "Background", true));
		add(Setting.bool("shadow", "Text shadow", true));
	}

	protected final Setting add(Setting s) {
		settings.add(s);
		return s;
	}

	public final List<Setting> settings() {
		return Collections.unmodifiableList(settings);
	}

	public abstract boolean enabledByDefault();

	public abstract WidgetLayout defaultLayout();

	/** Why the module cannot show live data right now, or null when it can. Shown in the inspector. */
	public String availability(Minecraft mc) {
		return null;
	}

	/** Extra honesty note shown in the inspector, e.g. where a number comes from. */
	public String dataNote() {
		return null;
	}

	/**
	 * Prepares this frame's content. When there is no live data and {@code allowSample} is true, prepares
	 * clearly labelled sample content instead and {@link #isShowingSample()} returns true.
	 */
	public abstract Size measure(Minecraft mc, Font font, boolean allowSample);

	public abstract void render(GuiGraphics g, Minecraft mc, Font font, Size size);

	/** Called when leaving a world or server. Drop per-session state here. */
	public void onDisconnect() {
	}

	protected final void setShowingSample(boolean sample) {
		this.showingSample = sample;
	}

	public final boolean isShowingSample() {
		return showingSample;
	}

	public final void bind(ModuleConfig config) {
		this.config = config;
	}

	public final ModuleConfig config() {
		return config;
	}

	public final String get(Setting s) {
		return s.normalize(config.settings.get(s.id));
	}

	public final String get(String settingId) {
		for (Setting s : settings) {
			if (s.id.equals(settingId)) {
				return get(s);
			}
		}
		throw new IllegalArgumentException(id + " has no setting " + settingId);
	}

	public final boolean bool(String settingId) {
		return Boolean.parseBoolean(get(settingId));
	}

	public final int integer(String settingId) {
		return Integer.parseInt(get(settingId));
	}

	// Shared drawing helpers ---------------------------------------------------------------------

	protected final void background(GuiGraphics g, int w, int h) {
		if (bool("background")) {
			g.fill(0, 0, w, h, Theme.HUD_BG);
		}
	}

	protected final void text(GuiGraphics g, Font font, String s, int x, int y, int color) {
		g.drawString(font, s, x, y, color, bool("shadow"));
	}
}
