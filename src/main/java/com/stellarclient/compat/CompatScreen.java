//? if <1.21.6 && !=1.21.2 {
/*package com.stellarclient.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

// What Stellar's screens extend instead of Screen on older Minecraft (a build replacement of "extends Screen",
// docs/port/1.21.4.md), so they are written once against the newer Screen:
// - input arrives as event records (1.21.9): the old int/double callbacks are passed on to the event methods,
//   and the event methods (what super.keyPressed(event) reaches) go back to the old ones;
// - the background is drawn before render() (1.21.6): ScreenBackdropMixin calls extractBackground before
//   render, and Screen.render's own renderBackground call does nothing;
// - resize(width, height) (26.1).
public abstract class CompatScreen extends net.minecraft.client.gui.screens.Screen {
	protected CompatScreen(Component title) {
		super(title);
	}

	// Background, drawn before render() like on newer Minecraft.
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.renderBackground(g, mouseX, mouseY, partialTick);
	}

	@Override
	public void renderBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		// Drawn already, before render (see extractBackground).
	}

	@Override
	public void resize(Minecraft minecraft, int width, int height) {
		resize(width, height);
	}

	public void resize(int width, int height) {
		super.resize(this.minecraft, width, height);
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		return mouseClicked(new MouseButtonEvent(x, y, button), false);
	}

	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return super.mouseClicked(event.x(), event.y(), event.button());
	}

	@Override
	public boolean mouseReleased(double x, double y, int button) {
		return mouseReleased(new MouseButtonEvent(x, y, button));
	}

	public boolean mouseReleased(MouseButtonEvent event) {
		return super.mouseReleased(event.x(), event.y(), event.button());
	}

	@Override
	public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
		return mouseDragged(new MouseButtonEvent(x, y, button), dx, dy);
	}

	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return super.mouseDragged(event.x(), event.y(), event.button(), dx, dy);
	}

	@Override
	public boolean keyPressed(int key, int scancode, int modifiers) {
		return keyPressed(new KeyEvent(key, scancode, modifiers));
	}

	public boolean keyPressed(KeyEvent event) {
		return super.keyPressed(event.key(), event.scancode(), event.modifiers());
	}

	@Override
	public boolean keyReleased(int key, int scancode, int modifiers) {
		return keyReleased(new KeyEvent(key, scancode, modifiers));
	}

	public boolean keyReleased(KeyEvent event) {
		return super.keyReleased(event.key(), event.scancode(), event.modifiers());
	}

	@Override
	public boolean charTyped(char c, int modifiers) {
		return charTyped(new CharacterEvent(c, modifiers));
	}

	public boolean charTyped(CharacterEvent event) {
		return super.charTyped((char) event.codepoint(), event.modifiers());
	}
}
*///?}
