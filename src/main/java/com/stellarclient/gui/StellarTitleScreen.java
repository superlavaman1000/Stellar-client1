package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.StellarClient;
import com.stellarclient.badges.Badges;
import com.stellarclient.data.Links;
import com.stellarclient.cosmetics.PreviewAvatar;
import com.stellarclient.gui.title.Motion;
import com.stellarclient.gui.title.TitleIntro;
import com.stellarclient.gui.title.TitleSky;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.performance.BoostScreen;
import com.stellarclient.performance.StellarBoost;
import com.stellarclient.practice.PracticeWorld;
import com.stellarclient.social.SocialClient;
import com.stellarclient.social.SocialScreen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The Stellar title screen. A galaxy over a glowing planet; the menu down the left with a clear
 * Quit Game button at the bottom; your own player, skin and cosmetics, standing on a podium in the
 * middle; and cards on the right to jump back into your last server, see friends and what's new.
 * Replaces the vanilla title screen while "Stellar title screen" is on.
 *
 * <p>Motion: the first time the game reaches this screen an intro plays (see {@link TitleIntro}); every time it
 * opens the menu flies in with a short stagger; the sky has mouse parallax; buttons glow, slide and pulse when
 * pressed; and opening another screen plays a quick warp out. All of it is time-based, and all of it is off
 * when "Menu animations" is off in Stellar Settings. Arrow keys / Tab and Enter work the menu too.
 */
public class StellarTitleScreen extends Screen {
	private static final Identifier WORDMARK = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/gui/wordmark.png");
	private static final int WORDMARK_W = 512;
	private static final int WORDMARK_H = 171;
	private static final int PAD = 14;
	private static final int CARD_W = 138;
	/** Menu entrance: each element starts this long after the one before, and takes ENTER_MS. */
	private static final int STAGGER_MS = 55;
	private static final int ENTER_MS = 520;
	/** Leaving: the warp out before the next screen opens. Short on purpose: menus must feel fast. */
	private static final int LEAVE_MS = 300;

	/** Shown on the "What's new" card. Keep it short: four lines fit on the smallest screens. */
	private static final String[] NEWS = {
		"Cosmetics preview",
		"New minimap + map",
		"No Fog, Clear Water",
		"Shield colors",
	};

	// 7x7 pixel icons for the menu, '#' is lit.
	private static final String[] ICON_GLOBE = {"..###..", ".#.#.#.", "#..#..#", "#######", "#..#..#", ".#.#.#.", "..###.."};
	private static final String[] ICON_PERSON = {"..###..", "..###..", "..###..", ".......", ".#####.", "#######", "#######"};
	private static final String[] ICON_SWORD = {"......#", ".....#.", "#...#..", ".#.#...", "..#....", ".#.#...", "#......"};
	private static final String[] ICON_GRID = {"###.###", "###.###", "###.###", ".......", "###.###", "###.###", "###.###"};
	private static final String[] ICON_GEAR = {"#.###.#", ".#####.", "##...##", "##...##", "##...##", ".#####.", "#.###.#"};
	private static final String[] ICON_POWER = {"...#...", ".#.#.#.", "#..#..#", "#.....#", "#.....#", ".#...#.", "..###.."};
	private static final String[] ICON_BOLT = {"...##..", "..##...", ".##....", "#####..", "...##..", "..##...", ".##...."};
	private static final String[] ICON_DISCORD = {".##...##.", "#########", "##.###.##", "##.###.##", "#########", ".##...##."};
	private static final int BLURPLE = 0xFF5865F2;
	private static final String[] ICON_PLAY = {".#.....", ".##....", ".###...", ".####..", ".###...", ".##....", ".#....."};

	/** The menu column in keyboard order. */
	private static final String[] FOCUS_ORDER = {"multiplayer", "singleplayer", "practice", "mods", "options", "quit"};
	/** Each menu button hovers on its own note, rising down the column (quit sits low). */
	private static final Map<String, Float> HOVER_PITCH = Map.of(
		"multiplayer", 1.0f, "singleplayer", 1.122f, "practice", 1.26f, "mods", 1.335f, "options", 1.498f, "quit", 0.84f);

	private record Button(String id, int x, int y, int w, int h, Runnable action) {
		boolean contains(double mx, double my) {
			return Ui.inside(mx, my, x, y, w, h);
		}
	}

	private static boolean introPlayed;

	private final List<Button> buttons = new ArrayList<>();
	private final Map<String, Float> hoverAnim = new HashMap<>();
	private final Map<String, Long> pressedAt = new HashMap<>();
	private final Map<String, Long> sweepAt = new HashMap<>();
	private final TitleSky sky = new TitleSky();
	private TitleIntro intro;
	private String hovered;
	private long lastFrame = System.currentTimeMillis();
	private long now = lastFrame;
	private ServerData lastServer;
	// The avatar: drag it to turn it.
	private int avatarX0, avatarY0, avatarX1, avatarY1;
	private boolean dragging;
	private float userSpin;

	// Entrance and exit.
	private long enterStart;
	private boolean wordmarkSettled;
	private long leaveStart = -1;
	private Runnable leaveAction;
	private boolean left;
	private boolean actionRan;
	// The element being drawn: its fade and slide (set by begin()).
	private float fade = 1f;
	// Keyboard focus in FOCUS_ORDER, or -1 when the mouse is in charge.
	private int focus = -1;
	private double lastMouseX = -1, lastMouseY = -1;

	public StellarTitleScreen() {
		super(Component.literal("Stellar Client"));
	}

	/** For tests: the next title screen plays the intro again. */
	public static void replayIntro() {
		introPlayed = false;
	}

	private boolean animate() {
		return Modules.SETTINGS.animations.get();
	}

	@Override
	protected void init() {
		long t = System.currentTimeMillis();
		if (!introPlayed) {
			introPlayed = true;
			if (animate()) {
				intro = new TitleIntro(t);
				enterStart = intro.menuStart();
				wordmarkSettled = true; // the intro hands the wordmark over in place
			} else {
				StellarSounds.play(StellarSounds.STARTUP, 1.0f, 0.7f);
				enterStart = t;
			}
		} else if (left || enterStart == 0) {
			// Coming back from another screen: fly the menu in again.
			enterStart = t;
			wordmarkSettled = false;
			left = false;
		}
		leaveStart = -1;
		leaveAction = null;
		actionRan = false;
		StellarBoost.autoTune(minecraft);
		// The top of your server list: Minecraft keeps the one you joined last up there if you sort it that way,
		// and it's the server most people play anyway.
		try {
			ServerList list = new ServerList(minecraft);
			list.load();
			lastServer = list.size() > 0 ? list.get(0) : null;
		} catch (RuntimeException e) {
			lastServer = null;
		}
	}

	// ---------- rendering ----------

	/** Our own sky instead of vanilla's panorama and blur, which would be drawn and then covered anyway. */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		long t = System.currentTimeMillis();
		sky.update(mouseX, mouseY, width, height, animate());
		float warp = 0;
		float travel = 0;
		if (leaveStart >= 0 && animate()) {
			float p = Motion.clamp01((t - leaveStart) / (float) LEAVE_MS);
			warp = Motion.inCubic(p) * 0.9f + p * 0.1f;
			travel = (t - leaveStart) / 1000f * 2.4f;
		}
		boolean behindIntro = intro != null && intro.hidesMenu(t);
		if (!behindIntro) sky.draw(g, width, height, mouseX, mouseY, animate(), Modules.SETTINGS.starfield.get(), warp, travel);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		now = System.currentTimeMillis();
		float dt = Math.min(0.1f, (now - lastFrame) / 1000f);
		lastFrame = now;
		buttons.clear();
		if (mouseX != lastMouseX || mouseY != lastMouseY) {
			if (lastMouseX >= 0) focus = -1; // the mouse moved: it's in charge again
			lastMouseX = mouseX;
			lastMouseY = mouseY;
		}

		// The warp out finished: open the next screen on the next frame (not in the middle of drawing this one).
		if (leaveStart >= 0 && leaveAction != null && now - leaveStart >= LEAVE_MS) {
			Runnable action = leaveAction;
			leaveAction = null;
			minecraft.schedule(() -> {
				actionRan = true;
				left = true;
				action.run();
			});
		}
		// The action didn't open another screen (it can just do nothing): come back instead of staying dark.
		if (actionRan && minecraft.gui.screen() == this) {
			actionRan = false;
			left = false;
			leaveStart = -1;
			enterStart = now;
			wordmarkSettled = false;
		}

		boolean behindIntro = intro != null && intro.hidesMenu(now);
		if (!behindIntro) drawMenuLayer(g, mouseX, mouseY, dt);

		if (intro != null) {
			if (intro.done(now)) {
				intro = null;
			} else {
				int colW = columnWidth();
				int[] wm = wordmarkRect(colW);
				intro.draw(g, font, width, height, now, WORDMARK, WORDMARK_W, WORDMARK_H, wm[0], wm[1], wm[2], wm[3]);
				if (intro.elapsed(now) > 500 && intro.hidesMenu(now)) {
					String skip = "Click to skip";
					g.text(font, skip, width - PAD - font.width(skip), height - 12, 0x60E8E8F0, false);
				}
			}
		}

		// Leaving: fade to midnight at the end so the next screen comes in from black, not mid-motion.
		if (leaveStart >= 0 && animate()) {
			float k = Motion.inCubic((now - leaveStart - LEAVE_MS * 0.35f) / (LEAVE_MS * 0.65f));
			if (k > 0) g.fill(0, 0, width, height, Motion.fade(TitleSky.MIDNIGHT, k));
		}

		ClickFx.draw(g);
	}

	private int columnWidth() {
		return Math.max(130, Math.min(168, width / 4));
	}

	private void drawMenuLayer(GuiGraphicsExtractor g, int mouseX, int mouseY, float dt) {
		current = g;
		int colW = columnWidth();
		drawMenu(g, mouseX, mouseY, dt, PAD, colW);

		// Cards on the right when there's room for them and the player in the middle.
		int cardsX = width - PAD - CARD_W;
		int middleX0 = PAD + colW + PAD;
		int middleX1 = width - PAD - CARD_W - PAD;
		boolean cards = middleX1 - middleX0 >= 100;
		if (!cards) middleX1 = width - PAD;
		drawProfile(g, mouseX, mouseY, dt);
		if (cards) drawCards(g, mouseX, mouseY, dt, cardsX, 40);
		drawAvatar(g, mouseX, mouseY, dt, middleX0, middleX1);
		if (begin(9, 0, 6)) {
			drawFooter(g);
			end();
		}

		// Hover tick when the pointer (or keyboard focus) moves onto a new button; each menu button has its own note.
		String over = null;
		if (leaveStart < 0) {
			for (Button b : buttons) if (b.contains(mouseX, mouseY)) over = b.id();
			if (focus >= 0) over = FOCUS_ORDER[focus];
		}
		if (over != null && !over.equals(hovered)) {
			hoverSound(over);
			sweepAt.put(over, now);
		}
		hovered = over;
	}

	private void hoverSound(String id) {
		StellarSounds.play(StellarSounds.HOVER, HOVER_PITCH.getOrDefault(id, 1.0f), 0.18f);
	}

	// ---------- entrance / exit for one element ----------

	/**
	 * Starts drawing element number index (its place in the entrance stagger), sliding in from (fromX, fromY).
	 * Returns false when it is not visible at all (skip drawing it). Pair with end().
	 */
	private boolean begin(int index, float fromX, float fromY) {
		if (!animate()) {
			fade = 1;
			g().pose().pushMatrix();
			return true;
		}
		float p = Motion.progress(now, enterStart, index * STAGGER_MS, ENTER_MS);
		float slide = 1 - Motion.outBack(p);
		float alpha = Motion.outCubic(p * 1.4f);
		float ox = fromX * slide;
		float oy = fromY * slide;
		if (leaveStart >= 0) {
			// Out in reverse order, quicker, toward where it came from.
			float q = Motion.inCubic(Motion.progress(now, leaveStart, Math.max(0, 9 - Math.max(0, index)) * 14, LEAVE_MS - 120));
			alpha *= 1 - q;
			ox += fromX * 1.2f * q;
			oy += fromY * 1.2f * q;
		}
		fade = alpha;
		if (alpha < 0.03f) return false;
		g().pose().pushMatrix();
		g().pose().translate(ox, oy);
		return true;
	}

	private void end() {
		g().pose().popMatrix();
		fade = 1;
	}

	// The graphics being drawn into this frame, so begin()/end() don't need it passed around.
	private GuiGraphicsExtractor current;

	private GuiGraphicsExtractor g() {
		return current;
	}

	/** A colour with the current element's fade applied. */
	private int c(int argb) {
		return fade >= 1 ? argb : Motion.fade(argb, fade);
	}

	private float enterProgress(int index) {
		return animate() ? Motion.progress(now, enterStart, index * STAGGER_MS, ENTER_MS) : 1;
	}

	// ---------- menu column ----------

	private int[] wordmarkRect(int w) {
		int bh = height >= 300 ? 22 : 18;
		int gap = height >= 300 ? 5 : 4;
		int wmH = w * WORDMARK_H / WORDMARK_W;
		int menuH = (bh + 4) + gap + (bh + gap) * 3 + 10 + bh;
		int blockH = wmH + 22 + menuH;
		int top = Math.max(10, (height - 16 - blockH) / 2);
		return new int[] {PAD - 4, top, w, wmH};
	}

	private void drawMenu(GuiGraphicsExtractor g, int mx, int my, float dt, int x, int w) {
		current = g;
		int bh = height >= 300 ? 22 : 18;
		int gap = height >= 300 ? 5 : 4;
		int[] wm = wordmarkRect(w);
		int top = wm[1];
		int wmH = wm[3];

		// The wordmark: handed over by the intro already in place, otherwise it fades in first.
		boolean introOwnsWordmark = intro != null;
		if (!introOwnsWordmark && begin(wordmarkSettled ? -20 : 0, -18, 0)) {
			g.blit(RenderPipelines.GUI_TEXTURED, WORDMARK, x - 4, top, 0, 0, w, wmH, WORDMARK_W, WORDMARK_H, WORDMARK_W, WORDMARK_H, c(0xFFFFFFFF));
			end();
		}
		int ty = top + wmH + 2;
		if (begin(1, -14, 0)) {
			g.text(font, "Light Years Ahead.", x + 2, ty, c(0xFFA3A3B8), false);
			end();
		}

		int y = ty + 18;
		menuButton(g, mx, my, dt, 2, "multiplayer", "Multiplayer", ICON_GLOBE, x, y, w, bh + 4, true,
			() -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this)));
		y += bh + 4 + gap;
		menuButton(g, mx, my, dt, 3, "singleplayer", "Singleplayer", ICON_PERSON, x, y, w, bh, false,
			() -> minecraft.gui.setScreen(new SelectWorldScreen(this)));
		y += bh + gap;
		menuButton(g, mx, my, dt, 4, "practice", "Practice Hub", ICON_SWORD, x, y, w, bh, false,
			() -> PracticeWorld.open(minecraft));
		y += bh + gap;
		int half = (w - gap) / 2;
		menuButton(g, mx, my, dt, 5, "mods", "Mods", ICON_GRID, x, y, half, bh, false,
			() -> minecraft.gui.setScreen(new StellarMenuScreen(null)));
		menuButton(g, mx, my, dt, 5, "options", "Options", ICON_GEAR, x + w - half, y, half, bh, false,
			() -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options)));
		y += bh + gap;

		// A hairline, then Quit Game: set apart and red, so it's easy to find and hard to hit by accident.
		if (begin(6, -26, 0)) {
			float grow = enterProgress(6);
			Ui.hGradient(g, x, y + 2, Math.max(1, Math.round(w * Motion.outCubic(grow))), 1, c(0x40FFFFFF), c(0x18FFFFFF), c(0x00FFFFFF));
			end();
		}
		y += 10 - gap;
		quitButton(g, mx, my, dt, 7, x, y, w, bh);
	}

	private boolean focused(String id) {
		return focus >= 0 && FOCUS_ORDER[focus].equals(id);
	}

	/** Press pulse: a quick squeeze and release, about 0.2 s. */
	private float pressScale(String id) {
		Long at = pressedAt.get(id);
		if (at == null || !animate()) return 1;
		float t = (now - at) / 200f;
		if (t >= 1) return 1;
		return 1 - 0.06f * (float) Math.sin(Math.PI * t);
	}

	private void pushPress(GuiGraphicsExtractor g, String id, int x, int y, int w, int h) {
		float s = pressScale(id);
		g.pose().pushMatrix();
		if (s != 1) {
			g.pose().translate(x + w / 2f, y + h / 2f);
			g.pose().scale(s, s);
			g.pose().translate(-(x + w / 2f), -(y + h / 2f));
		}
	}

	/** A light band that sweeps across a button once when you hover it (and now and then on the main one). */
	private void sweep(GuiGraphicsExtractor g, int x, int y, int w, int h, float p, float strength) {
		if (p <= 0 || p >= 1 || !animate()) return;
		float bx = x - 14 + p * (w + 28);
		int a = Math.round(0x50 * strength * (float) Math.sin(p * Math.PI) * fade);
		if (a <= 2) return;
		g.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
		VoxelLogo.quad(g, bx, y, 9, 0, -6, h, Theme.withAlpha(0xFFFFFFFF, a), Theme.withAlpha(0xFFFFFFFF, a / 3));
		VoxelLogo.quad(g, bx + 12, y, 3, 0, -6, h, Theme.withAlpha(0xFFFFFFFF, a / 2), Theme.withAlpha(0xFFFFFFFF, a / 6));
		g.disableScissor();
	}

	private float sweepProgress(String id) {
		Long at = sweepAt.get(id);
		return at == null ? 0 : (now - at) / 480f;
	}

	private void menuButton(GuiGraphicsExtractor g, int mx, int my, float dt, int index, String id, String label, String[] icon,
		int x, int y, int w, int h, boolean primary, Runnable action) {
		boolean over = leaveStart < 0 && (Ui.inside(mx, my, x, y, w, h) || focused(id));
		float a = hover(id, over, dt);
		buttons.add(new Button(id, x, y, w, h, () -> leave(action)));
		if (!begin(index, -26, 0)) return;
		pushPress(g, id, x, y, w, h);
		boolean pressing = pressScale(id) < 1;
		if (primary) {
			// Glowing halo, gradient face, a top highlight, and a light sweep on hover (and every few seconds).
			Theme.rounded(g, x - 2, y - 1, w + 4, h + 3, 3, c(Theme.withAlpha(Theme.SECONDARY, 0x18 + Math.round(a * 0x30))));
			if (a > 0.02f) Theme.rounded(g, x - 3, y - 2, w + 6, h + 5, 3, c(Theme.withAlpha(Theme.PRIMARY, Math.round(a * 0x22))));
			Theme.rounded(g, x, y, w, h, 3, c(Theme.PRIMARY));
			float lift = a * 0.12f + (pressing ? -0.1f : 0);
			Ui.hGradient(g, x + 1, y + 1, w - 2, h - 2, c(tint(Theme.PRIMARY, lift)), c(tint(0xFF3B82F6, lift)), c(tint(Theme.CYAN, lift)));
			g.fill(x + 2, y + 1, x + w - 2, y + 2, c(0x40FFFFFF));
			float idle = ((now - enterStart) % 6000) / 700f - 1.4f;
			sweep(g, x, y, w, h, Math.max(sweepProgress(id), idle), Math.max(a, 0.6f));
		} else {
			// Glass with a hairline edge; on hover it brightens, glows, and an accent bar grows on the left.
			if (a > 0.02f) Theme.rounded(g, x - 1, y - 1, w + 2, h + 2, 3, c(Theme.withAlpha(Theme.PRIMARY, Math.round(a * 0x2A))));
			Theme.rounded(g, x, y, w, h, 3, c(Theme.mix(0x26FFFFFF, 0x70C4B5FD, a)));
			int face = Theme.mix(0xD80E0E18, 0xEC1C1A30, a);
			if (pressing) face = Theme.mix(face, 0xFF2A2350, 0.5f);
			Theme.rounded(g, x + 1, y + 1, w - 2, h - 2, 2, c(face));
			int bar = Math.round(a * (h - 6));
			if (bar > 0) g.fillGradient(x + 1, y + h / 2 - bar / 2, x + 3, y + h / 2 - bar / 2 + bar, c(Theme.PRIMARY), c(Theme.CYAN));
			sweep(g, x, y, w, h, sweepProgress(id), a * 0.7f);
		}
		if (focused(id)) focusRing(g, x, y, w, h);
		g.pose().pushMatrix();
		g.pose().translate(a * 3, 0);
		int iconColor = primary ? 0xFFFFFFFF : Theme.mix(Theme.LAVENDER, 0xFFFFFFFF, a);
		icon(g, icon, x + 8, y + (h - 7) / 2, c(iconColor));
		g.text(font, label, x + 21, y + (h - 8) / 2 + 1, c(Theme.TEXT), primary);
		g.pose().popMatrix();
		if (!primary && a > 0.1f && w > 90) {
			g.text(font, "›", Math.round(x + w - 13 + a * 4), y + (h - 8) / 2 + 1, c(Theme.withAlpha(0xFFFFFFFF, Math.round(a * 0xB0))), false);
		}
		g.pose().popMatrix();
		end();
	}

	private static int tint(int color, float k) {
		return k >= 0 ? Theme.mix(color, 0xFFFFFFFF, k) : Theme.mix(color, 0xFF000000, -k);
	}

	private void focusRing(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		float pulse = animate() ? 0.65f + 0.35f * (float) Math.sin(now / 160.0) : 1;
		int col = c(Theme.withAlpha(Theme.LAVENDER, Math.round(0xE0 * pulse)));
		g.fill(x - 2, y - 2, x + w + 2, y - 1, col);
		g.fill(x - 2, y + h + 1, x + w + 2, y + h + 2, col);
		g.fill(x - 2, y - 1, x - 1, y + h + 1, col);
		g.fill(x + w + 1, y - 1, x + w + 2, y + h + 1, col);
	}

	private void quitButton(GuiGraphicsExtractor g, int mx, int my, float dt, int index, int x, int y, int w, int h) {
		boolean over = leaveStart < 0 && (Ui.inside(mx, my, x, y, w, h) || focused("quit"));
		float a = hover("quit", over, dt);
		buttons.add(new Button("quit", x, y, w, h, () -> leave(() -> minecraft.stop())));
		if (!begin(index, -26, 0)) return;
		pushPress(g, "quit", x, y, w, h);
		if (a > 0.02f) Theme.rounded(g, x - 2, y - 1, w + 4, h + 3, 3, c(Theme.withAlpha(Theme.BAD, Math.round(a * 0x30))));
		Theme.rounded(g, x, y, w, h, 3, c(Theme.mix(0x55F87171, 0xFFF87171, a)));
		Theme.rounded(g, x + 1, y + 1, w - 2, h - 2, 2, c(Theme.mix(0xE01A0B12, 0xF0461620, a)));
		if (focused("quit")) focusRing(g, x, y, w, h);
		int color = c(Theme.mix(0xFFF87171, 0xFFFFFFFF, a));
		g.pose().pushMatrix();
		g.pose().translate(a * 3, 0);
		icon(g, ICON_POWER, x + 8, y + (h - 7) / 2, color);
		g.text(font, "Quit Game", x + 21, y + (h - 8) / 2 + 1, color, false);
		g.pose().popMatrix();
		g.pose().popMatrix();
		end();
	}

	// ---------- the player ----------

	/** The player on a podium: your skin and equipped cosmetics, turning gently. Drag to spin, click Customize for the wardrobe. */
	private void drawAvatar(GuiGraphicsExtractor g, int mx, int my, float dt, int x0, int x1) {
		int top = 36;
		int labelsH = 32;
		int bottom = height - 18 - labelsH;
		int areaH = bottom - top;
		if (areaH < 60 || x1 - x0 < 60) return;
		double t = animate() ? now / 1000.0 : 0;
		// The box is centred on the body, with a little room above the head.
		int size = Math.max(24, Math.min(72, Math.round(areaH / 2.5f)));
		int cx = (x0 + x1) / 2;
		int boxW = Math.max(80, size * 2);
		int feet = bottom;
		int bodyY = feet - Math.round(size * 0.96f);
		int y0 = bodyY - Math.round(size * 1.3f);
		int y1 = bodyY + Math.round(size * 1.3f);

		float appear = Motion.outCubic(enterProgress(4) * 1.2f);
		float gone = leaveStart >= 0 && animate() ? Motion.inCubic(Motion.progress(now, leaveStart, 0, LEAVE_MS - 100)) : 0;
		float vis = appear * (1 - gone);
		if (vis < 0.03f) return;
		current = g;
		fade = vis;

		// Podium: a glowing disc under the feet that spreads out as it appears, and breathes slowly.
		float breathe = animate() ? 0.85f + 0.15f * (float) Math.sin(t * 1.6) : 1;
		int rx = Math.round((size * 3 / 4) * (0.4f + 0.6f * appear));
		Ui.glow(g, cx, feet, Math.round((size + 10) * (0.4f + 0.6f * appear)), size / 4 + 4, Theme.PRIMARY, Math.round(0x70 * vis * breathe));
		Ui.ellipse(g, cx, feet, rx, Math.max(4, size / 7), c(0xC0151230));
		Ui.ellipse(g, cx, feet - 1, Math.max(1, rx - 2), Math.max(3, size / 7 - 2), c(0xE0201A44));
		Ui.glow(g, cx, feet - 1, rx, Math.max(3, size / 8), Theme.CYAN, Math.round(0x30 * vis));

		// The player rises onto the podium as it appears.
		int rise = Math.round((1 - appear) * 14 + gone * 10);
		float sway = animate() ? (float) Math.sin(t * 0.55) * 24 : 0;
		float spin = 20 + sway + userSpin;
		avatarX0 = cx - boxW / 2;
		avatarX1 = cx + boxW / 2;
		avatarY0 = y0;
		avatarY1 = y1;
		if (vis > 0.35f) PreviewAvatar.draw(g, spin, now / 50f, avatarX0, y0 + rise, avatarX1, y1 + rise, size);

		// Name with badges, rank, and the Customize pill.
		String name = minecraft.getUser().getName();
		java.util.UUID uuid = minecraft.getUser().getProfileId();
		Component tag = Badges.decorate(Component.literal(name), uuid, name);
		int ny = feet + Math.max(4, size / 7) + 6;

		Badges.Entry entry = Badges.listed(uuid, name);
		String rank = entry == null ? "Stellar player" : entry.rank().label;
		int rankColor = entry == null ? Theme.TEXT_FAINT : 0xFF000000 | entry.rank().color;
		// One line: badges, name, then the rank in its colour.
		int lineW = font.width(tag) + 6 + font.width(rank);
		int lx = cx - lineW / 2;
		Theme.rounded(g, lx - 6, ny - 3, lineW + 12, 14, 3, c(0xC80C0B16));
		g.text(font, tag, lx, ny, c(Theme.TEXT), true);
		g.text(font, rank, lx + font.width(tag) + 6, ny, c(rankColor), true);
		String customize = "✦ Customize";
		int pw = font.width(customize) + 14;
		int px = cx - pw / 2;
		int py = ny + 13;
		boolean over = leaveStart < 0 && Ui.inside(mx, my, px, py, pw, 14);
		float a = hover("wardrobe", over, dt);
		pushPress(g, "wardrobe", px, py, pw, 14);
		if (a > 0.02f) Theme.rounded(g, px - 1, py - 1, pw + 2, 16, 3, c(Theme.withAlpha(Theme.PRIMARY, Math.round(a * 0x30))));
		Theme.rounded(g, px, py, pw, 14, 3, c(Theme.mix(0x40A78BFA, 0xFFA78BFA, a)));
		Theme.rounded(g, px + 1, py + 1, pw - 2, 12, 2, c(Theme.mix(0xE0140F28, 0xF0281E50, a)));
		g.centeredText(font, customize, cx, py + 3, c(Theme.mix(Theme.LAVENDER, 0xFFFFFFFF, a)));
		g.pose().popMatrix();
		buttons.add(new Button("wardrobe", px, py, pw, 14, () -> leave(() -> minecraft.gui.setScreen(new WardrobeScreen(this)))));
		fade = 1;
	}

	/** Top right: your face from your real skin, your name and how many friends are online. */
	private void drawProfile(GuiGraphicsExtractor g, int mx, int my, float dt) {
		current = g;
		String name = minecraft.getUser().getName();
		long online = SocialClient.friends.stream().filter(SocialClient.Friend::online).count();
		String sub = SocialClient.online() ? online + (online == 1 ? " friend online" : " friends online") : "Social offline";
		int w = Math.max(font.width(name), font.width(sub) + 7) + 36;
		int x = width - PAD - w;
		int y = 10;
		boolean over = leaveStart < 0 && Ui.inside(mx, my, x, y, w, 24);
		float a = hover("profile", over, dt);
		buttons.add(new Button("profile", x, y, w, 24, () -> leave(() -> minecraft.gui.setScreen(new SocialScreen(this)))));
		if (begin(3, 0, -16)) {
			pushPress(g, "profile", x, y, w, 24);
			if (a > 0.02f) Theme.rounded(g, x - 1, y - 1, w + 2, 26, 3, c(Theme.withAlpha(Theme.PRIMARY, Math.round(a * 0x26))));
			Theme.rounded(g, x, y, w, 24, 3, c(Theme.mix(0x30FFFFFF, 0x60FFFFFF, a)));
			Theme.rounded(g, x + 1, y + 1, w - 2, 22, 2, c(Theme.mix(0xE00E0E18, 0xF01C1A30, a)));
			if (fade > 0.6f) PlayerFaceExtractor.extractRenderState(g, PreviewAvatar.skin(), x + 4, y + 4, 16);
			g.text(font, name, x + 25, y + 4, c(Theme.TEXT), false);
			int dot = SocialClient.online() ? Theme.GOOD : Theme.TEXT_FAINT;
			// The online dot pulses softly, like a status light.
			if (SocialClient.online() && animate()) {
				float pulse = 0.5f + 0.5f * (float) Math.sin(now / 420.0);
				g.fill(x + 24, y + 14, x + 30, y + 20, c(Theme.withAlpha(Theme.GOOD, Math.round(0x50 * pulse))));
			}
			g.fill(x + 25, y + 15, x + 29, y + 19, c(dot));
			g.text(font, sub, x + 32, y + 13, c(SocialClient.online() ? Theme.TEXT_DIM : Theme.TEXT_FAINT), false);
			g.pose().popMatrix();
			end();
		}
		if (Links.hasDiscord()) {
			int dx = x - 6 - 24;
			boolean overD = leaveStart < 0 && Ui.inside(mx, my, dx, y, 24, 24);
			float d = hover("discord_icon", overD, dt);
			buttons.add(new Button("discord_icon", dx, y, 24, 24, () -> Links.openDiscord(this)));
			if (begin(4, 0, -16)) {
				pushPress(g, "discord_icon", dx, y, 24, 24);
				Theme.rounded(g, dx, y, 24, 24, 3, c(Theme.mix(0x605865F2, 0xFF7983F5, d)));
				Theme.rounded(g, dx + 1, y + 1, 22, 22, 2, c(Theme.mix(0xE0151838, BLURPLE, d)));
				icon(g, ICON_DISCORD, dx + 8, y + 9, c(0xFFFFFFFF));
				g.pose().popMatrix();
				if (overD) g.text(font, "Join our Discord", dx + 12 - font.width("Join our Discord") / 2, y + 28, c(Theme.TEXT_DIM), true);
				end();
			}
		}
	}

	// ---------- cards ----------

	/** Starts a card: slides in from the right in stagger order; returns false if it isn't visible yet. */
	private boolean beginCard(int index) {
		return begin(index, 30, 0);
	}

	private void drawCards(GuiGraphicsExtractor g, int mx, int my, float dt, int x, int y) {
		current = g;
		int limit = height - 22;
		int index = 4;
		// After the first-run auto-tune: what Stellar Boost applied, with Undo.
		if (StellarBoost.autoTuned != null && y + 40 <= limit) {
			boolean overCard = leaveStart < 0 && Ui.inside(mx, my, x, y, CARD_W - 40, 40);
			buttons.add(new Button("tuned", x, y, CARD_W - 40, 40, () -> leave(() -> minecraft.gui.setScreen(new BoostScreen(this)))));
			int uw = font.width("Undo") + 10;
			int ux = x + CARD_W - uw - 6;
			boolean over = leaveStart < 0 && Ui.inside(mx, my, ux, y + 24, uw, 13);
			float a = hover("undo_tune", over, dt);
			buttons.add(new Button("undo_tune", ux, y + 24, uw, 13, () -> {
				StellarBoost.undo(minecraft);
				StellarBoost.autoTuned = null;
			}));
			if (beginCard(index)) {
				card(g, x, y, CARD_W, 40, "STELLAR BOOST");
				icon(g, ICON_BOLT, x + 7, y + 17, c(Theme.GOOD));
				g.text(font, "Tuned for your PC", x + 17, y + 16, c(overCard ? Theme.TEXT : Theme.TEXT_DIM), false);
				g.text(font, StellarBoost.autoTuned.displayName, x + 7, y + 27, c(Theme.GOOD), false);
				Theme.rounded(g, ux, y + 24, uw, 13, 3, c(Theme.mix(0x30FFFFFF, 0x70FFFFFF, a)));
				g.text(font, "Undo", ux + 5, y + 27, c(Theme.mix(Theme.TEXT_DIM, 0xFFFFFFFF, a)), false);
				end();
			}
			index++;
			y += 46;
		}
		// Our Discord: the card is the first thing people see on the right.
		if (Links.hasDiscord() && y + 40 <= limit) {
			boolean over = leaveStart < 0 && Ui.inside(mx, my, x, y, CARD_W, 40);
			float a = hover("discord", over, dt);
			buttons.add(new Button("discord", x, y, CARD_W, 40, () -> Links.openDiscord(this)));
			if (beginCard(index)) {
				g.pose().translate(0, -a);
				Theme.rounded(g, x, y, CARD_W, 40, 3, c(Theme.mix(0x905865F2, 0xFF8891F7, a)));
				Theme.rounded(g, x + 1, y + 1, CARD_W - 2, 38, 2, c(Theme.mix(0xF0161A3C, 0xF0222864, a)));
				Ui.glow(g, x + 18, y + 20, 22, 16, BLURPLE, Math.round(0x50 * fade));
				Theme.rounded(g, x + 7, y + 9, 22, 22, 4, c(BLURPLE));
				icon(g, ICON_DISCORD, x + 14, y + 17, c(0xFFFFFFFF));
				g.text(font, "Join our Discord", x + 35, y + 10, c(Theme.TEXT), false);
				g.text(font, Ui.ellipsize(font, "News and giveaways", CARD_W - 40), x + 35, y + 22, c(Theme.mix(0xFFB9BEF9, 0xFFFFFFFF, a)), false);
				g.text(font, "›", Math.round(x + CARD_W - 10 + a * 2), y + 16, c(Theme.withAlpha(0xFFFFFFFF, 0x80 + Math.round(a * 0x7F))), false);
				end();
			}
			index++;
			y += 46;
		}
		// Jump back in.
		if (lastServer != null && y + 40 <= limit) {
			int bx = x + CARD_W - 37;
			int by = y + 16;
			boolean over = leaveStart < 0 && Ui.inside(mx, my, bx, by, 30, 16);
			float a = hover("join", over, dt);
			ServerData server = lastServer;
			buttons.add(new Button("join", bx, by, 30, 16, () -> leave(() -> ConnectScreen.startConnecting(this, minecraft,
				ServerAddress.parseString(server.ip), server, false, null))));
			if (beginCard(index)) {
				card(g, x, y, CARD_W, 40, "JUMP BACK IN");
				g.text(font, Ui.ellipsize(font, lastServer.name, CARD_W - 48), x + 7, y + 16, c(Theme.TEXT), false);
				g.text(font, Ui.ellipsize(font, lastServer.ip, CARD_W - 48), x + 7, y + 27, c(Theme.TEXT_FAINT), false);
				pushPress(g, "join", bx, by, 30, 16);
				if (a > 0.02f) Theme.rounded(g, bx - 1, by - 1, 32, 18, 3, c(Theme.withAlpha(Theme.CYAN, Math.round(a * 0x40))));
				Theme.rounded(g, bx, by, 30, 16, 3, c(Theme.mix(Theme.PRIMARY, Theme.CYAN, a * 0.6f)));
				icon(g, ICON_PLAY, bx + 4, by + 5, c(0xFFFFFFFF));
				g.text(font, "Join", bx + 11, by + 4, c(0xFFFFFFFF), false);
				g.pose().popMatrix();
				end();
			}
			index++;
			y += 46;
		}
		// Friends.
		List<SocialClient.Friend> on = SocialClient.friends.stream().filter(SocialClient.Friend::online).limit(3).toList();
		int rows = SocialClient.online() ? Math.max(1, on.size()) : 1;
		int fh = 20 + rows * 10 + 2;
		if (y + fh <= limit) {
			boolean over = leaveStart < 0 && Ui.inside(mx, my, x, y, CARD_W, fh);
			float a = hover("friends", over, dt);
			buttons.add(new Button("friends", x, y, CARD_W, fh, () -> leave(() -> minecraft.gui.setScreen(new SocialScreen(this)))));
			if (beginCard(index)) {
				g.pose().translate(0, -a);
				card(g, x, y, CARD_W, fh, "FRIENDS");
				if (a > 0.05f) Theme.rounded(g, x, y, CARD_W, fh, 3, c(Theme.withAlpha(0xFFFFFFFF, Math.round(a * 0x0C))));
				g.text(font, "›", Math.round(x + CARD_W - 10 + a * 2), y + 5, c(Theme.withAlpha(0xFFFFFFFF, 0x60 + Math.round(a * 0x90))), false);
				int ry = y + 17;
				if (!SocialClient.online()) {
					g.text(font, "Stellar Social is offline", x + 7, ry, c(Theme.TEXT_FAINT), false);
				} else if (on.isEmpty()) {
					g.text(font, "No friends online", x + 7, ry, c(Theme.TEXT_FAINT), false);
				} else {
					for (SocialClient.Friend f : on) {
						g.fill(x + 7, ry + 2, x + 11, ry + 6, c(Theme.GOOD));
						String where = f.server() == null || f.server().isEmpty() ? "" : " · " + f.server();
						g.text(font, Ui.ellipsize(font, f.name() + where, CARD_W - 22), x + 15, ry, c(Theme.TEXT_DIM), false);
						ry += 10;
					}
				}
				end();
			}
			index++;
			y += fh + 6;
		}
		// What's new.
		int lines = Math.min(NEWS.length, Math.max(0, (limit - y - 22) / 10));
		if (lines > 0 && beginCard(index)) {
			int nh = 20 + lines * 10 + 2;
			card(g, x, y, CARD_W, nh, "WHAT'S NEW · " + StellarClient.VERSION);
			for (int i = 0; i < lines; i++) {
				int ry = y + 17 + i * 10;
				// Each line ticks in after the card lands.
				float line = animate() ? Motion.outCubic(Motion.progress(now, enterStart, index * STAGGER_MS + 220 + i * 70, 300)) : 1;
				if (line <= 0.03f) continue;
				int lx = Math.round(x + 14 + (1 - line) * 6);
				g.fill(x + 8, ry + 3, x + 10, ry + 5, c(Motion.fade(Theme.CYAN, line)));
				g.text(font, Ui.ellipsize(font, NEWS[i], CARD_W - 20), lx, ry, c(Motion.fade(Theme.TEXT_DIM, line)), false);
			}
			end();
		}
	}

	private void card(GuiGraphicsExtractor g, int x, int y, int w, int h, String title) {
		Theme.rounded(g, x, y, w, h, 3, c(0x26FFFFFF));
		Theme.rounded(g, x + 1, y + 1, w - 2, h - 2, 2, c(0xD80C0B16));
		Ui.hGradient(g, x + 2, y + 1, w - 4, 1, c(Theme.withAlpha(Theme.PRIMARY, 0xA0)), c(Theme.withAlpha(Theme.CYAN, 0x60)), Theme.withAlpha(Theme.CYAN, 0));
		g.text(font, title, x + 7, y + 5, c(Theme.LAVENDER), false);
	}

	private void drawFooter(GuiGraphicsExtractor g) {
		int faint = c(Theme.withAlpha(0xFFE8E8F0, 0x90));
		String left = "Stellar Client " + StellarClient.VERSION + "  ·  " + minecraft.getFps() + " FPS";
		g.text(font, left, PAD, height - 12, faint, false);
		if (intro == null) {
			String legal = "Not an official Minecraft product";
			g.text(font, legal, width - PAD - font.width(legal), height - 12, c(Theme.withAlpha(0xFFE8E8F0, 0x60)), false);
		}
	}

	private static void icon(GuiGraphicsExtractor g, String[] rows, int x, int y, int color) {
		for (int r = 0; r < rows.length; r++) {
			String row = rows[r];
			for (int c = 0; c < row.length(); c++) {
				if (row.charAt(c) == '#') g.fill(x + c, y + r, x + c + 1, y + r + 1, color);
			}
		}
	}

	private float hover(String id, boolean over, float dt) {
		float h = hoverAnim.getOrDefault(id, 0f);
		if (!animate()) h = over ? 1f : 0f;
		else h += ((over ? 1f : 0f) - h) * Math.min(1f, dt * 14f);
		hoverAnim.put(id, h);
		return h;
	}

	// ---------- leaving ----------

	/** Plays the warp out, then runs action (which opens the next screen). Instant with animations off. */
	private void leave(Runnable action) {
		if (leaveStart >= 0) return;
		if (!animate()) {
			left = true;
			action.run();
			return;
		}
		leaveStart = System.currentTimeMillis();
		leaveAction = action;
		focus = -1;
		StellarSounds.play(StellarSounds.WHOOSH, 1.18f, 0.32f);
	}

	// ---------- input ----------

	private void press(Button b, double x, double y) {
		pressedAt.put(b.id(), System.currentTimeMillis());
		StellarSounds.click();
		ClickFx.spawn(x, y, b.id().equals("multiplayer") ? 1.6f : 1f);
		b.action().run();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		long t = System.currentTimeMillis();
		if (intro != null && intro.hidesMenu(t)) {
			intro.skip(t);
			return true;
		}
		if (leaveStart >= 0) return true;
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
		// Buttons are added back to front, so check the last one first.
		for (int i = buttons.size() - 1; i >= 0; i--) {
			Button b = buttons.get(i);
			if (b.contains(event.x(), event.y())) {
				press(b, event.x(), event.y());
				return true;
			}
		}
		if (Ui.inside(event.x(), event.y(), avatarX0, avatarY0, avatarX1 - avatarX0, avatarY1 - avatarY0)) {
			dragging = true;
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		long t = System.currentTimeMillis();
		if (intro != null && intro.hidesMenu(t)) {
			intro.skip(t);
			return true;
		}
		if (leaveStart >= 0) return true;
		int key = event.key();
		int next = focus;
		if (key == InputConstants.KEY_DOWN || (key == InputConstants.KEY_TAB && !Ui.shift(event))) {
			next = focus < 0 ? 0 : (focus + 1) % FOCUS_ORDER.length;
		} else if (key == InputConstants.KEY_UP || key == InputConstants.KEY_TAB) {
			next = focus < 0 ? FOCUS_ORDER.length - 1 : (focus + FOCUS_ORDER.length - 1) % FOCUS_ORDER.length;
		} else if (key == InputConstants.KEY_RIGHT && focus == 3) {
			next = 4;
		} else if (key == InputConstants.KEY_LEFT && focus == 4) {
			next = 3;
		} else if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER || key == InputConstants.KEY_SPACE) && focus >= 0) {
			String id = FOCUS_ORDER[focus];
			for (Button b : buttons) {
				if (b.id().equals(id)) {
					press(b, b.x() + b.w() / 2.0, b.y() + b.h() / 2.0);
					return true;
				}
			}
			return true;
		} else {
			return super.keyPressed(event);
		}
		focus = next;
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging) {
			userSpin = (float) ((userSpin - dx * 2.2) % 360);
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
