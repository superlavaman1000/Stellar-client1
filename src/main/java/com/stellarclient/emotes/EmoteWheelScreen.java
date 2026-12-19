package com.stellarclient.emotes;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.CosmeticIcons;
import com.stellarclient.gui.WardrobeScreen;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.social.Notifications;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Ease;
import com.stellarclient.ui.anim.Spring;
import com.stellarclient.ui.anim.Tween;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The emote wheel: hold the emote key, flick the mouse towards one of your eight emotes and let go to play
 * it (or, with the key set to Toggle, press it and click). Drawn over the world like Stellar Orbit. Clicking
 * the middle opens the Wardrobe to change what's on the wheel.
 */
public class EmoteWheelScreen extends UiScreen {
	private static final float RADIUS = 74;
	private static final float DEAD_ZONE = 22;
	private static final float BUBBLE = 19;
	private static final float CORE = 22;

	private final Spring[] hover = new Spring[EmoteWheel.SLOTS];
	private int hoverIndex = -1;
	private boolean done;
	/** Set by the game test to pretend the mouse points at a slot. */
	public int forcedHover = -1;

	public EmoteWheelScreen() {
		super(Component.literal("Emote wheel"));
		sounds = false;
		worldDim = 0;
		for (int i = 0; i < hover.length; i++) hover[i] = Spring.hover();
		root.tree.add(new Wheel());
	}

	@Override
	protected void layout(int w, int h) {
		root.tree.children().getFirst().bounds(0, 0, w, h);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static KeyMapping key() {
		return Modules.EMOTES.key;
	}

	private static boolean hold() {
		return Modules.EMOTES.holdMode();
	}

	private float cx() {
		return width / 2f;
	}

	private float cy() {
		return height / 2f;
	}

	private static double angleOf(int i) {
		return -Math.PI / 2 + i * Math.PI * 2 / EmoteWheel.SLOTS;
	}

	/** The slot the mouse points at, or -1 near the middle. */
	private int slotAt(double mx, double my) {
		double dx = mx - cx();
		double dy = my - cy();
		if (dx * dx + dy * dy < DEAD_ZONE * DEAD_ZONE) return -1;
		double slice = Math.PI * 2 / EmoteWheel.SLOTS;
		int i = (int) Math.round((Math.atan2(dy, dx) + Math.PI / 2) / slice);
		return ((i % EmoteWheel.SLOTS) + EmoteWheel.SLOTS) % EmoteWheel.SLOTS;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		clock.tick();
		Paint.glow(g, cx(), cy(), RADIUS + 70, RADIUS + 70, 0x8C000000);
	}

	@Override
	public void tick() {
		// Hold mode: letting go of the key plays what the mouse points at.
		if (!hold() || done || forcedHover >= 0 || key().isUnbound()) return;
		InputConstants.Key bound = KeyMappingHelper.getBoundKeyOf(key());
		if (bound.getType() == com.stellarclient.compat.Keys.KEYBOARD && !com.stellarclient.compat.Keys.isDown(bound.getValue())) choose(hoverIndex);
	}

	/** Closes the wheel and plays the emote in a slot (nothing for an empty slot or -1). */
	public void choose(int slot) {
		if (done) return;
		done = true;
		minecraft.gui.setScreen(null);
		Cosmetic emote = EmoteWheel.get(slot);
		if (emote == null) return;
		String why = Emotes.play(emote);
		if (why == null) Sfx.click();
		else Notifications.toast(emote.displayName, why, Theme.TEXT_FAINT);
	}

	private void editWheel() {
		done = true;
		Sfx.click();
		minecraft.gui.setScreen(new WardrobeScreen(null).slot(Cosmetic.Slot.EMOTE));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != 0) return super.mouseClicked(event, doubleClick);
		int i = slotAt(event.x(), event.y());
		if (i >= 0) choose(i);
		else editWheel();
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		//? if >=1.21.9
		if (hold() && !done && forcedHover < 0 && key().matchesMouse(event)) {
		//? else
		//if (hold() && !done && forcedHover < 0 && key().matchesMouse(event.button())) {
			choose(hoverIndex);
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		//? if >=1.21.9
		if (!hold() && key().matches(event)) {
		//? else
		//if (!hold() && key().matches(event.key(), event.scancode())) {
			choose(hoverIndex);
			return true;
		}
		return super.keyPressed(event);
	}

	private final class Wheel extends Node {
		private final Tween open = new Tween(0).from(0, 1, Tokens.OPEN_MS, Ease.OUT_CUBIC);

		@Override
		public boolean interactive() {
			return false;
		}

		@Override
		public CursorType cursor() {
			return CursorTypes.ARROW;
		}

		@Override
		protected void draw(Ctx c) {
			int now = forcedHover >= 0 ? forcedHover : slotAt(c.mx, c.my);
			if (now != hoverIndex && now >= 0 && !done && EmoteWheel.get(now) != null) Sfx.hover();
			hoverIndex = now;
			float o = Tokens.motion() ? open.update(c.dt) : 1;
			float r = RADIUS * (0.86f + 0.14f * o);
			float cx = cx();
			float cy = cy();
			Paint.pushAlpha(o);
			Paint.ring(c.g, cx, cy, r, 1, Theme.withAlpha(0xFFFFFF, 0x1C));

			Cosmetic pointed = EmoteWheel.get(hoverIndex);
			Cosmetic current = Emotes.playing();
			for (int i = 0; i < EmoteWheel.SLOTS; i++) {
				Cosmetic emote = EmoteWheel.get(i);
				float h = hover[i].update(i == hoverIndex && emote != null ? 1 : 0, c.dt);
				double ang = angleOf(i);
				float bx = cx + (float) Math.cos(ang) * r;
				float by = cy + (float) Math.sin(ang) * r;
				float size = BUBBLE + 3f * h;
				if (emote == null) {
					// An empty slot: a faint ring with a plus.
					Paint.circle(c.g, bx, by, BUBBLE - 4, Theme.withAlpha(Tokens.PANEL, 0x90));
					Paint.ring(c.g, bx, by, BUBBLE - 4, 1, Tokens.HAIRLINE);
					Paint.rect(c.g, bx - 3, by - 0.5f, 6, 1, Tokens.TEXT_FAINT);
					Paint.rect(c.g, bx - 0.5f, by - 3, 1, 6, Tokens.TEXT_FAINT);
					continue;
				}
				int rc = emote.rarity.color();
				if (h > 0.01f) Paint.glow(c.g, bx, by, size * 1.8f, size * 1.8f, Theme.withAlpha(rc, Math.round(0x60 * h)));
				Paint.circle(c.g, bx, by, size, Theme.mix(Tokens.PANEL, Theme.mix(Tokens.PANEL, rc, 0.35f), h));
				Paint.ring(c.g, bx, by, size, 1 + 0.5f * h, Theme.mix(Theme.withAlpha(rc, 0x90), rc, h));
				Identifier icon = CosmeticIcons.icon(emote);
				float s = size * 1.55f;
				if (icon != null) Paint.image(c.g, icon, bx - s / 2f, by - s / 2f, s, s, 0, 0, 0, 1, 1, 0xFFFFFFFF);
				else Icons.drawCentered(c.g, "person-arms-spread", Icons.Weight.FILL, bx, by, size, Tokens.TEXT_BODY);
				if (emote == current) {
					float dx = bx + size * 0.7f;
					float dy = by + size * 0.7f;
					Paint.circle(c.g, dx, dy, 3.4f, Tokens.SURFACE);
					Paint.circle(c.g, dx, dy, 2.3f, Tokens.SUCCESS);
				}
			}

			// The middle: what you're pointing at, or how to use the wheel.
			Paint.shadow(c.g, cx - CORE, cy - CORE, CORE * 2, CORE * 2, CORE, 10, 2, Tokens.SHADOW);
			Paint.circle(c.g, cx, cy, CORE, Tokens.PANEL);
			Paint.ring(c.g, cx, cy, CORE, 1, pointed != null ? Theme.withAlpha(pointed.rarity.color(), 0xC0) : Tokens.HAIRLINE);
			Icons.drawCentered(c.g, hoverIndex < 0 ? Icons.COSMETICS : "person-arms-spread", Icons.Weight.FILL, cx, cy, 15,
				pointed != null ? Tokens.TEXT : hoverIndex < 0 ? Tokens.accentHover() : Tokens.TEXT_FAINT);
			String label;
			String hint;
			if (pointed != null) {
				label = pointed.displayName;
				String why = Emotes.blocked(pointed);
				hint = why != null ? why : hold() ? "Let go to play" : "Click to play";
			} else if (hoverIndex >= 0) {
				label = "Empty slot";
				hint = "Add emotes in the Wardrobe";
			} else {
				label = EmoteWheel.count() == 0 ? "No emotes yet" : "Emotes";
				hint = "Click here to change your wheel";
			}
			float lw = Math.max(Text.width(TextRole.LABEL, label), Text.width(TextRole.CAPTION, hint)) + 14;
			float ly = cy + r + BUBBLE + 10;
			Paint.rect(c.g, cx - lw / 2f, ly, lw, 23, Tokens.R_PANEL, Tokens.PANEL);
			Paint.outline(c.g, cx - lw / 2f, ly, lw, 23, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
			Text.drawCentered(c.g, TextRole.LABEL, label, cx, ly + 8, pointed != null ? Tokens.TEXT : Tokens.TEXT_BODY);
			Text.drawCentered(c.g, TextRole.CAPTION, hint, cx, ly + 16.5f, Tokens.TEXT_MUTED);
			Paint.popAlpha();
		}
	}
}
