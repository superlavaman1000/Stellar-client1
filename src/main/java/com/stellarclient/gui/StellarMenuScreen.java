package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.StellarClient;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.data.Links;
import com.stellarclient.gui.menu.MenuTabs;
import com.stellarclient.gui.menu.ModGridPage;
import com.stellarclient.gui.menu.ModSettingsPage;
import com.stellarclient.hud.HudModule;
import com.stellarclient.module.Module;
import com.stellarclient.module.ModuleGroups;
import com.stellarclient.module.Modules;
import com.stellarclient.movement.KeybindsScreen;
import com.stellarclient.social.SocialClient;
import com.stellarclient.social.SocialScreen;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.KeybindField;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.TextField;
import java.util.Locale;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Stellar's mod menu, in the Feather v2 layout: the Stellar wordmark and page title, a row of tabs
 * (Stellar Mods, Settings, and quick ways into Edit HUD, Store, Cosmetics, Friends, Profiles, Keybinds, Discord), and
 * one large panel over the blurred world (or the End backdrop on the title screen). The panel holds the
 * card grid ({@link ModGridPage}) or one mod's settings ({@link ModSettingsPage}).
 *
 * <p>Typing anywhere goes to the search; Esc goes back (settings to grid, clears the search, closes a group)
 * and finally closes, to the screen the menu was opened from; the arrow keys scroll a row at a time; Tab moves the keyboard focus.
 */
public class StellarMenuScreen extends UiScreen {
	private static final Identifier WORDMARK = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/gui/wordmark.png");
	private static final float WORDMARK_ASPECT = 512f / 171f;

	/** Where Esc and the close button lead: the screen the menu was opened from, or null for the game. */
	private final Screen parent;
	/** Set while the menu shows the one mod it was opened for, so Esc skips the grid the player never saw. */
	private boolean openedOnMod;
	private final Panel panel;
	private final Header header;
	private final MenuTabs tabs;
	private final IconButton close;
	private final ModGridPage grid;
	private ModSettingsPage settings;
	private boolean roomy;
	private float pad = 12;

	/** Opens the mod grid, or straight into one module's settings when given. */
	public StellarMenuScreen(Module openSettingsFor) {
		this(null, openSettingsFor);
	}

	/** The same, opened from another Stellar screen: Esc and the close button go back to {@code parent}. */
	public StellarMenuScreen(Screen parent, Module openSettingsFor) {
		super(Component.literal("Stellar Mods"));
		this.parent = parent;
		header = root.tree.add(new Header());
		panel = root.tree.add(new Panel(Panel.Style.GLASS));
		grid = panel.add(new ModGridPage(this::openSettings, this::openPage));
		tabs = root.tree.add(new MenuTabs());
		tabs.add(Icons.GRID, "Stellar Mods", this::showModMenu, () -> onGridTab() && !grid.showingSection(ModuleGroups.OPTIMIZATIONS));
		// Everything for FPS in one place: the menu's Optimizations section (Boost, FPS limits, tweaks, readouts).
		tabs.add(Icons.section(ModuleGroups.OPTIMIZATIONS), "Optimizations", this::showOptimizations, () -> onGridTab() && grid.showingSection(ModuleGroups.OPTIMIZATIONS));
		tabs.add(Icons.SETTINGS, "Settings", () -> openSettings(Modules.SETTINGS, null), () -> settings != null && settings.module == Modules.SETTINGS);
		tabs.add("palette", "Customize", () -> openSettings(Modules.CUSTOMIZE, null), () -> settings != null && settings.module == Modules.CUSTOMIZE);
		tabs.add(Icons.EDIT_HUD, "Edit HUD", this::editHud, null);
		tabs.add(Icons.STORE, "Store", () -> go(new ShopScreen(this)), null);
		tabs.add(Icons.COSMETICS, "Cosmetics", () -> go(new WardrobeScreen(this)), null);
		tabs.add(Icons.FRIENDS, "Friends", () -> go(new SocialScreen(this)), null)
			.badge(() -> SocialClient.incoming.size() + SocialClient.partyInvites.size());
		tabs.add(Icons.PROFILES, "Profiles", () -> go(new ProfilesScreen(this)), null);
		tabs.add("sliders-horizontal", "Configs", () -> go(new com.stellarclient.configs.ConfigsScreen(this)), null);
		tabs.add("sword", "PvP Styles", () -> go(new com.stellarclient.pvpstyles.PvpStylesScreen(this)), null);
		tabs.add(Icons.KEYBINDS, "Keybinds", () -> go(new KeybindsScreen(this)), null);
		if (Links.hasDiscord()) tabs.add(Icons.DISCORD, "Our Discord", () -> Links.openDiscord(this), null);
		close = root.tree.add(new IconButton(Icons.CLOSE, this::onClose).style(IconButton.Style.CLOSE).iconScale(0.5f).tooltip("Close"));
		if (openSettingsFor != null) {
			openSettings(openSettingsFor, null);
			openedOnMod = parent != null;
		}
	}

	/** Opens with a group's card already open (e.g. "info"). */
	public StellarMenuScreen openGroup(String groupId) {
		for (ModuleGroups.Group group : ModuleGroups.GROUPS) if (group.id().equals(groupId)) grid.openGroup(group);
		return this;
	}

	// ------------------------------------------------------------------ pages

	private void go(Screen screen) {
		minecraft.gui.setScreen(screen);
	}

	/** Edit HUD: back to the editor the menu was opened from, or a new one. */
	private void editHud() {
		go(parent instanceof HudEditorScreen ? parent : new HudEditorScreen(this, null));
	}

	/** Esc and the back arrow on a settings page: the grid, or the screen that opened the menu on this mod. */
	private void leaveSettings() {
		if (openedOnMod) onClose();
		else showGrid();
	}

	/** Shows one module's settings, flashing {@code highlight} (a setting's name) when given. */
	public void openSettings(Module m, String highlight) {
		openedOnMod = false;
		if (settings != null) panel.remove(settings);
		Runnable edit = m instanceof HudModule hud ? () -> go(new HudEditorScreen(this, hud)) : null;
		Runnable page = hasOwnScreen(m) ? () -> openPage(m) : null;
		settings = panel.add(new ModSettingsPage(m, highlight, this::leaveSettings, edit, page));
		grid.visible = false;
		if (width > 0) placePages();
		settings.enter(0);
		root.focus(null);
	}

	/** True when the module overrides {@link Module#screen} (without building the screen to find out). */
	private static boolean hasOwnScreen(Module m) {
		try {
			return m.getClass().getMethod("screen", Screen.class).getDeclaringClass() != Module.class;
		} catch (NoSuchMethodException e) {
			return false;
		}
	}

	/** Mods without an on/off switch open their own screen, or their settings when they have none. */
	private void openPage(Module m) {
		Screen own = m.screen(this);
		if (own != null) go(own);
		else openSettings(m, null);
	}

	/** The grid, or a mod's settings opened from it (not the Settings or Customize pages, which have tabs of their own). */
	private boolean onGridTab() {
		return settings == null || (settings.module != Modules.SETTINGS && settings.module != Modules.CUSTOMIZE);
	}

	/** The Stellar Mods tab: the card grid, leaving the Optimizations section for all mods. */
	public void showModMenu() {
		showGrid();
		if (grid.showingSection(ModuleGroups.OPTIMIZATIONS)) grid.filter(ModGridPage.ALL);
	}

	/** The Optimizations tab: the grid on its Optimizations section. */
	public void showOptimizations() {
		showGrid();
		if (!grid.showingSection(ModuleGroups.OPTIMIZATIONS)) grid.filter(ModuleGroups.OPTIMIZATIONS);
	}

	/** Back to the card grid. */
	public void showGrid() {
		openedOnMod = false;
		if (settings != null) {
			panel.remove(settings);
			settings = null;
			grid.visible = true;
			grid.enter(0);
		}
		root.focus(null);
		StellarConfig.save();
	}

	/** The card grid page (tests drive it). */
	public ModGridPage grid() {
		return grid;
	}

	/** The open settings page, or null on the grid. */
	public ModSettingsPage settingsPage() {
		return settings;
	}

	/** Types into the search field, as if typed. */
	public void search(String query) {
		grid.search.setValue(query);
		grid.markDirty(false);
	}

	/** Screen-space centre of a node (for pointing the mouse at it in tests). */
	public float[] centreOf(Node n) {
		return new float[] {n.x - n.scrollOffsetX() + n.w / 2f, n.y - n.scrollOffsetY() + n.h / 2f};
	}

	// ------------------------------------------------------------------ layout

	@Override
	protected void layout(int w, int h) {
		com.stellarclient.settings.CustomizeModule cm = Modules.CUSTOMIZE;
		layoutKey = cm.menuWidth.get() + cm.menuHeader.get();
		roomy = h >= 400 && w >= 640 && cm.menuHeader.get();
		float pw = w < 600 ? w - 12 : Math.min(w - 12, Math.max(560, Math.min(880, Math.round(w * 0.68f))));
		if (cm.menuWidth.is(com.stellarclient.settings.CustomizeModule.WIDTH_WIDE)) pw = Math.round((pw + Math.max(pw, w - 12)) / 2f);
		else if (cm.menuWidth.is(com.stellarclient.settings.CustomizeModule.WIDTH_FULL)) pw = w - 12;
		float px = Math.round((w - pw) / 2f);
		float tabsY;
		float panelY;
		float bottom;
		if (roomy) {
			float headerY = Math.round(h * 0.075f);
			header.bounds(px, headerY, pw, 24);
			tabsY = headerY + 34;
			panelY = tabsY + MenuTabs.H + 8;
			bottom = h - Math.round(h * 0.08f);
		} else {
			header.bounds(px, 0, pw, 0);
			tabsY = 6;
			panelY = tabsY + MenuTabs.H + 6;
			bottom = h - 6;
		}
		header.visible = roomy;
		tabs.bounds(px, tabsY, pw - 30, MenuTabs.H);
		close.bounds(px + pw - MenuTabs.H, tabsY, MenuTabs.H, MenuTabs.H);
		panel.bounds(px, panelY, pw, bottom - panelY);
		pad = pw >= 560 ? 14 : 10;
		placePages();
	}

	private String layoutKey = "";

	@Override
	public boolean themeAware() {
		return true;
	}

	@Override
	public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		// Menu width and the header are changed from this very screen: lay out again when they do.
		com.stellarclient.settings.CustomizeModule cm = Modules.CUSTOMIZE;
		if (!layoutKey.equals(cm.menuWidth.get() + cm.menuHeader.get())) layout(width, height);
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	private void placePages() {
		float x = panel.x + pad;
		float y = panel.y + pad;
		float w = panel.w - pad * 2;
		float h = panel.h - pad - 6;
		grid.bounds(x, y, w, h);
		if (settings != null) settings.bounds(x, y, w, h);
	}

	// ------------------------------------------------------------------ input

	@Override
	public boolean keyPressed(KeyEvent event) {
		Node focused = root.focused();
		boolean listening = focused instanceof KeybindField k && k.listening();
		if (root.hasOverlay() || listening) return super.keyPressed(event);
		boolean typing = focused instanceof TextField;
		if (!typing && com.stellarclient.compat.Keys.matches(StellarClient.OPEN_MENU, event)) {
			onClose();
			return true;
		}
		if (event.isEscape()) {
			if (settings != null) {
				if (!openedOnMod) Sfx.back();
				leaveSettings();
			} else if (grid.back()) {
				Sfx.back();
			} else {
				onClose();
			}
			return true;
		}
		if (settings == null) {
			int key = event.key();
			if (key == InputConstants.KEY_F && Ui.ctrl(event)) {
				root.focus(grid.search);
				return true;
			}
			if ((key == InputConstants.KEY_UP || key == InputConstants.KEY_DOWN) && (focused == null || typing)) {
				grid.scrollRows(key == InputConstants.KEY_UP ? -1 : 1);
				return true;
			}
			if (!typing && key == InputConstants.KEY_BACKSPACE && !grid.search.value().isEmpty()) {
				root.focus(grid.search);
			}
		}
		return super.keyPressed(event);
	}

	@Override
	protected boolean typeAnywhere() {
		return settings == null && !root.hasOverlay();
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		// Typing anywhere on the grid goes to the search.
		if (settings == null && !root.hasOverlay() && !(root.focused() instanceof TextField) && event.isAllowedChatCharacter()) {
			root.focus(grid.search);
			return grid.search.charTyped(event);
		}
		return super.charTyped(event);
	}

	@Override
	public void onClose() {
		if (parent == null) {
			super.onClose();
			return;
		}
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void removed() {
		StellarConfig.save();
		super.removed();
	}

	// ------------------------------------------------------------------ chrome

	/** The Stellar wordmark and the page title above the panel, and the version line under it. */
	private final class Header extends Node {
		@Override
		protected void draw(Ctx c) {
			float wh = h;
			float ww = wh * WORDMARK_ASPECT;
			Paint.image(c.g, WORDMARK, x - 2, y, ww, wh, 0, 0, 0, 1, 1, 0xFFFFFFFF);
			String title;
			if (settings != null) title = settings.module.name();
			else if (grid.openGroup() != null) title = grid.openGroup().name();
			else title = "Mods";
			float tx = x + ww + 8;
			Paint.vline(c.g, tx, y + 5, wh - 10, 1, 0x33FFFFFF);
			// The header and version line sit on the game or the backdrop, not on a panel: always light text.
			Text.drawTracked(c.g, TextRole.HEADING, title.toUpperCase(Locale.ROOT), tx + 9, y + wh / 2f + 1, 0.9f, 0xFFFFFFFF);
			String version = "Stellar Client " + StellarClient.VERSION;
			Text.drawCentered(c.g, TextRole.CAPTION, version, x + w / 2f, panel.bottom() + 10, 0xFF5A5C5E);
		}
	}
}
