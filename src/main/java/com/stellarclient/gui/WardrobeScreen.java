package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.Rarity;
import com.stellarclient.cosmetics.Stardust;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.cosmetics.trim.ArmorTrims;
import com.stellarclient.cosmetics.trim.TrimColor;
import com.stellarclient.emotes.EmoteWheel;
import com.stellarclient.gui.wardrobe.EquipFx;
import com.stellarclient.gui.wardrobe.SpinController;
import com.stellarclient.gui.wardrobe.StoreUi;
import com.stellarclient.social.SocialClient;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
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
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.SearchField;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.TextField;
import com.stellarclient.ui.widgets.Toggle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/**
 * The Stellar Wardrobe, Feather style: slot tabs (capes, 3D hats, back items, pets, auras), a rarity filter
 * and search over a grid of tiles on the left (the equipped one outlined green, ones you don't own yet show
 * their Stardust price), and "YOUR PLAYER" on the right: your avatar on a stage you can drag to spin (it
 * keeps turning when you let go), with one accent button that equips what you're previewing, or buys it
 * when it isn't yours yet. Hover a tile to try it on; click it to keep previewing it; double-click to equip.
 * Your Stardust and a link to the Stellar Store sit in the header.
 */
public class WardrobeScreen extends UiScreen {
	/** How long a hovered tile waits before the preview tries it on, so sweeping past doesn't flicker. */
	private static final long TRY_ON_DELAY = 160;
	private static final String ALL = "All rarities";
	private static final float GAP = 6;
	/** Art box height over width on the tiles (the cape art is cropped to it). */
	private static final float ART = 1.0f;

	private final Screen parent;
	private Cosmetic.Slot slot = Cosmetic.Slot.CAPE;
	private String rarity = ALL;
	private String query = "";
	/** The tile you clicked: the preview keeps wearing it until you equip it or pick another. */
	private Cosmetic selected;
	private Cosmetic hoverCard;
	private long hoverSince;
	private boolean tryOnTurned;
	private Cosmetic popped;
	private long poppedAt;
	private Cosmetic lastEquipped;
	private boolean lastWasEquip;
	private long lastEquippedAt;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("WARDROBE", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final TextBlock subtitle = root.tree.add(new TextBlock("", TextRole.SMALL, Tokens.TEXT_LABEL));
	private final TextBlock showLabel = root.tree.add(new TextBlock("Show cosmetics", TextRole.LABEL, Tokens.TEXT_LABEL));
	private final Toggle show = root.tree.add(new Toggle(() -> Modules.COSMETICS.enabled, on -> {
		Modules.COSMETICS.setEnabled(on);
		StellarConfig.save();
	}));
	private final StoreUi.WalletChip wallet = root.tree.add(new StoreUi.WalletChip());
	private final Button store = root.tree.add(Button.secondary("Store", () -> minecraft.gui.setScreen(new ShopScreen(this))).icon(Icons.STORE));
	private final Node divider = root.tree.add(new Divider());
	private final FilterTabs slots;
	private final Dropdown rarityFilter;
	private final SearchField search = root.tree.add(new SearchField("Search capes"));
	private final ScrollPanel grid = root.tree.add(new ScrollPanel());
	private final List<Tile> tiles = new ArrayList<>();
	/** Armor trims come in a colour of your choice: one swatch per colour, shown on the Trims tab. */
	private final TextBlock colorLabel = root.tree.add(new TextBlock("Trim colour", TextRole.LABEL, Tokens.TEXT_LABEL));
	private final List<Swatch> swatches = new ArrayList<>();
	private final TextBlock empty = root.tree.add(new TextBlock("Nothing matches that search.", TextRole.BODY, Tokens.TEXT_FAINT));
	private final TextBlock note = root.tree.add(new TextBlock("", TextRole.CAPTION, Tokens.TEXT_FAINT));
	private final TextBlock playerLabel = root.tree.add(new TextBlock("YOUR PLAYER", TextRole.LABEL, Tokens.TEXT_LABEL).tracking(0.6f));
	private final Stage stage = root.tree.add(new Stage());
	private final AvatarView avatar;
	private final IconButton turn;
	private final Button equip = root.tree.add(Button.primary("Equip", this::commit));

	public WardrobeScreen(Screen parent) {
		super(Component.literal("Stellar Wardrobe"));
		this.parent = parent;
		List<String> slotNames = Arrays.stream(Cosmetic.Slot.values()).map(s -> s.displayName).toList();
		slots = root.tree.add(new FilterTabs(slotNames, () -> slot.displayName, name -> {
			for (Cosmetic.Slot s : Cosmetic.Slot.values()) if (s.displayName.equals(name) && s != slot) {
				slot = s;
				rarity = ALL;
				rebuild(true);
			}
		}));
		store.tooltip("Buy capes, hats, pets, auras, skins and emotes with Stardust");
		List<String> rarities = new ArrayList<>();
		rarities.add(ALL);
		for (Rarity r : Rarity.values()) if (Arrays.stream(Cosmetic.values()).anyMatch(c -> c.rarity == r)) rarities.add(r.displayName);
		rarityFilter = root.tree.add(new Dropdown(rarities, () -> rarity, r -> {
			if (!r.equals(rarity)) {
				rarity = r;
				rebuild(true);
			}
		}));
		search.onChange(s -> {
			query = s.trim().toLowerCase(Locale.ROOT);
			rebuild(true);
		});
		swatches.add(root.tree.add(new Swatch(null)));
		for (TrimColor color : TrimColor.values()) swatches.add(root.tree.add(new Swatch(color)));
		grid.edgeFade = Tokens.PANEL;
		avatar = stage.add(new AvatarView().draggable().tryOn(this::onShow));
		avatar.glow = false;
		avatar.modelScale = 0.82f; // room above and beside it for hats, wings and pets
		avatar.spinner().set(165);
		turn = stage.add(new IconButton("arrows-left-right", () -> {
			SpinController s = avatar.spinner();
			s.glideTo(Math.abs(norm(s.angle()) - 180) < 90 ? 0 : 180);
		}).style(IconButton.Style.GHOST).tooltip("Turn around"));
		rebuild(true);
	}

	/** Opens on the given slot; used by the game test. */
	public WardrobeScreen slot(Cosmetic.Slot slot) {
		this.slot = slot;
		rebuild(true);
		return this;
	}

	/** Sets the preview's angle in degrees (0 = facing you); used by the game test. */
	public WardrobeScreen spin(float degrees) {
		avatar.spinner().set(degrees);
		return this;
	}

	/** Puts a cosmetic on (or takes it off) exactly as the Equip button does for it; used by the game test. */
	public void equipForTest(Cosmetic c) {
		selected = c;
		equip(c);
	}

	/** Shows the given tile as previewed (clicked); used by the game test. */
	public void previewForTest(Cosmetic c) {
		selected = c;
	}

	/** Picks a rarity in the filter ("All rarities" for everything); used by the game test. */
	public void rarityForTest(String name) {
		rarity = name;
		rebuild(true);
	}

	/** The centre of a cosmetic's tile in GUI px, or null if it isn't shown; used by the game test. */
	public float[] tileCentre(Cosmetic c) {
		for (Tile t : tiles) if (t.item == c) return new float[] {t.x + t.w / 2f, t.y - grid.scrollY() + t.h / 2f};
		return null;
	}

	/** Types into the search field; used by the game test. */
	public void searchForTest(String text) {
		search.setValue(text);
		query = text.trim().toLowerCase(Locale.ROOT);
		rebuild(true);
	}

	// ------------------------------------------------------------------ data

	private List<Cosmetic> items() {
		return Arrays.stream(Cosmetic.values())
			.filter(c -> c.slot == slot)
			.filter(c -> rarity.equals(ALL) || c.rarity.displayName.equals(rarity))
			.filter(c -> query.isEmpty() || c.displayName.toLowerCase(Locale.ROOT).contains(query)
				|| c.description.toLowerCase(Locale.ROOT).contains(query) || c.rarity.displayName.toLowerCase(Locale.ROOT).contains(query))
			.toList();
	}

	/** Rebuilds the tiles for the current slot, filter and search; they come in one after another. */
	private void rebuild(boolean animate) {
		grid.clearChildren();
		tiles.clear();
		List<Cosmetic> list = items();
		for (int i = 0; i < list.size(); i++) {
			Tile t = grid.add(new Tile(list.get(i)));
			if (animate) t.enter(Math.min(i * Tokens.STAGGER_MS, Tokens.STAGGER_MAX_MS));
			tiles.add(t);
		}
		grid.scrollTo(0, true);
		search.setPlaceholder("Search " + slot.displayName.toLowerCase(Locale.ROOT));
		long count = Arrays.stream(Cosmetic.values()).filter(c -> c.slot == slot).count();
		subtitle.setText(subtitleText(count));
		if (width > 0) layout(width, height);
	}

	/** "28 capes · wearing Koi", or for emotes how many are on the wheel. */
	private String subtitleText(long count) {
		String base = count + " " + slot.displayName.toLowerCase(Locale.ROOT);
		if (emotes()) return base + "  ·  " + EmoteWheel.count() + " of " + EmoteWheel.SLOTS + " on your wheel";
		Cosmetic on = Wardrobe.equipped(slot);
		return base + (on != null ? "  ·  wearing " + on.displayName : "");
	}

	private boolean emotes() {
		return slot == Cosmetic.Slot.EMOTE;
	}

	/** What the avatar wears right now: a tile you rest on, else the one you clicked, else what's equipped. */
	private Cosmetic onShow() {
		long now = System.currentTimeMillis();
		Cosmetic hovered = null;
		for (Tile t : tiles) if (t.isHovered()) hovered = t.item;
		if (hovered != hoverCard) {
			hoverCard = hovered;
			hoverSince = now;
		}
		Cosmetic tryOn = hoverCard != null && now - hoverSince >= TRY_ON_DELAY ? hoverCard : selected;
		if (tryOn != null && tryOn.slot != Cosmetic.Slot.EMOTE && Wardrobe.isEquipped(tryOn) && Modules.COSMETICS.enabled) tryOn = null;
		if (tryOn != null && !tryOnTurned) {
			// Turn to the side it's worn on: capes and wings on your back, hats and auras from the front,
			// pets from the side they sit on.
			tryOnTurned = true;
			SpinController s = avatar.spinner();
			float want = showAngle(tryOn.slot);
			if (!s.dragging() && angleBetween(s.angle(), want) > 95) s.glideTo(want);
		}
		if (tryOn == null) tryOnTurned = false;
		return tryOn;
	}

	private Cosmetic shown() {
		Cosmetic t = onShow();
		return t != null ? t : Modules.COSMETICS.enabled ? Wardrobe.equipped(slot) : null;
	}

	/** The angle that shows a slot best (0 faces you). */
	private static float showAngle(Cosmetic.Slot s) {
		return switch (s) {
			case CAPE, BACK -> 165;
			case PET -> 330;
			case HAT, AURA, TRIM, EMOTE -> 20;
			case SHIELD -> 35;
			case SWORD, AXE, PICKAXE, MACE -> 290;
			case ELYTRA -> 160;
			case SKY -> 20;
		};
	}

	private static float angleBetween(float a, float b) {
		float d = Math.abs(norm(a) - norm(b));
		return Math.min(d, 360 - d);
	}

	/** The accent button: equip what you're previewing (or buy it first), or take off what you've picked if you wear it. */
	private void commit() {
		Cosmetic target = selected != null ? selected : Wardrobe.equipped(slot);
		if (target == null) return;
		if (!Stardust.owns(target)) buy(target);
		else equip(target);
	}

	/** "Buy X?" for an item you don't own yet (a toast explains when you can't). */
	private void buy(Cosmetic c) {
		if (StoreUi.cantBuy(c) != null) {
			Stardust.buy(c); // explains why not (offline, or how much more is needed)
			Sfx.error();
			return;
		}
		StoreUi.confirmBuy(root, c, null);
	}

	/** Equips (or takes off) with the moment: a sound, a soft flash and sparkles on the stage, a pop on the tile. */
	private void equip(Cosmetic c) {
		if (c == null) return;
		if (c.slot == Cosmetic.Slot.EMOTE && !Wardrobe.isEquipped(c) && EmoteWheel.full()) {
			com.stellarclient.social.Notifications.toast("Your emote wheel is full", "Take one off first: it holds " + EmoteWheel.SLOTS + ".", Theme.BAD);
			Sfx.error();
			return;
		}
		Wardrobe.toggle(c);
		SocialClient.syncCosmetics();
		boolean on = Wardrobe.isEquipped(c);
		long now = System.currentTimeMillis();
		lastEquipped = c;
		lastWasEquip = on;
		lastEquippedAt = now;
		popped = c;
		poppedAt = now;
		if (on) {
			if (c.slot != Cosmetic.Slot.EMOTE && !Modules.COSMETICS.enabled) Modules.COSMETICS.setEnabled(true);
			Sfx.success();
			if (Tokens.motion()) stage.fx.burst(c.rarity.color(), true, 0.8f);
			SpinController s = avatar.spinner();
			float want = showAngle(c.slot);
			if (!s.dragging() && angleBetween(s.angle(), want) > 40) s.glideTo(want);
		} else {
			Sfx.toggle(false);
			if (Tokens.motion()) stage.fx.burst(0xFF71717A, false, 0.6f);
		}
		if (selected == c) selected = null;
		StellarConfig.save();
		subtitle.setText(subtitleText(Arrays.stream(Cosmetic.values()).filter(x -> x.slot == slot).count()));
		if (width > 0) layout(width, height);
	}

	private void updateButton() {
		Cosmetic target = selected != null ? selected : Wardrobe.equipped(slot);
		equip.icon(null);
		if (target == null) {
			equip.setText("Pick " + (slot == Cosmetic.Slot.AURA || slot == Cosmetic.Slot.TRIM || emotes() ? "an " : "a ") + StoreUi.singular(slot).toLowerCase(Locale.ROOT));
			equip.enabled = false;
		} else if (!Stardust.owns(target) && target.earned != null) {
			equip.icon(Icons.LOCK);
			equip.setText(StoreUi.EARNED_ONLY);
			equip.enabled = true; // pressing it says how it's earned
		} else if (!Stardust.owns(target)) {
			String why = StoreUi.cantBuy(target);
			equip.icon(Icons.SPARKLE);
			equip.setText(why == null ? "Buy for " + StoreUi.amount(Stardust.price(target)) : StoreUi.amount(Stardust.price(target)) + "  ·  " + why);
			equip.enabled = true; // pressing it explains what's missing
		} else if (Wardrobe.isEquipped(target)) {
			equip.setText(emotes() ? "Take " + target.displayName + " off wheel" : "Take off " + target.displayName);
			equip.enabled = true;
		} else {
			equip.setText(emotes() ? "Add " + target.displayName + " to wheel" : "Equip " + target.displayName);
			equip.enabled = true;
		}
		if (target != null && target.earned != null) {
			note.setText(Stardust.earnedLine(target) + ".");
			return;
		}
		String wheelKey = Modules.EMOTES.keyHint();
		note.setText(emotes() ? (wheelKey == null ? "Set an emote wheel key in Controls to play these in game."
				: wheelKey + " in game for the emote wheel. It holds " + EmoteWheel.SLOTS + " emotes.")
			: SocialClient.online()
			? "Earn Stardust by playing: " + Stardust.earnedToday() + " / " + Stardust.dailyCap() + " today, plus a daily bonus."
			: SocialClient.unavailableText() + ", so the store can't sell or pay out Stardust.");
	}

	// ------------------------------------------------------------------ layout

	@Override
	protected void layout(int w, int h) {
		float pw = Math.min(w - 20, 600);
		float ph = Math.min(h - 16, 350);
		panel.bounds(Math.round((w - pw) / 2f), Math.round((h - ph) / 2f), pw, ph);
		float pad = Tokens.PAD_PANEL;
		float px = panel.x + pad;
		float inner = pw - pad * 2;
		float hy = panel.y + 9;

		back.bounds(px, hy, Tokens.H_CONTROL, Tokens.H_CONTROL);
		float titleW = title.prefWidth();
		title.bounds(back.right() + 8, hy + (Tokens.H_CONTROL - TextRole.HEADING.lineHeight()) / 2f, titleW, TextRole.HEADING.lineHeight());
		show.bounds(panel.right() - pad - Tokens.TOGGLE_W, hy, Tokens.TOGGLE_W, Tokens.H_CONTROL);
		float lw = showLabel.prefWidth();
		showLabel.bounds(show.x - 6 - lw, hy + (Tokens.H_CONTROL - TextRole.LABEL.lineHeight()) / 2f, lw, TextRole.LABEL.lineHeight());
		float storeW = store.prefWidth();
		store.bounds(showLabel.x - 14 - storeW, hy, storeW, Tokens.H_CONTROL);
		float walletW = wallet.prefWidth();
		wallet.bounds(store.x - 6 - walletW, hy + 2, walletW, Tokens.H_CONTROL - 4);
		float subX = title.right() + 8;
		float subW = wallet.x - 10 - subX;
		subtitle.visible = subW > 40;
		subtitle.bounds(subX, hy + (Tokens.H_CONTROL - TextRole.SMALL.lineHeight()) / 2f + 1, Math.max(0, subW), TextRole.SMALL.lineHeight());
		divider.bounds(panel.x, hy + Tokens.H_CONTROL + 8, pw, 1);

		// Right column: YOUR PLAYER.
		float rw = Math.max(112, Math.min(200, Math.round(inner * 0.34f)));
		float rx = panel.right() - pad - rw;
		float top = divider.y + 9;
		float bottom = panel.bottom() - pad;
		playerLabel.bounds(rx, top + (Tokens.H_CONTROL - TextRole.LABEL.lineHeight()) / 2f, rw, TextRole.LABEL.lineHeight());
		equip.bounds(rx, bottom - Tokens.H_CONTROL, rw, Tokens.H_CONTROL);
		float stageTop = top + Tokens.H_CONTROL + 6;
		stage.bounds(rx, stageTop, rw, equip.y - 6 - stageTop);

		// Left: the slot tabs, then the rarity filter and search (beside the tabs when they fit, else under them),
		// then the grid.
		float gw = rx - 12 - px;
		float tabsW = Math.min(slots.prefWidth(), gw);
		// more slots than fit on one row go on to a second
		int tabRows = slots.rows(gw);
		slots.wrapRowHeight = Tokens.H_CONTROL;
		float tabsH = tabRows * Tokens.H_CONTROL + (tabRows - 1) * slots.gap;
		slots.bounds(px, top, tabsW, tabsH);
		float ddW = rarityFilter.prefWidth() + 4;
		float searchW = Math.min(120, Math.max(80, gw * 0.3f));
		float filtersY;
		if (tabRows == 1 && tabsW + 8 + ddW + 6 + searchW <= gw) {
			filtersY = top;
			searchW = Math.min(120, gw - tabsW - 8 - ddW - 6);
		} else {
			filtersY = top + tabsH + 6;
			searchW = Math.min(140, gw - ddW - 6);
		}
		search.bounds(px + gw - searchW, filtersY, searchW, Tokens.H_CONTROL);
		rarityFilter.bounds(search.x - 6 - ddW, filtersY, ddW, Tokens.H_CONTROL);
		float gridTop = filtersY + Tokens.H_CONTROL + 8;
		boolean trims = slot == Cosmetic.Slot.TRIM;
		colorLabel.visible = trims;
		float sw = 11;
		float labelW = colorLabel.prefWidth();
		boolean labelFits = labelW + 8 + swatches.size() * (sw + 3) <= gw;
		colorLabel.visible = trims && labelFits;
		colorLabel.bounds(px, gridTop + (sw - TextRole.LABEL.lineHeight()) / 2f, labelW, TextRole.LABEL.lineHeight());
		float sx = labelFits ? px + labelW + 8 : px;
		for (Swatch swatch : swatches) {
			swatch.visible = trims;
			swatch.bounds(sx, gridTop, sw, sw);
			sx += sw + 3;
		}
		if (trims) gridTop += sw + 7;
		float noteH = TextRole.CAPTION.lineHeight();
		note.bounds(px, bottom - noteH, gw, noteH);
		grid.bounds(px, gridTop, gw + 9, note.y - 6 - gridTop);
		layoutTiles(gw);
		empty.bounds(px + (gw - empty.prefWidth()) / 2f, gridTop + 24, empty.prefWidth(), TextRole.BODY.lineHeight());
	}

	private void layoutTiles(float gw) {
		int cols = Math.max(2, (int) ((gw + GAP) / (54 + GAP)));
		float tw = (gw - GAP * (cols - 1)) / cols;
		float th = Tile.heightFor(tw);
		for (int i = 0; i < tiles.size(); i++) {
			int col = i % cols;
			int row = i / cols;
			tiles.get(i).bounds(grid.x + col * (tw + GAP), grid.y + 1 + row * (th + GAP), tw, th);
		}
		grid.fitContent();
	}

	@Override
	public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		updateButton();
		com.stellarclient.cosmetics.PreviewAvatar.focus(slot);
		empty.visible = tiles.isEmpty();
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	// ------------------------------------------------------------------ input

	@Override
	public boolean keyPressed(KeyEvent event) {
		// Arrow keys turn the preview an eighth at a time (unless you're typing in the search).
		boolean typing = root.focused() instanceof TextField;
		if (!typing && !root.hasOverlay() && (event.key() == InputConstants.KEY_LEFT || event.key() == InputConstants.KEY_RIGHT)) {
			SpinController s = avatar.spinner();
			float step = event.key() == InputConstants.KEY_LEFT ? 45 : -45;
			s.glideTo(Math.round((s.angle() + step) / 45f) * 45f);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void removed() {
		com.stellarclient.cosmetics.PreviewAvatar.focus(null);
		super.removed();
	}

	/** Picks the colour trims are worn in (null for each trim's own); used by the game test too. */
	public void pickTrimColor(TrimColor color) {
		Wardrobe.setTrimColor(color);
		SocialClient.syncCosmetics();
	}

	private static float norm(float degrees) {
		float d = degrees % 360;
		return d < 0 ? d + 360 : d;
	}

	// ------------------------------------------------------------------ nodes

	/** A hairline across the panel under the header. */
	private static final class Divider extends Node {
		@Override
		protected void draw(Ctx c) {
			Paint.hline(c.g, x, y, w, 1, Tokens.HAIRLINE);
		}
	}

	/** One tall cape tile: the art, name and rarity. Equipped = green outline; previewing = accent outline. */
	private final class Tile extends Node {
		final Cosmetic item;
		private long lastClick;

		Tile(Cosmetic item) {
			this.item = item;
		}

		@Override
		public String tooltip() {
			return StoreUi.describe(item);
		}

		static float heightFor(float w) {
			// Name, then rarity (and the price when it isn't yours yet).
			return 5 + (w - 10) * ART + 5 + TextRole.LABEL.lineHeight() + TextRole.CAPTION.lineHeight() + 6;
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
				selected = item;
				if (Stardust.owns(item)) equip(item); // double-click: put it on (or take it off) straight away
				else buy(item); // or ask to buy it
				return;
			}
			lastClick = now;
			activateQuiet();
		}

		@Override
		public void activate() {
			if (selected == item) commit();
			else activateQuiet();
		}

		private void activateQuiet() {
			if (selected != item) {
				selected = item;
				Sfx.click();
			}
		}

		@Override
		protected void draw(Ctx c) {
			boolean on = Wardrobe.isEquipped(item);
			boolean picked = selected == item;
			float hv = hoverAmount();
			float r = Tokens.R_PANEL;
			// The equip pop: the tile swells a touch.
			float pop = 0;
			if (item == popped && Tokens.motion()) {
				float t = (System.currentTimeMillis() - poppedAt) / 320f;
				if (t < 1) pop = (float) Math.sin(Math.PI * t);
			}
			boolean scaled = pop > 0.01f;
			if (scaled) {
				float s = 1 + 0.04f * pop;
				c.g.pose().pushMatrix();
				c.g.pose().translate(x + w / 2f, y + h / 2f);
				c.g.pose().scale(s, s);
				c.g.pose().translate(-(x + w / 2f), -(y + h / 2f));
			}
			float lift = hv * 1.5f;
			float ty = y - lift;
			if (hv > 0.02f) Paint.shadow(c.g, x, ty, w, h, r, 8, 3, Theme.withAlpha(0xFF000000, Math.round(0x55 * hv)));
			int bg = Theme.mix(Tokens.SURFACE, Tokens.CARD_HOVER, hv);
			if (on) bg = Theme.mix(bg, Tokens.ENABLED_FILL, 0.55f);
			Paint.rect(c.g, x, ty, w, h, r, bg);
			if (on) Paint.outline(c.g, x, ty, w, h, r, 1.5f, Tokens.ENABLED_TEXT);
			else if (picked) Paint.outline(c.g, x, ty, w, h, r, 1.5f, Tokens.accent());
			else Paint.outline(c.g, x, ty, w, h, r, 1, hv > 0.02f ? Tokens.CARD_OUTLINE_HOVER : Tokens.CARD_OUTLINE);

			// The art: the cape's outside cropped to the tile, or the 3D item's picture.
			float ax = x + 5;
			float aw = w - 10;
			float ah = aw * ART;
			float ay = ty + 5;
			boolean mine = Stardust.owns(item);
			StoreUi.art(c.g, item, ax, ay, aw, ah, Tokens.R_CONTROL);
			if (pop > 0) Paint.rect(c.g, ax, ay, aw, ah, Tokens.R_CONTROL, Theme.withAlpha(0xFFFFFFFF, Math.round(0x40 * pop)));
			if (on) {
				// A small green check on the art.
				float cx = ax + aw - 6;
				float cy = ay + 6;
				Paint.circle(c.g, cx, cy, 5, Tokens.ENABLED_TEXT);
				Icons.drawCentered(c.g, Icons.CHECK, Icons.Weight.BOLD, cx, cy, 6, 0xFFFFFFFF);
			} else if (!mine) {
				// Not yours yet: a small lock.
				float cx = ax + aw - 6;
				float cy = ay + 6;
				Paint.circle(c.g, cx, cy, 5, 0xC0101216);
				Icons.drawCentered(c.g, Icons.LOCK, Icons.Weight.FILL, cx, cy, 5.5f, StoreUi.STARDUST);
			}
			float nameY = ay + ah + 5;
			Text.drawEllipsized(c.g, TextRole.LABEL, item.displayName, x + 5, nameY + TextRole.LABEL.lineHeight() / 2f, w - 10, Tokens.TEXT_BODY);
			float ry = nameY + TextRole.LABEL.lineHeight() + TextRole.CAPTION.lineHeight() / 2f;
			int rc = item.rarity.color();
			Paint.circle(c.g, x + 7, ry, 1.6f, rc);
			float priceW = 0;
			if (!mine && item.earned != null) {
				// No price: it's earned.
				priceW = Text.width(TextRole.CAPTION, "Earned") + 4;
				Text.drawMid(c.g, TextRole.CAPTION, "Earned", x + w - 5 - priceW + 4, ry, StoreUi.STARDUST_DIM);
			} else if (!mine) {
				int price = Stardust.price(item);
				priceW = StoreUi.priceWidth(TextRole.CAPTION, price) + 4;
				boolean afford = Stardust.balance() >= price;
				StoreUi.price(c.g, TextRole.CAPTION, price, x + w - 5 - priceW + 4, ry, afford ? StoreUi.STARDUST : StoreUi.STARDUST_DIM);
			}
			// "· Equipped" only when it fits whole; the green outline and check already say it on narrow tiles.
			// A clipped rarity ("Le...") reads worse than none: the dot already carries its colour.
			String caption = item.rarity.displayName;
			String worn = item.slot == Cosmetic.Slot.EMOTE ? "  ·  On wheel" : "  ·  Equipped";
			if (on && Text.width(TextRole.CAPTION, caption + worn) <= w - 16 - priceW) caption += worn;
			else if (!on && mine && item.earned != null && Text.width(TextRole.CAPTION, caption + "  ·  Earned") <= w - 16) caption += "  ·  Earned";
			float room = w - 16 - priceW;
			if (priceW > 0 && Text.width(TextRole.CAPTION, caption) > room) caption = "";
			Text.drawEllipsized(c.g, TextRole.CAPTION, caption, x + 11, ry, room,
				on ? Tokens.ENABLED_TEXT : Theme.mix(rc, Tokens.TEXT_LABEL, 0.35f));
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, ty - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.accent());
			if (scaled) c.g.pose().popMatrix();
		}
	}

	/** One trim colour to pick (or "each trim's own" for null): a filled dot, ringed when it is the one you wear. */
	private final class Swatch extends Node {
		private final TrimColor color;

		Swatch(TrimColor color) {
			this.color = color;
			tooltip(color == null ? "Each trim's own colour" : color.displayName);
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
			if (inside) activate();
		}

		@Override
		public void activate() {
			if (Wardrobe.trimColor() == color) return;
			Sfx.click();
			pickTrimColor(color);
		}

		@Override
		protected void draw(Ctx c) {
			float cx = x + w / 2f, cy = y + h / 2f, r = w / 2f - 1 + hoverAmount() * 0.6f;
			boolean on = Wardrobe.trimColor() == color;
			if (color == null) {
				// each trim's own colour: the colour of the trim on show, or a neutral ring
				Cosmetic t = shown();
				int own = t != null && t.slot == Cosmetic.Slot.TRIM ? ArmorTrims.signature(t).color : Tokens.TEXT_LABEL;
				Paint.circle(c.g, cx, cy, r, Tokens.SURFACE);
				Paint.outline(c.g, cx - r, cy - r, r * 2, r * 2, r, 1, own);
				Text.drawCentered(c.g, TextRole.CAPTION, "A", cx, cy, own);
			} else {
				Paint.circle(c.g, cx, cy, r, color.shade(2));
				Paint.circle(c.g, cx, cy, r - 1, color.color);
			}
			if (on || showFocusRing()) Paint.outline(c.g, cx - r - 1.5f, cy - r - 1.5f, r * 2 + 3, r * 2 + 3, r + 1.5f, 1, on ? Tokens.ENABLED_TEXT : Tokens.accent());
		}
	}

	/** The dark stage the avatar stands on: a soft light in the rarity colour, the equip flash and sparkles. */
	private final class Stage extends Node {
		final EquipFx fx = new EquipFx();
		private int light;

		@Override
		protected void layout() {
			float s = Tokens.H_SMALL + 2;
			if (turn != null) turn.bounds(x + w - s - 4, y + 4, s, s);
			if (avatar != null) {
				// The box is the stage's width so wings and pets aren't clipped; the model is sized from its height.
				float feet = y + h - 18;
				float f = avatar.feetFraction();
				float ah = Math.min((feet - y - 2) / f, w * 1.9f);
				float aw = w - 8;
				avatar.bounds(Math.round(x + 4), Math.round(feet - ah * f), Math.round(aw), Math.round(ah));
			}
		}

		@Override
		protected void draw(Ctx c) {
			Cosmetic worn = shown();
			int target = worn != null ? worn.rarity.color() : Tokens.accent();
			light = light == 0 || !Tokens.motion() ? target : Theme.mix(light, target, 1f - (float) Math.exp(-c.dt / 160f));
			float r = Tokens.R_PANEL;
			// A sky on show fills the stage; anything else gets the dark stage with a few faint stars.
			boolean sky = StoreUi.skyStage(c.g, worn, x, y, w, h, r);
			if (!sky) Paint.gradientV(c.g, x, y, w, h, r, Theme.mix(Tokens.SURFACE, light, 0.10f), Tokens.SURFACE);
			Paint.outline(c.g, x, y, w, h, r, 1, isHovered() || avatar.isHovered() ? Theme.withAlpha(light, 0x50) : Tokens.CARD_OUTLINE);
			for (int i = 0; i < (sky ? 0 : 12); i++) {
				int seed = 7 + i * 37;
				float sx = x + 6 + (seed * 53 % 997) / 997f * (w - 12);
				float sy = y + 6 + (seed * 71 % 991) / 991f * (h * 0.6f);
				float tw = Tokens.motion() ? 0.5f + 0.5f * (float) Math.sin(c.time * 1.4 + seed) : 0.7f;
				Paint.rect(c.g, Math.round(sx), Math.round(sy), 1, 1, Theme.withAlpha(i % 3 == 0 ? light : 0xFFFFFFFF, Math.round(25 + 60 * tw)));
			}
			// The pedestal: a soft light pool under the feet.
			float footY = avatar.y + avatar.h * avatar.feetFraction();
			Paint.glow(c.g, x + w / 2f, footY, w * 0.42f, 7, Theme.withAlpha(light, 0x60));
			Paint.glow(c.g, x + w / 2f, y + h * 0.45f, w * 0.5f, h * 0.4f, Theme.withAlpha(light, 0x18));
			fx.drawBehind(c.g, Math.round(x), Math.round(y), Math.round(w), Math.round(h));
		}

		@Override
		protected void drawOver(Ctx c) {
			fx.drawFront(c.g, Math.round(x), Math.round(y), Math.round(w), Math.round(h));
			// Bottom caption: what's on show, or the equip moment.
			long now = System.currentTimeMillis();
			float since = now - lastEquippedAt;
			String text;
			int col;
			float a;
			if (lastEquipped != null && since < 1800) {
				float in = Tokens.motion() ? Math.min(1, since / 200f) : 1;
				float out = since > 1400 ? 1 - (since - 1400) / 400f : 1;
				a = Math.max(0, Math.min(in, out));
				text = lastEquipped.displayName + (lastEquipped.slot == Cosmetic.Slot.EMOTE ? (lastWasEquip ? " added to your wheel" : " taken off your wheel")
					: lastWasEquip ? " equipped" : " taken off");
				col = lastWasEquip ? Tokens.ENABLED_TEXT : Tokens.TEXT_LABEL;
			} else {
				Cosmetic t = onShow();
				SpinController s = avatar.spinner();
				if (t != null) {
					text = "Previewing " + t.displayName;
					col = Theme.mix(t.rarity.color(), Tokens.TEXT_BODY, 0.3f);
					a = 1;
				} else if (!s.touched()) {
					text = "Drag to spin";
					col = Tokens.TEXT_FAINT;
					a = 1;
				} else {
					return;
				}
			}
			if (a <= 0.02f) return;
			Paint.pushAlpha(a);
			float tw = Math.min(w - 12, Text.width(TextRole.CAPTION, text) + 12);
			float cy = y + h - 14;
			Paint.pill(c.g, x + (w - tw) / 2f, cy, tw, 11, Theme.withAlpha(Tokens.CHIP, 0xE0));
			Text.drawCentered(c.g, TextRole.CAPTION, Text.ellipsize(TextRole.CAPTION, text, tw - 8), x + w / 2f, cy + 5.5f, col);
			Paint.popAlpha();
		}
	}
}
