package com.stellarclient.orbit;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.stellarclient.StellarClient;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.gui.ProfilesScreen;
import com.stellarclient.gui.StellarMenuScreen;
import com.stellarclient.gui.ShopScreen;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.performance.BoostScreen;
import com.stellarclient.social.Notifications;
import com.stellarclient.social.SocialScreen;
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
import com.stellarclient.waypoints.Waypoints;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Stellar Orbit: hold the Orbit key, point at an action, let go. Clicking an action works too.
 * A radial menu over the world (no blur, so you keep seeing the game).
 */
public class OrbitScreen extends UiScreen {
	private record Action(String icon, String label, Runnable run, BooleanSupplier active) {
	}

	private static final float RADIUS = 80;
	private static final float DEAD_ZONE = 18;
	private static final float BUBBLE = 14;
	private static final float CORE = 24;

	private final List<Action> actions;
	private final Spring[] hover;
	private int hoverIndex = -1;
	private boolean done;
	/** Set by the game test to pretend the mouse points at an action. */
	public int forcedHover = -1;

	public OrbitScreen() {
		super(Component.literal("Stellar Orbit"));
		sounds = false; // a hold-and-release menu: no open/close whoosh, only hover ticks and the click
		worldDim = 0;
		Minecraft mc = Minecraft.getInstance();
		actions = List.of(
			new Action(Icons.PROFILES, "Profiles", () -> open(new ProfilesScreen(null)), () -> false),
			new Action(Icons.SPARKLE, "Cosmetics", () -> toggle(Modules.COSMETICS), () -> Modules.COSMETICS.enabled),
			new Action(Icons.FRIENDS, "Friends", () -> open(new SocialScreen(null)), () -> false),
			new Action("map-pin", "Waypoint", () -> {
				Waypoints.Waypoint w = Waypoints.addHere(mc, null);
				if (w != null) Notifications.toast("Waypoint added", w.name + " at " + w.x + ", " + w.y + ", " + w.z, w.color);
			}, () -> false),
			new Action("eye", "Focus", () -> toggle(Modules.FOCUS), () -> Modules.FOCUS.enabled),
			new Action("rocket-launch", "Performance", () -> open(new BoostScreen(null)), () -> false),
			new Action(Icons.EDIT_HUD, "Toggle HUD", () -> StellarHud.hidden = !StellarHud.hidden, () -> !StellarHud.hidden),
			new Action("video-camera", "Streamer", () -> toggle(Modules.STREAMER), () -> Modules.STREAMER.enabled),
			new Action(Icons.STORE, "Store", () -> open(new ShopScreen(null)), () -> false),
			new Action(Icons.SETTINGS, "Settings", () -> open(new StellarMenuScreen(null)), () -> false));
		hover = new Spring[actions.size()];
		for (int i = 0; i < hover.length; i++) hover[i] = Spring.hover();
		root.tree.add(new Ring());
	}

	@Override
	protected void layout(int w, int h) {
		root.tree.children().getFirst().bounds(0, 0, w, h);
	}

	private void open(Screen screen) {
		done = true;
		minecraft.gui.setScreen(screen);
	}

	private void toggle(Module module) {
		module.toggle();
		StellarConfig.save();
		Notifications.toast(module.name(), module.enabled ? "On" : "Off", module.enabled ? Theme.GOOD : Theme.TEXT_FAINT);
	}

	private float cx() {
		return width / 2f;
	}

	private float cy() {
		return height / 2f;
	}

	private double angleOf(int i) {
		return -Math.PI / 2 + i * Math.PI * 2 / actions.size();
	}

	private int actionAt(double mx, double my) {
		double dx = mx - cx();
		double dy = my - cy();
		if (dx * dx + dy * dy < DEAD_ZONE * DEAD_ZONE) return -1;
		double angle = Math.atan2(dy, dx) + Math.PI / 2;
		double slice = Math.PI * 2 / actions.size();
		int i = (int) Math.round(angle / slice);
		return ((i % actions.size()) + actions.size()) % actions.size();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		clock.tick();
		// No blur and no dim: the world stays visible. A soft shade behind the ring keeps it readable.
		Paint.glow(g, cx(), cy(), RADIUS + 70, RADIUS + 70, 0x8C000000);
	}

	@Override
	public void tick() {
		// In Hold mode, letting go of the Orbit key picks whatever the mouse points at.
		InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(StellarClient.OPEN_ORBIT);
		if (!hold() || done || forcedHover >= 0 || StellarClient.OPEN_ORBIT.isUnbound()) return;
		if (key.getType() == com.stellarclient.compat.Keys.KEYBOARD && !com.stellarclient.compat.Keys.isDown(key.getValue())) choose(hoverIndex);
	}

	private static boolean hold() {
		return com.stellarclient.input.Keybinds.ORBIT_BIND.is(com.stellarclient.input.Keybind.Mode.HOLD);
	}

	private void choose(int index) {
		if (done) return;
		done = true;
		if (index >= 0) Sfx.click();
		minecraft.gui.setScreen(null);
		if (index >= 0) actions.get(index).run().run();
	}

	/** Runs an action by its label (used by the game test). */
	public void choose(String label) {
		for (int i = 0; i < actions.size(); i++) if (actions.get(i).label().equals(label)) choose(i);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int i = actionAt(event.x(), event.y());
		if (i >= 0) {
			choose(i);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		// Hold mode on a mouse button: letting go of it chooses.
		//? if >=1.21.9
		if (hold() && !done && forcedHover < 0 && StellarClient.OPEN_ORBIT.matchesMouse(event)) {
		//? else
		//if (hold() && !done && forcedHover < 0 && StellarClient.OPEN_ORBIT.matchesMouse(event.button())) {
			choose(hoverIndex);
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		// Toggle mode: pressing the Orbit key again picks what the mouse points at (or closes).
		//? if >=1.21.9
		if (!hold() && StellarClient.OPEN_ORBIT.matches(event)) {
		//? else
		//if (!hold() && StellarClient.OPEN_ORBIT.matches(event.key(), event.scancode())) {
			choose(hoverIndex);
			return true;
		}
		return super.keyPressed(event);
	}

	/** The whole radial menu, drawn around the screen centre. */
	private final class Ring extends Node {
		private final Tween open = new Tween(0).from(0, 1, Tokens.OPEN_MS, Ease.OUT_CUBIC);
		private final Spring pointer = Spring.smooth();
		private final Spring pointerAlpha = Spring.hover();
		private float age;
		private boolean pointerSet;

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
			int now = forcedHover >= 0 ? forcedHover : actionAt(c.mx, c.my);
			if (now != hoverIndex && now >= 0 && !done) Sfx.hover();
			hoverIndex = now;
			age += c.dt * 1000f;
			float o = open.update(c.dt);
			float r = RADIUS * (0.86f + 0.14f * o);
			float cx = cx();
			float cy = cy();

			// Orbit track.
			Paint.ring(c.g, cx, cy, r, 1, Theme.withAlpha(0xFFFFFF, 0x1C));
			Paint.ring(c.g, cx, cy, r - 22, 1, Theme.withAlpha(0xFFFFFF, 0x0A));

			// Pointer from the centre toward the hoverIndex action (eases round the shortest way).
			float pa = pointerAlpha.update(hoverIndex >= 0 ? 1 : 0, c.dt);
			if (hoverIndex >= 0) {
				float target = (float) angleOf(hoverIndex);
				if (!pointerSet) {
					pointer.snap(target);
					pointerSet = true;
				}
				float cur = pointer.value();
				while (target - cur > Math.PI) target -= (float) (Math.PI * 2);
				while (target - cur < -Math.PI) target += (float) (Math.PI * 2);
				pointer.update(target, c.dt);
			}
			if (pa > 0.01f && pointerSet) {
				double a = pointer.value();
				float cos = (float) Math.cos(a);
				float sin = (float) Math.sin(a);
				Paint.pushAlpha(pa);
				for (float d = CORE + 6; d < r - BUBBLE - 4; d += 4) {
					float f = (d - CORE) / (r - CORE);
					Paint.circle(c.g, cx + cos * d, cy + sin * d, 0.9f + f * 0.6f, Theme.withAlpha(Tokens.accentHover(), Math.round(0x40 + 0x90 * f)));
				}
				Paint.circle(c.g, cx + cos * (CORE + 1), cy + sin * (CORE + 1), 2.2f, Tokens.accent());
				Paint.popAlpha();
			}

			// Centre: the hoverIndex action's icon and name, or the Stellar mark.
			Paint.shadow(c.g, cx - CORE, cy - CORE, CORE * 2, CORE * 2, CORE, 10, 2, Tokens.SHADOW);
			Paint.circle(c.g, cx, cy, CORE, Tokens.PANEL);
			Paint.ring(c.g, cx, cy, CORE, 1, hoverIndex >= 0 ? Theme.withAlpha(Tokens.accent(), 0xAA) : Tokens.HAIRLINE);
			Action hv = hoverIndex >= 0 ? actions.get(hoverIndex) : null;
			Icons.drawCentered(c.g, hv != null ? hv.icon() : Icons.SPARKLE, Icons.Weight.FILL, cx, cy, 16, hv != null ? Tokens.TEXT : Tokens.accentHover());

			// Name chip under the centre: the action's name, and a short hint (kept narrow so it clears the bubbles).
			String label = hv != null ? hv.label() : "Stellar Orbit";
			String hint = hold() ? "Let go to choose" : "Click to choose";
			float lw = Math.max(Text.width(TextRole.LABEL, label), Text.width(TextRole.CAPTION, hint)) + 14;
			float ly = cy + CORE + 7;
			Paint.rect(c.g, cx - lw / 2f, ly, lw, 23, Tokens.R_PANEL, Tokens.PANEL);
			Paint.outline(c.g, cx - lw / 2f, ly, lw, 23, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
			Text.drawCentered(c.g, TextRole.LABEL, label, cx, ly + 8, hv != null ? Tokens.TEXT : Tokens.TEXT_BODY);
			Text.drawCentered(c.g, TextRole.CAPTION, hint, cx, ly + 16.5f, Tokens.TEXT_MUTED);

			// The actions.
			for (int i = 0; i < actions.size(); i++) {
				Action action = actions.get(i);
				float a = 1f;
				if (Tokens.motion()) {
					float delay = Math.min(i * Tokens.STAGGER_MS * 0.6f, Tokens.STAGGER_MAX_MS - Tokens.OPEN_MS);
					a = Ease.OUT_CUBIC.apply(Math.max(0, Math.min(1, (age - delay) / Tokens.OPEN_MS)));
				}
				if (a <= 0.01f) continue;
				float h = hover[i].update(i == hoverIndex ? 1 : 0, c.dt);
				double ang = angleOf(i);
				float rr = r * (0.9f + 0.1f * a);
				float bx = cx + (float) Math.cos(ang) * rr;
				float by = cy + (float) Math.sin(ang) * rr;
				float size = BUBBLE + 2.5f * h;
				Paint.pushAlpha(a);
				if (h > 0.01f) Paint.glow(c.g, bx, by, size * 1.9f, size * 1.9f, Theme.withAlpha(Tokens.accent(), Math.round(0x55 * h)));
				Paint.circle(c.g, bx, by, size, Theme.mix(Tokens.PANEL, Tokens.accent(), h));
				Paint.ring(c.g, bx, by, size, 1, Theme.mix(Tokens.HAIRLINE, Tokens.accentHover(), h));
				Icons.drawCentered(c.g, action.icon(), Icons.Weight.BOLD, bx, by, 11 + 1.5f * h, Theme.mix(Tokens.TEXT_BODY, Tokens.TEXT, h));
				if (action.active().getAsBoolean()) {
					float dx = bx + size * 0.68f;
					float dy = by + size * 0.68f;
					Paint.circle(c.g, dx, dy, 3.4f, Tokens.SURFACE);
					Paint.circle(c.g, dx, dy, 2.3f, Tokens.SUCCESS);
				}
				Paint.popAlpha();
			}

		}
	}
}
