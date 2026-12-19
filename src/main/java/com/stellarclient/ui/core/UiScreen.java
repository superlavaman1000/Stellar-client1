package com.stellarclient.ui.core;

import com.stellarclient.ui.Backdrop;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.UiScale;
import com.stellarclient.ui.UiTheme;
import com.stellarclient.ui.anim.Clock;
import com.stellarclient.ui.anim.Ease;
import com.stellarclient.ui.anim.Tween;
import com.stellarclient.ui.render.Paint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Base class for Stellar screens built with the toolkit. Build your nodes once in the constructor
 * (add them to {@link #root}{@code .tree}), position them in {@link #layout(int, int)} (runs on open and on
 * every resize), and the screen does the rest: background (the End backdrop outside a world, the blurred
 * world inside one), open animation, sounds, hover, focus, tooltips, overlays and input routing.
 *
 * <pre>{@code
 * public final class MyScreen extends UiScreen {
 *     private final Button ok;
 *     public MyScreen() {
 *         super(Component.literal("My screen"));
 *         ok = root.tree.add(Button.primary("Done", this::onClose));
 *     }
 *     @Override protected void layout(int w, int h) {
 *         ok.bounds(w / 2f - 40, h - 40, 80, Tokens.H_CONTROL);
 *     }
 * }
 * }</pre>
 */
public abstract class UiScreen extends Screen {
	protected final UiRoot root = new UiRoot();
	protected final Clock clock = new Clock();
	private final Tween openFade = new Tween(0);
	private boolean opened;
	/** Set false to skip the open/close sounds (e.g. pages that swap inside one screen). */
	protected boolean sounds = true;
	/** Set false to keep the vanilla dim off in a world (e.g. the HUD editor wants the world clearer). */
	protected float worldDim = 0.25f;
	/**
	 * Set true to replay the open fade and rise each time the screen comes back after another screen
	 * (e.g. the title screen after Options), so returning feels the same as opening. Off by default.
	 */
	protected boolean fadeOnReturn;
	/** The "Stellar menu size" factor this screen was last laid out for. */
	private float laidOutFor = 1f;

	protected UiScreen(Component title) {
		super(title);
		//? if <1.21.9
		/*minecraft = Minecraft.getInstance(); font = minecraft.font; // 26.x screens get these in the constructor, 1.21.2 to 1.21.8 ones in init()*/
		root.deferTooltip = true;
	}

	/** True while a modal dialog is open on this screen; Stellar's in-game toasts wait until it closes. */
	public boolean modalOpen() {
		return root.hasModal();
	}

	/**
	 * The top layer, drawn after Stellar's in-game toasts and before vanilla's deferred tooltips
	 * ({@code ScreenBackdropMixin}): this screen's tooltip, so a toast never covers it.
	 */
	public void extractTopLayer(GuiGraphicsExtractor g) {
		root.renderDeferredTooltip(g);
	}

	@Override
	public void added() {
		super.added();
		if (opened && fadeOnReturn) openFade.from(0, 1, Tokens.OPEN_MS, Ease.OUT_CUBIC);
	}

	/**
	 * False for a screen that must stay in Minecraft's own GUI pixels (the HUD editor, which shows the HUD at
	 * its real size, and the world map with its one-pixel-per-block zoom). Everything else follows
	 * "Stellar menu size" on the Customize page, see {@link UiScale}.
	 */
	public boolean usesUiScale() {
		return !(this instanceof com.stellarclient.map.WorldMapScreen);
	}

	/**
	 * True once a screen has been checked on a light colour scheme: every colour it draws comes from
	 * {@link Tokens} (or {@link Tokens#g}). Other screens keep the dark scheme while Light is selected, see
	 * {@link UiTheme}.
	 */
	public boolean themeAware() {
		return false;
	}

	/** Start of a frame: the colour scheme this screen draws in, and a new layout when the menu size changed. */
	private void beginFrame() {
		UiTheme.use(themeAware());
		if (minecraft != null && laidOutFor != UiScale.factorFor(this)) {
			//? if >=1.21.9 {
			resize(minecraft.getWindow().getGuiScaledWidth(), minecraft.getWindow().getGuiScaledHeight());
			//?} else {
			/*resize(minecraft, minecraft.getWindow().getGuiScaledWidth(), minecraft.getWindow().getGuiScaledHeight());
			*///?}
		}
	}

	/** Place the nodes for this screen size. Called on open and on every resize. */
	protected abstract void layout(int width, int height);

	@Override
	protected final void init() {
		super.init();
		// "Stellar menu size": lay out in the space the window has at that scale (drawing and the mouse follow).
		laidOutFor = UiScale.factorFor(this);
		if (laidOutFor != 1f) {
			width = Math.max(1, (int) Math.ceil(minecraft.getWindow().getGuiScaledWidth() / laidOutFor));
			height = Math.max(1, (int) Math.ceil(minecraft.getWindow().getGuiScaledHeight() / laidOutFor));
		}
		UiTheme.use(themeAware());
		root.resize(width, height);
		layout(width, height);
		if (!opened) {
			opened = true;
			openFade.from(0, 1, Tokens.OPEN_MS, Ease.OUT_CUBIC);
			if (sounds) Sfx.open();
			onOpened();
		}
	}

	/** Called once, the first time the screen is shown. */
	protected void onOpened() {
	}

	/** True while any toolkit screen is open (used to force the menu blur radius). */
	public static boolean isOpen() {
		return Minecraft.getInstance().gui.screen() instanceof UiScreen;
	}

	/** Whether the world is visible behind this screen. */
	protected boolean inWorld() {
		return minecraft != null && minecraft.level != null;
	}

	//? if >=26.4 {
	/*// 26.4 screens get the mouse and frame time from the graphics; Stellar screens keep receiving them as before.
	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		extractBackground(g, g.mouseX(), g.mouseY(), g.partialTicks());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		extractRenderState(g, g.mouseX(), g.mouseY(), g.partialTicks());
	}

	*///?}
	//? if !=1.21.2 <26.4
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		beginFrame();
		clock.tick();
		if (inWorld()) {
			//? if =1.21.2 {
			/*if (Tokens.menuBlur()) renderBlurredBackground();
			*///?} else
			if (Tokens.menuBlur()) g.blurBeforeThisStratum();
			float dim = Math.min(0.9f, worldDim * UiTheme.dimScale());
			if (dim > 0) Paint.rect(g, 0, 0, width, height, (Math.round(dim * 255) << 24));
		} else {
			drawBackdrop(g, mouseX, mouseY);
		}
	}

	/** Draws the background outside a world. Default: the shared End backdrop. */
	protected void drawBackdrop(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		Backdrop.shared().draw(g, mouseX, mouseY, width, height, clock.dt);
	}

	/**
	 * True while typing anywhere on this screen should reach it (e.g. a "type to search" page). Characters only
	 * arrive while the window's text input is on; a focused {@code TextField} turns it on by itself, this keeps
	 * it on with nothing focused.
	 */
	protected boolean typeAnywhere() {
		return false;
	}

	//? if !=1.21.2 <26.4
	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		//? if <1.21.9
		//com.stellarclient.compat.cursor.CursorTypes.beginFrame();
		if (typeAnywhere()) com.stellarclient.ui.widgets.TextField.textInput(this, true);
		else com.stellarclient.ui.widgets.TextField.textInput(this, false);
		UiTheme.use(themeAware());
		float a = openFade.update(clock.dt);
		g.pose().pushMatrix();
		g.pose().translate(0, (1f - a) * Tokens.RISE);
		Paint.resetAlpha();
		Paint.pushAlpha(a);
		root.render(g, mouseX, mouseY - (1f - a) * Tokens.RISE, clock.dt, clock.time, width, height);
		Paint.resetAlpha();
		g.pose().popMatrix();
		//? if =1.21.2 {
		/*super.render(g, mouseX, mouseY, partialTick); // vanilla widgets, if a screen adds any
		*///?}
		//? if >=26.4 {
		/*super.extractRenderState(g); // vanilla widgets, if a screen adds any
		*///?}
		//? if !=1.21.2 <26.4
		super.extractRenderState(g, mouseX, mouseY, partialTick); // vanilla widgets, if a screen adds any
		//? if <1.21.9
		//com.stellarclient.compat.cursor.CursorTypes.endFrame();
	}

	//? if =1.21.2 {
	/*// 1.21.2's Screen draws with render() and passes plain numbers for input: route both into the 26.3-style
	// methods above (the background is drawn by render() itself, so renderBackground() draws nothing).
	@Override
	public void render(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		extractBackground(g, mouseX, mouseY, partialTick);
		extractRenderState(g, mouseX, mouseY, partialTick);
	}

	@Override
	public void renderBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		return mouseClicked(new MouseButtonEvent(mouseX, mouseY, button), false);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		return mouseReleased(new MouseButtonEvent(mouseX, mouseY, button));
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
		return mouseDragged(new MouseButtonEvent(mouseX, mouseY, button), dx, dy);
	}

	@Override
	public boolean keyPressed(int key, int scancode, int modifiers) {
		return keyPressed(new KeyEvent(key, scancode, modifiers));
	}

	@Override
	public boolean charTyped(char c, int modifiers) {
		return charTyped(new CharacterEvent(c, modifiers));
	}
	*///?}

	//? if >=1.21.9
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (root.mouseClicked(event.x(), event.y(), event.button())) return true;
		//? if >=1.21.9 {
		return super.mouseClicked(event, doubleClick);
		//?} else {
		/*return super.mouseClicked(event.x(), event.y(), event.button());
		*///?}
	}

	//? if >=1.21.9
	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (root.mouseReleased(event.x(), event.y(), event.button())) return true;
		//? if >=1.21.9 {
		return super.mouseReleased(event);
		//?} else {
		/*return super.mouseReleased(event.x(), event.y(), event.button());
		*///?}
	}

	//? if >=1.21.9
	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (root.mouseDragged(event.x(), event.y(), event.button(), dx, dy)) return true;
		//? if >=1.21.9 {
		return super.mouseDragged(event, dx, dy);
		//?} else {
		/*return super.mouseDragged(event.x(), event.y(), event.button(), dx, dy);
		*///?}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (root.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	//? if >=1.21.9
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (root.keyPressed(event)) return true;
		//? if =1.21.2 {
		/*return super.keyPressed(event.key(), event.keycode(), event.modifiers());
		*///?} else if >=1.21.9 {
		return super.keyPressed(event);
		//?} else {
		/*return super.keyPressed(event.key(), event.scancode(), event.modifiers());
		*///?}
	}

	//? if >=1.21.9
	@Override
	public boolean charTyped(CharacterEvent event) {
		if (root.charTyped(event)) return true;
		//? if >=1.21.9 {
		return super.charTyped(event);
		//?} else {
		/*return super.charTyped((char) event.codepoint(), event.modifiers());
		*///?}
	}

	//? if <1.21.9 && !=1.21.2 {
	/*// Before 1.21.9 vanilla hands screens plain numbers: turn them into the event objects the methods above take,
	// so Stellar's screens override one set of methods on every version.
	@Override
	public void removed() {
		super.removed();
		com.stellarclient.compat.cursor.CursorTypes.reset();
	}

	@Override
	public final boolean mouseClicked(double x, double y, int button) {
		return mouseClicked(MouseButtonEvent.of(x, y, button), false);
	}

	@Override
	public final boolean mouseReleased(double x, double y, int button) {
		return mouseReleased(MouseButtonEvent.of(x, y, button));
	}

	@Override
	public final boolean mouseDragged(double x, double y, int button, double dx, double dy) {
		return mouseDragged(MouseButtonEvent.of(x, y, button), dx, dy);
	}

	@Override
	public final boolean keyPressed(int key, int scancode, int modifiers) {
		return keyPressed(new KeyEvent(key, scancode, modifiers));
	}

	@Override
	public final boolean charTyped(char c, int modifiers) {
		return charTyped(new CharacterEvent(c, modifiers));
	}
	*///?}

	@Override
	public void onClose() {
		if (sounds) Sfx.close();
		super.onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
