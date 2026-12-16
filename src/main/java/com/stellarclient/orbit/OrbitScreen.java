package com.stellarclient.orbit;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.StellarClient;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.gui.ProfilesScreen;
import com.stellarclient.gui.StellarMenuScreen;
import com.stellarclient.gui.WardrobeScreen;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.performance.BoostScreen;
import com.stellarclient.social.Notifications;
import com.stellarclient.social.SocialScreen;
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
 */
public class OrbitScreen extends Screen {
	private record Action(String icon, String label, Runnable run, BooleanSupplier active) {
	}

	private static final int RADIUS = 78;
	private static final int DEAD_ZONE = 18;

	private final List<Action> actions;
	private final long openedAt = System.currentTimeMillis();
	private int hovered = -1;
	private boolean done;
	/** Set by the game test to pretend the mouse points at an action. */
	public int forcedHover = -1;

	public OrbitScreen() {
		super(Component.literal("Stellar Orbit"));
		Minecraft mc = Minecraft.getInstance();
		actions = List.of(
			new Action("☰", "Profiles", () -> open(new ProfilesScreen(null)), () -> false),
			new Action("✦", "Cosmetics", () -> toggle(Modules.COSMETICS), () -> Modules.COSMETICS.enabled),
			new Action("☺", "Friends", () -> open(new SocialScreen(null)), () -> false),
			new Action("⚑", "Waypoint", () -> {
				Waypoints.Waypoint w = Waypoints.addHere(mc, null);
				if (w != null) Notifications.toast("Waypoint added", w.name + " at " + w.x + ", " + w.y + ", " + w.z, w.color);
			}, () -> false),
			new Action("◎", "Focus", () -> toggle(Modules.FOCUS), () -> Modules.FOCUS.enabled),
			new Action("⚡", "Performance", () -> open(new BoostScreen(null)), () -> false),
			new Action("▣", "Toggle HUD", () -> StellarHud.hidden = !StellarHud.hidden, () -> !StellarHud.hidden),
			new Action("◉", "Streamer", () -> toggle(Modules.STREAMER), () -> Modules.STREAMER.enabled),
			new Action("✦", "Store", () -> open(new com.stellarclient.gui.ShopScreen(null)), () -> false),
			new Action("⚙", "Settings", () -> open(new StellarMenuScreen(null)), () -> false));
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

	private int cx() {
		return width / 2;
	}

	private int cy() {
		return height / 2;
	}

	private double angleOf(int i) {
		return -Math.PI / 2 + i * Math.PI * 2 / actions.size();
	}

	private int pick(double mx, double my) {
		double dx = mx - cx();
		double dy = my - cy();
		if (dx * dx + dy * dy < DEAD_ZONE * DEAD_ZONE) return -1;
		double angle = Math.atan2(dy, dx) + Math.PI / 2;
		double slice = Math.PI * 2 / actions.size();
		int i = (int) Math.round(angle / slice);
		return ((i % actions.size()) + actions.size()) % actions.size();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		// No dark background: the world stays visible behind the ring.
		hovered = forcedHover >= 0 ? forcedHover : pick(mx, my);
		float open = Math.min(1, (System.currentTimeMillis() - openedAt) / 140f);
		float ease = 1 - (1 - open) * (1 - open);
		int r = (int) (RADIUS * (0.6f + 0.4f * ease));

		// Orbit ring of dots.
		for (int i = 0; i < 72; i++) {
			double a = i * Math.PI * 2 / 72;
			int x = cx() + (int) Math.round(Math.cos(a) * r);
			int y = cy() + (int) Math.round(Math.sin(a) * r);
			g.fill(x, y, x + 1, y + 1, Theme.withAlpha(Theme.LAVENDER, 0x55));
		}
		// Pointer from the center toward the hovered action.
		if (hovered >= 0) {
			double a = angleOf(hovered);
			for (int d = DEAD_ZONE; d < r - 16; d += 3) {
				int x = cx() + (int) Math.round(Math.cos(a) * d);
				int y = cy() + (int) Math.round(Math.sin(a) * d);
				g.fill(x, y, x + 2, y + 2, Theme.withAlpha(Theme.CYAN, 0xAA));
			}
		}

		// Center: the hovered action's name, or a hint.
		Theme.rounded(g, cx() - 14, cy() - 14, 28, 28, 3, 0xEB0E0E18);
		g.centeredText(font, "✦", cx(), cy() - 4, Theme.LAVENDER);
		String center = hovered >= 0 ? actions.get(hovered).label() : "Stellar Orbit";
		int tw = font.width(center) + 12;
		Theme.rounded(g, cx() - tw / 2, cy() + 20, tw, 14, 2, 0xD00E0E18);
		g.centeredText(font, center, cx(), cy() + 23, hovered >= 0 ? Theme.TEXT : Theme.TEXT_DIM);

		for (int i = 0; i < actions.size(); i++) {
			Action action = actions.get(i);
			double a = angleOf(i);
			int x = cx() + (int) Math.round(Math.cos(a) * r);
			int y = cy() + (int) Math.round(Math.sin(a) * r);
			boolean hover = i == hovered;
			int size = hover ? 30 : 26;
			int bg = hover ? Theme.withAlpha(Theme.PRIMARY, 0xE6) : 0xE6161624;
			Theme.rounded(g, x - size / 2, y - size / 2, size, size, 3, bg);
			if (action.active().getAsBoolean()) g.fill(x - 3, y + size / 2 - 3, x + 3, y + size / 2 - 2, Theme.GOOD);
			g.centeredText(font, action.icon(), x, y - 4, hover ? Theme.TEXT : Theme.LAVENDER);
		}

		String hint = hold() ? "Let go to choose · Esc to close" : "Click to choose · Esc to close";
		g.centeredText(font, hint, cx(), cy() + r + 22, Theme.withAlpha(Theme.TEXT, 0x99));
	}

	@Override
	public void tick() {
		// In Hold mode, letting go of the Orbit key picks whatever the mouse points at.
		InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(StellarClient.OPEN_ORBIT);
		if (!hold() || done || forcedHover >= 0 || StellarClient.OPEN_ORBIT.isUnbound()) return;
		if (key.getType() == InputConstants.Type.KEYBOARD && !InputConstants.isKeyDown(key.getValue())) choose(hovered);
	}

	private static boolean hold() {
		return com.stellarclient.input.Keybinds.ORBIT_BIND.is(com.stellarclient.input.Keybind.Mode.HOLD);
	}

	private void choose(int index) {
		if (done) return;
		done = true;
		minecraft.gui.setScreen(null);
		if (index >= 0) actions.get(index).run().run();
	}

	/** Runs an action by its label (used by the game test). */
	public void choose(String label) {
		for (int i = 0; i < actions.size(); i++) if (actions.get(i).label().equals(label)) choose(i);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int i = pick(event.x(), event.y());
		if (i >= 0) {
			choose(i);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		// Hold mode on a mouse button: letting go of it chooses.
		if (hold() && !done && forcedHover < 0 && StellarClient.OPEN_ORBIT.matchesMouse(event)) {
			choose(hovered);
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		// Toggle mode: pressing the Orbit key again picks what the mouse points at (or closes).
		if (!hold() && StellarClient.OPEN_ORBIT.matches(event)) {
			choose(hovered);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
