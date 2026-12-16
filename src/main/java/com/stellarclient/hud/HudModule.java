package com.stellarclient.hud;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * One piece of the Stellar HUD (FPS, CPS, keystrokes, ...).
 *
 * Position: x/y are distances in GUI pixels from the anchored screen edges. An element on the
 * right half is anchored to the right edge, so it stays put when the window is resized.
 */
public abstract class HudModule extends Module {
	private final int defaultX;
	private final int defaultY;
	private final boolean defaultRight;
	private final boolean defaultBottom;

	public int x;
	public int y;
	public boolean anchorRight;
	public boolean anchorBottom;

	public final NumberSetting scale = add(new NumberSetting("scale", "Scale", 1.0, 0.5, 2.0, 0.05, "x"));
	public final BooleanSetting background = add(new BooleanSetting("background", "Background", true));
	public final NumberSetting backgroundOpacity = add(new NumberSetting("background_opacity", "Background opacity", 60, 0, 100, 5, "%"));
	public final ColorSetting textColor = add(new ColorSetting("text_color", "Text color", Theme.TEXT));
	private static final int DEFAULT_ACCENT = 0xFFA78BFA;
	public final ColorSetting accentColor = add(new ColorSetting("accent_color", "Accent color", DEFAULT_ACCENT));
	/** Locked elements can't be moved or resized in the HUD editor. */
	public final BooleanSetting locked = add(new BooleanSetting("locked", "Lock position", false));

	protected HudModule(String id, String name, String description, int x, int y, boolean right, boolean bottom) {
		this(id, name, description, Category.HUD, true, x, y, right, bottom);
	}

	protected HudModule(String id, String name, String description, Category category, boolean enabledByDefault,
		int x, int y, boolean right, boolean bottom) {
		super(id, name, description, category, enabledByDefault);
		this.defaultX = x;
		this.defaultY = y;
		this.defaultRight = right;
		this.defaultBottom = bottom;
		resetPosition();
	}

	@Override
	protected void onEnable() {
		HudPlacement.placeIfOverlapping(this);
	}

	public void resetPosition() {
		x = defaultX;
		y = defaultY;
		anchorRight = defaultRight;
		anchorBottom = defaultBottom;
	}

	@Override
	public void resetToDefaults() {
		super.resetToDefaults();
		resetPosition();
	}

	/** Unscaled width of the content this frame. */
	public abstract int width(Minecraft mc);

	/** Unscaled height of the content this frame. */
	public abstract int height(Minecraft mc);

	/** Whether there is anything to draw right now (e.g. no armor means no armor panel). */
	public boolean shouldRender(Minecraft mc) {
		return true;
	}

	/** Draws the content with its top-left corner at (left, top), unscaled. */
	public abstract void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top);

	/** Optional full-screen layer drawn under the HUD elements (e.g. a low-health edge glow). */
	public void renderScreenOverlay(GuiGraphicsExtractor g, Minecraft mc) {
	}

	// ---------- size & position on screen ----------

	private int contentWidth(Minecraft mc) {
		return shouldRender(mc) ? width(mc) : mc.font.width(name()) + 12;
	}

	private int contentHeight(Minecraft mc) {
		return shouldRender(mc) ? height(mc) : mc.font.lineHeight + 6;
	}

	/** Width before scaling, including the editor placeholder when there's nothing to show. */
	public int unscaledWidth(Minecraft mc) {
		return contentWidth(mc);
	}

	/** Height before scaling, including the editor placeholder when there's nothing to show. */
	public int unscaledHeight(Minecraft mc) {
		return contentHeight(mc);
	}

	public float scaleFactor() {
		return scale.get().floatValue();
	}

	public int screenWidth(Minecraft mc) {
		return Math.round(contentWidth(mc) * scaleFactor());
	}

	public int screenHeight(Minecraft mc) {
		return Math.round(contentHeight(mc) * scaleFactor());
	}

	public int screenLeft(Minecraft mc, int screenW) {
		int w = screenWidth(mc);
		int left = anchorRight ? screenW - x - w : x;
		return Math.max(0, Math.min(screenW - w, left)); // stay on screen after a resize
	}

	public int screenTop(Minecraft mc, int screenH) {
		int h = screenHeight(mc);
		int top = anchorBottom ? screenH - y - h : y;
		return Math.max(0, Math.min(screenH - h, top));
	}

	@Override
	public int previewHeight() {
		return 44;
	}

	@Override
	public void drawPreview(GuiGraphicsExtractor g, Minecraft mc, int x, int y, int w, int h) {
		int pw = screenWidth(mc);
		int ph = screenHeight(mc);
		if (pw > w || ph > h) return;
		drawAt(g, mc, x + (w - pw) / 2, y + (h - ph) / 2);
	}

	/** Moves the element so its top-left is at (left, top), choosing the nearest edges as anchors. */
	public void moveTo(Minecraft mc, int left, int top, int screenW, int screenH) {
		int w = screenWidth(mc);
		int h = screenHeight(mc);
		anchorRight = left + w / 2 > screenW / 2;
		anchorBottom = top + h / 2 > screenH / 2;
		x = anchorRight ? screenW - left - w : left;
		y = anchorBottom ? screenH - top - h : top;
	}

	/** Draws the element at its configured position and scale. */
	public final void draw(GuiGraphicsExtractor g, Minecraft mc) {
		drawAt(g, mc, screenLeft(mc, g.guiWidth()), screenTop(mc, g.guiHeight()));
	}

	public final void drawAt(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		drawAt(g, mc, left, top, scaleFactor());
	}

	/** Draws the element at an explicit scale (the HUD editor glides between sizes with this). */
	public final void drawAt(GuiGraphicsExtractor g, Minecraft mc, int left, int top, float s) {
		g.pose().pushMatrix();
		g.pose().translate(left, top);
		g.pose().scale(s, s);
		if (shouldRender(mc)) {
			render(g, mc, 0, 0);
		} else {
			// Placeholder shown in the HUD editor when there's nothing to display yet.
			int w = contentWidth(mc);
			int h = contentHeight(mc);
			Theme.panel(g, 0, 0, w, h, 0x6609090F);
			g.text(mc.font, name(), 6, 3, Theme.TEXT_DIM, true);
		}
		g.pose().popMatrix();
	}

	// ---------- colors ----------

	/** Panel color from the background settings (fully transparent when the background is off). */
	public int panelColor() {
		if (!background.get()) return 0;
		int alpha = (int) Math.round(backgroundOpacity.get() * 2.55);
		return (alpha << 24) | (Theme.BACKGROUND & 0xFFFFFF);
	}

	public int text() {
		return textColor.get();
	}

	public int accent() {
		// An accent left at its default follows the selected theme.
		if (accentColor.get() == DEFAULT_ACCENT && com.stellarclient.module.Modules.SETTINGS.themeHud.get()) return Theme.LAVENDER;
		return accentColor.get();
	}

	/** Panel plus a thin accent strip on its left edge. */
	protected void accentPanel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		int panel = panelColor();
		if ((panel >>> 24) > 0) Theme.panel(g, x, y, w, h, panel);
		if (background.get()) g.fill(x, y + 1, x + 1, y + h - 1, accent());
	}
}
