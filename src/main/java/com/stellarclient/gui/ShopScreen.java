package com.stellarclient.gui;

import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.PreviewAvatar;
import com.stellarclient.cosmetics.Stardust;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.gui.wardrobe.SpinController;
import com.stellarclient.gui.wardrobe.StoreUi;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.social.SocialClient;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.ScrollPanel;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.AvatarView;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.Dropdown;
import com.stellarclient.ui.widgets.FilterTabs;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Modal;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.Toggle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * The Stellar Store, Feather style: every cosmetic for sale by category, with the Winter Festival collection
 * featured. On the left your player tries on the item you pick (drag to spin, auras play around it), with
 * its name, rarity and one accent button: Buy with Stardust (with a confirm dialog), or Equip / Take off once
 * it's yours. Double-click a card to do the same. Your Stardust and a link to the Wardrobe sit in the header.
 */
public class ShopScreen extends UiScreen {
	/** The store's tabs: the featured collection, then one per slot. */
	private enum Tab {
		FEATURED("Winter", null),
		CAPES("Capes", Cosmetic.Slot.CAPE),
		HATS("Hats", Cosmetic.Slot.HAT),
		BACK("Back", Cosmetic.Slot.BACK),
		PETS("Pets", Cosmetic.Slot.PET),
		AURAS("Auras", Cosmetic.Slot.AURA),
		SHIELDS("Shields", Cosmetic.Slot.SHIELD),
		SWORDS("Swords", Cosmetic.Slot.SWORD),
		AXES("Axes", Cosmetic.Slot.AXE),
		PICKAXES("Pickaxes", Cosmetic.Slot.PICKAXE),
		MACES("Maces", Cosmetic.Slot.MACE),
		ELYTRA("Elytra", Cosmetic.Slot.ELYTRA),
		TRIMS("Trims", Cosmetic.Slot.TRIM),
		SKIES("Skies", Cosmetic.Slot.SKY),
		EMOTES("Emotes", Cosmetic.Slot.EMOTE);

		final String label;
		final Cosmetic.Slot slot;

		Tab(String label, Cosmetic.Slot slot) {
			this.label = label;
			this.slot = slot;
		}

		static Tab byLabel(String label) {
			for (Tab t : values()) if (t.label.equals(label)) return t;
			return FEATURED;
		}
	}

	private static final float GAP = 6;

	private final Screen parent;
	private Tab tab = Tab.FEATURED;
	private Cosmetic selected;
	private boolean hideOwned;
	private Modal buyDialog;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("STELLAR STORE", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final TextBlock subtitle = root.tree.add(new TextBlock("", TextRole.SMALL, Tokens.TEXT_LABEL));
	private final StoreUi.WalletChip wallet = root.tree.add(new StoreUi.WalletChip());
	private final Button wardrobe = root.tree.add(Button.secondary("Wardrobe", () -> minecraft.gui.setScreen(new WardrobeScreen(this))).icon(Icons.COSMETICS));
	private final Node divider = root.tree.add(new Divider());
	private final FilterTabs tabs;
	private final Dropdown tabPicker;
	private final TextBlock hideLabel = root.tree.add(new TextBlock("Hide owned", TextRole.LABEL, Tokens.TEXT_LABEL));
	private final Toggle hide = root.tree.add(new Toggle(() -> hideOwned, on -> {
		hideOwned = on;
		rebuild(true);
	}));
	private final ScrollPanel grid = root.tree.add(new ScrollPanel());
	private Banner banner;
	private final List<Card> cards = new ArrayList<>();
	private final TextBlock empty = root.tree.add(new TextBlock("", TextRole.BODY, Tokens.TEXT_FAINT));
	private final Stage stage = root.tree.add(new Stage());
	private final AvatarView avatar;
	private final Details details = root.tree.add(new Details());
	private final Button action = root.tree.add(Button.primary("Pick something", this::act));

	public ShopScreen(Screen parent) {
		super(Component.literal("Stellar Store"));
		this.parent = parent;
		List<String> names = Arrays.stream(Tab.values()).map(t -> t.label).toList();
		tabs = root.tree.add(new FilterTabs(names, () -> tab.label, n -> pickTab(Tab.byLabel(n))));
		tabs.icon(Tab.FEATURED.label, "tree-evergreen");
		tabPicker = root.tree.add(new Dropdown(names, () -> tab.label, n -> pickTab(Tab.byLabel(n))));
		wardrobe.tooltip("Wear what you own");
		grid.edgeFade = Tokens.PANEL;
		avatar = stage.add(new AvatarView().draggable().tryOn(() -> selected));
		avatar.glow = false;
		avatar.modelScale = 0.8f;
		avatar.spinner().set(200);
		rebuild(true);
	}

	// ------------------------------------------------------------------ test and link hooks

	/** Opens on a slot's tab with an item selected (tests and links). */
	public ShopScreen open(Cosmetic c) {
		if (c != null) {
			for (Tab t : Tab.values()) if (t.slot == c.slot) tab = t;
			rebuild(false);
			select(c, true);
		}
		return this;
	}

	public ShopScreen featured() {
		tab = Tab.FEATURED;
		rebuild(false);
		return this;
	}

	public ShopScreen spin(float degrees) {
		avatar.spinner().set(degrees);
		return this;
	}

	/** For tests: the tab, what's selected and whether the buy dialog is open. */
	public String state() {
		boolean buying = buyDialog != null && !buyDialog.closing() && root.hasOverlay();
		return tab.name() + " " + (selected == null ? "none" : selected.name()) + " " + buying;
	}

	/** For tests: press Buy on the selected item (opens the confirm dialog). */
	public void pressBuy() {
		if (selected != null && !Stardust.owns(selected)) buyDialog = StoreUi.confirmBuy(root, selected, null);
	}

	// ------------------------------------------------------------------ data

	private void pickTab(Tab t) {
		if (t == tab) return;
		tab = t;
		rebuild(true);
	}

	private List<Cosmetic> items() {
		List<Cosmetic> list = new ArrayList<>(Arrays.stream(Cosmetic.values())
			.filter(c -> tab == Tab.FEATURED ? c.festive : c.slot == tab.slot)
			.filter(c -> !hideOwned || !Stardust.owns(c) || Stardust.price(c) == 0 && c.earned == null)
			.toList());
		if (tab == Tab.FEATURED) list.sort(Comparator.comparingInt((Cosmetic c) -> c.slot.ordinal()).thenComparing(c -> -c.rarity.ordinal()));
		else list.sort(Comparator.comparing((Cosmetic c) -> !c.festive).thenComparing(c -> -c.rarity.ordinal()));
		return list;
	}

	private void rebuild(boolean animate) {
		grid.clearChildren();
		cards.clear();
		banner = tab == Tab.FEATURED ? grid.add(new Banner()) : null;
		if (banner != null && animate) banner.enter(0);
		List<Cosmetic> list = items();
		for (int i = 0; i < list.size(); i++) {
			Card k = grid.add(new Card(list.get(i)));
			if (animate) k.enter(Math.min((i + 1) * Tokens.STAGGER_MS, Tokens.STAGGER_MAX_MS));
			cards.add(k);
		}
		grid.scrollTo(0, true);
		empty.setText(hideOwned ? "You own everything here!" : "Nothing here yet.");
		long count = tab == Tab.FEATURED ? Arrays.stream(Cosmetic.values()).filter(c -> c.festive).count()
			: Arrays.stream(Cosmetic.values()).filter(c -> c.slot == tab.slot).count();
		subtitle.setText(count + (tab == Tab.FEATURED ? " holiday items" : (tab == Tab.BACK ? " back items" : tab == Tab.SHIELDS ? " shield skins" : tab.slot == Cosmetic.Slot.ELYTRA || com.stellarclient.cosmetics.items.ItemSkins.isItemSlot(tab.slot) ? " " + StoreUi.singular(tab.slot).toLowerCase(Locale.ROOT) + "s" : tab == Tab.TRIMS ? " armor trims" : " " + tab.label.toLowerCase(Locale.ROOT))));
		if (width > 0) layout(width, height);
	}

	private void select(Cosmetic c, boolean instant) {
		selected = c;
		com.stellarclient.cosmetics.PreviewAvatar.focus(c == null ? null : c.slot);
		if (c == null) return;
		// Show the side it's worn on.
		float want = switch (c.slot) {
			case CAPE, BACK -> 160;
			case PET -> 330;
			case HAT, AURA, TRIM, EMOTE -> 20;
			case SHIELD -> 35;
			case SWORD, AXE, PICKAXE, MACE -> 290;
			case ELYTRA -> 160;
			case SKY -> 20;
		};
		SpinController s = avatar.spinner();
		if (instant) s.set(want);
		else if (!s.dragging()) s.glideTo(want);
	}

	/** The accent button: buy, or equip / take off once it's yours. */
	private void act() {
		Cosmetic c = selected;
		if (c == null) return;
		if (Stardust.owns(c)) {
			toggleWorn(c);
		} else if (StoreUi.cantBuy(c) != null) {
			Stardust.buy(c); // a toast explains why not
			Sfx.error();
		} else {
			buyDialog = StoreUi.confirmBuy(root, c, null);
		}
	}

	private void toggleWorn(Cosmetic c) {
		boolean emote = c.slot == Cosmetic.Slot.EMOTE;
		if (emote && !Wardrobe.isEquipped(c) && com.stellarclient.emotes.EmoteWheel.full()) {
			com.stellarclient.social.Notifications.toast("Your emote wheel is full", "Take one off in the Wardrobe first.", Theme.BAD);
			Sfx.error();
			return;
		}
		Wardrobe.toggle(c);
		SocialClient.syncCosmetics();
		if (Wardrobe.isEquipped(c)) {
			if (!emote && !Modules.COSMETICS.enabled) Modules.COSMETICS.setEnabled(true);
			Sfx.success();
		} else {
			Sfx.toggle(false);
		}
		com.stellarclient.config.StellarConfig.save();
	}

	private void updateAction() {
		Cosmetic c = selected;
		action.icon(null);
		if (c == null) {
			action.setText("Pick something to try on");
			action.enabled = false;
			return;
		}
		action.enabled = true;
		if (Stardust.owns(c)) {
			boolean on = Wardrobe.isEquipped(c);
			if (c.slot == Cosmetic.Slot.EMOTE) action.setText(on ? "Take off wheel" : Stardust.price(c) == 0 ? "Free  ·  Add to wheel" : "Add to wheel");
			else action.setText(on ? "Take off" : Stardust.price(c) == 0 && c.earned == null ? "Free  ·  Equip" : "Equip");
			if (on) action.icon(Icons.CHECK);
			return;
		}
		if (c.earned != null) {
			// No price: pressing it says how it's earned.
			action.icon(Icons.LOCK);
			action.setText(StoreUi.EARNED_ONLY);
			return;
		}
		action.icon(Icons.SPARKLE);
		String why = StoreUi.cantBuy(c);
		int price = Stardust.price(c);
		action.setText(why == null ? "Buy for " + StoreUi.amount(price) : StoreUi.amount(price) + "  ·  " + why);
	}

	// ------------------------------------------------------------------ layout

	@Override
	protected void layout(int w, int h) {
		float pw = Math.min(w - 20, 640);
		float ph = Math.min(h - 16, 360);
		panel.bounds(Math.round((w - pw) / 2f), Math.round((h - ph) / 2f), pw, ph);
		float pad = Tokens.PAD_PANEL;
		float px = panel.x + pad;
		float inner = pw - pad * 2;
		float hy = panel.y + 9;

		back.bounds(px, hy, Tokens.H_CONTROL, Tokens.H_CONTROL);
		title.bounds(back.right() + 8, hy + (Tokens.H_CONTROL - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		float ww = wardrobe.prefWidth();
		wardrobe.bounds(panel.right() - pad - ww, hy, ww, Tokens.H_CONTROL);
		float cw = wallet.prefWidth();
		wallet.bounds(wardrobe.x - 6 - cw, hy + 2, cw, Tokens.H_CONTROL - 4);
		float subX = title.right() + 8;
		float subW = wallet.x - 10 - subX;
		subtitle.visible = subW > 40;
		subtitle.bounds(subX, hy + (Tokens.H_CONTROL - TextRole.SMALL.lineHeight()) / 2f + 1, Math.max(0, subW), TextRole.SMALL.lineHeight());
		divider.bounds(panel.x, hy + Tokens.H_CONTROL + 8, pw, 1);

		float top = divider.y + 9;
		float bottom = panel.bottom() - pad;

		// Left: the try-on stage, the item's details and the action button.
		float lw = Math.max(112, Math.min(190, Math.round(inner * 0.32f)));
		action.bounds(px, bottom - Tokens.H_CONTROL, lw, Tokens.H_CONTROL);
		float colH = bottom - top;
		details.roomy = colH >= 210;
		float dh = details.prefHeight(lw);
		details.bounds(px, action.y - 6 - dh, lw, dh);
		stage.bounds(px, top, lw, details.y - 6 - top);

		// Right: the category tabs (a dropdown when they don't fit) and Hide owned, then the cards.
		float gx = px + lw + 12;
		float gw = panel.right() - pad - gx;
		float toggleW = Tokens.TOGGLE_W;
		float hlw = hideLabel.prefWidth();
		hide.bounds(gx + gw - toggleW, top, toggleW, Tokens.H_CONTROL);
		hideLabel.bounds(hide.x - 6 - hlw, top + (Tokens.H_CONTROL - TextRole.LABEL.lineHeight()) / 2f, hlw, TextRole.LABEL.lineHeight());
		float tabsRoom = hideLabel.x - 10 - gx;
		boolean fits = tabs.prefWidth() <= tabsRoom;
		tabs.visible = fits;
		tabPicker.visible = !fits;
		tabs.bounds(gx, top, Math.min(tabs.prefWidth(), tabsRoom), Tokens.H_CONTROL);
		tabPicker.bounds(gx, top, Math.min(tabPicker.prefWidth() + 4, tabsRoom), Tokens.H_CONTROL);
		float gridTop = top + Tokens.H_CONTROL + 8;
		grid.bounds(gx, gridTop, gw + 9, bottom - gridTop);
		layoutCards(gw);
		empty.bounds(gx + (gw - empty.prefWidth()) / 2f, gridTop + (banner != null ? 70 : 24), empty.prefWidth(), TextRole.BODY.lineHeight());
	}

	private void layoutCards(float gw) {
		float y0 = grid.y + 1;
		if (banner != null) {
			banner.bounds(grid.x, y0, gw, Banner.H);
			y0 += Banner.H + GAP;
		}
		int cols = Math.max(2, (int) ((gw + GAP) / (58 + GAP)));
		float tw = (gw - GAP * (cols - 1)) / cols;
		float th = Card.heightFor(tw);
		for (int i = 0; i < cards.size(); i++) {
			int col = i % cols;
			int row = i / cols;
			cards.get(i).bounds(grid.x + col * (tw + GAP), y0 + row * (th + GAP), tw, th);
		}
		grid.fitContent();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		updateAction();
		empty.visible = cards.isEmpty();
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	@Override
	public void onClose() {
		Sfx.close();
		PreviewAvatar.tryOn(null);
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void removed() {
		PreviewAvatar.tryOn(null);
		PreviewAvatar.focus(null);
		super.removed();
	}

	// ------------------------------------------------------------------ nodes

	/** A hairline across the panel under the header. */
	private static final class Divider extends Node {
		@Override
		protected void draw(Ctx c) {
			Paint.hline(c.g, x, y, w, 1, Tokens.HAIRLINE);
		}
	}

	/** The Winter Festival banner on the Featured tab: deep red to pine green, falling snow, a string of lights. */
	private static final class Banner extends Node {
		static final float H = 44;
		private static final int[] BULBS = {0xFFE0283A, 0xFFFFD45A, 0xFF2ACB55, 0xFF4FA8FF};

		@Override
		protected void draw(Ctx c) {
			GuiGraphicsExtractor g = c.g;
			float r = Tokens.R_PANEL;
			Paint.gradientH(g, x, y, w, h, r, 0xFF6E1020, 0xFF123F26);
			Paint.outline(g, x, y, w, h, r, 1, 0x30FFFFFF);
			double t = Tokens.motion() ? c.time : 0;
			// Falling snow.
			for (int i = 0; i < 30; i++) {
				float sx = (float) ((i * 97.3 + Math.sin(i * 1.7 + t / 1.4) * 6) % (w - 6));
				float sy = (float) ((i * 37.1 + t * 1000 / (55.0 + i % 5 * 12)) % (h - 4));
				int a = 0x50 + (i % 4) * 0x22;
				float s = i % 3 == 0 ? 1.5f : 1f;
				Paint.rect(g, x + 3 + sx, y + 2 + sy, s, s, a << 24 | 0xFFFFFF);
			}
			// A string of lights along the top.
			int i = 0;
			for (float bx = x + 8; bx < x + w - 6; bx += 14, i++) {
				float by = y + 3 + (float) Math.sin(i * 0.9) * 1.5f;
				boolean lit = ((long) (t / 0.4) + i) % 3 != 0;
				int col = BULBS[i % BULBS.length];
				if (lit) Paint.glow(g, bx + 1.5f, by + 2, 4, 4, Theme.withAlpha(col, 0x60));
				Paint.rect(g, bx, by, 3, 4, 1, lit ? col : Theme.mix(col, 0xFF000000, 0.5f));
			}
			Text.drawTracked(g, TextRole.CAPTION, "FEATURED", x + 10, y + 15, 1.2f, 0xFFFDE7B0);
			Text.drawMid(g, TextRole.TITLE, "Winter Festival", x + 10, y + 26, 0xFFFFFFFF);
			long festive = Arrays.stream(Cosmetic.values()).filter(cc -> cc.festive).count();
			Text.drawEllipsized(g, TextRole.SMALL, festive + " holiday cosmetics: capes, hats, pets, wings and auras", x + 10, y + 37, w - 20,
				0xFFF5E6C8);
		}
	}

	/** One item: its picture, name and price (or Owned / Equipped). Picked = accent outline. */
	private final class Card extends Node {
		final Cosmetic item;
		private long lastClick;

		Card(Cosmetic item) {
			this.item = item;
		}

		@Override
		public String tooltip() {
			return StoreUi.describe(item);
		}

		static float heightFor(float w) {
			return 4 + (w - 8) + 4 + TextRole.LABEL.lineHeight() + TextRole.CAPTION.lineHeight() + 4;
		}

		@Override
		public boolean interactive() {
			return true;
		}

		@Override
		public boolean focusable() {
			return true;
		}

		@Override
		public boolean mouseDown(float lx, float ly, int button) {
			return button == 0;
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			if (!inside) return;
			long now = System.currentTimeMillis();
			if (now - lastClick < 320) {
				lastClick = 0;
				select(item, false);
				act(); // double-click: buy (with the confirm) or equip
				return;
			}
			lastClick = now;
			Sfx.click();
			select(selected == item ? null : item, false);
		}

		@Override
		public void activate() {
			if (selected == item) act();
			else select(item, false);
		}

		@Override
		protected void draw(Ctx c) {
			boolean sel = selected == item;
			boolean owns = Stardust.owns(item);
			boolean on = Wardrobe.isEquipped(item);
			float hv = hoverAmount();
			float r = Tokens.R_PANEL;
			float ty = y - hv * 1.5f;
			int rc = item.rarity.color();
			if (hv > 0.02f) Paint.shadow(c.g, x, ty, w, h, r, 8, 3, Theme.withAlpha(0xFF000000, Math.round(0x55 * hv)));
			Paint.rect(c.g, x, ty, w, h, r, Theme.mix(Tokens.SURFACE, Tokens.CARD_HOVER, Math.max(hv, sel ? 0.6f : 0)));
			if (sel) Paint.outline(c.g, x, ty, w, h, r, 1.5f, Tokens.accent());
			else Paint.outline(c.g, x, ty, w, h, r, 1, hv > 0.02f ? Tokens.CARD_OUTLINE_HOVER : Tokens.CARD_OUTLINE);

			float ax = x + 4;
			float aw = w - 8;
			float ay = ty + 4;
			Paint.rect(c.g, ax, ay, aw, aw, Tokens.R_CONTROL, 0xFF0C0E11);
			StoreUi.art(c.g, item, ax, ay, aw, aw, Tokens.R_CONTROL);
			if (item.festive) {
				Paint.circle(c.g, ax + 6, ay + 6, 5, 0xC0101216);
				Icons.drawCentered(c.g, "tree-evergreen", Icons.Weight.FILL, ax + 6, ay + 6, 6, 0xFF6EE7A0);
			}
			if (on) {
				Paint.circle(c.g, ax + aw - 6, ay + 6, 5, Tokens.ENABLED_TEXT);
				Icons.drawCentered(c.g, Icons.CHECK, Icons.Weight.BOLD, ax + aw - 6, ay + 6, 6, 0xFFFFFFFF);
			}
			// A rarity line under the picture.
			Paint.rect(c.g, ax + 2, ay + aw - 1.5f, aw - 4, 1.5f, 0.75f, Theme.withAlpha(rc, sel || hv > 0.02f ? 0xFF : 0xB0));

			float nameY = ay + aw + 4;
			Text.drawEllipsized(c.g, TextRole.LABEL, item.displayName, x + 5, nameY + TextRole.LABEL.lineHeight() / 2f, w - 10, Tokens.TEXT_BODY);
			float ry = nameY + TextRole.LABEL.lineHeight() + TextRole.CAPTION.lineHeight() / 2f;
			int price = Stardust.price(item);
			if (owns) {
				String tag = on ? (item.slot == Cosmetic.Slot.EMOTE ? "On wheel" : "Equipped") : item.earned != null ? "Earned" : price == 0 ? "Free" : "Owned";
				Text.drawMid(c.g, TextRole.CAPTION, tag, x + 5, ry, on ? Tokens.ENABLED_TEXT : Tokens.TEXT_MUTED);
			} else if (item.earned != null) {
				// No price: a lock and "Earned" (the details and the hover text say how).
				Icons.drawCentered(c.g, Icons.LOCK, Icons.Weight.FILL, x + 5 + 3, ry, 6, StoreUi.STARDUST_DIM);
				Text.drawMid(c.g, TextRole.CAPTION, "Earned", x + 5 + 8, ry, StoreUi.STARDUST_DIM);
			} else {
				boolean afford = Stardust.balance() >= price;
				StoreUi.price(c.g, TextRole.CAPTION, price, x + 5, ry, afford ? StoreUi.STARDUST : StoreUi.STARDUST_DIM);
			}
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, ty - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.accent());
		}
	}

	/** The dark stage the avatar tries things on: a soft light in the item's rarity colour. */
	private final class Stage extends Node {
		private int light;

		@Override
		protected void layout() {
			if (avatar != null) {
				float feet = y + h - 12;
				float f = avatar.feetFraction();
				float ah = Math.min((feet - y - 2) / f, w * 2.2f);
				avatar.bounds(Math.round(x + 2), Math.round(feet - ah * f), Math.round(w - 4), Math.round(ah));
			}
		}

		@Override
		protected void draw(Ctx c) {
			int target = selected != null ? selected.rarity.color() : Tokens.accent();
			light = light == 0 || !Tokens.motion() ? target : Theme.mix(light, target, 1f - (float) Math.exp(-c.dt / 160f));
			float r = Tokens.R_PANEL;
			boolean sky = StoreUi.skyStage(c.g, selected, x, y, w, h, r);
			if (!sky) Paint.gradientV(c.g, x, y, w, h, r, Tokens.SURFACE, Theme.mix(Tokens.SURFACE, light, 0.14f));
			Paint.outline(c.g, x, y, w, h, r, 1, isHovered() || avatar.isHovered() ? Theme.withAlpha(light, 0x50) : Tokens.CARD_OUTLINE);
			for (int i = 0; i < (sky ? 0 : 12); i++) {
				int seed = 11 + i * 41;
				float sx = x + 6 + (seed * 53 % 997) / 997f * (w - 12);
				float sy = y + 6 + (seed * 71 % 991) / 991f * (h * 0.6f);
				float tw = Tokens.motion() ? 0.5f + 0.5f * (float) Math.sin(c.time * 1.4 + seed) : 0.7f;
				Paint.rect(c.g, Math.round(sx), Math.round(sy), 1, 1, Theme.withAlpha(i % 3 == 0 ? light : 0xFFFFFFFF, Math.round(25 + 60 * tw)));
			}
			float footY = avatar.y + avatar.h * avatar.feetFraction();
			Paint.glow(c.g, x + w / 2f, footY, w * 0.42f, 7, Theme.withAlpha(light, 0x60));
			Paint.glow(c.g, x + w / 2f, y + h * 0.45f, w * 0.5f, h * 0.4f, Theme.withAlpha(light, 0x18));
		}

		@Override
		protected void drawOver(Ctx c) {
			if (selected != null || avatar.spinner().touched()) return;
			String text = "Drag to spin";
			float tw = Text.width(TextRole.CAPTION, text) + 12;
			float cy = y + 5;
			Paint.pill(c.g, x + (w - tw) / 2f, cy, tw, 11, Theme.withAlpha(Tokens.CHIP, 0xE0));
			Text.drawCentered(c.g, TextRole.CAPTION, text, x + w / 2f, cy + 5.5f, Tokens.TEXT_FAINT);
		}
	}

	/** Under the stage: the picked item's name, rarity and slot, and (when there's room) its description. */
	private final class Details extends Node {
		boolean roomy;
		private String wrappedFor;
		private List<FormattedCharSequence> lines = List.of();

		float prefHeight(float width) {
			float base = 8 + TextRole.STRONG.lineHeight() + TextRole.CAPTION.lineHeight() + 6;
			return roomy ? base + 2 * TextRole.CAPTION.lineHeight() + 2 : base;
		}

		@Override
		protected void draw(Ctx c) {
			float r = Tokens.R_PANEL;
			Paint.rect(c.g, x, y, w, h, r, Tokens.SURFACE);
			Paint.outline(c.g, x, y, w, h, r, 1, Tokens.CARD_OUTLINE);
			float tx = x + 8;
			float iw = w - 16;
			if (selected == null) {
				Text.drawCentered(c.g, TextRole.SMALL, "Pick a card to try it on", x + w / 2f, y + h / 2f - 4, Tokens.TEXT_LABEL);
				Text.drawCentered(c.g, TextRole.CAPTION, SocialClient.online() ? "Earn Stardust by playing" : "Stellar Social is offline", x + w / 2f,
					y + h / 2f + 6, Tokens.TEXT_FAINT);
				return;
			}
			Cosmetic it = selected;
			int rc = it.rarity.color();
			Paint.rect(c.g, x, y + 4, 2, h - 8, 1, rc);
			float ny = y + 4 + TextRole.STRONG.lineHeight() / 2f + 1;
			Text.drawEllipsized(c.g, TextRole.STRONG, it.displayName, tx, ny, iw, Tokens.TEXT);
			String sub = it.rarity.displayName + "  ·  " + StoreUi.singular(it.slot) + (it.festive ? "  ·  Winter" : "") + (it.earned != null ? "  ·  Earned" : "");
			float sy = ny + TextRole.STRONG.lineHeight() / 2f + TextRole.CAPTION.lineHeight() / 2f + 1;
			Text.drawEllipsized(c.g, TextRole.CAPTION, sub, tx, sy, iw, Theme.mix(rc, Tokens.TEXT_BODY, 0.25f));
			if (roomy) {
				// An earned item says how it's earned here (its description is the card's hover text).
				String text = it.earned != null ? Stardust.earnedLine(it) + "." : it.description;
				String key = it.name() + "@" + iw + text.length();
				if (!key.equals(wrappedFor)) {
					wrappedFor = key;
					lines = Text.wrap(TextRole.CAPTION, text, iw);
				}
				Text.drawWrapped(c.g, TextRole.CAPTION, lines.subList(0, Math.min(2, lines.size())), tx,
					sy + TextRole.CAPTION.lineHeight() / 2f + 3, Tokens.TEXT_MUTED);
			}
		}
	}
}
