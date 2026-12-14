package com.stellarclient.movement;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Every keybind in one searchable list, with conflicts marked. Click a key to rebind it
 * (Esc unbinds), right-click to reset it to its default.
 */
public class KeybindsScreen extends Screen {
	private record Row(int y, KeyMapping mapping, int keyX, int keyW) {
	}

	private static final int ROW_H = 16;

	private final Screen parent;
	private String query = "";
	private boolean conflictsOnly;
	private KeyMapping editing;
	private int scroll;
	private int maxScroll;
	private final List<Row> rows = new ArrayList<>();
	private int filterX, filterY, filterW;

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

	private List<KeyMapping> matches() {
		String q = query.toLowerCase(Locale.ROOT).trim();
		List<KeyMapping> out = new ArrayList<>();
		KeyMapping[] all = minecraft.options.keyMappings.clone();
		java.util.Arrays.sort(all);
		for (KeyMapping k : all) {
			if (conflictsOnly && conflicts(all, k).isEmpty()) continue;
			if (q.isEmpty() || name(k).toLowerCase(Locale.ROOT).contains(q)
				|| k.getCategory().label().getString().toLowerCase(Locale.ROOT).contains(q)
				|| k.getTranslatedKeyMessage().getString().toLowerCase(Locale.ROOT).contains(q)) {
				out.add(k);
			}
		}
		return out;
	}

	private static String name(KeyMapping k) {
		return Component.translatable(k.getName()).getString();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		rows.clear();
		int pw = Math.min(width - 24, 420);
		int ph = Math.min(height - 16, 300);
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Theme.rounded(g, px, py, pw, ph, 3, 0xEB0E0E18);
		g.fillGradient(px + 3, py, px + pw - 3, py + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));
		int cx = px + 10, cw = pw - 20;

		KeyMapping[] all = minecraft.options.keyMappings;
		int conflictCount = 0;
		for (KeyMapping k : all) {
			if (!conflicts(all, k).isEmpty()) conflictCount++;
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
		List<KeyMapping> found = matches();
		g.enableScissor(cx, top, cx + cw, bottom);
		int y = top - scroll;
		KeyMapping.Category lastCategory = null;
		int total = 0;
		int keyW = 86;
		for (KeyMapping k : found) {
			if (!conflictsOnly && query.isEmpty() && k.getCategory() != lastCategory) {
				lastCategory = k.getCategory();
				if (y + 14 >= top && y <= bottom) g.text(font, k.getCategory().label(), cx + 2, y + 4, Theme.PRIMARY_HOVER, false);
				y += 14;
				total += 14;
			}
			if (y + ROW_H >= top && y <= bottom) {
				List<KeyMapping> clash = conflicts(all, k);
				boolean hover = Ui.inside(mx, my, cx, y, cw, ROW_H) && my >= top && my < bottom;
				if (hover) g.fill(cx, y, cx + cw, y + ROW_H, 0x14FFFFFF);
				int nameW = cw - keyW - 8;
				g.text(font, Ui.ellipsize(font, name(k), nameW), cx + 4, y + 4, Theme.TEXT, false);
				if (!clash.isEmpty() && hover) {
					String with = "Also: " + name(clash.getFirst()) + (clash.size() > 1 ? " +" + (clash.size() - 1) : "");
					int ww = Math.min(nameW, font.width(with));
					g.text(font, Ui.ellipsize(font, with, nameW), cx + nameW - ww, y + 4, 0xFFF87171, false);
				}
				int kx = cx + cw - keyW;
				boolean keyHover = Ui.inside(mx, my, kx, y + 1, keyW, ROW_H - 2);
				int bg = k == editing ? Theme.withAlpha(Theme.PRIMARY, 0xCC) : keyHover ? 0x33FFFFFF : 0x1AFFFFFF;
				Theme.rounded(g, kx, y + 1, keyW, ROW_H - 2, 2, bg);
				if (!clash.isEmpty()) g.outline(kx, y + 1, keyW, ROW_H - 2, 0xFFF87171);
				String label = k == editing ? "> press a key <" : k.isUnbound() ? "None" : k.getTranslatedKeyMessage().getString();
				int color = k == editing ? 0xFFFFFFFF : !clash.isEmpty() ? 0xFFF87171 : k.isDefault() ? Theme.TEXT_DIM : Theme.CYAN;
				g.centeredText(font, Ui.ellipsize(font, label, keyW - 6), kx + keyW / 2, y + 4, color);
				rows.add(new Row(y, k, kx, keyW));
			}
			y += ROW_H;
			total += ROW_H;
		}
		g.disableScissor();
		maxScroll = Math.max(0, total - (bottom - top));
		if (found.isEmpty()) g.centeredText(font, conflictsOnly ? "No conflicts. Nice." : "No keybinds match.", px + pw / 2, top + 30, Theme.TEXT_FAINT);
		String hint = editing != null ? "Press a key or mouse button · Esc to unbind" : "Click a key to change it · right-click to reset · changed keys are cyan";
		g.text(font, Ui.ellipsize(font, hint, cw), cx, py + ph - 12, Theme.TEXT_FAINT, false);
	}

	private void bind(KeyMapping mapping, InputConstants.Key key) {
		mapping.setKey(key);
		KeyMapping.resetMapping();
		minecraft.options.save();
		editing = null;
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
				if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
					bind(row.mapping(), row.mapping().getDefaultKey());
					Ui.click();
					return true;
				}
				if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
					editing = row.mapping();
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
