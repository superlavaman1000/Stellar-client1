package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The Stellar Wardrobe: try on capes on a live preview of your player. */
public class WardrobeScreen extends Screen {
	private static final int PREVIEW_W = 130;

	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private final Screen parent;
	private final List<Hit> hits = new ArrayList<>();
	private Cosmetic.Slot slot = Cosmetic.Slot.CAPE;
	/** Preview rotation in degrees; 0 faces you, 180 shows your back. Drag the preview to spin it. */
	private float spin = 200;
	private boolean dragging;
	private int previewX, previewY, previewH;
	private double scroll;
	private int maxScroll;
	/** A cape waiting for a second click to confirm buying it. */
	private com.stellarclient.cosmetics.Cosmetic confirming;

	public WardrobeScreen(Screen parent) {
		super(Component.literal("Stellar Wardrobe"));
		this.parent = parent;
	}

	/** Opens on the given slot; used by the game test. */
	public WardrobeScreen slot(Cosmetic.Slot slot) {
		this.slot = slot;
		return this;
	}

	public WardrobeScreen spin(float degrees) {
		this.spin = degrees;
		return this;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hits.clear();
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 0.9f);

		int pw = Math.min(width - 24, 460);
		int ph = Math.min(height - 24, 300);
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Theme.rounded(g, px, py, pw, ph, 3, 0xEB0E0E18);
		g.fillGradient(px + 3, py, px + pw - 3, py + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));

		int cx = px + 12;
		int cw = pw - 24;
		button(g, mx, my, cx, py + 9, 40, 14, "‹ Back", false, this::onClose);
		g.text(font, "Wardrobe", cx + 48, py + 12, Theme.TEXT, true);
		int walletX = cx + 48 + font.width("Wardrobe") + 10;
		drawWallet(g, walletX, py + 9);
		int storeX = walletX + font.width(com.stellarclient.cosmetics.Stardust.SYMBOL + " 0,000") + 22;
		button(g, mx, my, storeX, py + 9, font.width("✦ Store") + 14, 14, "✦ Store", true, () -> minecraft.gui.setScreen(new ShopScreen(this)));

		// Show cosmetics switch, top right.
		boolean shown = Modules.COSMETICS.enabled;
		String label = "Show cosmetics";
		int lw = font.width(label);
		int tx = cx + cw - Ui.TOGGLE_W;
		g.text(font, label, tx - lw - 6, py + 12, Theme.TEXT_DIM, false);
		Ui.toggle(g, tx, py + 11, shown);
		hits.add(new Hit(tx - lw - 6, py + 9, lw + 6 + Ui.TOGGLE_W, 14, () -> {
			Modules.COSMETICS.toggle();
			StellarConfig.save();
		}));

		int top = py + 32;
		int bodyH = ph - 40;
		drawPreview(g, mx, my, cx, top, PREVIEW_W, bodyH);
		drawCatalog(g, mx, my, cx + PREVIEW_W + 10, top, cw - PREVIEW_W - 10, bodyH);
		ClickFx.draw(g);
	}

	private void drawPreview(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		previewX = x;
		previewY = y;
		previewH = h - 24;
		g.fillGradient(x, y, x + w, y + previewH, 0xE0161624, Theme.withAlpha(Theme.PRIMARY, 0x30));
		g.outline(x, y, w, previewH, 0x1FFFFFFF);
		LivingEntity player = minecraft.player;
		int size = (int) Math.min(58, previewH * 0.33f);
		if (player == null) {
			// No world: draw your skin and equipped cosmetics on a stand-in avatar.
			com.stellarclient.cosmetics.PreviewAvatar.draw(g, spin, System.currentTimeMillis() / 50f, x, y + 4, x + w, y + previewH - 4, size);
		} else {
			drawPlayer(g, player, x, y + 4, x + w, y + previewH - 4, size);
		}
		g.centeredText(font, "Drag to spin", x + w / 2, y + previewH - 12, Theme.TEXT_FAINT);
		int by = y + previewH + 6;
		int half = (w - 4) / 2;
		button(g, mx, my, x, by, half, 16, "Front", false, () -> spin = 0);
		button(g, mx, my, x + half + 4, by, half, 16, "Back", false, () -> spin = 180);
	}

	private void drawPlayer(GuiGraphicsExtractor g, LivingEntity entity, int x0, int y0, int x1, int y1, int size) {
		@SuppressWarnings("unchecked")
		EntityRenderer<? super LivingEntity, ?> renderer = (EntityRenderer<? super LivingEntity, ?>) minecraft.getEntityRenderDispatcher().getRenderer(entity);
		EntityRenderState state = renderer.createRenderState(entity, 1.0F);
		state.shadowPieces.clear();
		state.outlineColor = 0;
		if (state instanceof LivingEntityRenderState living) {
			living.bodyRot = 180.0F + spin;
			living.yRot = 0;
			living.xRot = 0;
			living.boundingBoxWidth = living.boundingBoxWidth / living.scale;
			living.boundingBoxHeight = living.boundingBoxHeight / living.scale;
			living.scale = 1.0F;
		}
		Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
		Quaternionf tilt = new Quaternionf().rotateX(-8 * (float) (Math.PI / 180.0));
		rotation.mul(tilt);
		Vector3f translation = new Vector3f(0.0F, state.boundingBoxHeight / 2.0F + 0.0625F, 0.0F);
		g.entity(state, size, translation, rotation, tilt, x0, y0, x1, y1);
	}

	/** Your Stardust balance as a pill next to the title. */
	private void drawWallet(GuiGraphicsExtractor g, int x, int y) {
		int bal = com.stellarclient.cosmetics.Stardust.balance();
		String text = com.stellarclient.cosmetics.Stardust.SYMBOL + " " + (bal < 0 ? "?" : String.format(java.util.Locale.ROOT, "%,d", bal));
		int w = font.width(text) + 12;
		Theme.rounded(g, x, y, w, 14, 3, 0x40A78BFA);
		Theme.rounded(g, x + 1, y + 1, w - 2, 12, 2, 0xE0140F28);
		g.text(font, text, x + 6, y + 3, 0xFFE9D5FF, true);
	}

	private void drawCatalog(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		// Slot tabs, or just a heading while capes are the only slot.
		Cosmetic.Slot[] slots = Cosmetic.Slot.values();
		if (slots.length == 1) {
			g.text(font, slot.displayName, x + 2, y + 4, Theme.TEXT, false);
			String count = Long.toString(Arrays.stream(Cosmetic.values()).filter(c -> c.slot == slot).count());
			g.text(font, count, x + 2 + font.width(slot.displayName) + 6, y + 4, Theme.TEXT_FAINT, false);
			slots = new Cosmetic.Slot[0];
		}
		int tabW = slots.length == 0 ? 0 : (w - (slots.length - 1) * 3) / slots.length;
		for (int i = 0; i < slots.length; i++) {
			Cosmetic.Slot s = slots[i];
			int tx = x + i * (tabW + 3);
			boolean selected = s == slot;
			boolean hover = Ui.inside(mx, my, tx, y, tabW, 16);
			Theme.rounded(g, tx, y, tabW, 16, 2, selected ? Theme.withAlpha(Theme.PRIMARY, 0x55) : hover ? 0x1AFFFFFF : 0x0DFFFFFF);
			g.centeredText(font, Ui.ellipsize(font, s.displayName, tabW - 4), tx + tabW / 2, y + 4, selected ? Theme.TEXT : Theme.TEXT_DIM);
			if (Wardrobe.equipped(s) != null) g.fill(tx + tabW - 5, y + 3, tx + tabW - 3, y + 5, Theme.CYAN);
			hits.add(new Hit(tx, y, tabW, 16, () -> {
				slot = s;
				scroll = 0;
			}));
		}

		// Cards.
		List<Cosmetic> items = Arrays.stream(Cosmetic.values()).filter(c -> c.slot == slot).toList();
		int top = y + 22;
		int areaH = h - 22 - 22;
		int cols = w >= 260 ? 2 : 1;
		int gap = 6;
		int cardW = (w - gap * (cols - 1)) / cols;
		int cardH = 46;
		int rows = (items.size() + cols - 1) / cols;
		maxScroll = Math.max(0, rows * (cardH + gap) - gap - areaH);
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		g.enableScissor(x - 2, top, x + w + 2, top + areaH);
		for (int i = 0; i < items.size(); i++) {
			Cosmetic c = items.get(i);
			int kx = x + (i % cols) * (cardW + gap);
			int ky = top + (i / cols) * (cardH + gap) - (int) scroll;
			boolean visible = ky + cardH > top && ky < top + areaH;
			boolean hover = visible && my >= top && my < top + areaH && Ui.inside(mx, my, kx, ky, cardW, cardH);
			boolean on = Wardrobe.isEquipped(c);
			boolean mine = com.stellarclient.cosmetics.Stardust.owns(c);
			int price = com.stellarclient.cosmetics.Stardust.price(c);
			int rarity = c.rarity.color();
			Theme.rounded(g, kx, ky, cardW, cardH, 2, on ? Theme.withAlpha(rarity, 0x26) : hover ? 0xF0202034 : 0xE0161624);
			g.fillGradient(kx, ky, kx + 2, ky + cardH, rarity, Theme.withAlpha(rarity, 0x40));
			if (on) g.outline(kx, ky, cardW, cardH, Theme.withAlpha(rarity, 0xB0));
			// Picture capes show their art on the card.
			int tx = kx + 9;
			if (c.art != null) {
				g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, c.artTexture(), kx + 7, ky + 4, 0, 0, 24, 38, 160, 256, 160, 256);
				tx = kx + 37;
			} else {
				net.minecraft.resources.Identifier icon = com.stellarclient.cosmetics.CosmeticIcons.icon(c);
				if (icon != null) {
					int s = cardH - 8;
					g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, icon, kx + 5, ky + 4, 0, 0, s, s, 96, 96, 96, 96);
				}
				tx = kx + cardH;
			}
			g.text(font, Ui.ellipsize(font, c.displayName, cardW - 70 - (tx - kx - 9)), tx, ky + 6, Theme.TEXT, false);
			g.text(font, c.rarity.displayName, tx, ky + 17, rarity, false);
			g.text(font, Ui.ellipsize(font, c.description, cardW - 16 - (tx - kx - 9)), tx, ky + 31, Theme.TEXT_FAINT, false);
			String action;
			int actionBg;
			if (!mine) {
				// Not yours yet: its price, then a confirm step so one click can't spend Stardust by accident.
				boolean afford = com.stellarclient.cosmetics.Stardust.balance() >= price;
				action = confirming == c ? "Buy for " + price + " ✦?" : "✦ " + price;
				actionBg = confirming == c ? Theme.PRIMARY : afford ? 0x40A78BFA : 0x40F87171;
			} else {
				action = on ? "Equipped" : hover ? "Equip" : price > 0 ? "Owned" : "";
				actionBg = on ? Theme.withAlpha(rarity, 0x55) : 0x26FFFFFF;
			}
			if (!action.isEmpty()) {
				int aw = font.width(action) + 10;
				Theme.rounded(g, kx + cardW - aw - 6, ky + 5, aw, 13, 2, actionBg);
				g.centeredText(font, action, kx + cardW - aw / 2 - 6, ky + 8, mine || confirming == c ? Theme.TEXT : 0xFFE9D5FF);
			}
			if (visible) {
				int clipTop = Math.max(ky, top);
				int clipBottom = Math.min(ky + cardH, top + areaH);
				hits.add(new Hit(kx, clipTop, cardW, clipBottom - clipTop, () -> {
					if (mine) {
						confirming = null;
						Wardrobe.toggle(c);
						com.stellarclient.social.SocialClient.syncCosmetics();
					} else if (confirming == c) {
						confirming = null;
						com.stellarclient.cosmetics.Stardust.buy(c);
					} else if (com.stellarclient.cosmetics.Stardust.balance() >= price || !com.stellarclient.social.SocialClient.online()) {
						if (com.stellarclient.social.SocialClient.online()) confirming = c;
						else com.stellarclient.cosmetics.Stardust.buy(c); // explains why it can't
					} else {
						com.stellarclient.cosmetics.Stardust.buy(c); // explains how much more is needed
					}
				}));
			}
		}
		g.disableScissor();

		int footY = y + h - 16;
		int noteW = w;
		if (Wardrobe.equipped(slot) != null) {
			String takeOff = "Take off";
			int bw = font.width(takeOff) + 14;
			button(g, mx, my, x + w - bw, footY, bw, 16, takeOff, false, () -> Wardrobe.toggle(Wardrobe.equipped(slot)));
			noteW = w - bw - 8;
		}
		String note = com.stellarclient.social.SocialClient.online()
			? "Earn ✦ by playing: " + com.stellarclient.cosmetics.Stardust.earnedToday() + "/" + com.stellarclient.cosmetics.Stardust.dailyCap() + " today, plus a daily bonus."
			: "Connect to Stellar Social to earn and spend ✦ Stardust.";
		g.text(font, Ui.ellipsize(font, note, noteW), x, footY + 4, Theme.TEXT_FAINT, false);
	}

	private void button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, String label, boolean primary, Runnable action) {
		boolean hover = Ui.inside(mx, my, x, y, w, h);
		int color = primary ? (hover ? Theme.PRIMARY_HOVER : Theme.PRIMARY) : (hover ? 0x33FFFFFF : 0x1AFFFFFF);
		Theme.rounded(g, x, y, w, h, 2, color);
		g.centeredText(font, label, x + w / 2, y + (h - 8) / 2, primary || hover ? Theme.TEXT : Theme.TEXT_DIM);
		hits.add(new Hit(x, y, w, h, action));
	}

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
		if (Ui.inside(event.x(), event.y(), previewX, previewY, PREVIEW_W, previewH)) {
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
		scroll = Math.max(0, Math.min(maxScroll, scroll - scrollY * 18));
		return true;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
