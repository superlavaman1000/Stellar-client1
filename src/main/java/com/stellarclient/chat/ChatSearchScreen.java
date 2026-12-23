package com.stellarclient.chat;

import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.ScrollPanel;
import com.stellarclient.ui.core.Stack;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.SearchField;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.Toast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Search everything that's been in chat this session. Click a line to copy it. Opened with Ctrl+F in chat. */
public class ChatSearchScreen extends UiScreen {
	private static final SimpleDateFormat TIME = new SimpleDateFormat("HH:mm:ss", Locale.ROOT);
	private static final float TIME_W = 40;
	/** The "08:06 " Stellar Chat puts in front of a line; the row shows its own time column instead. */
	private static final java.util.regex.Pattern CHAT_TIME = java.util.regex.Pattern.compile("\\d{1,2}:\\d{2}(:\\d{2})?( ?[AaPp][Mm])? ?");
	/** Rows are built for at most this many matches (newest first); the count still shows them all. */
	private static final int MAX_ROWS = 400;

	private final Screen parent;
	private String query = "";
	private int matchCount;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("SEARCH CHAT", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final Count count = root.tree.add(new Count());
	private final Node divider = root.tree.add(new Divider());
	private final SearchField search = root.tree.add(new SearchField("Type to search chat…"));
	private final ScrollPanel scroll = root.tree.add(new ScrollPanel());
	private final Stack stack = scroll.add(new Stack(1));
	private final EmptyNote empty = root.tree.add(new EmptyNote());
	private final TextBlock hint = root.tree.add(new TextBlock("Click a line to copy it  ·  Esc to go back", TextRole.CAPTION, Tokens.TEXT_FAINT));

	public ChatSearchScreen(Screen parent) {
		super(Component.literal("Search chat"));
		this.parent = parent;
		search.maxLength(60);
		search.onChange(q -> {
			query = q;
			rebuild();
		});
		scroll.autoFit = true;
		scroll.bottomPad = 2;
		rebuild();
	}

	public ChatSearchScreen query(String q) {
		this.query = q;
		search.setValue(q);
		rebuild();
		return this;
	}

	private void rebuild() {
		String q = query.toLowerCase(Locale.ROOT).trim();
		stack.clearChildren();
		int n = 0;
		for (StellarChat.Line line : StellarChat.HISTORY) {
			if (!q.isEmpty() && !ChatHeads.text(line.text()).toLowerCase(Locale.ROOT).contains(q)) continue;
			if (n < MAX_ROWS) stack.add(new Row(line));
			n++;
		}
		matchCount = n;
		scroll.scrollTo(0, true);
		if (width > 0) layout(width, height);
	}

	@Override
	protected void onOpened() {
		root.focus(search);
	}

	@Override
	protected void layout(int w, int h) {
		float pw = Math.min(w - 20, 480);
		float ph = Math.min(h - 16, 310);
		panel.bounds(Math.round((w - pw) / 2f), Math.round((h - ph) / 2f), pw, ph);
		float px = panel.x + Tokens.PAD_PANEL;
		float cw = pw - Tokens.PAD_PANEL * 2;
		float hy = panel.y + 10;
		back.bounds(px, hy, Tokens.H_CONTROL, Tokens.H_CONTROL);
		title.bounds(back.right() + 8, hy + (Tokens.H_CONTROL - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		count.bounds(px + cw - count.prefWidth(), hy + (Tokens.H_CONTROL - 13) / 2f, count.prefWidth(), 13);
		divider.bounds(panel.x, hy + Tokens.H_CONTROL + 8, pw, 1);
		float y = divider.y + 10;
		search.bounds(px, y, cw, Tokens.H_CONTROL);
		y = search.bottom() + 8;
		float footer = panel.bottom() - 8 - TextRole.CAPTION.lineHeight();
		hint.bounds(px, footer, cw, TextRole.CAPTION.lineHeight());
		// The scroll area reaches into the padding on the right, so the scrollbar never covers a line.
		scroll.bounds(px - 2, y, cw + 10, footer - 6 - y);
		stack.bounds(px, y, cw, stack.prefHeight());
		empty.visible = matchCount == 0;
		empty.bounds(px, y, cw, footer - 6 - y);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		// Esc goes straight back, even while the search field has focus.
		if (event.isEscape() && !root.hasOverlay()) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	/** Keeps the window's text input on, so typing reaches the search even after a click moved the focus off it. */
	@Override
	protected boolean typeAnywhere() {
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		// Typing anywhere goes into the search field.
		if (root.focused() != search) root.focus(search);
		return super.charTyped(event);
	}

	@Override
	public void onClose() {
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	/** The line as shown in chat, minus Stellar Chat's leading timestamp. */
	static Component withoutTimestamp(Component text) {
		List<Component> parts = text.getSiblings();
		if (parts.isEmpty() || !text.getContents().equals(Component.empty().getContents())
			|| !CHAT_TIME.matcher(parts.getFirst().getString()).matches()) return text;
		net.minecraft.network.chat.MutableComponent out = text.plainCopy().setStyle(text.getStyle());
		for (int i = 1; i < parts.size(); i++) out.append(parts.get(i));
		return out;
	}

	private void copy(StellarChat.Line line) {
		String text = ChatHeads.text(withoutTimestamp(line.text()));
		minecraft.keyboardHandler.setClipboard(text);
		root.toast(Toast.success("Copied", text));
	}

	// ------------------------------------------------------------------ nodes

	static final class Divider extends Node {
		@Override
		protected void draw(Ctx c) {
			Paint.hline(c.g, x, y, w, 1, Tokens.HAIRLINE);
		}
	}

	/** "12 lines" chip in the header. */
	final class Count extends Node {
		private String text() {
			return matchCount + (matchCount == 1 ? " line" : " lines");
		}

		@Override
		public float prefWidth() {
			return (float) Math.ceil(Text.width(TextRole.CAPTION, matchCount + " lines") + 14);
		}

		@Override
		protected void draw(Ctx c) {
			String t = text();
			float tw = Text.width(TextRole.CAPTION, t) + 14;
			float rx = x + w - tw;
			Paint.pill(c.g, rx, y, tw, h, Tokens.CHIP);
			Paint.outline(c.g, rx, y, tw, h, h / 2f, 1, Tokens.HAIRLINE);
			Text.drawCentered(c.g, TextRole.CAPTION, t, rx + tw / 2f, y + h / 2f, Tokens.TEXT_MUTED);
		}
	}

	/** Shown when there's nothing to list. */
	final class EmptyNote extends Node {
		@Override
		protected void draw(Ctx c) {
			float cx = x + w / 2f;
			float cy = y + Math.min(h / 2f, 46);
			Paint.circle(c.g, cx, cy - 12, 13, Tokens.RAISED);
			Icons.drawCentered(c.g, "chat-centered-text", Icons.Weight.BOLD, cx, cy - 12, 12, Tokens.TEXT_MUTED);
			String t = StellarChat.HISTORY.isEmpty() ? "Nothing in chat yet." : "No lines match.";
			Text.drawCentered(c.g, TextRole.LABEL, t, cx, cy + 10, Tokens.TEXT_LABEL);
		}
	}

	/** One chat line: time on the left, the message (with its colours) wrapped on the right. */
	final class Row extends Node {
		private final StellarChat.Line line;
		private final String time;
		private List<FormattedCharSequence> lines = List.of();
		private float builtFor = -1;
		private int builtGen = -1;

		Row(StellarChat.Line line) {
			this.line = line;
			this.time = TIME.format(new Date(line.at()));
		}

		private List<FormattedCharSequence> lines() {
			float tw = Math.max(20, w - TIME_W - 12);
			if (builtFor != tw || builtGen != Text.generation()) {
				Component styled = Component.empty().withStyle(Text.style(TextRole.SMALL)).append(withoutTimestamp(line.text()));
				lines = new ArrayList<>(Text.font().split(styled, (int) Math.floor(tw)));
				if (lines.isEmpty()) lines.add(FormattedCharSequence.EMPTY);
				builtFor = tw;
				builtGen = Text.generation();
			}
			return lines;
		}

		@Override
		public float prefHeight() {
			return lines().size() * TextRole.SMALL.lineHeight() + 6;
		}

		@Override
		public boolean interactive() {
			return true;
		}

		@Override
		public boolean mouseDown(float lx, float ly, int button) {
			return button == 0;
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			if (inside) {
				Sfx.click();
				copy(line);
			}
		}

		@Override
		protected void draw(Ctx c) {
			float hv = hoverAmount();
			if (hv > 0.01f) Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL, Theme.withAlpha(0xFFFFFF, Math.round(0x14 * hv)));
			float lh = TextRole.SMALL.lineHeight();
			Text.drawMid(c.g, TextRole.CAPTION, time, x + 5, y + 3 + lh / 2f, Theme.mix(Tokens.TEXT_FAINT, Tokens.TEXT_MUTED, hv));
			List<FormattedCharSequence> ls = lines();
			for (int i = 0; i < ls.size(); i++) Text.drawMid(c.g, TextRole.SMALL, ls.get(i), x + TIME_W + 6, y + 3 + i * lh + lh / 2f, Tokens.TEXT_BODY);
		}
	}
}
