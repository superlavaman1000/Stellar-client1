package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.StellarClient;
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
 * The Stellar title screen. Minecraft's own rotating panorama, softly blurred, behind a centred
 * logo and a column of big buttons, with Quit Game set apart at the bottom. Your profile and quick
 * icons sit top right; Discord, your last server and friends top left; what's new bottom left and
 * Stellar Boost bottom right. Replaces the vanilla title screen while "Stellar title screen" is on.
 */
public class StellarTitleScreen extends Screen {
	private static final Identifier WORDMARK = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/gui/wordmark.png");
	private static final int WORDMARK_W = 512;
	private static final int WORDMARK_H = 171;
	private static final int PAD = 10;
	private static final int ICON_BOX = 22;

	/** The "What's new" carousel: a headline and one line about it. */
	private static final String[][] NEWS = {
		{"Waypoint editor", "36 colours, icons and beacon beams"},
		{"Slime chunks", "See them on the map and minimap"},
		{"Smarter search", "Find any mod or setting from one box"},
		{"Picture capes", "Preview them without joining a world"},
	};
	private static final long NEWS_MS = 5000;

	// 7x7 pixel icons, '#' is lit.
	private static final String[] ICON_GLOBE = {"..###..", ".#.#.#.", "#..#..#", "#######", "#..#..#", ".#.#.#.", "..###.."};
	private static final String[] ICON_PERSON = {"..###..", "..###..", "..###..", ".......", ".#####.", "#######", "#######"};
	private static final String[] ICON_SWORD = {"......#", ".....#.", "#...#..", ".#.#...", "..#....", ".#.#...", "#......"};
	private static final String[] ICON_GRID = {"###.###", "###.###", "###.###", ".......", "###.###", "###.###", "###.###"};
	private static final String[] ICON_GEAR = {"#.###.#", ".#####.", "##...##", "##...##", "##...##", ".#####.", "#.###.#"};
	private static final String[] ICON_POWER = {"...#...", ".#.#.#.", "#..#..#", "#.....#", "#.....#", ".#...#.", "..###.."};
	private static final String[] ICON_BOLT = {"...##..", "..##...", ".##....", "#####..", "...##..", "..##...", ".##...."};
	private static final String[] ICON_CHAT = {"#######", "#.....#", "#.###.#", "#.....#", "#######", ".##....", "#......"};
	private static final String[] ICON_SHIRT = {"##...##", "#######", "#######", ".#####.", ".#####.", ".#####.", ".#####."};
	private static final String[] ICON_DISCORD = {".##...##.", "#########", "##.###.##", "##.###.##", "#########", ".##...##."};
	private static final String[] ICON_PLAY = {".#.....", ".##....", ".###...", ".####..", ".###...", ".##....", ".#....."};
	private static final int BLURPLE = 0xFF5865F2;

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
	/** Your player on the right: drag to turn it. */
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
		minecraft.gameRenderer.panorama().startSpin();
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

	/** Minecraft's own title panorama, blurred like the rest of the menus so the buttons read cleanly over it. */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		extractPanorama(g, partialTick);
		extractBlurredBackground(g);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		long now = System.currentTimeMillis();
		float dt = Math.min(0.1f, (now - lastFrame) / 1000f);
		lastFrame = now;
		float intro = animate() ? Math.min(1f, (now - openedAt) / 900f) : 1f;
		int rise = Math.round((1 - easeOut(intro)) * 14);
		buttons.clear();

		// Darken the edges a little so the corner cards and the footer stand out from the world.
		g.fill(0, 0, width, height, 0x38000000);
		Ui.hGradient(g, 0, 0, width / 3, height, 0x70000000, 0x30000000, 0x00000000);
		Ui.hGradient(g, width - width / 3, 0, width / 3, height, 0x00000000, 0x30000000, 0x70000000);
		Ui.glow(g, width / 2, height / 2, width / 3, height / 3, Theme.PRIMARY, 0x22);

		int colW = Math.max(140, Math.min(200, width / 3));
		int colX = (width - colW) / 2;
		int sideW = Math.min(160, (width - colW) / 2 - PAD * 2);
		boolean side = sideW >= 100;

		int rowLeft = drawTopRight(g, mouseX, mouseY, dt);
		drawCenter(g, mouseX, mouseY, dt, colX, colW, rise);
		if (side) {
			int leftTop = rowLeft < PAD + sideW + PAD ? 40 : PAD;
			int newsH = drawNews(g, mouseX, mouseY, dt, PAD, sideW, now, true);
			drawLeft(g, mouseX, mouseY, dt, PAD - rise, leftTop, sideW, height - 8 - newsH - 6);
			drawBoost(g, mouseX, mouseY, dt, width - PAD - sideW + rise, sideW);
			drawPlayer(g, mouseX, mouseY, dt, now, width - PAD - sideW + rise, sideW, PAD + ICON_BOX + 8, height - 8 - 40 - 6);
		}
		drawFooter(g, side ? PAD + sideW + 4 : 0, side ? width - PAD - sideW - 4 : width);

		// Hover tick when the pointer moves onto a new button.
		String over = null;
		for (Button b : buttons) if (b.contains(mouseX, mouseY)) over = b.id();
		if (over != null && !over.equals(hovered)) StellarSounds.hover();
		hovered = over;

		ClickFx.draw(g);
	}

	/** The logo, the main buttons, and Quit Game set apart at the bottom. */
	private void drawCenter(GuiGraphicsExtractor g, int mx, int my, float dt, int x, int w, int rise) {
		int bh = height >= 300 ? 24 : height >= 250 ? 21 : 19;
		int gap = height >= 300 ? 6 : 4;
		int quitH = bh - 2;
		int quitY = height - 16 - quitH;
		int wmW = Math.min(w + 20, width - 40);
		int wmH = wmW * WORDMARK_H / WORDMARK_W;
		int menuH = (bh + gap) * 5 - gap;
		int blockH = wmH + 8 + menuH;
		int areaTop = 36;
		int areaBottom = quitY - 8;
		if (blockH > areaBottom - areaTop) {
			// Short window: shrink the logo before anything else.
			wmH = Math.max(18, areaBottom - areaTop - 8 - menuH);
			wmW = wmH * WORDMARK_W / WORDMARK_H;
			blockH = wmH + 8 + menuH;
		}
		int top = areaTop + Math.max(0, (areaBottom - areaTop - blockH) / 2) + rise;

		Ui.glow(g, width / 2, top + wmH / 2, wmW * 3 / 4, wmH, Theme.PRIMARY, 0x40);
		g.blit(RenderPipelines.GUI_TEXTURED, WORDMARK, (width - wmW) / 2, top, 0, 0, wmW, wmH, WORDMARK_W, WORDMARK_H, WORDMARK_W, WORDMARK_H);

		int y = top + wmH + 8;
		bigButton(g, mx, my, dt, "singleplayer", "Singleplayer", ICON_PERSON, x, y, w, bh, false,
			() -> minecraft.gui.setScreen(new SelectWorldScreen(this)));
		y += bh + gap;
		bigButton(g, mx, my, dt, "multiplayer", "Multiplayer", ICON_GLOBE, x, y, w, bh, false,
			() -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this)));
		y += bh + gap;
		bigButton(g, mx, my, dt, "practice", "Practice Hub", ICON_SWORD, x, y, w, bh, false,
			() -> PracticeWorld.open(minecraft));
		y += bh + gap;
		bigButton(g, mx, my, dt, "cosmetics", "Stellar Store", ICON_SHIRT, x, y, w, bh, false,
			() -> minecraft.gui.setScreen(new ShopScreen(this)));
		y += bh + gap;
		bigButton(g, mx, my, dt, "mods", "Stellar Mods", ICON_GRID, x, y, w, bh, true,
			() -> minecraft.gui.setScreen(new StellarMenuScreen(null)));

		int qw = Math.max(100, w * 3 / 4);
		quitButton(g, mx, my, dt, (width - qw) / 2, quitY, qw, quitH);
	}

	/** A wide centred button: dark glass with a hairline edge, or the purple accent for the main one. */
	private void bigButton(GuiGraphicsExtractor g, int mx, int my, float dt, String id, String label, String[] icon,
		int x, int y, int w, int h, boolean accent, Runnable action) {
		boolean over = Ui.inside(mx, my, x, y, w, h);
		float a = hover(id, over, dt);
		if (accent) {
			Theme.rounded(g, x - 2, y - 2, w + 4, h + 4, 4, Theme.withAlpha(Theme.SECONDARY, 0x30 + Math.round(a * 0x40)));
			Theme.rounded(g, x, y, w, h, 3, Theme.mix(Theme.LAVENDER, 0xFFFFFFFF, a * 0.5f));
			Ui.hGradient(g, x + 1, y + 1, w - 2, h - 2, Theme.mix(Theme.PRIMARY, 0xFFFFFFFF, a * 0.12f),
				Theme.mix(0xFF6D4AE8, 0xFFFFFFFF, a * 0.12f), Theme.mix(0xFF3B1E8A, 0xFFFFFFFF, a * 0.12f));
			g.fill(x + 2, y + 1, x + w - 2, y + 2, 0x50FFFFFF);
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
			Theme.rounded(g, x, y, w, h, 3, Theme.mix(0x30FFFFFF, Theme.withAlpha(Theme.LAVENDER, 0xC0), a));
			Theme.rounded(g, x + 1, y + 1, w - 2, h - 2, 2, Theme.mix(0xE60B0A14, 0xF01A1730, a));
			g.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, 0x40000000);
		}
		int contentW = 7 + 6 + font.width(label);
		int cx = x + (w - contentW) / 2;
		int iconColor = accent ? 0xFFFFFFFF : Theme.mix(Theme.LAVENDER, 0xFFFFFFFF, a);
		icon(g, icon, cx, y + (h - 7) / 2, iconColor);
		g.text(font, label, cx + 13, y + (h - 8) / 2 + 1, Theme.mix(0xFFE8E8F0, 0xFFFFFFFF, a), true);
		buttons.add(new Button(id, x, y, w, h, action));
	}

	private void quitButton(GuiGraphicsExtractor g, int mx, int my, float dt, int x, int y, int w, int h) {
		boolean over = Ui.inside(mx, my, x, y, w, h);
		float a = hover("quit", over, dt);
		if (a > 0.02f) Theme.rounded(g, x - 2, y - 2, w + 4, h + 4, 4, Theme.withAlpha(Theme.BAD, Math.round(a * 0x38)));
		Theme.rounded(g, x, y, w, h, 3, Theme.mix(0x70F87171, 0xFFF87171, a));
		Theme.rounded(g, x + 1, y + 1, w - 2, h - 2, 2, Theme.mix(0xE01A0B12, 0xF0461620, a));
		int color = Theme.mix(0xFFF87171, 0xFFFFFFFF, a);
		String label = "QUIT GAME";
		int contentW = 7 + 6 + font.width(label);
		int cx = x + (w - contentW) / 2;
		icon(g, ICON_POWER, cx, y + (h - 7) / 2, color);
		g.text(font, label, cx + 13, y + (h - 8) / 2 + 1, color, true);
		buttons.add(new Button("quit", x, y, w, h, () -> minecraft.stop()));
	}

	/**
	 * Top right: your face from your real skin and your name, then square quick buttons for the Stellar
	 * menu, friends, Minecraft's options and Stellar Boost. Returns the left edge of the row.
	 */
	private int drawTopRight(GuiGraphicsExtractor g, int mx, int my, float dt) {
		int y = PAD;
		int x = width - PAD;
		x -= ICON_BOX;
		quickIcon(g, mx, my, dt, "q_boost", "Stellar Boost", ICON_BOLT, x, y, () -> minecraft.gui.setScreen(new BoostScreen(this)));
		x -= ICON_BOX + 4;
		quickIcon(g, mx, my, dt, "q_options", "Options", ICON_GEAR, x, y, () -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options)));
		x -= ICON_BOX + 4;
		quickIcon(g, mx, my, dt, "q_friends", "Friends", ICON_CHAT, x, y, () -> minecraft.gui.setScreen(new SocialScreen(this)));
		x -= ICON_BOX + 4;
		quickIcon(g, mx, my, dt, "q_mods", "Stellar Mods", ICON_GRID, x, y, () -> minecraft.gui.setScreen(new StellarMenuScreen(null)));

		String name = minecraft.getUser().getName();
		long online = SocialClient.friends.stream().filter(SocialClient.Friend::online).count();
		String sub = SocialClient.online() ? online + " online" : "Offline";
		int w = Math.max(font.width(name), font.width(sub) + 7) + 32;
		x -= w + 6;
		boolean over = Ui.inside(mx, my, x, y, w, ICON_BOX);
		float a = hover("profile", over, dt);
		Theme.rounded(g, x, y, w, ICON_BOX, 3, Theme.mix(0x30FFFFFF, Theme.withAlpha(Theme.LAVENDER, 0xC0), a));
		Theme.rounded(g, x + 1, y + 1, w - 2, ICON_BOX - 2, 2, Theme.mix(0xE60B0A14, 0xF01A1730, a));
		PlayerFaceExtractor.extractRenderState(g, PreviewAvatar.skin(), x + 4, y + 3, 16);
		g.text(font, name, x + 25, y + 3, Theme.TEXT, true);
		int dot = SocialClient.online() ? Theme.GOOD : Theme.TEXT_FAINT;
		g.fill(x + 25, y + 14, x + 29, y + 18, dot);
		g.text(font, sub, x + 32, y + 12, SocialClient.online() ? Theme.TEXT_DIM : Theme.TEXT_FAINT, false);
		buttons.add(new Button("profile", x, y, w, ICON_BOX, () -> minecraft.gui.setScreen(new SocialScreen(this))));
		return x;
	}

	private void quickIcon(GuiGraphicsExtractor g, int mx, int my, float dt, String id, String tip, String[] icon,
		int x, int y, Runnable action) {
		boolean over = Ui.inside(mx, my, x, y, ICON_BOX, ICON_BOX);
		float a = hover(id, over, dt);
		Theme.rounded(g, x, y, ICON_BOX, ICON_BOX, 3, Theme.mix(0x30FFFFFF, Theme.withAlpha(Theme.LAVENDER, 0xC0), a));
		Theme.rounded(g, x + 1, y + 1, ICON_BOX - 2, ICON_BOX - 2, 2, Theme.mix(0xE60B0A14, 0xF01A1730, a));
		icon(g, icon, x + (ICON_BOX - 7) / 2, y + (ICON_BOX - 7) / 2, Theme.mix(0xFFD4D4E0, 0xFFFFFFFF, a));
		if (over) {
			int tw = font.width(tip) + 8;
			int tx = Math.min(width - 2 - tw, x + ICON_BOX / 2 - tw / 2);
			Theme.rounded(g, tx, y + ICON_BOX + 3, tw, 12, 2, 0xF00B0A14);
			g.text(font, tip, tx + 4, y + ICON_BOX + 5, Theme.TEXT, false);
		}
		buttons.add(new Button(id, x, y, ICON_BOX, ICON_BOX, action));
	}

	/** Top left: Discord, the server you play most, and who's online. Stops before {@code limit}. */
	private void drawLeft(GuiGraphicsExtractor g, int mx, int my, float dt, int x, int y, int w, int limit) {
		if (Links.hasDiscord() && y + 34 <= limit) {
			boolean over = Ui.inside(mx, my, x, y, w, 34);
			float a = hover("discord", over, dt);
			Theme.rounded(g, x, y, w, 34, 3, Theme.mix(0x905865F2, 0xFF8891F7, a));
			Theme.rounded(g, x + 1, y + 1, w - 2, 32, 2, Theme.mix(0xF0161A3C, 0xF0222864, a));
			Theme.rounded(g, x + 6, y + 6, 22, 22, 4, BLURPLE);
			icon(g, ICON_DISCORD, x + 13, y + 14, 0xFFFFFFFF);
			g.text(font, "Join our Discord", x + 34, y + 7, Theme.TEXT, true);
			g.text(font, Ui.ellipsize(font, Links.discord().replaceFirst("^https?://(www\\.)?", ""), w - 40), x + 34, y + 19, Theme.mix(0xFFB9BEF9, 0xFFFFFFFF, a), false);
			buttons.add(new Button("discord", x, y, w, 34, () -> Links.openDiscord(this)));
			y += 40;
		}
		if (lastServer != null && y + 34 <= limit) {
			boolean overCard = Ui.inside(mx, my, x, y, w, 34);
			float c = hover("server_card", overCard, dt);
			glass(g, x, y, w, 34, c);
			icon(g, ICON_GLOBE, x + 8, y + 7, Theme.LAVENDER);
			g.text(font, Ui.ellipsize(font, lastServer.name, w - 56), x + 20, y + 6, Theme.TEXT, true);
			g.text(font, Ui.ellipsize(font, lastServer.ip, w - 46), x + 8, y + 20, Theme.TEXT_FAINT, false);
			int bx = x + w - 36;
			int by = y + 9;
			boolean over = Ui.inside(mx, my, bx, by, 30, 16);
			float a = hover("join", over, dt);
			Theme.rounded(g, bx, by, 30, 16, 3, Theme.mix(Theme.PRIMARY, Theme.CYAN, a * 0.6f));
			icon(g, ICON_PLAY, bx + 4, by + 5, 0xFFFFFFFF);
			g.text(font, "Join", bx + 11, by + 4, 0xFFFFFFFF, false);
			ServerData server = lastServer;
			buttons.add(new Button("join", bx, by, 30, 16, () -> ConnectScreen.startConnecting(this, minecraft,
				ServerAddress.parseString(server.ip), server, false, null)));
			y += 40;
		}
		// Friends as small pills under the cards, like a party list.
		List<SocialClient.Friend> on = SocialClient.friends.stream().filter(SocialClient.Friend::online).limit(4).toList();
		if (!SocialClient.online()) {
			if (y + 14 <= limit) pill(g, mx, my, dt, "friends_off", x + 2, y, w - 4, Theme.TEXT_FAINT, "Social offline", null);
		} else if (on.isEmpty()) {
			if (y + 14 <= limit) pill(g, mx, my, dt, "friends_none", x + 2, y, w - 4, Theme.TEXT_FAINT, "No friends online", null);
		} else {
			for (SocialClient.Friend f : on) {
				if (y + 14 > limit) break;
				pill(g, mx, my, dt, "friend_" + f.name(), x + 2, y, w - 4, Theme.GOOD, f.name(), f.server());
				y += 17;
			}
		}
	}

	private void pill(GuiGraphicsExtractor g, int mx, int my, float dt, String id, int x, int y, int maxW, int dot,
		String name, String tag) {
		String tagText = tag == null || tag.isEmpty() ? null : Ui.ellipsize(font, tag, 60);
		int w = Math.min(maxW, 16 + font.width(name) + (tagText == null ? 0 : font.width(tagText) + 10) + 4);
		boolean over = Ui.inside(mx, my, x, y, w, 14);
		float a = hover(id, over, dt);
		Theme.rounded(g, x, y, w, 14, 3, Theme.mix(0xB00B0A14, 0xE01A1730, a));
		g.fill(x + 5, y + 5, x + 9, y + 9, dot);
		g.text(font, Ui.ellipsize(font, name, w - 16), x + 13, y + 3, Theme.TEXT_DIM, false);
		if (tagText != null) {
			int tx = x + 13 + font.width(name) + 4;
			if (tx + font.width(tagText) + 6 <= x + w) {
				Theme.rounded(g, tx, y + 2, font.width(tagText) + 6, 10, 2, Theme.withAlpha(Theme.PRIMARY, 0x90));
				g.text(font, tagText, tx + 3, y + 3, 0xFFFFFFFF, false);
			}
		}
		buttons.add(new Button(id, x, y, w, 14, () -> minecraft.gui.setScreen(new SocialScreen(this))));
	}

	/** Bottom left: what's new, one headline at a time. Returns its height. */
	private int drawNews(GuiGraphicsExtractor g, int mx, int my, float dt, int x, int w, long now, boolean draw) {
		int h = 72;
		int y = height - 8 - h;
		boolean overCard = Ui.inside(mx, my, x, y, w, h);
		float c = hover("news_card", overCard, dt);
		glass(g, x, y, w, h, c);
		Ui.glow(g, x + w / 2, y + 22, w / 2, 18, Theme.PRIMARY, 0x30);
		long since = now - openedAt;
		int index = (int) ((since / NEWS_MS) % NEWS.length);
		float phase = (since % NEWS_MS) / 350f;
		int alpha = animate() ? Math.round(Math.min(1f, phase) * 0xFF) : 0xFF;
		String label = "NEW IN " + StellarClient.VERSION;
		g.text(font, label, x + (w - font.width(label)) / 2, y + 6, Theme.withAlpha(0xFFFFB86B, Math.max(0x40, alpha)), false);
		String title = NEWS[index][0];
		float scale = font.width(title) * 1.5f <= w - 12 ? 1.5f : 1f;
		int tw = Math.round(font.width(title) * scale);
		g.pose().pushMatrix();
		g.pose().translate(x + (w - tw) / 2f, y + 17);
		g.pose().scale(scale, scale);
		g.text(font, title, 0, 0, Theme.withAlpha(0xFFFFFF, Math.max(0x10, alpha)), true);
		g.pose().popMatrix();
		String line = Ui.ellipsize(font, NEWS[index][1], w - 10);
		g.text(font, line, x + (w - font.width(line)) / 2, y + 32, Theme.withAlpha(0xFFB8B8C8, Math.max(0x10, alpha)), false);
		// Dots for the carousel.
		int dotsW = NEWS.length * 6 - 2;
		for (int i = 0; i < NEWS.length; i++) {
			int dx = x + (w - dotsW) / 2 + i * 6;
			g.fill(dx, y + 44, dx + 4, y + 46, i == index ? Theme.LAVENDER : 0x50FFFFFF);
		}
		int bx = x + 6;
		int by = y + h - 20;
		int bw = w - 12;
		boolean over = Ui.inside(mx, my, bx, by, bw, 15);
		float a = hover("news_open", over, dt);
		Theme.rounded(g, bx, by, bw, 15, 3, Theme.mix(Theme.PRIMARY, Theme.mix(Theme.PRIMARY, 0xFFFFFFFF, 0.25f), a));
		g.text(font, "See what's new", bx + (bw - font.width("See what's new")) / 2, by + 4, 0xFFFFFFFF, true);
		buttons.add(new Button("news_open", bx, by, bw, 15, () -> minecraft.gui.setScreen(new StellarMenuScreen(null))));
		return h;
	}

	/**
	 * Right side: your own player in 3D, with your real skin and equipped cosmetics, turning gently over a
	 * glowing disc. Drag it to spin; your name, badges and rank sit under it with a Customize button.
	 */
	private void drawPlayer(GuiGraphicsExtractor g, int mx, int my, float dt, long now, int x, int w, int top, int bottom) {
		int labelsH = 34;
		int feet = bottom - labelsH;
		int areaH = feet - top;
		if (areaH < 50) {
			avatarX1 = avatarX0;
			return;
		}
		int size = Math.max(20, Math.min(64, Math.round(areaH / 2.35f)));
		int cx = x + w / 2;
		int bodyY = feet - Math.round(size * 0.96f);
		int y0 = Math.max(top, bodyY - Math.round(size * 1.3f));
		int y1 = bodyY + Math.round(size * 1.3f);

		Ui.glow(g, cx, feet, size + 8, size / 4 + 4, Theme.PRIMARY, 0x60);
		Ui.ellipse(g, cx, feet, size * 3 / 4, Math.max(4, size / 7), 0xB0151230);
		Ui.ellipse(g, cx, feet - 1, size * 3 / 4 - 2, Math.max(3, size / 7 - 2), 0xD0201A44);

		double t = (now - openedAt) / 1000.0;
		float sway = animate() && !dragging ? (float) Math.sin(t * 0.55) * 22 : 0;
		avatarX0 = x;
		avatarX1 = x + w;
		avatarY0 = y0;
		avatarY1 = feet + 4;
		PreviewAvatar.draw(g, 20 + sway + userSpin, now / 50f, x, y0, x + w, y1, size);

		// Name with badges and rank, then Customize.
		String name = minecraft.getUser().getName();
		java.util.UUID uuid = minecraft.getUser().getProfileId();
		Component tag = com.stellarclient.badges.Badges.decorate(Component.literal(name), uuid, name);
		com.stellarclient.badges.Badges.Entry entry = com.stellarclient.badges.Badges.listed(uuid, name);
		String rank = entry == null ? "" : entry.rank().label;
		int rankColor = entry == null ? Theme.TEXT_FAINT : 0xFF000000 | entry.rank().color;
		int lineW = font.width(tag) + (rank.isEmpty() ? 0 : 6 + font.width(rank));
		if (lineW > w - 8) {
			rank = "";
			lineW = font.width(tag);
		}
		int ny = feet + Math.max(4, size / 7) + 4;
		int lx = cx - lineW / 2;
		Theme.rounded(g, lx - 6, ny - 3, lineW + 12, 14, 3, 0xC80C0B16);
		g.text(font, tag, lx, ny, Theme.TEXT, true);
		if (!rank.isEmpty()) g.text(font, rank, lx + font.width(tag) + 6, ny, rankColor, true);
		String customize = "✦ Customize";
		int pw = font.width(customize) + 14;
		int px = cx - pw / 2;
		int py = ny + 14;
		boolean over = Ui.inside(mx, my, px, py, pw, 14);
		float a = hover("wardrobe_pill", over, dt);
		Theme.rounded(g, px, py, pw, 14, 3, Theme.mix(0x40A78BFA, 0xFFA78BFA, a));
		Theme.rounded(g, px + 1, py + 1, pw - 2, 12, 2, Theme.mix(0xE0140F28, 0xF0281E50, a));
		g.centeredText(font, customize, cx, py + 3, Theme.mix(Theme.LAVENDER, 0xFFFFFFFF, a));
		buttons.add(new Button("wardrobe_pill", px, py, pw, 14, () -> minecraft.gui.setScreen(new WardrobeScreen(this))));
	}

	/** Bottom right: Stellar Boost. After the first-run auto-tune it shows what it applied, with Undo. */
	private void drawBoost(GuiGraphicsExtractor g, int mx, int my, float dt, int x, int w) {
		int h = 40;
		int y = height - 8 - h;
		boolean overCard = Ui.inside(mx, my, x, y, w, h);
		float c = hover("boost_card", overCard, dt);
		glass(g, x, y, w, h, c);
		Theme.rounded(g, x + 6, y + 9, 22, 22, 4, Theme.withAlpha(Theme.GOOD, 0x30));
		icon(g, ICON_BOLT, x + 14, y + 17, Theme.GOOD);
		boolean tuned = StellarBoost.autoTuned != null;
		g.text(font, tuned ? "Tuned for your PC" : "Stellar Boost", x + 34, y + 9, Theme.TEXT, true);
		String sub = tuned ? StellarBoost.autoTuned.displayName : "More FPS in one click";
		g.text(font, Ui.ellipsize(font, sub, w - 40 - (tuned ? font.width("Undo") + 14 : 0)), x + 34, y + 22, tuned ? Theme.GOOD : Theme.TEXT_DIM, false);
		buttons.add(new Button("boost_card", x, y, w, h, () -> minecraft.gui.setScreen(new BoostScreen(this))));
		if (tuned) {
			int uw = font.width("Undo") + 10;
			int ux = x + w - uw - 6;
			int uy = y + 20;
			boolean over = Ui.inside(mx, my, ux, uy, uw, 13);
			float a = hover("undo_tune", over, dt);
			Theme.rounded(g, ux, uy, uw, 13, 3, Theme.mix(0x30FFFFFF, 0x70FFFFFF, a));
			g.text(font, "Undo", ux + 5, uy + 3, Theme.mix(Theme.TEXT_DIM, 0xFFFFFFFF, a), false);
			buttons.add(new Button("undo_tune", ux, uy, uw, 13, () -> {
				StellarBoost.undo(minecraft);
				StellarBoost.autoTuned = null;
			}));
		}
	}

	private void glass(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover) {
		Theme.rounded(g, x, y, w, h, 3, Theme.mix(0x30FFFFFF, 0x60FFFFFF, hover));
		Theme.rounded(g, x + 1, y + 1, w - 2, h - 2, 2, Theme.mix(0xE60B0A14, 0xF0141226, hover));
	}

	/** The version under Quit Game, kept between the corner cards. */
	private void drawFooter(GuiGraphicsExtractor g, int x0, int x1) {
		String full = "Stellar Client " + StellarClient.VERSION + "  ·  Not an official Minecraft product";
		String text = font.width(full) <= x1 - x0 ? full : "Stellar Client " + StellarClient.VERSION;
		g.text(font, text, (width - font.width(text)) / 2, height - 11, Theme.withAlpha(0xFFE8E8F0, 0x90), true);
	}

	private void card(GuiGraphicsExtractor g, int x, int y, int w, int h, String title) {
		Theme.rounded(g, x, y, w, h, 3, 0x26FFFFFF);
		Theme.rounded(g, x + 1, y + 1, w - 2, h - 2, 2, 0xD80C0B16);
		Ui.hGradient(g, x + 2, y + 1, w - 4, 1, Theme.withAlpha(Theme.PRIMARY, 0xA0), Theme.withAlpha(Theme.CYAN, 0x60), Theme.withAlpha(Theme.CYAN, 0));
		g.text(font, title, x + 7, y + 5, Theme.LAVENDER, false);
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
				if (b.id().equals("mods") || b.id().equals("multiplayer")) ClickFx.spawn(event.x(), event.y(), 1.6f);
				b.action().run();
				return true;
			}
		}
		if (avatarX1 > avatarX0 && Ui.inside(event.x(), event.y(), avatarX0, avatarY0, avatarX1 - avatarX0, avatarY1 - avatarY0)) {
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
