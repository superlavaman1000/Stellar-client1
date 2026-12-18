package com.stellarclient.chat;

import com.stellarclient.config.StellarConfig;
import com.stellarclient.data.ServerRules;
import com.stellarclient.module.Module;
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
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.Toggle;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The editor shared by Auto Text, Auto GG and Kits: a glass panel with back, the title, an Enabled switch and an
 * Add button, optional fields above a scrolling list of editable rows, an empty state and a hint line.
 */
public abstract class MacroListScreen extends UiScreen {
	protected static final float HEADER = 18;
	protected static final float ROW_H = 24;

	protected final Screen parent;
	protected final Module module;
	private boolean built;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title;
	private final TextBlock subtitle;
	private final TextBlock enabledLabel = root.tree.add(new TextBlock("Enabled", TextRole.LABEL, Tokens.TEXT_LABEL));
	private final Toggle enabledToggle;
	protected final Button addButton;
	protected final ScrollPanel list = root.tree.add(new ScrollPanel());
	protected final List<Node> rows = new ArrayList<>();
	private final Footer footer = root.tree.add(new Footer());

	protected MacroListScreen(Screen parent, Module module, String heading, String sub, String addText) {
		super(Component.literal(module.name()));
		this.parent = parent;
		this.module = module;
		title = root.tree.add(new TextBlock(heading, TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
		subtitle = root.tree.add(new TextBlock(sub, TextRole.SMALL, Tokens.TEXT_MUTED));
		enabledToggle = root.tree.add(new Toggle(() -> module.enabled, v -> {
			module.setEnabled(v);
			StellarConfig.save();
		}));
		addButton = root.tree.add(Button.primary(addText, this::addItem));
		list.bottomPad = 4;
	}

	/** Builds one node per item, in order. */
	protected abstract List<Node> buildRows();

	/** Adds an item (then call {@link #rebuild}). */
	protected abstract void addItem();

	protected abstract String hint();

	protected abstract String emptyTitle();

	protected abstract String emptyBody();

	/** Height of the fields between the header and the list (0 for none). */
	protected float extraHeight() {
		return 0;
	}

	/** Places the fields between the header and the list. */
	protected void layoutExtra(float x, float y, float w) {
	}

	/** Extra header buttons, placed left of Add (right to left). */
	protected List<Node> headerButtons() {
		return List.of();
	}

	protected void rebuild() {
		if (minecraft == null) return;
		built = true;
		for (Node n : rows) list.remove(n);
		rows.clear();
		for (Node n : buildRows()) rows.add(list.add(n));
		layoutRows();
	}

	private void layoutRows() {
		float y = list.y;
		for (Node n : rows) {
			n.bounds(list.x + 4, y, list.w - 14, ROW_H);
			y += ROW_H;
		}
		list.fitContent();
	}

	@Override
	protected void layout(int w, int h) {
		if (!built) rebuild();
		float pw = Math.min(w - 20, 440);
		float ph = Math.min(h - 16, 320);
		panel.bounds(Math.round((w - pw) / 2f), Math.round((h - ph) / 2f), pw, ph);
		float px = panel.x + Tokens.PAD_PANEL;
		float cw = pw - Tokens.PAD_PANEL * 2;
		float hy = panel.y + 10;
		back.bounds(px, hy, HEADER, HEADER);
		title.bounds(back.right() + 8, hy + (HEADER - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());

		float rx = px + cw;
		float aw = addButton.prefWidth();
		addButton.bounds(rx - aw, hy, aw, HEADER);
		rx = addButton.x - 6;
		for (Node b : headerButtons()) {
			float bw = b.prefWidth();
			b.bounds(rx - bw, hy, bw, HEADER);
			rx = b.x - 6;
		}
		enabledToggle.bounds(rx - Tokens.TOGGLE_W, hy + (HEADER - Tokens.TOGGLE_H) / 2f, Tokens.TOGGLE_W, Tokens.TOGGLE_H);
		float lw = enabledLabel.prefWidth();
		enabledLabel.bounds(enabledToggle.x - 5 - lw, hy + (HEADER - TextRole.LABEL.lineHeight()) / 2f, lw, TextRole.LABEL.lineHeight());
		subtitle.bounds(title.right() + 8, hy + (HEADER - TextRole.SMALL.lineHeight()) / 2f + 1,
			Math.max(0, enabledLabel.x - 8 - title.right() - 8), TextRole.SMALL.lineHeight());

		float top = hy + HEADER + 8;
		float extra = extraHeight();
		if (extra > 0) {
			layoutExtra(px, top, cw);
			top += extra + 4;
		}
		float footerH = 10;
		float bottom = panel.bottom() - Tokens.PAD_PANEL - footerH - 4;
		list.bounds(px - 4, top, cw + 8, bottom - top);
		list.edgeFade = inWorld() ? Tokens.PANEL : 0;
		footer.bounds(px, panel.bottom() - Tokens.PAD_PANEL - footerH + 2, cw, footerH);
		layoutRows();
	}

	@Override
	public void onClose() {
		StellarConfig.save();
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	/** A row's hover wash, shared by the subclasses' rows. */
	protected static void rowBackground(Ctx c, Node n) {
		float hv = n.hoverAmount();
		if (hv > 0.01f) Paint.rect(c.g, n.x, n.y + 1, n.w, n.h - 2, Tokens.R_CONTROL, com.stellarclient.hud.Theme.withAlpha(0xFFFFFF, Math.round(0x0C * hv)));
	}

	/** The hint (or why the server switched this off), and the empty-list message. */
	private final class Footer extends Node {
		@Override
		protected void draw(Ctx c) {
			float mid = y + h / 2f;
			String blocked = ServerRules.blockedNote(module);
			String text = blocked != null ? blocked : hint();
			int col = blocked != null ? Tokens.WARNING : Tokens.TEXT_FAINT;
			Icons.draw(c.g, blocked != null ? Icons.WARNING : Icons.INFO, Icons.Weight.BOLD, x, mid - Tokens.ICON_SM / 2f, Tokens.ICON_SM, col);
			Text.drawEllipsized(c.g, TextRole.SMALL, text, x + Tokens.ICON_SM + 4, mid, w - Tokens.ICON_SM - 4, blocked != null ? Tokens.WARNING : Tokens.TEXT_LABEL);
			if (rows.isEmpty()) {
				float cx = list.x + list.w / 2f, cy = list.y + list.h / 2f - 6;
				Paint.circle(c.g, cx, cy - 14, 14, Tokens.RAISED);
				Icons.drawCentered(c.g, Icons.module(module), Icons.Weight.BOLD, cx, cy - 14, Tokens.ICON_LG, Tokens.TEXT_MUTED);
				Text.drawCentered(c.g, TextRole.SUBTITLE, emptyTitle(), cx, cy + 10, Tokens.TEXT);
				Text.drawCentered(c.g, TextRole.SMALL, emptyBody(), cx, cy + 22, Tokens.TEXT_MUTED);
			}
		}
	}
}
