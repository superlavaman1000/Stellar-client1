package com.stellarclient.chat;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Search everything that's been in chat this session. Click a line to copy it. Opened with Ctrl+F in chat. */
public class ChatSearchScreen extends Screen {
	private record Row(int y, int h, StellarChat.Line line) {
	}

	private static final SimpleDateFormat TIME = new SimpleDateFormat("HH:mm:ss", Locale.ROOT);

	private final Screen parent;
	private String query = "";
	private int scroll;
	private int maxScroll;
	private final List<Row> rows = new ArrayList<>();
	private String copied = "";
	private long copiedAt;

	public ChatSearchScreen(Screen parent) {
		super(Component.literal("Search chat"));
		this.parent = parent;
	}

	public ChatSearchScreen query(String q) {
		this.query = q;
		return this;
	}

	private List<StellarChat.Line> matches() {
		String q = query.toLowerCase(Locale.ROOT).trim();
		List<StellarChat.Line> out = new ArrayList<>();
		for (StellarChat.Line line : StellarChat.HISTORY) {
			if (q.isEmpty() || line.text().getString().toLowerCase(Locale.ROOT).contains(q)) out.add(line);
		}
		return out;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		rows.clear();
		int pw = Math.min(width - 24, 460);
		int ph = Math.min(height - 16, 300);
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Theme.rounded(g, px, py, pw, ph, 3, 0xEB0E0E18);
		g.fillGradient(px + 3, py, px + pw - 3, py + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));
		int cx = px + 10, cw = pw - 20;

		// Search box.
		Theme.rounded(g, cx, py + 10, cw, 18, 2, 0x66000000);
		g.outline(cx, py + 10, cw, 18, Theme.withAlpha(Theme.PRIMARY, 0x99));
		boolean caret = (System.currentTimeMillis() / 500) % 2 == 0;
		String shown = query.isEmpty() ? "" : query;
		g.text(font, "⌕ ", cx + 5, py + 15, Theme.TEXT_FAINT, false);
		g.text(font, shown + (caret ? "_" : ""), cx + 5 + font.width("⌕ "), py + 15, Theme.TEXT, false);
		List<StellarChat.Line> found = matches();
		String count = found.size() + (found.size() == 1 ? " line" : " lines");
		g.text(font, count, cx + cw - 6 - font.width(count), py + 15, Theme.TEXT_FAINT, false);
		if (query.isEmpty()) g.text(font, "Type to search chat…", cx + 5 + font.width("⌕ _ "), py + 15, Theme.TEXT_FAINT, false);

		int top = py + 34, bottom = py + ph - 16;
		g.enableScissor(cx, top, cx + cw, bottom);
		int y = top - scroll;
		int total = 0;
		for (StellarChat.Line line : found) {
			List<FormattedCharSequence> parts = font.split(line.text(), cw - 58);
			int h = parts.size() * 10 + 4;
			if (y + h >= top && y <= bottom) {
				boolean hover = Ui.inside(mx, my, cx, y, cw, h) && my >= top && my < bottom;
				if (hover) g.fill(cx, y, cx + cw, y + h, 0x22FFFFFF);
				g.text(font, TIME.format(new Date(line.at())), cx + 3, y + 2, Theme.TEXT_FAINT, false);
				for (int i = 0; i < parts.size(); i++) g.text(font, parts.get(i), cx + 54, y + 2 + i * 10, -1, false);
				rows.add(new Row(y, h, line));
			}
			y += h;
			total += h;
		}
		g.disableScissor();
		maxScroll = Math.max(0, total - (bottom - top));
		if (found.isEmpty()) g.centeredText(font, StellarChat.HISTORY.isEmpty() ? "Nothing in chat yet." : "No lines match.", px + pw / 2, top + 30, Theme.TEXT_FAINT);
		String hint = System.currentTimeMillis() - copiedAt < 2000 ? "Copied: " + copied : "Click a line to copy it · Esc to go back";
		g.text(font, Ui.ellipsize(font, hint, cw), cx, py + ph - 12, System.currentTimeMillis() - copiedAt < 2000 ? Theme.CYAN : Theme.TEXT_FAINT, false);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			for (Row row : rows) {
				if (event.y() >= row.y() && event.y() < row.y() + row.h()) {
					String text = row.line().text().getString();
					minecraft.keyboardHandler.setClipboard(text);
					copied = text;
					copiedAt = System.currentTimeMillis();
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
		if (event.key() == InputConstants.KEY_BACKSPACE && !query.isEmpty()) {
			query = Ui.ctrl(event) ? "" : query.substring(0, query.length() - 1);
			scroll = 0;
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (event.isAllowedChatCharacter() && query.length() < 60) {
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
