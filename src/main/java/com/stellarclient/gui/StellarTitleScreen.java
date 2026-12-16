package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.StellarClient;
import com.stellarclient.badges.Badges;
import com.stellarclient.data.Links;
import com.stellarclient.cosmetics.PreviewAvatar;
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
 */
public class StellarTitleScreen extends Screen {
	private static final Identifier WORDMARK = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/gui/wordmark.png");
	private static final int WORDMARK_W = 512;
	private static final int WORDMARK_H = 171;
	private static final int PAD = 14;
	private static final int CARD_W = 138;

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

	private record Button(String id, int x, int y, int w, int h, Runnable action) {
		boolean contains(double mx, double my) {
			return Ui.inside(mx, my, x, y, w, h);
		}
	}

	private static boolean chimePlayed;

	private final List<Button> buttons = new ArrayList<>();
	private final Map<String, Float> hoverAnim = new HashMap<>();
	private final long openedAt = System.currentTimeMillis();
	private String hovered;
	private long lastFrame = System.currentTimeMillis();
	private ServerData lastServer;
	// The avatar: drag it to turn it.
	private int avatarX0, avatarY0, avatarX1, avatarY1;
	private boolean dragging;
	private float userSpin;

	public StellarTitleScreen() {
		super(Component.literal("Stellar Client"));
	}

	private boolean animate() {
		return Modules.SETTINGS.animations.get();
	}

	@Override
	protected void init() {
		if (!chimePlayed) {
			chimePlayed = true;
			StellarSounds.play(StellarSounds.STARTUP, 1.0f, 0.7f);
		}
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

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		long now = System.currentTimeMillis();
		float dt = Math.min(0.1f, (now - lastFrame) / 1000f);
		lastFrame = now;
		float intro = animate() ? Math.min(1f, (now - openedAt) / 1100f) : 1f;
		double t = animate() ? now / 1000.0 : 0;
		buttons.clear();

		drawSky(g, t);

		int colW = Math.max(130, Math.min(168, width / 4));
		int slideIn = Math.round((1 - easeOut(intro)) * 24);
		int colX = PAD - slideIn;
		drawMenu(g, mouseX, mouseY, dt, colX, colW);

		// Cards on the right when there's room for them and the player in the middle.
		int cardsX = width - PAD - CARD_W + slideIn;
		int middleX0 = PAD + colW + PAD;
		int middleX1 = width - PAD - CARD_W - PAD;
		boolean cards = middleX1 - middleX0 >= 100;
		if (!cards) middleX1 = width - PAD;
		drawProfile(g, mouseX, mouseY, dt);
		if (cards) drawCards(g, mouseX, mouseY, dt, cardsX, 40);
		drawAvatar(g, mouseX, mouseY, dt, t, middleX0, middleX1);
		drawFooter(g);

		// Hover tick when the pointer moves onto a new button.
		String over = null;
		for (Button b : buttons) if (b.contains(mouseX, mouseY)) over = b.id();
		if (over != null && !over.equals(hovered)) StellarSounds.hover();
		hovered = over;

		ClickFx.draw(g);
	}

	private void drawSky(GuiGraphicsExtractor g, double t) {
		g.fill(0, 0, width, height, 0xFF05040C);
		float d = (float) Math.sin(t / 7);
		float e = (float) Math.cos(t / 9);
		Ui.glow(g, width * 55 / 100 + Math.round(d * 12), height * 2 / 5, width * 9 / 20, height * 11 / 20, Theme.PRIMARY, 0x5A);
		Ui.glow(g, width * 66 / 100 + Math.round(e * 10), height * 46 / 100, width * 3 / 10, height * 3 / 10, Theme.CYAN, 0x30);
		Ui.glow(g, width / 2, height, width * 7 / 10, height * 3 / 10, Theme.SECONDARY, 0x2C);
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 1f);

		// The planet's curve along the bottom, with a glowing rim.
		int pr = width * 6 / 10;
		int py = height + pr - height / 7;
		Ui.glow(g, width / 2, py - pr, width * 7 / 10, height / 7, Theme.PRIMARY, 0x40);
		for (int y = py - pr; y < height; y++) {
			double k = (y - py) / (double) pr;
			int half = (int) Math.round(pr * Math.sqrt(Math.max(0, 1 - k * k)));
			float depth = (y - (py - pr)) / (float) Math.max(1, height - (py - pr));
			int color = Theme.mix(0xFF3B2A8A, 0xFF120C30, Math.min(1, depth * 1.6f));
			g.fill(width / 2 - half, y, width / 2 + half, y + 1, color);
		}
		int rimHalf = (int) Math.round(pr * 0.98);
		g.fill(width / 2 - rimHalf / 2, py - pr, width / 2 + rimHalf / 2, py - pr + 1, Theme.withAlpha(Theme.LAVENDER, 0xC0));
		float glint = 0.5f + (float) Math.sin(t / 9) * 0.25f;
		int gx = width / 2 - rimHalf / 2 + Math.round(glint * rimHalf);
		Ui.glow(g, gx, py - pr, 70, 18, 0xFFE0F7FF, 0x50);
		Ui.hGradient(g, gx - 60, py - pr, 120, 1, Theme.withAlpha(0xFFFFFF, 0), 0xFFFFFFFF, Theme.withAlpha(0xFFFFFF, 0));

		// Darken the left side so the menu reads cleanly over the stars.
		int shade = Math.min(width / 2, 260);
		Ui.hGradient(g, 0, 0, shade, height, 0xD005040C, 0x9005040C, 0x0005040C);
	}

	private void drawMenu(GuiGraphicsExtractor g, int mx, int my, float dt, int x, int w) {
		int bh = height >= 300 ? 22 : 18;
		int gap = height >= 300 ? 5 : 4;
		int wmW = w;
		int wmH = wmW * WORDMARK_H / WORDMARK_W;
		int menuH = (bh + 4) + gap + (bh + gap) * 3 + 10 + bh;
		int blockH = wmH + 22 + menuH;
		int top = Math.max(10, (height - 16 - blockH) / 2);

		g.blit(RenderPipelines.GUI_TEXTURED, WORDMARK, x - 4, top, 0, 0, wmW, wmH, WORDMARK_W, WORDMARK_H, WORDMARK_W, WORDMARK_H);
		int ty = top + wmH + 2;
		g.text(font, "Light Years Ahead.", x + 2, ty, 0xFFA3A3B8, false);

		int y = ty + 18;
		menuButton(g, mx, my, dt, "multiplayer", "Multiplayer", ICON_GLOBE, x, y, w, bh + 4, true,
			() -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this)));
		y += bh + 4 + gap;
		menuButton(g, mx, my, dt, "singleplayer", "Singleplayer", ICON_PERSON, x, y, w, bh, false,
			() -> minecraft.gui.setScreen(new SelectWorldScreen(this)));
		y += bh + gap;
		menuButton(g, mx, my, dt, "practice", "Practice Hub", ICON_SWORD, x, y, w, bh, false,
			() -> PracticeWorld.open(minecraft));
		y += bh + gap;
		int half = (w - gap) / 2;
		menuButton(g, mx, my, dt, "mods", "Mods", ICON_GRID, x, y, half, bh, false,
			() -> minecraft.gui.setScreen(new StellarMenuScreen(null)));
		menuButton(g, mx, my, dt, "options", "Options", ICON_GEAR, x + w - half, y, half, bh, false,
			() -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options)));
		y += bh + gap;

		// A hairline, then Quit Game: set apart and red, so it's easy to find and hard to hit by accident.
		Ui.hGradient(g, x, y + 2, w, 1, 0x40FFFFFF, 0x18FFFFFF, 0x00FFFFFF);
		y += 10 - gap;
		quitButton(g, mx, my, dt, x, y, w, bh);
	}

	private void menuButton(GuiGraphicsExtractor g, int mx, int my, float dt, String id, String label, String[] icon,
		int x, int y, int w, int h, boolean primary, Runnable action) {
		boolean over = Ui.inside(mx, my, x, y, w, h);
		float a = hover(id, over, dt);
		if (primary) {
			Theme.rounded(g, x - 2, y - 1, w + 4, h + 3, 3, Theme.withAlpha(Theme.SECONDARY, 0x18 + Math.round(a * 0x28)));
			Theme.rounded(g, x, y, w, h, 3, Theme.PRIMARY);
			Ui.hGradient(g, x + 1, y + 1, w - 2, h - 2, Theme.mix(Theme.PRIMARY, 0xFFFFFFFF, a * 0.12f),
				Theme.mix(0xFF3B82F6, 0xFFFFFFFF, a * 0.12f), Theme.mix(Theme.CYAN, 0xFFFFFFFF, a * 0.12f));
			g.fill(x + 2, y + 1, x + w - 2, y + 2, 0x40FFFFFF);
			if (a > 0.05f && animate()) {
				long period = 1400;
				float p = (System.currentTimeMillis() % period) / (float) period;
				int sx = x + Math.round(p * (w + 30)) - 15;
				for (int i = 0; i < 10; i++) {
					int col = sx + i;
					if (col > x + 1 && col < x + w - 1) g.fill(col, y + 1, col + 1, y + h - 1, Theme.withAlpha(0xFFFFFFFF, Math.round((5 - Math.abs(i - 5)) * 14 * a)));
				}
			}
		} else {
			// Glass with a hairline edge; on hover it brightens and an accent bar slides in on the left.
			Theme.rounded(g, x, y, w, h, 3, Theme.mix(0x26FFFFFF, 0x55FFFFFF, a));
			Theme.rounded(g, x + 1, y + 1, w - 2, h - 2, 2, Theme.mix(0xD80E0E18, 0xEC1C1A30, a));
			int bar = Math.round(a * (h - 6));
			if (bar > 0) g.fill(x + 1, y + h / 2 - bar / 2, x + 3, y + h / 2 - bar / 2 + bar, Theme.mix(Theme.PRIMARY, Theme.CYAN, 0.4f));
		}
		int shift = Math.round(a * 2);
		int iconColor = primary ? 0xFFFFFFFF : Theme.mix(Theme.LAVENDER, 0xFFFFFFFF, a);
		icon(g, icon, x + 8 + shift, y + (h - 7) / 2, iconColor);
		g.text(font, label, x + 21 + shift, y + (h - 8) / 2 + 1, Theme.TEXT, primary);
		if (!primary && a > 0.1f && w > 90) {
			g.text(font, "›", x + w - 9, y + (h - 8) / 2 + 1, Theme.withAlpha(0xFFFFFFFF, Math.round(a * 0xB0)), false);
		}
		buttons.add(new Button(id, x, y, w, h, action));
	}

	private void quitButton(GuiGraphicsExtractor g, int mx, int my, float dt, int x, int y, int w, int h) {
		boolean over = Ui.inside(mx, my, x, y, w, h);
		float a = hover("quit", over, dt);
		if (a > 0.02f) Theme.rounded(g, x - 2, y - 1, w + 4, h + 3, 3, Theme.withAlpha(Theme.BAD, Math.round(a * 0x30)));
		Theme.rounded(g, x, y, w, h, 3, Theme.mix(0x55F87171, 0xFFF87171, a));
		Theme.rounded(g, x + 1, y + 1, w - 2, h - 2, 2, Theme.mix(0xE01A0B12, 0xF0461620, a));
		int color = Theme.mix(0xFFF87171, 0xFFFFFFFF, a);
		int shift = Math.round(a * 2);
		icon(g, ICON_POWER, x + 8 + shift, y + (h - 7) / 2, color);
		g.text(font, "Quit Game", x + 21 + shift, y + (h - 8) / 2 + 1, color, false);
		buttons.add(new Button("quit", x, y, w, h, () -> minecraft.stop()));
	}

	/** The player on a podium: your skin and equipped cosmetics, turning gently. Drag to spin, click Customize for the wardrobe. */
	private void drawAvatar(GuiGraphicsExtractor g, int mx, int my, float dt, double t, int x0, int x1) {
		int top = 36;
		int labelsH = 32;
		int bottom = height - 18 - labelsH;
		int areaH = bottom - top;
		if (areaH < 60 || x1 - x0 < 60) return;
		// The box is centred on the body, with room above the head for halos and crowns.
		int size = Math.max(24, Math.min(72, Math.round(areaH / 2.5f)));
		int cx = (x0 + x1) / 2;
		int boxW = Math.max(80, size * 2);
		int feet = bottom;
		int bodyY = feet - Math.round(size * 0.96f);
		int y0 = bodyY - Math.round(size * 1.3f);
		int y1 = bodyY + Math.round(size * 1.3f);

		// Podium: a glowing disc under the feet.
		Ui.glow(g, cx, feet, size + 10, size / 4 + 4, Theme.PRIMARY, 0x70);
		Ui.ellipse(g, cx, feet, size * 3 / 4, Math.max(4, size / 7), 0xC0151230);
		Ui.ellipse(g, cx, feet - 1, size * 3 / 4 - 2, Math.max(3, size / 7 - 2), 0xE0201A44);
		Ui.glow(g, cx, feet - 1, size * 3 / 4, Math.max(3, size / 8), Theme.CYAN, 0x30);

		float sway = animate() ? (float) Math.sin(t * 0.55) * 24 : 0;
		float spin = 20 + sway + userSpin;
		avatarX0 = cx - boxW / 2;
		avatarX1 = cx + boxW / 2;
		avatarY0 = y0;
		avatarY1 = y1;
		PreviewAvatar.draw(g, spin, System.currentTimeMillis() / 50f, avatarX0, y0, avatarX1, y1, size);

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
		Theme.rounded(g, lx - 6, ny - 3, lineW + 12, 14, 3, 0xC80C0B16);
		g.text(font, tag, lx, ny, Theme.TEXT, true);
		g.text(font, rank, lx + font.width(tag) + 6, ny, rankColor, true);
		String customize = "✦ Customize";
		int pw = font.width(customize) + 14;
		int px = cx - pw / 2;
		int py = ny + 13;
		boolean over = Ui.inside(mx, my, px, py, pw, 14);
		float a = hover("wardrobe", over, dt);
		Theme.rounded(g, px, py, pw, 14, 3, Theme.mix(0x40A78BFA, 0xFFA78BFA, a));
		Theme.rounded(g, px + 1, py + 1, pw - 2, 12, 2, Theme.mix(0xE0140F28, 0xF0281E50, a));
		g.centeredText(font, customize, cx, py + 3, Theme.mix(Theme.LAVENDER, 0xFFFFFFFF, a));
		buttons.add(new Button("wardrobe", px, py, pw, 14, () -> minecraft.gui.setScreen(new WardrobeScreen(this))));
	}

	/** Top right: your face from your real skin, your name and how many friends are online. */
	private void drawProfile(GuiGraphicsExtractor g, int mx, int my, float dt) {
		String name = minecraft.getUser().getName();
		long online = SocialClient.friends.stream().filter(SocialClient.Friend::online).count();
		String sub = SocialClient.online() ? online + (online == 1 ? " friend online" : " friends online") : "Social offline";
		int w = Math.max(font.width(name), font.width(sub) + 7) + 36;
		int x = width - PAD - w;
		int y = 10;
		boolean over = Ui.inside(mx, my, x, y, w, 24);
		float a = hover("profile", over, dt);
		Theme.rounded(g, x, y, w, 24, 3, Theme.mix(0x30FFFFFF, 0x60FFFFFF, a));
		Theme.rounded(g, x + 1, y + 1, w - 2, 22, 2, Theme.mix(0xE00E0E18, 0xF01C1A30, a));
		PlayerFaceExtractor.extractRenderState(g, PreviewAvatar.skin(), x + 4, y + 4, 16);
		g.text(font, name, x + 25, y + 4, Theme.TEXT, false);
		int dot = SocialClient.online() ? Theme.GOOD : Theme.TEXT_FAINT;
		g.fill(x + 25, y + 15, x + 29, y + 19, dot);
		g.text(font, sub, x + 32, y + 13, SocialClient.online() ? Theme.TEXT_DIM : Theme.TEXT_FAINT, false);
		buttons.add(new Button("profile", x, y, w, 24, () -> minecraft.gui.setScreen(new SocialScreen(this))));
		if (Links.hasDiscord()) {
			int dx = x - 6 - 24;
			boolean overD = Ui.inside(mx, my, dx, y, 24, 24);
			float d = hover("discord_icon", overD, dt);
			Theme.rounded(g, dx, y, 24, 24, 3, Theme.mix(0x605865F2, 0xFF7983F5, d));
			Theme.rounded(g, dx + 1, y + 1, 22, 22, 2, Theme.mix(0xE0151838, BLURPLE, d));
			icon(g, ICON_DISCORD, dx + 8, y + 9, 0xFFFFFFFF);
			buttons.add(new Button("discord_icon", dx, y, 24, 24, () -> Links.openDiscord(this)));
			if (overD) g.text(font, "Join our Discord", dx + 12 - font.width("Join our Discord") / 2, y + 28, Theme.TEXT_DIM, true);
		}
	}

	private void drawCards(GuiGraphicsExtractor g, int mx, int my, float dt, int x, int y) {
		int limit = height - 22;
		// After the first-run auto-tune: what Stellar Boost applied, with Undo.
		if (StellarBoost.autoTuned != null && y + 40 <= limit) {
			boolean overCard = Ui.inside(mx, my, x, y, CARD_W - 40, 40);
			card(g, x, y, CARD_W, 40, "STELLAR BOOST");
			icon(g, ICON_BOLT, x + 7, y + 17, Theme.GOOD);
			g.text(font, "Tuned for your PC", x + 17, y + 16, overCard ? Theme.TEXT : Theme.TEXT_DIM, false);
			g.text(font, StellarBoost.autoTuned.displayName, x + 7, y + 27, Theme.GOOD, false);
			buttons.add(new Button("tuned", x, y, CARD_W - 40, 40, () -> minecraft.gui.setScreen(new BoostScreen(this))));
			int uw = font.width("Undo") + 10;
			int ux = x + CARD_W - uw - 6;
			boolean over = Ui.inside(mx, my, ux, y + 24, uw, 13);
			float a = hover("undo_tune", over, dt);
			Theme.rounded(g, ux, y + 24, uw, 13, 3, Theme.mix(0x30FFFFFF, 0x70FFFFFF, a));
			g.text(font, "Undo", ux + 5, y + 27, Theme.mix(Theme.TEXT_DIM, 0xFFFFFFFF, a), false);
			buttons.add(new Button("undo_tune", ux, y + 24, uw, 13, () -> {
				StellarBoost.undo(minecraft);
				StellarBoost.autoTuned = null;
			}));
			y += 46;
		}
		// Our Discord: the card is the first thing people see on the right.
		if (Links.hasDiscord() && y + 40 <= limit) {
			boolean over = Ui.inside(mx, my, x, y, CARD_W, 40);
			float a = hover("discord", over, dt);
			Theme.rounded(g, x, y, CARD_W, 40, 3, Theme.mix(0x905865F2, 0xFF8891F7, a));
			Theme.rounded(g, x + 1, y + 1, CARD_W - 2, 38, 2, Theme.mix(0xF0161A3C, 0xF0222864, a));
			Ui.glow(g, x + 18, y + 20, 22, 16, BLURPLE, 0x50);
			Theme.rounded(g, x + 7, y + 9, 22, 22, 4, BLURPLE);
			icon(g, ICON_DISCORD, x + 14, y + 17, 0xFFFFFFFF);
			g.text(font, "Join our Discord", x + 35, y + 10, Theme.TEXT, false);
			g.text(font, Ui.ellipsize(font, "News and giveaways", CARD_W - 40), x + 35, y + 22, Theme.mix(0xFFB9BEF9, 0xFFFFFFFF, a), false);
			g.text(font, "›", x + CARD_W - 9, y + 16, Theme.withAlpha(0xFFFFFFFF, 0x80 + Math.round(a * 0x7F)), false);
			buttons.add(new Button("discord", x, y, CARD_W, 40, () -> Links.openDiscord(this)));
			y += 46;
		}
		// Jump back in.
		if (lastServer != null && y + 40 <= limit) {
			card(g, x, y, CARD_W, 40, "JUMP BACK IN");
			g.text(font, Ui.ellipsize(font, lastServer.name, CARD_W - 48), x + 7, y + 16, Theme.TEXT, false);
			g.text(font, Ui.ellipsize(font, lastServer.ip, CARD_W - 48), x + 7, y + 27, Theme.TEXT_FAINT, false);
			int bx = x + CARD_W - 37;
			int by = y + 16;
			boolean over = Ui.inside(mx, my, bx, by, 30, 16);
			float a = hover("join", over, dt);
			Theme.rounded(g, bx, by, 30, 16, 3, Theme.mix(Theme.PRIMARY, Theme.CYAN, a * 0.6f));
			icon(g, ICON_PLAY, bx + 4, by + 5, 0xFFFFFFFF);
			g.text(font, "Join", bx + 11, by + 4, 0xFFFFFFFF, false);
			ServerData server = lastServer;
			buttons.add(new Button("join", bx, by, 30, 16, () -> ConnectScreen.startConnecting(this, minecraft,
				ServerAddress.parseString(server.ip), server, false, null)));
			y += 46;
		}
		// Friends.
		List<SocialClient.Friend> on = SocialClient.friends.stream().filter(SocialClient.Friend::online).limit(3).toList();
		int rows = SocialClient.online() ? Math.max(1, on.size()) : 1;
		int fh = 20 + rows * 10 + 2;
		if (y + fh <= limit) {
			boolean over = Ui.inside(mx, my, x, y, CARD_W, fh);
			float a = hover("friends", over, dt);
			card(g, x, y, CARD_W, fh, "FRIENDS");
			if (a > 0.05f) Theme.rounded(g, x, y, CARD_W, fh, 3, Theme.withAlpha(0xFFFFFFFF, Math.round(a * 0x0C)));
			g.text(font, "›", x + CARD_W - 10, y + 5, Theme.withAlpha(0xFFFFFFFF, 0x60 + Math.round(a * 0x90)), false);
			int ry = y + 17;
			if (!SocialClient.online()) {
				g.text(font, "Stellar Social is offline", x + 7, ry, Theme.TEXT_FAINT, false);
			} else if (on.isEmpty()) {
				g.text(font, "No friends online", x + 7, ry, Theme.TEXT_FAINT, false);
			} else {
				for (SocialClient.Friend f : on) {
					g.fill(x + 7, ry + 2, x + 11, ry + 6, Theme.GOOD);
					String where = f.server() == null || f.server().isEmpty() ? "" : " · " + f.server();
					g.text(font, Ui.ellipsize(font, f.name() + where, CARD_W - 22), x + 15, ry, Theme.TEXT_DIM, false);
					ry += 10;
				}
			}
			buttons.add(new Button("friends", x, y, CARD_W, fh, () -> minecraft.gui.setScreen(new SocialScreen(this))));
			y += fh + 6;
		}
		// What's new.
		int lines = Math.min(NEWS.length, Math.max(0, (limit - y - 22) / 10));
		if (lines > 0) {
			int nh = 20 + lines * 10 + 2;
			card(g, x, y, CARD_W, nh, "WHAT'S NEW · " + StellarClient.VERSION);
			for (int i = 0; i < lines; i++) {
				int ry = y + 17 + i * 10;
				g.fill(x + 8, ry + 3, x + 10, ry + 5, Theme.CYAN);
				g.text(font, Ui.ellipsize(font, NEWS[i], CARD_W - 20), x + 14, ry, Theme.TEXT_DIM, false);
			}
		}
	}

	private void card(GuiGraphicsExtractor g, int x, int y, int w, int h, String title) {
		Theme.rounded(g, x, y, w, h, 3, 0x26FFFFFF);
		Theme.rounded(g, x + 1, y + 1, w - 2, h - 2, 2, 0xD80C0B16);
		Ui.hGradient(g, x + 2, y + 1, w - 4, 1, Theme.withAlpha(Theme.PRIMARY, 0xA0), Theme.withAlpha(Theme.CYAN, 0x60), Theme.withAlpha(Theme.CYAN, 0));
		g.text(font, title, x + 7, y + 5, Theme.LAVENDER, false);
	}

	private void drawFooter(GuiGraphicsExtractor g) {
		int faint = Theme.withAlpha(0xFFE8E8F0, 0x90);
		String left = "Stellar Client " + StellarClient.VERSION + "  ·  " + minecraft.getFps() + " FPS";
		g.text(font, left, PAD, height - 12, faint, false);
		String legal = "Not an official Minecraft product";
		g.text(font, legal, width - PAD - font.width(legal), height - 12, Theme.withAlpha(0xFFE8E8F0, 0x60), false);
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
		h += ((over ? 1f : 0f) - h) * Math.min(1f, dt * 14f);
		hoverAnim.put(id, h);
		return h;
	}

	private static float easeOut(float t) {
		return 1 - (1 - t) * (1 - t) * (1 - t);
	}

	// ---------- input ----------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
		// Buttons are added back to front, so check the last one first.
		for (int i = buttons.size() - 1; i >= 0; i--) {
			Button b = buttons.get(i);
			if (b.contains(event.x(), event.y())) {
				StellarSounds.click();
				if (b.id().equals("multiplayer")) ClickFx.spawn(event.x(), event.y(), 1.6f);
				b.action().run();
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
