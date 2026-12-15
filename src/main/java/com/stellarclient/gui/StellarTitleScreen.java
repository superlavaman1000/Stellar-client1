package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.StellarClient;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.practice.PracticeWorld;
import com.stellarclient.social.SocialClient;
import com.stellarclient.social.SocialScreen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The Stellar title screen: a galaxy with the 3D voxel logo over a glowing planet, and big
 * Stellar-styled buttons. Replaces the vanilla title screen while "Stellar title screen" is on.
 */
public class StellarTitleScreen extends Screen {
	private static final Identifier WORDMARK = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/gui/wordmark.png");
	private static final int WORDMARK_W = 512;
	private static final int WORDMARK_H = 171;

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
	}

	// ---------- rendering ----------

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		long now = System.currentTimeMillis();
		float dt = Math.min(0.1f, (now - lastFrame) / 1000f);
		lastFrame = now;
		float intro = animate() ? Math.min(1f, (now - openedAt) / 1400f) : 1f;
		double t = animate() ? now / 1000.0 : 0;

		drawSky(g, t);

		// Logo, wordmark and tagline, stacked in the upper middle.
		int cx = width / 2;
		int cube = Math.max(6, Math.min(14, height / 26));
		int logoY = Math.max(cube * 4, height / 2 - cube * 7);
		VoxelLogo.draw(g, cx, logoY, cube, animate(), intro);

		int wmW = Math.min(220, width - 40);
		int wmH = wmW * WORDMARK_H / WORDMARK_W;
		int wmY = logoY + cube * 3 + 8;
		float wmFade = Math.max(0, Math.min(1, (intro - 0.5f) * 2));
		if (wmFade > 0) {
			g.blit(RenderPipelines.GUI_TEXTURED, WORDMARK, cx - wmW / 2, wmY, 0, 0, wmW, wmH, WORDMARK_W, WORDMARK_H, WORDMARK_W, WORDMARK_H);
		}
		String tagline = "Light Years Ahead.";
		g.centeredText(font, tagline, cx, wmY + wmH + 4, Theme.withAlpha(0xFFA3A3B8, Math.max(8, Math.round(255 * wmFade))));

		// Buttons.
		buttons.clear();
		int bw = Math.min(220, width - 40);
		int bx = cx - bw / 2;
		int by = Math.min(height - 92, wmY + wmH + 20);
		int slide = Math.round((1 - easeOut(Math.max(0, Math.min(1, (intro - 0.35f) / 0.65f)))) * 18);
		by += slide;
		addButton(g, mouseX, mouseY, dt, "multiplayer", "Multiplayer", bx, by, bw, 22, true,
			() -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this)));
		int half = (bw - 6) / 2;
		addButton(g, mouseX, mouseY, dt, "singleplayer", "Singleplayer", bx, by + 27, half, 20, false,
			() -> minecraft.gui.setScreen(new SelectWorldScreen(this)));
		addButton(g, mouseX, mouseY, dt, "practice", "Practice Hub", bx + half + 6, by + 27, half, 20, false,
			() -> PracticeWorld.open(minecraft));
		addButton(g, mouseX, mouseY, dt, "mods", "Stellar Mods", bx, by + 52, half, 20, false,
			() -> minecraft.gui.setScreen(new StellarMenuScreen(null)));
		addButton(g, mouseX, mouseY, dt, "options", "Options", bx + half + 6, by + 52, half, 20, false,
			() -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options)));

		// Top right: Wardrobe, Friends, Quit.
		int ix = width - 10 - 22;
		addIcon(g, mouseX, mouseY, dt, "quit", "×", ix, 10, Theme.BAD, () -> minecraft.stop());
		addIcon(g, mouseX, mouseY, dt, "friends", "☺", ix - 26, 10, Theme.LAVENDER,
			() -> minecraft.gui.setScreen(new SocialScreen(this)));
		addIcon(g, mouseX, mouseY, dt, "wardrobe", "✦", ix - 52, 10, Theme.LAVENDER,
			() -> minecraft.gui.setScreen(new WardrobeScreen(this)));
		String tip = hovered == null ? null : switch (hovered) {
			case "quit" -> "Quit game";
			case "friends" -> "Friends";
			case "wardrobe" -> "Wardrobe";
			default -> null;
		};
		if (tip != null) g.text(font, tip, width - 10 - font.width(tip), 36, Theme.TEXT_DIM, true);

		drawProfile(g);

		// Footer.
		int faint = Theme.withAlpha(0xFFE8E8F0, 0xA0);
		g.text(font, "Stellar Client " + StellarClient.VERSION, 8, height - 12, faint, false);
		String legal = "Not an official Minecraft product";
		g.text(font, legal, width - 8 - font.width(legal), height - 12, Theme.withAlpha(0xFFE8E8F0, 0x70), false);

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
		Ui.glow(g, width / 2 + Math.round(d * 12), height * 2 / 5, width * 9 / 20, height * 11 / 20, Theme.PRIMARY, 0x66);
		Ui.glow(g, width * 62 / 100 + Math.round(e * 10), height * 46 / 100, width * 3 / 10, height * 3 / 10, Theme.CYAN, 0x38);
		Ui.glow(g, width / 2, height, width * 7 / 10, height * 3 / 10, Theme.SECONDARY, 0x2C);
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 1f);

		// The planet's curve along the bottom, with a glowing rim.
		int pr = width * 6 / 10;
		int py = height + pr - height / 6;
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
		// A slow glint of sunlight sliding along the rim, like the launcher's Horizon background.
		float glint = 0.5f + (float) Math.sin(t / 9) * 0.25f;
		int gx = width / 2 - rimHalf / 2 + Math.round(glint * rimHalf);
		Ui.glow(g, gx, py - pr, 70, 18, 0xFFE0F7FF, 0x50);
		Ui.hGradient(g, gx - 60, py - pr, 120, 1, Theme.withAlpha(0xFFFFFF, 0), 0xFFFFFFFF, Theme.withAlpha(0xFFFFFF, 0));
	}

	private void drawProfile(GuiGraphicsExtractor g) {
		String name = minecraft.getUser().getName();
		long online = SocialClient.friends.stream().filter(SocialClient.Friend::online).count();
		String sub = SocialClient.online() ? "● " + online + (online == 1 ? " friend online" : " friends online") : "Stellar Social offline";
		int w = Math.max(font.width(name), font.width(sub)) + 34;
		Theme.rounded(g, 8, 8, w, 26, 3, 0xB8100E22);
		g.fill(10, 9, 8 + w - 2, 10, 0x1FFFFFFF);
		Theme.rounded(g, 12, 12, 18, 18, 2, Theme.PRIMARY);
		g.centeredText(font, name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(), 21, 17, Theme.TEXT);
		g.text(font, name, 34, 12, Theme.TEXT, false);
		g.text(font, sub, 34, 22, SocialClient.online() ? Theme.GOOD : Theme.TEXT_FAINT, false);
	}

	private float hover(String id, boolean over, float dt) {
		float h = hoverAnim.getOrDefault(id, 0f);
		h += ((over ? 1f : 0f) - h) * Math.min(1f, dt * 14f);
		hoverAnim.put(id, h);
		return h;
	}

	private void addButton(GuiGraphicsExtractor g, int mx, int my, float dt, String id, String label, int x, int y, int w, int h,
		boolean primary, Runnable action) {
		boolean over = Ui.inside(mx, my, x, y, w, h);
		float a = hover(id, over, dt);
		int lift = Math.round(a * 2);
		int yy = y - lift;
		// Glow behind, stronger on hover.
		int glow = primary ? 0x40 + Math.round(a * 0x50) : Math.round(a * 0x40);
		if (glow > 0) Theme.rounded(g, x - 2, yy - 1, w + 4, h + 3, 3, Theme.withAlpha(primary ? Theme.SECONDARY : Theme.PRIMARY, glow / 3));
		if (primary) {
			Theme.rounded(g, x, yy, w, h, 3, Theme.PRIMARY);
			Ui.hGradient(g, x + 1, yy + 1, w - 2, h - 2, Theme.mix(Theme.PRIMARY, 0xFFFFFFFF, a * 0.12f),
				Theme.mix(0xFF3B82F6, 0xFFFFFFFF, a * 0.12f), Theme.mix(Theme.CYAN, 0xFFFFFFFF, a * 0.12f));
			g.fill(x + 2, yy + 1, x + w - 2, yy + 2, 0x40FFFFFF);
			// Light sweep across on hover.
			if (a > 0.05f && animate()) {
				long period = 1400;
				float p = (System.currentTimeMillis() % period) / (float) period;
				int sx = x + Math.round(p * (w + 30)) - 15;
				for (int i = 0; i < 10; i++) {
					int col = sx + i;
					if (col > x + 1 && col < x + w - 1) g.fill(col, yy + 1, col + 1, yy + h - 1, Theme.withAlpha(0xFFFFFFFF, Math.round((5 - Math.abs(i - 5)) * 14 * a)));
				}
			}
		} else {
			// Flat glass: a hairline edge that brightens on hover, nothing louder.
			Theme.rounded(g, x, yy, w, h, 3, Theme.mix(0x30FFFFFF, 0x60FFFFFF, a));
			Theme.rounded(g, x + 1, yy + 1, w - 2, h - 2, 2, Theme.mix(0xE60E0E18, 0xF01C1C2C, a));
		}
		g.centeredText(font, label, x + w / 2, yy + (h - 8) / 2, Theme.TEXT);
		buttons.add(new Button(id, x, y - 2, w, h + 2, action));
	}

	private void addIcon(GuiGraphicsExtractor g, int mx, int my, float dt, String id, String glyph, int x, int y, int color, Runnable action) {
		boolean over = Ui.inside(mx, my, x, y, 22, 22);
		float a = hover(id, over, dt);
		Theme.rounded(g, x, y, 22, 22, 3, Theme.mix(0xFF2A2548, color, a * 0.6f));
		Theme.rounded(g, x + 1, y + 1, 20, 20, 2, Theme.mix(0xF0100E22, 0xF0201A40, a));
		g.centeredText(font, glyph, x + 11, y + 7, Theme.mix(color, 0xFFFFFFFF, a));
		buttons.add(new Button(id, x, y, 22, 22, action));
	}

	private static float easeOut(float t) {
		return 1 - (1 - t) * (1 - t) * (1 - t);
	}

	// ---------- input ----------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
		for (Button b : buttons) {
			if (b.contains(event.x(), event.y())) {
				StellarSounds.click();
				// Sparks are saved for the big button, like Launch in the launcher.
				if (b.id().equals("multiplayer")) ClickFx.spawn(event.x(), event.y(), 1.6f);
				b.action().run();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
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
