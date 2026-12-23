package com.stellarclient.hud;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.NumberSetting;
import java.util.List;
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
	// The rest of an element's own look. Like the three above, they only count while "Own style" is on;
	// otherwise the element wears the global HUD style from the Customize page.
	public final ColorSetting backgroundColor = add(new ColorSetting("background_color", "Background color", Theme.BACKGROUND));
	public final BooleanSetting border = add(new BooleanSetting("border", "Border", false));
	public final NumberSetting cornerRadius = add(new NumberSetting("corner_radius", "Corner roundness", 1, 0, 8, 1, "px"));
	public final BooleanSetting textShadow = add(new BooleanSetting("text_shadow", "Text shadow", true));
	/**
	 * Off: the element follows the global HUD style. On: it uses its own Appearance settings. Changing one of
	 * those switches it on (so does loading a config from before the global style, where they differ from the
	 * defaults). Added last on purpose: a reset or a loaded value for it has the final word.
	 */
	public final BooleanSetting ownStyle = new BooleanSetting("own_style", "Own style", false);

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
		for (com.stellarclient.setting.Setting<?> look : ownLook()) look.onChange(() -> ownStyle.set(true));
		ownStyle.setHint("On: this element keeps its own background, border, corners and text colour. Off: it follows the HUD style on the Customize page.");
		add(ownStyle);
	}

	/** The settings that make up an element's own look (they switch "Own style" on when changed). */
	public List<com.stellarclient.setting.Setting<?>> ownLook() {
		return List.of(background, backgroundOpacity, textColor, backgroundColor, border, cornerRadius, textShadow);
	}

	/** The look to draw with: the element's own while "Own style" is on, else the global HUD style. */
	public HudStyle.Look look() {
		if (!ownStyle.get() || HudStyle.forceGlobal) return HudStyle.global();
		int alpha = (int) Math.round(backgroundOpacity.get() * 2.55);
		return new HudStyle.Look(background.get(), (alpha << 24) | (backgroundColor.get() & 0xFFFFFF), border.get(), accent(), 1f, true,
			cornerRadius.get().floatValue(), textShadow.get(), textColor.get(), 0);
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

	// ---------- asked once per draw ----------

	/** True from {@link #hold} to {@link #release}: one drawing of the element, while its answers below count. */
	private boolean held;
	private boolean sized;
	private boolean heldShown;
	private int heldWidth, heldHeight;
	private HudStyle.Look heldLook;

	/**
	 * Asks the element once whether it shows and how big it is; until {@link #release} its place, size and
	 * drawing all use those answers. Outside of a drawing (editor, previews, tests) every question is asked anew.
	 */
	private void hold(Minecraft mc) {
		held = true;
		forget();
		heldShown = shouldRender(mc);
		if (heldShown) {
			heldLook = look();
			HudStyle.Look before = HudStyle.begin(heldLook);
			try {
				heldWidth = width(mc);
				heldHeight = height(mc);
			} finally {
				HudStyle.end(before);
			}
		} else {
			heldWidth = HudText.width(mc.font, name()) + 12;
			heldHeight = mc.font.lineHeight + 6;
		}
		sized = true;
	}

	private void release() {
		held = false;
		sized = false;
		heldLook = null;
		forget();
	}

	/**
	 * True during one drawing of the element (its visibility and size questions included): what an element works
	 * out for one of them it may keep for the others, until {@link #forget}.
	 */
	protected final boolean holding() {
		return held;
	}

	/** Drops what was kept while {@link #holding}. Called before and after every drawing. */
	protected void forget() {
	}

	/** Optional full-screen layer drawn under the HUD elements (e.g. a low-health edge glow). */
	public void renderScreenOverlay(GuiGraphicsExtractor g, Minecraft mc) {
	}

	// ---------- size & position on screen ----------

	private int contentWidth(Minecraft mc) {
		if (sized) return heldWidth;
		return shouldRender(mc) ? width(mc) : mc.font.width(name()) + 12;
	}

	private int contentHeight(Minecraft mc) {
		if (sized) return heldHeight;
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

	/** The element's size on screen: its own scale times the global HUD size. */
	public float scaleFactor() {
		return scale.get().floatValue() * HudStyle.scale();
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
		draw(g, mc, true);
	}

	/** {@link #draw}, but nothing at all while the element has nothing to show. */
	public final void drawIfShown(GuiGraphicsExtractor g, Minecraft mc) {
		draw(g, mc, false);
	}

	private void draw(GuiGraphicsExtractor g, Minecraft mc, boolean placeholder) {
		boolean mine = !held;
		try {
			if (mine) hold(mc);
			if (heldShown || placeholder) drawAt(g, mc, screenLeft(mc, g.guiWidth()), screenTop(mc, g.guiHeight()));
		} finally {
			if (mine) release();
		}
	}

	public final void drawAt(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		drawAt(g, mc, left, top, scaleFactor());
	}

	/** Draws the element at an explicit scale (the HUD editor glides between sizes with this). */
	public final void drawAt(GuiGraphicsExtractor g, Minecraft mc, int left, int top, float s) {
		boolean mine = !held;
		try {
			if (mine) hold(mc);
			drawHeld(g, mc, left, top, s);
		} finally {
			if (mine) release();
		}
	}

	private void drawHeld(GuiGraphicsExtractor g, Minecraft mc, int left, int top, float s) {
		g.pose().pushMatrix();
		g.pose().translate(left, top);
		g.pose().scale(s, s);
		if (heldShown) {
			HudStyle.Look before = HudStyle.begin(heldLook);
			try {
				render(g, mc, 0, 0);
			} finally {
				HudStyle.end(before);
			}
		} else {
			// Placeholder shown in the HUD editor when there's nothing to display yet.
			Theme.panel(g, 0, 0, heldWidth, heldHeight, 0x6609090F);
			HudText.draw(g, mc.font, name(), 6, 3, Theme.TEXT_DIM, true);
		}
		g.pose().popMatrix();
	}

	// ---------- colors ----------

	/** Panel color from the background settings (fully transparent when the background is off). */
	public int panelColor() {
		HudStyle.Look l = currentLook();
		return l.background() ? l.fill() : 0;
	}

	public int text() {
		return currentLook().text();
	}

	/** The look in force while this element draws; outside drawing (size questions), worked out afresh. */
	protected HudStyle.Look currentLook() {
		HudStyle.Look l = HudStyle.active();
		return l != null ? l : look();
	}

	/** Extra padding (GUI px, may be negative) the look asks for around text. */
	protected int extraPadding() {
		return Math.max(-2, currentLook().padding());
	}

	public int accent() {
		// An accent left at its default follows the selected theme.
		if (accentColor.get() == DEFAULT_ACCENT && com.stellarclient.module.Modules.SETTINGS.themeHud.get()) return Theme.LAVENDER;
		return accentColor.get();
	}

	/** Panel plus a thin accent strip on its left edge. */
	protected void accentPanel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		HudStyle.Look l = currentLook();
		int panel = panelColor();
		if ((panel >>> 24) > 0 || (l.background() && l.border())) Theme.panel(g, x, y, w, h, panel);
		// With rounded corners the strip stops short of them, so it never pokes out of the curve.
		int inset = Math.max(1, Math.round(Math.min(l.radius(), h / 2f - 1)));
		if (l.background() && l.strip()) g.fill(x, y + inset, x + 1, y + h - inset, accent());
	}
}
