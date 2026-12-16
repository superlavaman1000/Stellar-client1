package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.PreviewAvatar;
import com.stellarclient.cosmetics.Rarity;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.gui.wardrobe.EquipFx;
import com.stellarclient.gui.wardrobe.SpinController;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The Stellar Wardrobe: try on capes on a live preview of your player.
 * Drag the preview to spin it (it keeps turning when you let go), leave it and it drifts round on a slow
 * turntable. Hovering a cape tries it on; clicking puts it on with a flash, an orbit ring and sparkles.
 */
public class WardrobeScreen extends Screen {
	private static final int PREVIEW_W = 130;
	private static final int CARD_H = 46;
	private static final int GAP = 6;
	/** How long a hovered card waits before the preview tries it on, so sweeping past doesn't flicker. */
	private static final long TRY_ON_DELAY = 160;
	private static final int[] BACKDROP_STARS = {7, 11, 23, 37, 41, 53, 61, 73, 89, 97, 109, 127, 131, 149};

	private record Hit(int x, int y, int w, int h, Runnable action, boolean quiet) {
	}

	private final Screen parent;
	private final List<Hit> hits = new ArrayList<>();
	private final SpinController spin = new SpinController(200);
	private final EquipFx fx = new EquipFx();
	private Cosmetic.Slot slot = Cosmetic.Slot.CAPE;
	/** Rarity filter; null shows everything. */
	private Rarity filter;
	private boolean dragging;
	private int previewX, previewY, previewH;
	private int catalogX, catalogY, catalogW, catalogH;
	private double scroll, scrollTarget;
	private int maxScroll;
	private long scrollMovedAt;
	private long frameAt = System.nanoTime();
	private float frameDt;
	private int accent;
	/** When the card list last (re)appeared; cards fly in one after another from here. */
	private long listShownAt = System.currentTimeMillis();
	private String hoverKey;
	private Cosmetic hoverCard;
	private long hoverCardSince;
	private boolean tryOnTurned;
	private Cosmetic lastEquipped;
	private long lastEquippedAt;
	private boolean lastWasEquip;
	private Cosmetic poppedCard;
	private long poppedAt;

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
		spin.set(degrees);
		return this;
	}

	/** Puts a cosmetic on (or takes it off) exactly as a click on its card does; used by the game test. */
	public void equipForTest(Cosmetic c) {
		equip(c);
	}

	@Override
	protected void init() {
		listShownAt = System.currentTimeMillis();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hits.clear();
		long nowNs = System.nanoTime();
		float dt = Math.min(100f, (nowNs - frameAt) / 1_000_000f);
		frameAt = nowNs;
		frameDt = dt;
		// Smooth scrolling: the list eases toward where the wheel sent it.
		if (Ui.animations()) {
			scroll += (scrollTarget - scroll) * (1f - Math.exp(-dt / 70f));
			if (Math.abs(scrollTarget - scroll) < 0.3) scroll = scrollTarget;
		} else {
			scroll = scrollTarget;
		}
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 0.9f);

		int pw = Math.min(width - 24, 460);
		int ph = Math.min(height - 24, 300);
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Ui.shadow(g, px, py, pw, ph);
		Theme.rounded(g, px, py, pw, ph, 3, 0xEB0E0E18);
		g.fillGradient(px + 3, py, px + pw - 3, py + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));

		int cx = px + 12;
		int cw = pw - 24;
		String hovered = null;
		if (button(g, mx, my, cx, py + 9, 40, 14, "‹ Back", false, this::onClose)) hovered = "back";
		g.text(font, "Wardrobe", cx + 48, py + 12, Theme.TEXT, true);
		long count = Arrays.stream(Cosmetic.values()).filter(c -> c.slot == slot).count();
		String sub = "· " + slot.displayName + " " + count;
		g.text(font, sub, cx + 48 + font.width("Wardrobe") + 5, py + 12, Theme.TEXT_FAINT, false);

		// Show cosmetics switch, top right.
		boolean shown = Modules.COSMETICS.enabled;
		String label = "Show cosmetics";
		int lw = font.width(label);
		int tx = cx + cw - Ui.TOGGLE_W;
		boolean toggleHover = Ui.inside(mx, my, tx - lw - 6, py + 9, lw + 6 + Ui.TOGGLE_W, 14);
		g.text(font, label, tx - lw - 6, py + 12, toggleHover ? Theme.TEXT : Theme.TEXT_DIM, false);
		Ui.toggle(g, tx, py + 11, "wardrobe.show", shown);
		if (toggleHover) hovered = "show";
		hits.add(new Hit(tx - lw - 6, py + 9, lw + 6 + Ui.TOGGLE_W, 14, () -> {
			Modules.COSMETICS.toggle();
			StellarConfig.save();
			StellarSounds.toggle(Modules.COSMETICS.enabled);
			ClickFx.spawnAtMouse();
		}, true));

		int top = py + 32;
		int bodyH = ph - 40;
		Cosmetic hoveredCard = drawCatalog(g, mx, my, cx + PREVIEW_W + 10, top, cw - PREVIEW_W - 10, bodyH);
		if (hoveredCard != null) hovered = "card." + hoveredCard.name();
		String previewHover = drawPreview(g, mx, my, cx, top, PREVIEW_W, bodyH, hoveredCard);
		if (previewHover != null) hovered = previewHover;
		if (hoveredCatalogKey != null) hovered = hoveredCatalogKey;

		// A quiet tick as the pointer moves onto something new.
		if (hovered != null && !hovered.equals(hoverKey)) StellarSounds.hover();
		hoverKey = hovered;
		ClickFx.draw(g);
	}

	private String hoveredCatalogKey;

	// ---- preview ----

	private String drawPreview(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, Cosmetic hoveredCard) {
		previewX = x;
		previewY = y;
		previewH = h - 24;
		boolean over = Ui.inside(mx, my, x, y, w, previewH);
		spin.pause(over);
		float angle = spin.update();

		// Try-on: rest on a card for a moment and the preview wears it.
		long now = System.currentTimeMillis();
		if (hoveredCard != hoverCard) {
			hoverCard = hoveredCard;
			hoverCardSince = now;
		}
		Cosmetic tryOn = hoverCard != null && !Wardrobe.isEquipped(hoverCard) && now - hoverCardSince >= TRY_ON_DELAY ? hoverCard : null;
		if (tryOn != null && !tryOnTurned) {
			// Capes hang on your back: turn round to show it if you're looking at the front.
			tryOnTurned = true;
			if (!spin.dragging() && Math.abs(norm(angle) - 180) > 95) spin.glideTo(165);
		}
		if (hoverCard == null) tryOnTurned = false;

		Cosmetic worn = tryOn != null ? tryOn : Modules.COSMETICS.enabled ? Wardrobe.equipped(slot) : null;
		// The preview's light shifts smoothly to the rarity color of what's on show.
		int accentTarget = worn != null ? worn.rarity.color() : Theme.PRIMARY;
		accent = accent == 0 || !Ui.animations() ? accentTarget : Theme.mix(accent, accentTarget, 1f - (float) Math.exp(-frameDt / 140f));

		g.fillGradient(x, y, x + w, y + previewH, 0xE0161624, Theme.withAlpha(accent, 0x30));
		g.enableScissor(x, y, x + w, y + previewH);
		drawBackdrop(g, x, y, w, previewH);
		int footY = y + previewH - 22;
		// Pedestal: a soft glow and the back half of an orbit ring around the feet.
		Ui.glow(g, x + w / 2, footY, 34, 8, accent, 0x60);
		drawOrbit(g, x + w / 2, footY, 30, 7, accent, true);
		fx.drawBehind(g, x, y, w, previewH);
		g.disableScissor();

		int size = (int) Math.min(58, previewH * 0.33f);
		LivingEntity player = minecraft.player;
		float speed = spin.velocity();
		if (player == null) {
			// No world: draw your skin and equipped cosmetics on a stand-in avatar.
			PreviewAvatar.draw(g, angle, now / 50f, x, y + 4, x + w, y + previewH - 4, size, tryOn, speed);
		} else {
			drawPlayer(g, player, x, y + 4, x + w, y + previewH - 4, size, angle, tryOn, speed);
		}

		g.enableScissor(x, y, x + w, y + previewH);
		drawOrbit(g, x + w / 2, footY, 30, 7, accent, false);
		fx.drawFront(g, x, y, w, previewH);
		g.disableScissor();
		g.outline(x, y, w, previewH, over || spin.dragging() ? Theme.withAlpha(accent, 0x55) : 0x1FFFFFFF);

		// Top: what's on show.
		if (tryOn != null) {
			g.centeredText(font, Ui.ellipsize(font, "Trying on " + tryOn.displayName, w - 8), x + w / 2, y + 5, Theme.withAlpha(tryOn.rarity.color(), 0xE6));
		}

		// Equip caption: slides up from the bottom of the preview, then fades.
		float since = now - lastEquippedAt;
		if (lastEquipped != null && since < 1700) {
			float in = Ui.animations() ? Ui.ease(since / 220f) : 1;
			float out = since > 1350 ? 1 - (since - 1350) / 350f : 1;
			float a = Math.max(0, Math.min(in, out));
			String text = lastEquipped.displayName + (lastWasEquip ? " equipped" : " taken off");
			int tw = Math.min(w - 8, font.width(text) + 12);
			int cy = y + previewH - 18 + Math.round((1 - in) * 10);
			int col = lastWasEquip ? lastEquipped.rarity.color() : 0xFF71717A;
			Theme.rounded(g, x + (w - tw) / 2, cy, tw, 13, 2, Theme.withAlpha(Theme.mix(0xFF0E0E18, col, 0.35f), Math.round(0xE6 * a)));
			if (a > 0.05f) g.centeredText(font, Ui.ellipsize(font, text, tw - 8), x + w / 2, cy + 3, Theme.withAlpha(Theme.TEXT, Math.round(255 * a)));
		} else {
			// The hint fades away once you've turned the avatar yourself.
			float hint = Ui.approach("wardrobe.hint", !spin.touched() || over, 400);
			if (hint > 0.05f) {
				String text = spin.dragging() ? "Let go to fling" : "Drag to spin";
				g.centeredText(font, text, x + w / 2, y + previewH - 12, Theme.withAlpha(Theme.TEXT_FAINT, Math.round(255 * hint)));
			}
		}

		int by = y + previewH + 6;
		int half = (w - 4) / 2;
		String hovered = over ? "preview" : null;
		if (button(g, mx, my, x, by, half, 16, "Front", false, () -> spin.glideTo(0))) hovered = "front";
		if (button(g, mx, my, x + half + 4, by, half, 16, "Back", false, () -> spin.glideTo(180))) hovered = "backview";
		return hovered;
	}

	/** A few faint twinkling stars behind the avatar. */
	private void drawBackdrop(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		long now = System.currentTimeMillis();
		for (int i = 0; i < BACKDROP_STARS.length; i++) {
			int seed = BACKDROP_STARS[i];
			int sx = x + 4 + (seed * 37 + i * 13) % Math.max(1, w - 8);
			int sy = y + 4 + (seed * 53 + i * 29) % Math.max(1, h - 30);
			float tw = Ui.animations() ? 0.5f + 0.5f * (float) Math.sin(now / 700.0 + seed) : 0.7f;
			int c = Theme.withAlpha(i % 3 == 0 ? Theme.LAVENDER : 0xFFFFFFFF, Math.round(30 + 70 * tw));
			g.fill(sx, sy, sx + 1, sy + 1, c);
			if (i % 5 == 0 && tw > 0.8f) {
				int dim = Theme.withAlpha(0xFFFFFFFF, Math.round(30 * tw));
				g.fill(sx - 1, sy, sx, sy + 1, dim);
				g.fill(sx + 1, sy, sx + 2, sy + 1, dim);
				g.fill(sx, sy - 1, sx + 1, sy, dim);
				g.fill(sx, sy + 1, sx + 1, sy + 2, dim);
			}
		}
	}

	/** Half of an orbit ellipse (the back half behind the avatar, the front half over it) with a star running round. */
	private void drawOrbit(GuiGraphicsExtractor g, int cx, int cy, int rx, int ry, int color, boolean back) {
		int points = rx * 3;
		for (int i = 0; i < points; i++) {
			double a = Math.PI * 2 * i / points;
			double s = Math.sin(a);
			if (back != (s < 0)) continue;
			int px = (int) Math.round(cx + Math.cos(a) * rx);
			int py = (int) Math.round(cy + s * ry);
			g.fill(px, py, px + 1, py + 1, Theme.withAlpha(color, back ? 0x45 : 0x70));
		}
		double t = Ui.animations() ? System.currentTimeMillis() / 1400.0 : 0.6;
		double a = t % (Math.PI * 2);
		if (back == (Math.sin(a) < 0)) {
			int px = (int) Math.round(cx + Math.cos(a) * rx);
			int py = (int) Math.round(cy + Math.sin(a) * ry);
			int c = Theme.withAlpha(Theme.mix(color, 0xFFFFFFFF, 0.6f), back ? 0x90 : 0xF0);
			g.fill(px - 1, py, px + 2, py + 1, c);
			g.fill(px, py - 1, px + 1, py + 2, c);
		}
	}

	private void drawPlayer(GuiGraphicsExtractor g, LivingEntity entity, int x0, int y0, int x1, int y1, int size, float angle, Cosmetic tryOn, float speed) {
		@SuppressWarnings("unchecked")
		EntityRenderer<? super LivingEntity, ?> renderer = (EntityRenderer<? super LivingEntity, ?>) minecraft.getEntityRenderDispatcher().getRenderer(entity);
		EntityRenderState state = renderer.createRenderState(entity, 1.0F);
		state.shadowPieces.clear();
		state.outlineColor = 0;
		if (state instanceof LivingEntityRenderState living) {
			living.bodyRot = 180.0F + angle;
			living.yRot = 0;
			living.xRot = 0;
			living.boundingBoxWidth = living.boundingBoxWidth / living.scale;
			living.boundingBoxHeight = living.boundingBoxHeight / living.scale;
			living.scale = 1.0F;
		}
		if (state instanceof AvatarRenderState avatar) {
			PreviewAvatar.wear(avatar, tryOn);
			PreviewAvatar.swing(avatar, speed);
		}
		Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
		Quaternionf tilt = new Quaternionf().rotateX(-8 * (float) (Math.PI / 180.0));
		rotation.mul(tilt);
		Vector3f translation = new Vector3f(0.0F, state.boundingBoxHeight / 2.0F + 0.0625F, 0.0F);
		g.entity(state, size, translation, rotation, tilt, x0, y0, x1, y1);
	}

	// ---- catalog ----

	/** Draws the tabs and cards; returns the card under the pointer, if any. */
	private Cosmetic drawCatalog(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		hoveredCatalogKey = null;
		catalogX = x;
		catalogY = y;
		catalogW = w;
		catalogH = h;
		int rowY = y;
		// Slot tabs, once there's more than one slot.
		Cosmetic.Slot[] slots = Cosmetic.Slot.values();
		if (slots.length > 1) {
			List<String> labels = Arrays.stream(slots).map(s -> s.displayName).toList();
			int sel = Arrays.asList(slots).indexOf(slot);
			int[] slotEdges = tabs(g, mx, my, "wardrobe.slots", x, rowY, w, 16, labels, null, sel);
			for (int i = 0; i < slots.length; i++) {
				Cosmetic.Slot s = slots[i];
				if (Ui.inside(mx, my, slotEdges[i], rowY, slotEdges[i + 1] - slotEdges[i], 16)) hoveredCatalogKey = "slot." + i;
				hits.add(new Hit(slotEdges[i], rowY, slotEdges[i + 1] - slotEdges[i], 16, () -> {
					if (slot != s) {
						slot = s;
						filter = null;
						resetList();
					}
				}, false));
			}
			rowY += 20;
		}

		// Rarity tabs: All, then each rarity that has something in this slot.
		List<Rarity> rarities = Arrays.stream(Rarity.values())
			.filter(r -> Arrays.stream(Cosmetic.values()).anyMatch(c -> c.slot == slot && c.rarity == r)).toList();
		List<String> labels = new ArrayList<>();
		List<Integer> colors = new ArrayList<>();
		labels.add("All");
		colors.add(Theme.LAVENDER);
		for (Rarity r : rarities) {
			labels.add(r.displayName);
			colors.add(r.color());
		}
		if (filter != null && !rarities.contains(filter)) filter = null;
		int sel = filter == null ? 0 : rarities.indexOf(filter) + 1;
		int[] edges = tabs(g, mx, my, "wardrobe.filter", x, rowY, w, 15, labels, colors, sel);
		for (int i = 0; i < labels.size(); i++) {
			Rarity r = i == 0 ? null : rarities.get(i - 1);
			if (Ui.inside(mx, my, edges[i], rowY, edges[i + 1] - edges[i], 15)) hoveredCatalogKey = "tab." + i;
			hits.add(new Hit(edges[i], rowY, edges[i + 1] - edges[i], 15, () -> {
				if (filter != r) {
					filter = r;
					resetList();
				}
			}, false));
		}
		rowY += 21;

		// Cards.
		List<Cosmetic> items = Arrays.stream(Cosmetic.values()).filter(c -> c.slot == slot && (filter == null || c.rarity == filter)).toList();
		int top = rowY;
		int areaH = y + h - 22 - top;
		int cols = w >= 260 ? 2 : 1;
		int cardW = (w - GAP * (cols - 1) - 4) / cols;
		int rows = (items.size() + cols - 1) / cols;
		maxScroll = Math.max(0, rows * (CARD_H + GAP) - GAP - areaH);
		scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		long now = System.currentTimeMillis();
		Cosmetic hoveredCard = null;
		boolean inArea = my >= top && my < top + areaH;
		int firstRow = (int) (scroll / (CARD_H + GAP));
		g.enableScissor(x - 2, top, x + w + 2, top + areaH);
		for (int i = 0; i < items.size(); i++) {
			Cosmetic c = items.get(i);
			int col = i % cols;
			int row = i / cols;
			int kx = x + col * (cardW + GAP);
			int baseY = top + row * (CARD_H + GAP) - (int) Math.round(scroll);
			if (baseY + CARD_H + 4 <= top || baseY - 4 >= top + areaH) continue;
			// Fly-in: each visible card a little after the one before it.
			int order = Math.max(0, (row - firstRow) * cols + col);
			float appear = Ui.animations() ? Ui.ease((now - listShownAt - Math.min(order, 10) * 24) / 240f) : 1;
			if (appear <= 0) continue;
			boolean hover = inArea && appear >= 1 && Ui.inside(mx, my, kx, baseY, cardW, CARD_H);
			if (hover) hoveredCard = c;
			float lift = Ui.approach("wardrobe.lift." + c.name(), hover, 140);
			int ky = baseY - Math.round(lift * 2) + Math.round((1 - appear) * 12);
			drawCard(g, c, kx, ky, cardW, appear, lift, hover, now);
			if (appear >= 1) {
				int clipTop = Math.max(baseY, top);
				int clipBottom = Math.min(baseY + CARD_H, top + areaH);
				if (clipBottom > clipTop) hits.add(new Hit(kx, clipTop, cardW, clipBottom - clipTop, () -> equip(c), true));
			}
		}
		g.disableScissor();
		if (items.isEmpty()) g.centeredText(font, "Nothing here yet.", x + w / 2, top + 20, Theme.TEXT_FAINT);

		// Scrollbar: a thin rail that brightens while you scroll or point at the list.
		if (maxScroll > 0) {
			boolean active = (inArea && Ui.inside(mx, my, x, top, w, areaH)) || now - scrollMovedAt < 700;
			float vis = Ui.approach("wardrobe.scrollbar", active, 250);
			int railX = x + w - 1;
			int thumbH = Math.max(14, Math.round(areaH * (areaH / (float) (areaH + maxScroll))));
			int thumbY = top + Math.round((areaH - thumbH) * (float) (scroll / maxScroll));
			g.fill(railX, top, railX + 1, top + areaH, Theme.withAlpha(0xFFFFFFFF, Math.round(0x10 + 0x10 * vis)));
			g.fill(railX - 1, thumbY, railX + 1, thumbY + thumbH, Theme.withAlpha(Theme.LAVENDER, Math.round(0x50 + 0x8F * vis)));
		}

		int footY = y + h - 16;
		int noteW = w;
		if (Wardrobe.equipped(slot) != null) {
			String takeOff = "Take off";
			int bw = font.width(takeOff) + 14;
			// Quiet: the take-off moment plays its own sound.
			if (button(g, mx, my, x + w - bw, footY, bw, 16, takeOff, false, true, () -> equip(Wardrobe.equipped(slot)))) hoveredCatalogKey = "takeoff";
			noteW = w - bw - 8;
		}
		g.text(font, Ui.ellipsize(font, "Others see these once Stellar servers launch.", noteW), x, footY + 4, Theme.TEXT_FAINT, false);
		return hoveredCard;
	}

	private void drawCard(GuiGraphicsExtractor g, Cosmetic c, int kx, int ky, int cardW, float appear, float lift, boolean hover, long now) {
		boolean on = Wardrobe.isEquipped(c);
		int rarity = c.rarity.color();
		float a = appear;
		// The equip pop: the card swells a touch and flashes in its rarity color.
		float pop = 0;
		if (c == poppedCard && Ui.animations()) {
			float t = (now - poppedAt) / 300f;
			if (t < 1) pop = (float) Math.sin(Math.PI * t);
		}
		boolean scaled = pop > 0.01f;
		if (scaled) {
			float s = 1 + 0.035f * pop;
			g.pose().pushMatrix();
			g.pose().translate(kx + cardW / 2f, ky + CARD_H / 2f);
			g.pose().scale(s, s);
			g.pose().translate(-(kx + cardW / 2f), -(ky + CARD_H / 2f));
		}
		// Shadow under a lifted card.
		if (lift > 0.02f) Theme.rounded(g, kx + 1, ky + 3, cardW - 2, CARD_H, 2, Theme.withAlpha(0xFF000000, Math.round(0x50 * lift * a)));
		int bg = on ? Theme.mix(0xE0161624, Theme.withAlpha(rarity, 0xE0), 0.16f) : Theme.mix(0xE0161624, 0xF0222238, lift);
		Theme.rounded(g, kx, ky, cardW, CARD_H, 2, fade(bg, a));
		g.fillGradient(kx, ky, kx + 2, ky + CARD_H, fade(rarity, a), fade(Theme.withAlpha(rarity, 0x40), a));
		if (on) {
			g.outline(kx, ky, cardW, CARD_H, fade(Theme.withAlpha(rarity, 0xB0), a));
			// A slow sheen sweeps across what you're wearing.
			if (Ui.animations()) {
				float t = (now % 3200) / 3200f * 1.6f - 0.3f;
				int sx = kx + Math.round(t * cardW);
				g.enableScissor(kx + 1, ky + 1, kx + cardW - 1, ky + CARD_H - 1);
				for (int i = 0; i < 10; i++) {
					int alpha = Math.round(0x16 * (1 - Math.abs(i - 5) / 5f) * a);
					g.fill(sx + i, ky, sx + i + 1, ky + CARD_H, Theme.withAlpha(0xFFFFFFFF, alpha));
				}
				g.disableScissor();
			}
		} else if (lift > 0.02f) {
			g.outline(kx, ky, cardW, CARD_H, fade(Theme.withAlpha(rarity, Math.round(0x70 * lift)), a));
		}
		if (pop > 0) Theme.rounded(g, kx, ky, cardW, CARD_H, 2, Theme.withAlpha(rarity, Math.round(0x50 * pop)));

		// Picture capes show their art on the card.
		int tx = kx + 9;
		if (c.art != null) {
			int artColor = Theme.withAlpha(0xFFFFFF, Math.round(255 * a));
			g.blit(RenderPipelines.GUI_TEXTURED, c.artTexture(), kx + 7, ky + 4, 0, 0, 24, 38, 160, 256, 160, 256, artColor);
			if (lift > 0.02f) g.outline(kx + 6, ky + 3, 26, 40, Theme.withAlpha(rarity, Math.round(0x80 * lift * a)));
			tx = kx + 37;
		}
		if (a > 0.08f) {
			g.text(font, Ui.ellipsize(font, c.displayName, cardW - 70 - (tx - kx - 9)), tx, ky + 6, fade(Theme.TEXT, a), false);
			g.text(font, c.rarity.displayName, tx, ky + 17, fade(rarity, a), false);
			g.text(font, Ui.ellipsize(font, c.description, cardW - 16 - (tx - kx - 9)), tx, ky + 31, fade(Theme.TEXT_FAINT, a), false);
			String action = on ? "✓ Equipped" : hover ? "Equip" : "";
			if (!action.isEmpty()) {
				int aw = font.width(action) + 10;
				Theme.rounded(g, kx + cardW - aw - 6, ky + 5, aw, 13, 2, fade(on ? Theme.withAlpha(rarity, 0x55) : Theme.withAlpha(Theme.PRIMARY, 0x99), a));
				g.centeredText(font, action, kx + cardW - aw / 2 - 6, ky + 8, fade(Theme.TEXT, a));
			}
		}
		if (scaled) g.pose().popMatrix();
	}

	/** Equips (or takes off) with the full moment: sound, flash and sparkles on the preview, a pop on the card. */
	private void equip(Cosmetic c) {
		if (c == null) return;
		Wardrobe.toggle(c);
		boolean on = Wardrobe.isEquipped(c);
		long now = System.currentTimeMillis();
		lastEquipped = c;
		lastEquippedAt = now;
		lastWasEquip = on;
		poppedCard = c;
		poppedAt = now;
		int tier = Math.max(0, c.rarity.ordinal() - Rarity.UNCOMMON.ordinal());
		if (on) {
			// The chime climbs with rarity; Epic and up get a bright second note on top.
			StellarSounds.play(StellarSounds.TOGGLE_ON, 0.95f + tier * 0.07f, 0.75f);
			if (c.rarity.ordinal() >= Rarity.EPIC.ordinal()) StellarSounds.play(StellarSounds.NOTIFY, 1.15f + tier * 0.06f, 0.3f);
			fx.burst(c.rarity.color(), true, 1f + tier * 0.25f);
			// Turn to show the cape on your back.
			if (!spin.dragging() && Math.abs(norm(spin.angle()) - 170) > 40) spin.glideTo(165);
		} else {
			StellarSounds.play(StellarSounds.TOGGLE_OFF, 0.9f, 0.6f);
			fx.burst(0xFF71717A, false, 1f);
		}
		ClickFx.spawnAtMouse();
	}

	private void resetList() {
		scroll = scrollTarget = 0;
		listShownAt = System.currentTimeMillis();
	}

	// ---- widgets ----

	/**
	 * A row of tabs with a highlight that glides to the selected one; returns the tab edges (n + 1 x positions)
	 * for hit testing. colors may be null; otherwise each tab gets a dot in its color. When the full labels
	 * don't fit, the tabs you haven't picked shrink to short names and the picked one opens out to its full name.
	 */
	private int[] tabs(GuiGraphicsExtractor g, int mx, int my, String key, int x, int y, int w, int h, List<String> labels, List<Integer> colors, int selected) {
		int dot = colors == null ? 0 : 6;
		List<String> shown = fitLabels(labels, selected, w, dot);
		int[] target = tabEdges(x, w, shown, dot);
		int[] edges = new int[target.length];
		for (int i = 0; i < target.length; i++) edges[i] = Math.round(Ui.approach(key + ".e" + i + "." + labels.size(), (float) target[i], 180));
		edges[0] = x;
		edges[edges.length - 1] = target[target.length - 1];
		float ix = Ui.approach(key + ".x", (float) target[selected], 200);
		float iw = Ui.approach(key + ".w", (float) (target[selected + 1] - target[selected]), 200);
		Theme.rounded(g, x, y, w, h, 2, 0x0DFFFFFF);
		int selColor = colors == null ? Theme.PRIMARY : colors.get(selected);
		Theme.rounded(g, Math.round(ix), y, Math.round(iw) - 2, h, 2, Theme.withAlpha(Theme.mix(Theme.PRIMARY, selColor, 0.35f), 0x55));
		g.fill(Math.round(ix) + 3, y + h - 1, Math.round(ix + iw) - 5, y + h, Theme.withAlpha(selColor, 0xD0));
		for (int i = 0; i < labels.size(); i++) {
			int tx = edges[i];
			int tw = edges[i + 1] - edges[i] - 2;
			boolean hover = Ui.inside(mx, my, tx, y, tw, h);
			float hl = Ui.approach(key + ".hover." + i, hover && i != selected, 120);
			if (hl > 0.02f) Theme.rounded(g, tx, y, tw, h, 2, Theme.withAlpha(0xFFFFFFFF, Math.round(0x14 * hl)));
			boolean sel = i == selected;
			String label = shown.get(i);
			int room = tw - 4 - dot;
			if (font.width(label) > room) label = room < 6 ? "" : Ui.ellipsize(font, label, room);
			int textW = font.width(label);
			int start = tx + (tw - textW - dot + (label.isEmpty() ? 2 : 0)) / 2;
			if (colors != null) {
				int c = colors.get(i);
				g.fill(start, y + h / 2 - 2, start + 3, y + h / 2 + 1, sel || hover ? c : Theme.withAlpha(c, 0x90));
			}
			if (!label.isEmpty()) g.text(font, label, start + dot, y + (h - 8) / 2, sel || hover ? Theme.TEXT : Theme.TEXT_DIM, false);
		}
		return edges;
	}

	/** Full labels when they fit; otherwise short ones (first three letters) for every tab but the picked one. */
	private List<String> fitLabels(List<String> labels, int selected, int w, int dot) {
		int pad = 10 + dot;
		int total = 0;
		for (String l : labels) total += font.width(l) + pad;
		if (total <= w) return labels;
		List<String> out = new ArrayList<>();
		for (int i = 0; i < labels.size(); i++) {
			String l = labels.get(i);
			out.add(i == selected || l.length() <= 4 ? l : l.substring(0, 3));
		}
		return out;
	}

	/** Tab edges, each tab as wide as its label plus padding, stretched to fill the row. */
	private int[] tabEdges(int x, int w, List<String> labels, int dot) {
		int n = labels.size();
		int[] want = new int[n];
		int total = 0;
		for (int i = 0; i < n; i++) {
			want[i] = font.width(labels.get(i)) + 10 + dot;
			total += want[i];
		}
		int[] edges = new int[n + 1];
		edges[0] = x;
		float k = w / (float) Math.max(1, total);
		float acc = x;
		for (int i = 0; i < n; i++) {
			acc += want[i] * k;
			edges[i + 1] = i == n - 1 ? x + w + 2 : Math.round(acc);
		}
		return edges;
	}

	/** Draws a button; returns whether the pointer is on it. */
	private boolean button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, String label, boolean primary, Runnable action) {
		return button(g, mx, my, x, y, w, h, label, primary, false, action);
	}

	private boolean button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, String label, boolean primary, boolean quiet, Runnable action) {
		boolean hover = Ui.inside(mx, my, x, y, w, h);
		float hl = Ui.approach("wardrobe.btn." + label, hover, 120);
		int color = primary ? Theme.mix(Theme.PRIMARY, Theme.PRIMARY_HOVER, hl) : Theme.mix(0x1AFFFFFF, 0x33FFFFFF, hl);
		Theme.rounded(g, x, y, w, h, 2, color);
		g.centeredText(font, label, x + w / 2, y + (h - 8) / 2, primary ? Theme.TEXT : Theme.mix(Theme.TEXT_DIM, Theme.TEXT, hl));
		hits.add(new Hit(x, y, w, h, action, quiet));
		return hover;
	}

	/** Multiplies a color's alpha by a (0..1). */
	private static int fade(int color, float a) {
		return Theme.withAlpha(color, Math.round((color >>> 24) * Math.max(0, Math.min(1, a))));
	}

	private static float norm(float degrees) {
		float d = degrees % 360;
		return d < 0 ? d + 360 : d;
	}

	// ---- input ----

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit hit = hits.get(i);
			if (Ui.inside(event.x(), event.y(), hit.x(), hit.y(), hit.w(), hit.h())) {
				hit.action().run();
				if (!hit.quiet()) Ui.click();
				return true;
			}
		}
		if (Ui.inside(event.x(), event.y(), previewX, previewY, PREVIEW_W, previewH)) {
			dragging = true;
			spin.startDrag();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging) {
			spin.drag(dx);
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging) spin.release();
		dragging = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		double before = scrollTarget;
		scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget - scrollY * 24));
		if (scrollTarget != before) scrollMovedAt = System.currentTimeMillis();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		// Arrow keys turn the preview an eighth at a time.
		if (event.key() == InputConstants.KEY_LEFT || event.key() == InputConstants.KEY_RIGHT) {
			float step = event.key() == InputConstants.KEY_LEFT ? 45 : -45;
			spin.glideTo(Math.round((spin.angle() + step) / 45f) * 45f);
			return true;
		}
		return super.keyPressed(event);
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
