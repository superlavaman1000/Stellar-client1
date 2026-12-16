package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.cosmetics.AuraPreview;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.CosmeticIcons;
import com.stellarclient.cosmetics.PreviewAvatar;
import com.stellarclient.cosmetics.Stardust;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.social.SocialClient;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/**
 * The Stellar Store: every cosmetic for sale, by category, with the Winter Festival collection featured.
 * Pick a card to try it on the live preview (drag to spin, auras play around it), then buy it with Stardust
 * or wear it if it's already yours.
 */
public class ShopScreen extends Screen {
	/** The store's tabs: the featured collection, then one per slot. */
	private enum Tab {
		FEATURED("❄ Featured", null),
		CAPES("Capes", Cosmetic.Slot.CAPE),
		HATS("Hats", Cosmetic.Slot.HAT),
		BACK("Back", Cosmetic.Slot.BACK),
		PETS("Pets", Cosmetic.Slot.PET),
		AURAS("Auras", Cosmetic.Slot.AURA);

		final String label;
		final Cosmetic.Slot slot;

		Tab(String label, Cosmetic.Slot slot) {
			this.label = label;
			this.slot = slot;
		}
	}

	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private final Screen parent;
	private final List<Hit> hits = new ArrayList<>();
	private Tab tab = Tab.FEATURED;
	private Cosmetic selected;
	private Cosmetic buying;
	private boolean hideOwned;
	private float spin = 200;
	private boolean dragging;
	private int stageX, stageY, stageW, stageH;
	private double scroll, scrollGoal;
	private int maxScroll;
	private long opened = System.currentTimeMillis();

	public ShopScreen(Screen parent) {
		super(Component.literal("Stellar Store"));
		this.parent = parent;
	}

	/** Opens on a slot's tab with an item selected (tests and links). */
	public ShopScreen open(Cosmetic c) {
		if (c != null) {
			for (Tab t : Tab.values()) if (t.slot == c.slot) tab = t;
			select(c);
		}
		return this;
	}

	@Override
	protected void init() {
		super.init();
		// Coming back from another screen (or a previous store closing after this one opened) clears try-ons.
		if (selected != null) {
			PreviewAvatar.tryOn(null);
			PreviewAvatar.tryOn(selected);
		}
	}

	public ShopScreen featured() {
		tab = Tab.FEATURED;
		return this;
	}

	public ShopScreen spin(float degrees) {
		spin = degrees;
		return this;
	}

	private void select(Cosmetic c) {
		selected = c;
		PreviewAvatar.tryOn(null);
		if (c != null) {
			PreviewAvatar.tryOn(c);
			// Show the side it's worn on.
			if (c.slot == Cosmetic.Slot.CAPE || c.slot == Cosmetic.Slot.BACK) spin = 160;
			else if (c.slot == Cosmetic.Slot.PET) spin = 330;
			else spin = 20;
		}
	}

	private List<Cosmetic> items() {
		List<Cosmetic> list = new ArrayList<>(Arrays.stream(Cosmetic.values())
			.filter(c -> tab == Tab.FEATURED ? c.festive : c.slot == tab.slot)
			.filter(c -> !hideOwned || !Stardust.owns(c) || Stardust.price(c) == 0)
			.toList());
		if (tab == Tab.FEATURED) list.sort(Comparator.comparingInt((Cosmetic c) -> c.slot.ordinal()).thenComparing(c -> -c.rarity.ordinal()));
		else list.sort(Comparator.comparing((Cosmetic c) -> !c.festive).thenComparing(c -> -c.rarity.ordinal()));
		return list;
	}

	// ---- drawing ----

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hits.clear();
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 0.9f);
		scroll += (scrollGoal - scroll) * 0.35;
		if (Math.abs(scrollGoal - scroll) < 0.5) scroll = scrollGoal;

		int pw = Math.min(width - 12, 620);
		int ph = Math.min(height - 12, 360);
		int px = (width - pw) / 2, py = (height - ph) / 2;
		Ui.shadow(g, px, py, pw, ph);
		Theme.rounded(g, px, py, pw, ph, 4, 0xF00C0C16);
		Ui.hGradient(g, px + 4, py, pw - 8, 1, Theme.withAlpha(Theme.PRIMARY, 0xC0), Theme.withAlpha(Theme.SECONDARY, 0xC0), Theme.withAlpha(0xFF2ACB55, 0x90));

		drawHeader(g, mx, my, px + 10, py + 7, pw - 20);
		int top = py + 30;
		int bodyH = ph - 38;
		int previewW = Math.max(118, Math.min(190, pw * 32 / 100));
		drawStage(g, mx, my, px + 10, top, previewW, bodyH);
		int gx = px + 10 + previewW + 10;
		drawCatalog(g, mx, my, gx, top, px + pw - 10 - gx, bodyH);
		if (buying != null) drawConfirm(g, mx, my);
		ClickFx.draw(g);
	}

	private void drawHeader(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w) {
		button(g, mx, my, x, y, 38, 15, "‹ Back", false, this::onClose);
		int tx = x + 46;
		g.text(font, "✦", tx, y + 4, Theme.LAVENDER, true);
		g.text(font, "Stellar Store", tx + 10, y + 4, Theme.TEXT, true);
		int wx = tx + 10 + font.width("Stellar Store") + 10;
		drawWallet(g, wx, y);
		// Right side: open the wardrobe.
		String label = "Wardrobe";
		int bw = font.width(label) + 16;
		button(g, mx, my, x + w - bw, y, bw, 15, label, false, () -> minecraft.gui.setScreen(new WardrobeScreen(this)));
		// Earning progress, if there's room.
		int left = x + w - bw - 8;
		int walletEnd = wx + font.width(Stardust.SYMBOL + " 0,000") + 22;
		if (left - walletEnd > 110 && SocialClient.online()) {
			int earned = Stardust.earnedToday(), cap = Math.max(1, Stardust.dailyCap());
			int barW = Math.min(90, left - walletEnd - 60);
			String txt = "Today " + earned + "/" + cap;
			int bx = left - barW;
			g.text(font, txt, bx - font.width(txt) - 6, y + 4, Theme.TEXT_FAINT, false);
			Theme.rounded(g, bx, y + 5, barW, 5, 2, 0x26FFFFFF);
			int fill = (int) (barW * Math.min(1f, earned / (float) cap));
			if (fill > 0) Ui.hGradient(g, bx, y + 5, fill, 5, Theme.PRIMARY, Theme.LAVENDER, Theme.CYAN);
		}
	}

	private void drawWallet(GuiGraphicsExtractor g, int x, int y) {
		int bal = Stardust.balance();
		String text = Stardust.SYMBOL + " " + (bal < 0 ? "—" : String.format(Locale.ROOT, "%,d", bal));
		int w = font.width(text) + 14;
		Theme.rounded(g, x, y, w, 15, 3, 0x55A78BFA);
		Theme.rounded(g, x + 1, y + 1, w - 2, 13, 2, 0xF0140F28);
		g.text(font, text, x + 7, y + 4, 0xFFE9D5FF, true);
	}

	/** The try-on stage: your player wearing the selected item, and its details and buy button below. */
	private void drawStage(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		int detailsH = 83;
		stageX = x;
		stageY = y;
		stageW = w;
		stageH = h - detailsH - 6;
		int accent = selected != null ? selected.rarity.color() : Theme.PRIMARY;
		Theme.rounded(g, x, y, w, stageH, 3, 0xF0121220);
		g.fillGradient(x + 1, y + 1, x + w - 1, y + stageH - 1, 0x00000000, Theme.withAlpha(accent, 0x38));
		Ui.glow(g, x + w / 2, y + stageH - 16, w / 2 - 6, 10, accent, 0x50);
		Ui.ellipse(g, x + w / 2, y + stageH - 14, w / 4, 4, 0x55000000);
		float age = (System.currentTimeMillis() - opened) / 50f;
		int size = (int) Math.min(w * 0.30f, stageH * 0.30f);
		if (selected != null && selected.slot == Cosmetic.Slot.AURA) {
			AuraPreview.draw(g, selected, x + w / 2, y + stageH - 14, size, age, true);
		}
		PreviewAvatar.draw(g, spin, age, x, y + 6, x + w, y + stageH - 8, size);
		if (selected != null && selected.slot == Cosmetic.Slot.AURA) {
			AuraPreview.draw(g, selected, x + w / 2, y + stageH - 14, size, age, false);
		}
		// Hats and pets reach the top of the stage, so the hint only shows until you pick something.
		if (selected == null) g.centeredText(font, "Drag to spin", x + w / 2, y + 5, Theme.withAlpha(Theme.TEXT_FAINT, 0xA0));

		// Details card.
		int dy = y + stageH + 6;
		Theme.rounded(g, x, dy, w, detailsH, 3, 0xF0161624);
		if (selected == null) {
			g.centeredText(font, "Pick something to try it on", x + w / 2, dy + 20, Theme.TEXT_DIM);
			g.centeredText(font, "Earn " + Stardust.SYMBOL + " by playing", x + w / 2, dy + 34, Theme.TEXT_FAINT);
			return;
		}
		Cosmetic c = selected;
		g.fillGradient(x, dy, x + 2, dy + detailsH, c.rarity.color(), Theme.withAlpha(c.rarity.color(), 0x30));
		g.text(font, Ui.ellipsize(font, c.displayName, w - 12), x + 8, dy + 6, Theme.TEXT, true);
		String sub = c.rarity.displayName + " · " + singular(c.slot) + (c.festive ? " · Winter" : "");
		g.text(font, Ui.ellipsize(font, sub, w - 12), x + 8, dy + 17, c.rarity.color(), false);
		List<FormattedCharSequence> lines = font.split(Component.literal(c.description), w - 14);
		for (int i = 0; i < Math.min(3, lines.size()); i++) g.text(font, lines.get(i), x + 8, dy + 29 + i * 9, Theme.TEXT_FAINT, false);
		drawAction(g, mx, my, c, x + 6, dy + detailsH - 21, w - 12, 16);
	}

	private static String singular(Cosmetic.Slot s) {
		return switch (s) {
			case CAPE -> "Cape";
			case HAT -> "Hat";
			case BACK -> "Back";
			case PET -> "Pet";
			case AURA -> "Aura";
		};
	}

	/** Buy, Equip or Take off, depending on whether it's yours and worn. */
	private void drawAction(GuiGraphicsExtractor g, int mx, int my, Cosmetic c, int x, int y, int w, int h) {
		boolean owns = Stardust.owns(c);
		int price = Stardust.price(c);
		if (owns) {
			boolean on = Wardrobe.isEquipped(c);
			button(g, mx, my, x, y, w, h, on ? "✔ Equipped · Take off" : (price == 0 ? "Free · Equip" : "Equip"), !on, () -> {
				Wardrobe.toggle(c);
				SocialClient.syncCosmetics();
			});
			return;
		}
		if (!SocialClient.online()) {
			disabled(g, x, y, w, h, font.width("Offline · Stellar Social needed") < w - 6 ? "Offline · Stellar Social needed" : "Store offline");
			return;
		}
		int bal = Stardust.balance();
		if (bal < price) {
			disabled(g, x, y, w, h, "✦ " + price + " · need " + (price - Math.max(0, bal)) + " more");
			return;
		}
		button(g, mx, my, x, y, w, h, "Buy for ✦ " + String.format(Locale.ROOT, "%,d", price), true, () -> buying = c);
	}

	private void disabled(GuiGraphicsExtractor g, int x, int y, int w, int h, String label) {
		Theme.rounded(g, x, y, w, h, 2, 0x14FFFFFF);
		g.centeredText(font, Ui.ellipsize(font, label, w - 6), x + w / 2, y + (h - 8) / 2, Theme.TEXT_FAINT);
	}

	private int tabsWidth(Tab[] tabs, int pad, int gap, boolean shortFeatured) {
		int sum = 0;
		for (int i = 0; i < tabs.length; i++) sum += font.width(label(tabs[i], shortFeatured)) + pad + (i > 0 ? gap : 0);
		return sum;
	}

	private static String label(Tab t, boolean shortFeatured) {
		return shortFeatured && t == Tab.FEATURED ? "❄ Winter" : t.label;
	}

	private void drawCatalog(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		// Tabs.
		Tab[] tabs = Tab.values();
		int tabGap = 3;
		// Roomy: full labels and a 'Hide owned' chip. Narrow: tighter padding, a short Featured label and a
		// square toggle for hiding owned items.
		int pad = 14;
		boolean compactChip = false, shortFeatured = false;
		int chipW = font.width("Hide owned") + 18;
		int natural = tabsWidth(tabs, pad, tabGap, false);
		if (natural + chipW + 6 > w) {
			pad = 9;
			natural = tabsWidth(tabs, pad, tabGap, false);
		}
		if (natural + chipW + 6 > w) {
			compactChip = true;
			chipW = 16;
		}
		if (natural + chipW + 6 > w) {
			shortFeatured = true;
			natural = tabsWidth(tabs, pad, tabGap, true);
		}
		int tabsW = w - chipW - 6;
		int tx = x;
		int[] widths = new int[tabs.length];
		for (int i = 0; i < tabs.length; i++) widths[i] = font.width(label(tabs[i], shortFeatured)) + pad;
		float k = natural > tabsW ? tabsW / (float) natural : 1f;
		for (int i = 0; i < tabs.length; i++) {
			Tab t = tabs[i];
			int tw = (int) (widths[i] * k);
			boolean sel = t == tab;
			boolean hover = Ui.inside(mx, my, tx, y, tw, 16);
			int bg = sel ? (t == Tab.FEATURED ? 0x66C81E32 : Theme.withAlpha(Theme.PRIMARY, 0x60)) : hover ? 0x1FFFFFFF : 0x0FFFFFFF;
			Theme.rounded(g, tx, y, tw, 16, 3, bg);
			if (sel) g.fill(tx + 4, y + 14, tx + tw - 4, y + 15, t == Tab.FEATURED ? 0xFFFFD45A : Theme.LAVENDER);
			g.centeredText(font, Ui.ellipsize(font, label(t, shortFeatured), tw - 4), tx + tw / 2, y + 4, sel ? Theme.TEXT : Theme.TEXT_DIM);
			Tab target = t;
			hits.add(new Hit(tx, y, tw, 16, () -> {
				tab = target;
				scroll = scrollGoal = 0;
			}));
			tx += tw + tabGap;
		}
		// Hide owned chip.
		int cx = x + w - chipW;
		boolean ch = Ui.inside(mx, my, cx, y, chipW, 16);
		Theme.rounded(g, cx, y, chipW, 16, 3, hideOwned ? Theme.withAlpha(Theme.PRIMARY, 0x55) : ch ? 0x1FFFFFFF : 0x0FFFFFFF);
		Theme.rounded(g, cx + 5, y + 5, 6, 6, 1, hideOwned ? Theme.CYAN : 0x40FFFFFF);
		if (!compactChip) g.text(font, "Hide owned", cx + 14, y + 4, hideOwned ? Theme.TEXT : Theme.TEXT_DIM, false);
		else if (ch) g.setTooltipForNextFrame(Component.literal(hideOwned ? "Showing items you don't own" : "Hide items you own"), mx, my);
		hits.add(new Hit(cx, y, chipW, 16, () -> {
			hideOwned = !hideOwned;
			scroll = scrollGoal = 0;
		}));

		int top = y + 22;
		int areaH = h - 22;
		List<Cosmetic> items = items();
		int contentTop = top;
		g.enableScissor(x - 2, top, x + w + 2, top + areaH);
		int offset = 0;
		if (tab == Tab.FEATURED) {
			offset = drawBanner(g, x, top - (int) scroll, w) + 6;
		}
		int gap = 6;
		int cardW = 66;
		int cols = Math.max(2, (w + gap) / (cardW + gap));
		cardW = (w - gap * (cols - 1)) / cols;
		int cardH = cardW + 22;
		int rows = (items.size() + cols - 1) / cols;
		maxScroll = Math.max(0, offset + rows * (cardH + gap) - gap - areaH);
		scrollGoal = Math.max(0, Math.min(maxScroll, scrollGoal));
		for (int i = 0; i < items.size(); i++) {
			Cosmetic c = items.get(i);
			int kx = x + (i % cols) * (cardW + gap);
			int ky = contentTop + offset + (i / cols) * (cardH + gap) - (int) scroll;
			if (ky + cardH < top || ky > top + areaH) continue;
			boolean hover = buying == null && my >= top && my < top + areaH && Ui.inside(mx, my, kx, ky, cardW, cardH);
			drawCard(g, c, kx, ky, cardW, cardH, hover);
			int clipTop = Math.max(ky, top), clipBottom = Math.min(ky + cardH, top + areaH);
			hits.add(new Hit(kx, clipTop, cardW, clipBottom - clipTop, () -> select(selected == c ? null : c)));
		}
		if (items.isEmpty()) g.centeredText(font, hideOwned ? "You own everything here!" : "Nothing here yet", x + w / 2, top + offset + 30, Theme.TEXT_FAINT);
		g.disableScissor();
		// Scroll fade at the edges.
		if (scroll > 1) g.fillGradient(x, top, x + w, top + 8, 0xC00C0C16, 0x000C0C16);
		if (scroll < maxScroll - 1) g.fillGradient(x, top + areaH - 10, x + w, top + areaH, 0x000C0C16, 0xC00C0C16);
	}

	/** The Winter Festival banner on the Featured tab; returns its height. */
	private int drawBanner(GuiGraphicsExtractor g, int x, int y, int w) {
		int h = 46;
		Theme.rounded(g, x, y, w, h, 4, 0xFF4A0D16);
		g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF8E1424, 0xFF14532D);
		// Falling snow.
		long t = System.currentTimeMillis();
		for (int i = 0; i < 34; i++) {
			float sx = (float) ((i * 97.3 + Math.sin(i * 1.7 + t / 1400.0) * 6) % (w - 6));
			float sy = (float) ((i * 37.1 + t / (55.0 + i % 5 * 12)) % (h - 4));
			int a = 0x60 + (i % 4) * 0x28;
			g.fill(x + 3 + (int) sx, y + 2 + (int) sy, x + 4 + (int) sx + (i % 3 == 0 ? 1 : 0), y + 3 + (int) sy + (i % 3 == 0 ? 1 : 0), a << 24 | 0xFFFFFF);
		}
		// A string of lights along the top.
		int[] bulbs = {0xFFE0283A, 0xFFFFD45A, 0xFF2ACB55, 0xFF4FA8FF};
		for (int bx = x + 8, i = 0; bx < x + w - 6; bx += 14, i++) {
			int by = y + 3 + (int) (Math.sin(i * 0.9) * 1.5);
			boolean lit = ((t / 400) + i) % 3 != 0;
			int col = bulbs[i % bulbs.length];
			if (lit) Ui.glow(g, bx + 1, by + 2, 4, 4, col, 0x60);
			g.fill(bx, by, bx + 3, by + 4, lit ? col : Theme.mix(col, 0xFF000000, 0.5f));
		}
		g.text(font, "❄ Winter Festival", x + 10, y + 14, 0xFFFFFFFF, true);
		long festive = Arrays.stream(Cosmetic.values()).filter(c -> c.festive).count();
		g.text(font, Ui.ellipsize(font, festive + " holiday cosmetics · capes, hats, pets, wings and auras", w - 20), x + 10, y + 27, 0xFFFDE7B0, false);
		return h;
	}

	private void drawCard(GuiGraphicsExtractor g, Cosmetic c, int x, int y, int w, int h, boolean hover) {
		int rarity = c.rarity.color();
		boolean sel = c == selected;
		boolean owns = Stardust.owns(c);
		boolean on = Wardrobe.isEquipped(c);
		int lift = hover ? 1 : 0;
		y -= lift;
		Theme.rounded(g, x, y, w, h, 3, sel ? 0xFF1E1A34 : hover ? 0xFF1C1C2E : 0xFF151522);
		// Icon area with a rarity-tinted glow.
		int iw = w - 6, ih = w - 6;
		int ix = x + 3, iy = y + 3;
		Theme.rounded(g, ix, iy, iw, ih, 2, 0xFF0F0F1A);
		g.fillGradient(ix, iy + ih / 3, ix + iw, iy + ih, 0x00000000, Theme.withAlpha(rarity, hover || sel ? 0x55 : 0x33));
		Ui.glow(g, ix + iw / 2, iy + ih / 2, iw / 3, ih / 3, rarity, hover || sel ? 0x40 : 0x24);
		if (c.slot == Cosmetic.Slot.CAPE) {
			int ah = ih - 6;
			int aw = ah * 10 / 16;
			g.blit(RenderPipelines.GUI_TEXTURED, c.artTexture(), ix + (iw - aw) / 2, iy + 3, 0, 0, aw, ah, 160, 256, 160, 256);
			g.outline(ix + (iw - aw) / 2 - 1, iy + 2, aw + 2, ah + 2, 0x40000000);
		} else {
			Identifier icon = CosmeticIcons.icon(c);
			int s = iw - 4;
			if (icon != null) {
				g.blit(RenderPipelines.GUI_TEXTURED, icon, ix + (iw - s) / 2, iy + (ih - s) / 2, 0, 0, s, s, CosmeticIcons.SIZE, CosmeticIcons.SIZE,
					CosmeticIcons.SIZE, CosmeticIcons.SIZE);
			} else {
				g.centeredText(font, "…", ix + iw / 2, iy + ih / 2 - 4, Theme.TEXT_FAINT);
			}
		}
		if (c.festive) g.text(font, "❄", ix + 3, iy + 3, 0xFFDDF4FF, true);
		if (on) {
			Theme.rounded(g, ix + iw - 12, iy + 2, 10, 10, 2, Theme.withAlpha(Theme.GOOD, 0xE0));
			g.centeredText(font, "✔", ix + iw - 7, iy + 3, 0xFF0B2A14);
		}
		// Name and price.
		g.text(font, Ui.ellipsize(font, c.displayName, w - 6), x + 3, y + ih + 6, Theme.TEXT, false);
		int price = Stardust.price(c);
		String tag;
		int tagColor;
		if (owns) {
			tag = price == 0 ? "Free" : "Owned";
			tagColor = Theme.GOOD;
		} else {
			tag = "✦ " + price;
			tagColor = Stardust.balance() >= price ? 0xFFE9D5FF : 0xFFB0A0C8;
		}
		g.text(font, tag, x + 3, y + ih + 15, tagColor, false);
		// Rarity bar along the bottom.
		g.fill(x + 3, y + h - 2, x + w - 3, y + h - 1, Theme.withAlpha(rarity, sel ? 0xFF : 0xB0));
		if (sel) g.outline(x, y, w, h, Theme.withAlpha(rarity, 0xD0));
		else if (hover) g.outline(x, y, w, h, 0x30FFFFFF);
	}

	/** "Buy X for N?" over everything, so one click can't spend Stardust by accident. */
	private void drawConfirm(GuiGraphicsExtractor g, int mx, int my) {
		hits.clear();
		g.fill(0, 0, width, height, 0x99000000);
		Cosmetic c = buying;
		int w = 220, h = 92;
		int x = (width - w) / 2, y = (height - h) / 2;
		Ui.shadow(g, x, y, w, h);
		Theme.rounded(g, x, y, w, h, 4, 0xFF14141F);
		Ui.hGradient(g, x + 4, y, w - 8, 1, c.rarity.color(), Theme.LAVENDER, c.rarity.color());
		int s = 40;
		Theme.rounded(g, x + 10, y + 12, s, s, 3, 0xFF0F0F1A);
		if (c.slot == Cosmetic.Slot.CAPE) {
			g.blit(RenderPipelines.GUI_TEXTURED, c.artTexture(), x + 10 + (s - 22) / 2, y + 14, 0, 0, 22, 36, 160, 256, 160, 256);
		} else {
			Identifier icon = CosmeticIcons.icon(c);
			if (icon != null) g.blit(RenderPipelines.GUI_TEXTURED, icon, x + 12, y + 14, 0, 0, s - 4, s - 4, 96, 96, 96, 96);
		}
		g.text(font, "Buy " + Ui.ellipsize(font, c.displayName, w - 80) + "?", x + 58, y + 14, Theme.TEXT, true);
		g.text(font, c.rarity.displayName + " " + singular(c.slot).toLowerCase(Locale.ROOT), x + 58, y + 26, c.rarity.color(), false);
		int bal = Math.max(0, Stardust.balance());
		g.text(font, "Price  ✦ " + String.format(Locale.ROOT, "%,d", Stardust.price(c)), x + 58, y + 40, Theme.TEXT_DIM, false);
		g.text(font, "After  ✦ " + String.format(Locale.ROOT, "%,d", bal - Stardust.price(c)), x + 58, y + 50, Theme.TEXT_FAINT, false);
		int bw = (w - 30) / 2;
		button(g, mx, my, x + 10, y + h - 26, bw, 16, "Cancel", false, () -> buying = null);
		button(g, mx, my, x + 20 + bw, y + h - 26, bw, 16, "Buy ✦ " + Stardust.price(c), true, () -> {
			Stardust.buy(c);
			buying = null;
		});
	}

	private void button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, String label, boolean primary, Runnable action) {
		boolean hover = Ui.inside(mx, my, x, y, w, h);
		int color = primary ? (hover ? Theme.PRIMARY_HOVER : Theme.PRIMARY) : (hover ? 0x33FFFFFF : 0x1AFFFFFF);
		Theme.rounded(g, x, y, w, h, 2, color);
		g.centeredText(font, Ui.ellipsize(font, label, w - 6), x + w / 2, y + (h - 8) / 2, primary || hover ? Theme.TEXT : Theme.TEXT_DIM);
		hits.add(new Hit(x, y, w, h, action));
	}

	// ---- input ----

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit hit = hits.get(i);
			if (Ui.inside(event.x(), event.y(), hit.x(), hit.y(), hit.w(), hit.h())) {
				hit.action().run();
				Ui.click();
				return true;
			}
		}
		if (buying != null) {
			buying = null;
			return true;
		}
		if (Ui.inside(event.x(), event.y(), stageX, stageY, stageW, stageH)) {
			dragging = true;
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging) {
			spin = (float) ((spin - dx * 2.2) % 360);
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
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		scrollGoal = Math.max(0, Math.min(maxScroll, scrollGoal - scrollY * 30));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (buying != null && event.key() == InputConstants.KEY_ESCAPE) {
			buying = null;
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		PreviewAvatar.tryOn(null);
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void removed() {
		PreviewAvatar.tryOn(null);
		super.removed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** For tests: what's selected and whether the buy dialog is open. */
	public String state() {
		return tab.name() + " " + (selected == null ? "none" : selected.name()) + " " + (buying != null);
	}

	/** For tests: press Buy on the selected item. */
	public void pressBuy() {
		if (selected != null) buying = selected;
	}

}
