package com.stellarclient.movement;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.input.Keybind;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Module;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Every keybind in one searchable list: Minecraft's, Stellar's, and each module's own key, with conflicts
 * marked. Click a key to rebind it (Esc unbinds), right-click to reset it. Keys that can act in more than one
 * way have a Hold / Toggle switch next to them.
 */
public class KeybindsScreen extends Screen {
	/**
	 * One row. At most one of bind / toggle is used for the mode switch: bind for Stellar keys with modes,
	 * toggle for Minecraft's own hold-or-toggle options (Attack, Use, Sprint, Sneak).
	 */
	private record Entry(String category, String name, KeyMapping mapping, Keybind bind, OptionInstance<Boolean> toggle) {
		boolean hasModes() {
			return toggle != null || bind != null && bind.modes().size() > 1;
		}

		String modeLabel() {
			if (toggle != null) return toggle.get() ? "Toggle" : "Hold";
			return bind.mode().label;
		}
	}

	private record Row(int y, Entry entry) {
	}

	private static final int ROW_H = 16;
	private static final int KEY_W = 86;
	private static final int MODE_W = 46;

	private final Screen parent;
	private String query = "";
	private boolean conflictsOnly;
	private Entry editing;
	private int scroll;
	private int maxScroll;
	private final List<Row> rows = new ArrayList<>();
	private int filterX, filterY, filterW;
	private int keyX, modeX;

	public KeybindsScreen(Screen parent) {
		super(Component.literal("Keybinds"));
		this.parent = parent;
	}

	public KeybindsScreen query(String q) {
		this.query = q;
		return this;
	}

	public KeybindsScreen conflictsOnly(boolean on) {
		this.conflictsOnly = on;
		return this;
	}

	/**
	 * The other keybinds that share this one's key. Like vanilla, two keys that are both still on
	 * their defaults don't count, and F3 debug combos never clash with normal keys.
	 */
	public static List<KeyMapping> conflicts(KeyMapping[] all, KeyMapping mapping) {
		List<KeyMapping> out = new ArrayList<>();
		if (mapping.isUnbound() || mapping.getCategory() == KeyMapping.Category.DEBUG) return out;
		for (KeyMapping other : all) {
			if (other != mapping && other.getCategory() != KeyMapping.Category.DEBUG && mapping.same(other)
				&& (!other.isDefault() || !mapping.isDefault())) {
				out.add(other);
			}
		}
		return out;
	}

	private static OptionInstance<Boolean> toggleOption(Options o, KeyMapping k) {
		if (k == o.keyAttack) return o.toggleAttack();
		if (k == o.keyUse) return o.toggleUse();
		if (k == o.keySprint) return o.toggleSprint();
		if (k == o.keyShift) return o.toggleCrouch();
		return null;
	}

	/** Minecraft's keys (Stellar's actions among them), then every module's key. */
	private List<Entry> entries() {
		List<Entry> out = new ArrayList<>();
		KeyMapping[] vanilla = minecraft.options.keyMappings.clone();
		java.util.Arrays.sort(vanilla);
		for (KeyMapping k : vanilla) {
			out.add(new Entry(k.getCategory().label().getString(), Component.translatable(k.getName()).getString(), k,
				Keybinds.actionFor(k), toggleOption(minecraft.options, k)));
		}
		String modules = Keybinds.MODULES.label().getString();
		for (Module m : Keybinds.bindableModules()) out.add(new Entry(modules, m.name(), m.bind().mapping, m.bind(), null));
		return out;
	}

	private List<Entry> matches(List<Entry> all, KeyMapping[] mappings) {
		String q = query.toLowerCase(Locale.ROOT).trim();
		List<Entry> out = new ArrayList<>();
		for (Entry e : all) {
			if (conflictsOnly && conflicts(mappings, e.mapping()).isEmpty()) continue;
			if (q.isEmpty() || e.name().toLowerCase(Locale.ROOT).contains(q)
				|| e.category().toLowerCase(Locale.ROOT).contains(q)
				|| e.mapping().getTranslatedKeyMessage().getString().toLowerCase(Locale.ROOT).contains(q)) {
				out.add(e);
			}
		}
		return out;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		rows.clear();
		int pw = Math.min(width - 24, 440);
		int ph = Math.min(height - 16, 300);
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Theme.rounded(g, px, py, pw, ph, 3, 0xEB0E0E18);
		g.fillGradient(px + 3, py, px + pw - 3, py + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));
		int cx = px + 10, cw = pw - 20;

		KeyMapping[] mappings = Keybinds.allMappings(minecraft);
		List<Entry> all = entries();
		int conflictCount = 0;
		for (Entry e : all) {
			if (!conflicts(mappings, e.mapping()).isEmpty()) conflictCount++;
		}

		// Search box and the conflicts filter.
		String filter = conflictsOnly ? "Showing conflicts" : "Conflicts: " + conflictCount;
		filterW = font.width(filter) + 12;
		filterX = cx + cw - filterW;
		filterY = py + 10;
		int sw = cw - filterW - 6;
		Theme.rounded(g, cx, py + 10, sw, 18, 2, 0x66000000);
		g.outline(cx, py + 10, sw, 18, Theme.withAlpha(Theme.PRIMARY, editing == null ? 0x99 : 0x33));
		boolean caret = editing == null && (System.currentTimeMillis() / 500) % 2 == 0;
		g.text(font, "⌕ ", cx + 5, py + 15, Theme.TEXT_FAINT, false);
		g.text(font, query + (caret ? "_" : ""), cx + 5 + font.width("⌕ "), py + 15, Theme.TEXT, false);
		if (query.isEmpty()) g.text(font, "Search keybinds…", cx + 5 + font.width("⌕ _ "), py + 15, Theme.TEXT_FAINT, false);
		boolean filterHover = Ui.inside(mx, my, filterX, filterY, filterW, 18);
		int filterColor = conflictsOnly ? Theme.withAlpha(Theme.PRIMARY, 0xCC) : filterHover ? 0x33FFFFFF : 0x1AFFFFFF;
		Theme.rounded(g, filterX, filterY, filterW, 18, 2, filterColor);
		g.text(font, filter, filterX + 6, filterY + 5, conflictCount > 0 && !conflictsOnly ? 0xFFF87171 : Theme.TEXT, false);

		int top = py + 34, bottom = py + ph - 16;
		List<Entry> found = matches(all, mappings);
		keyX = cx + cw - KEY_W;
		modeX = keyX - MODE_W - 4;
		g.enableScissor(cx, top, cx + cw, bottom);
		int y = top - scroll;
		String lastCategory = null;
		int total = 0;
		for (Entry e : found) {
			if (!conflictsOnly && query.isEmpty() && !e.category().equals(lastCategory)) {
				lastCategory = e.category();
				if (y + 14 >= top && y <= bottom) g.text(font, e.category(), cx + 2, y + 4, Theme.PRIMARY_HOVER, false);
				y += 14;
				total += 14;
			}
			if (y + ROW_H >= top && y <= bottom) drawRow(g, e, mappings, mx, my, cx, cw, y, top, bottom);
			y += ROW_H;
			total += ROW_H;
		}
		g.disableScissor();
		maxScroll = Math.max(0, total - (bottom - top));
		if (found.isEmpty()) g.centeredText(font, conflictsOnly ? "No conflicts. Nice." : "No keybinds match.", px + pw / 2, top + 30, Theme.TEXT_FAINT);
		String hint = editing != null ? "Press a key or mouse button · Esc to unbind"
			: "Click a key to change it · right-click to reset · Hold/Toggle sets how it acts";
		g.text(font, Ui.ellipsize(font, hint, cw), cx, py + ph - 12, Theme.TEXT_FAINT, false);
		com.stellarclient.gui.ClickFx.draw(g);
	}

	private void drawRow(GuiGraphicsExtractor g, Entry e, KeyMapping[] mappings, int mx, int my, int cx, int cw, int y, int top, int bottom) {
		KeyMapping k = e.mapping();
		List<KeyMapping> clash = conflicts(mappings, k);
		boolean hover = Ui.inside(mx, my, cx, y, cw, ROW_H) && my >= top && my < bottom;
		if (hover) g.fill(cx, y, cx + cw, y + ROW_H, 0x14FFFFFF);
		int nameW = modeX - cx - 8;
		g.text(font, Ui.ellipsize(font, e.name(), nameW), cx + 4, y + 4, Theme.TEXT, false);
		if (!clash.isEmpty() && hover) {
			String with = "Also: " + Keybinds.displayName(clash.getFirst()) + (clash.size() > 1 ? " +" + (clash.size() - 1) : "");
			int ww = Math.min(nameW, font.width(with));
			g.text(font, Ui.ellipsize(font, with, nameW), cx + nameW - ww, y + 4, 0xFFF87171, false);
		}

		if (e.hasModes()) {
			boolean modeHover = Ui.inside(mx, my, modeX, y + 1, MODE_W, ROW_H - 2);
			boolean toggle = e.modeLabel().equals("Toggle");
			Theme.rounded(g, modeX, y + 1, MODE_W, ROW_H - 2, 2, modeHover ? 0x33FFFFFF : toggle ? Theme.withAlpha(Theme.PRIMARY, 0x55) : 0x14FFFFFF);
			g.centeredText(font, e.modeLabel(), modeX + MODE_W / 2, y + 4, toggle ? Theme.TEXT : Theme.TEXT_DIM);
		}

		boolean keyHover = Ui.inside(mx, my, keyX, y + 1, KEY_W, ROW_H - 2);
		int bg = e == editing ? Theme.withAlpha(Theme.PRIMARY, 0xCC) : keyHover ? 0x33FFFFFF : 0x1AFFFFFF;
		Theme.rounded(g, keyX, y + 1, KEY_W, ROW_H - 2, 2, bg);
		if (!clash.isEmpty()) g.outline(keyX, y + 1, KEY_W, ROW_H - 2, 0xFFF87171);
		String label = e == editing ? "> press a key <" : k.isUnbound() ? "None" : k.getTranslatedKeyMessage().getString();
		int color = e == editing ? 0xFFFFFFFF : !clash.isEmpty() ? 0xFFF87171 : k.isDefault() ? Theme.TEXT_DIM : Theme.CYAN;
		g.centeredText(font, Ui.ellipsize(font, label, KEY_W - 6), keyX + KEY_W / 2, y + 4, color);
		rows.add(new Row(y, e));
	}

	private void bind(Entry e, InputConstants.Key key) {
		if (e.bind() != null) {
			e.bind().setKey(key);
		} else {
			e.mapping().setKey(key);
			KeyMapping.resetMapping();
		}
		minecraft.options.save();
		StellarConfig.save();
		editing = null;
	}

	private void cycleMode(Entry e) {
		if (e.toggle() != null) {
			e.toggle().set(!e.toggle().get());
			minecraft.options.save();
		} else {
			e.bind().cycleMode();
			StellarConfig.save();
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (editing != null) {
			bind(editing, InputConstants.Type.MOUSE.getOrCreate(event.button()));
			return true;
		}
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && Ui.inside(event.x(), event.y(), filterX, filterY, filterW, 18)) {
			conflictsOnly = !conflictsOnly;
			scroll = 0;
			Ui.click();
			return true;
		}
		for (Row row : rows) {
			if (event.y() >= row.y() && event.y() < row.y() + ROW_H) {
				Entry e = row.entry();
				if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && e.hasModes() && event.x() >= modeX && event.x() < modeX + MODE_W) {
					cycleMode(e);
					Ui.click();
					return true;
				}
				if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
					bind(e, e.mapping().getDefaultKey());
					Ui.click();
					return true;
				}
				if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
					editing = e;
					Ui.click();
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		scroll = (int) Math.max(0, Math.min(maxScroll, scroll - scrollY * 20));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (editing != null) {
			bind(editing, event.key() == InputConstants.KEY_ESCAPE ? InputConstants.UNKNOWN : InputConstants.getKey(event));
			return true;
		}
		if (event.key() == InputConstants.KEY_BACKSPACE && !query.isEmpty()) {
			query = Ui.ctrl(event) ? "" : query.substring(0, query.length() - 1);
			scroll = 0;
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (editing == null && event.isAllowedChatCharacter() && query.length() < 40) {
			query += event.codepointAsString();
			scroll = 0;
			return true;
		}
		return super.charTyped(event);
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
