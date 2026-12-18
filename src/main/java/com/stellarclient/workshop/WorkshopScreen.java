package com.stellarclient.workshop;

import com.stellarclient.hud.Theme;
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
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.FilterTabs;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Modal;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.Pill;
import com.stellarclient.ui.widgets.SearchField;
import com.stellarclient.ui.widgets.Segmented;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.TextField;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Stellar Workshop: browse what other players share, install it in one click, or share your own. */
public class WorkshopScreen extends UiScreen {
	private static final float HEADER = 18;
	private static final float CARD_H = 58;
	private static final float CARD_GAP = 8;

	private final Screen parent;
	private Workshop.Kind kind = Workshop.Kind.HUD;
	private boolean newest;
	private boolean mine;
	private boolean requested;
	private List<Workshop.Item> shown;
	private List<String> shownIds = List.of();
	private int columns = 2;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("WORKSHOP", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final TextBlock subtitle = root.tree.add(new TextBlock("Setups shared by Stellar players", TextRole.SMALL, Tokens.TEXT_MUTED));
	private final Button share = root.tree.add(Button.primary("Share yours", this::openShare).icon("cloud-arrow-up"));
	private final FilterTabs tabs;
	private final SearchField search = root.tree.add(new SearchField("Search"));
	private final TextBlock results = root.tree.add(new TextBlock("", TextRole.SMALL, Tokens.TEXT_LABEL));
	private final Segmented sort = root.tree.add(new Segmented(List.of("Popular", "Newest"), () -> newest ? "Newest" : "Popular", s -> {
		newest = s.equals("Newest");
		refresh();
	}));
	private final Pill mineFilter = root.tree.add(new Pill("Mine", () -> {
		mine = !mine;
		refresh();
	}));
	private final ScrollPanel list = root.tree.add(new ScrollPanel());
	private final List<Card> cards = new ArrayList<>();
	private final EmptyState empty = root.tree.add(new EmptyState());

	public WorkshopScreen(Screen parent) {
		super(Component.literal("Stellar Workshop"));
		this.parent = parent;
		List<String> names = new ArrayList<>();
		for (Workshop.Kind k : Workshop.Kind.values()) names.add(k.displayName);
		tabs = root.tree.add(new FilterTabs(names, () -> kind.displayName, n -> {
			for (Workshop.Kind k : Workshop.Kind.values()) if (k.displayName.equals(n) && k != kind) {
				kind = k;
				refresh();
			}
		}));
		for (Workshop.Kind k : Workshop.Kind.values()) tabs.icon(k.displayName, icon(k));
		mineFilter.icon(Icons.PROFILES).selected(() -> mine);
		mineFilter.tooltip("Only what you've shared");
		search.maxLength(40);
		search.onEnter(this::refresh);
		search.onChange(s -> {
			if (s.isEmpty()) refresh();
		});
		share.tooltip("Share what you're using now");
		list.bottomPad = 4;
	}

	public WorkshopScreen kind(Workshop.Kind kind) {
		this.kind = kind;
		return this;
	}

	private static String icon(Workshop.Kind k) {
		return switch (k) {
			case HUD -> Icons.EDIT_HUD;
			case CROSSHAIR -> "crosshair";
			case THEME -> "palette";
			case CONFIG -> "sliders-horizontal";
		};
	}

	private void refresh() {
		list.scrollTo(0, true);
		requested = SocialClient.online();
		Workshop.list(kind, newest, search.value().trim(), mine);
	}

	@Override
	protected void onOpened() {
		refresh();
	}

	@Override
	public void tick() {
		// Ask again once Stellar Social connects.
		if (!requested && SocialClient.online()) refresh();
		syncCards();
	}

	// ------------------------------------------------------------------ cards

	/** Rebuilds the cards when the list changes; an update to one item (a like) just swaps its data. */
	private void syncCards() {
		List<Workshop.Item> items = SocialClient.online() ? Workshop.items : List.of();
		if (items == shown) return;
		shown = items;
		List<String> ids = items.stream().map(Workshop.Item::id).toList();
		if (ids.equals(shownIds)) {
			for (int i = 0; i < cards.size(); i++) cards.get(i).item = items.get(i);
		} else {
			shownIds = ids;
			for (Card c : cards) list.remove(c);
			cards.clear();
			for (int i = 0; i < items.size(); i++) {
				Card c = list.add(new Card(items.get(i)));
				c.enter(Math.min(i * Tokens.STAGGER_MS, Tokens.STAGGER_MAX_MS));
				cards.add(c);
			}
			layoutCards();
		}
		updateResults();
	}

	private void layoutCards() {
		float x = list.x + 2, w = list.w - 4;
		float cw = (w - CARD_GAP * (columns - 1)) / columns;
		for (int i = 0; i < cards.size(); i++) {
			int col = i % columns, row = i / columns;
			cards.get(i).bounds(Math.round(x + col * (cw + CARD_GAP)), list.y + 2 + row * (CARD_H + CARD_GAP), Math.round(cw), CARD_H);
		}
		list.fitContent();
	}

	private void updateResults() {
		boolean online = SocialClient.online();
		String noun = kind == Workshop.Kind.HUD ? "HUD layout" : kind.displayName.toLowerCase(Locale.ROOT).replaceFirst("s$", "");
		int n = cards.size();
		String text = !online ? "Offline" : Workshop.loading && n == 0 ? "Loading..." : n + " " + noun + (n == 1 ? "" : "s");
		if (online && !Workshop.status.isEmpty()) text += "  ·  " + Workshop.status;
		results.setText(text);
		share.visible = sort.visible = mineFilter.visible = online;
		empty.visible = cards.isEmpty();
	}

	// ------------------------------------------------------------------ layout

	@Override
	protected void layout(int w, int h) {
		float pw = Math.min(w - 20, 600);
		float ph = Math.min(h - 16, 360);
		panel.bounds(Math.round((w - pw) / 2f), Math.round((h - ph) / 2f), pw, ph);
		float px = panel.x + Tokens.PAD_PANEL;
		float cw = pw - Tokens.PAD_PANEL * 2;
		float hy = panel.y + 10;
		back.bounds(px, hy, HEADER, HEADER);
		title.bounds(back.right() + 8, hy + (HEADER - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		float sw = share.prefWidth();
		share.bounds(px + cw - sw, hy, sw, HEADER);
		subtitle.bounds(title.right() + 8, hy + (HEADER - TextRole.SMALL.lineHeight()) / 2f + 1, Math.max(0, share.x - 8 - title.right() - 8),
			TextRole.SMALL.lineHeight());

		float ry = hy + HEADER + 10;
		float tabsW = tabs.prefWidth();
		tabs.bounds(px, ry, tabsW, Tokens.H_CONTROL);
		search.bounds(px + tabsW + 8, ry, cw - tabsW - 8, Tokens.H_CONTROL);

		float by = ry + Tokens.H_CONTROL + 8;
		float mw = mineFilter.prefWidth();
		mineFilter.bounds(px + cw - mw, by, mw, Tokens.H_SMALL);
		float sgw = sort.prefWidth();
		sort.bounds(mineFilter.x - 6 - sgw, by, sgw, Tokens.H_SMALL);
		results.bounds(px, by + (Tokens.H_SMALL - TextRole.SMALL.lineHeight()) / 2f, sort.x - 8 - px, TextRole.SMALL.lineHeight());

		float top = by + Tokens.H_SMALL + 6;
		float bottom = panel.bottom() - Tokens.PAD_PANEL + 4;
		columns = cw >= 300 ? 2 : 1;
		list.bounds(px - 2, top, cw + 4, bottom - top);
		list.edgeFade = inWorld() ? Tokens.PANEL : 0;
		empty.bounds(px, top, cw, bottom - top);
		layoutCards();
		updateResults();
	}

	// ------------------------------------------------------------------ sharing

	private String kindNoun() {
		return switch (kind) {
			case HUD -> "HUD layout";
			case CROSSHAIR -> "crosshair";
			case THEME -> "theme";
			case CONFIG -> "whole config";
		};
	}

	private void openShare() {
		if (!SocialClient.online()) return;
		Modal m = new Modal("Share your " + kindNoun(), "Shares what you're using right now. Anyone can install it.").width(240);
		ShareFields fields = m.content(new ShareFields(), Tokens.H_CONTROL * 2 + 6);
		Runnable send = () -> {
			String name = fields.name.value().trim();
			if (name.isEmpty()) {
				Sfx.error();
				root.focus(fields.name);
				return;
			}
			Workshop.publish(kind, name, fields.description.value().trim());
			m.close();
		};
		fields.name.onEnter(send);
		fields.description.onEnter(send);
		m.button(Button.secondary("Cancel", m::close).back());
		m.button(Button.primary("Share", send).icon("cloud-arrow-up"));
		root.open(m);
		root.focus(fields.name);
	}

	/** For tests: opens the share dialog. */
	public void testShare() {
		openShare();
	}

	/** The two fields of the share dialog. */
	private static final class ShareFields extends Node {
		final TextField name = add(new TextField("Name").maxLength(32));
		final TextField description = add(new TextField("Short description (optional)").maxLength(120));

		@Override
		protected void layout() {
			name.bounds(x, y, w, Tokens.H_CONTROL);
			description.bounds(x, y + Tokens.H_CONTROL + 6, w, Tokens.H_CONTROL);
		}
	}

	@Override
	public void onClose() {
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	// ------------------------------------------------------------------ nodes

	/** One shared item: kind icon, name, author, description, likes, installs and the actions. */
	private final class Card extends Node {
		Workshop.Item item;
		private final IconButton heart;
		private final Button install;
		private final Button remove;

		Card(Workshop.Item item) {
			this.item = item;
			heart = add(new IconButton(Icons.HEART, () -> Workshop.like(this.item)).style(IconButton.Style.GHOST)
				.toggleIcon(Icons.HEART, Tokens.DANGER, () -> this.item.liked()).tooltip("Like"));
			install = add(Button.secondary("Install", () -> Workshop.install(this.item)));
			remove = add(Button.danger("Delete", () -> Modal.confirmDanger(root, "Delete " + this.item.name() + "?",
				"It's removed from the Workshop for everyone. You can't undo this.", "Delete", () -> Workshop.delete(this.item))));
			install.tooltip("Apply it to your settings");
		}

		@Override
		protected void layout() {
			float by = y + h - 8 - Tokens.H_SMALL;
			heart.bounds(x + 6, by, Tokens.H_SMALL, Tokens.H_SMALL);
			float iw = Math.max(44, install.prefWidth());
			install.bounds(x + w - 8 - iw, by, iw, Tokens.H_SMALL);
			float dw = remove.prefWidth();
			remove.bounds(install.x - 4 - dw, by, dw, Tokens.H_SMALL);
		}

		@Override
		protected void draw(Ctx c) {
			remove.visible = item.mine();
			float hv = hoverAmount();
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Theme.mix(Tokens.SURFACE, Tokens.CARD_HOVER, hv * 0.6f));
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Theme.mix(Tokens.CARD_OUTLINE, Tokens.CARD_OUTLINE_HOVER, hv));
			// Kind icon tile.
			float tx = x + 8, ty = y + 8, ts = 24;
			Paint.rect(c.g, tx, ty, ts, ts, Tokens.R_CONTROL, Tokens.accentDim());
			Icons.drawCentered(c.g, icon(item.kind()), Icons.Weight.FILL, tx + ts / 2f, ty + ts / 2f, 12, Tokens.accentHover());
			float textX = tx + ts + 8;
			float right = x + w - 8;
			String by = "by " + item.author();
			float byW = Math.min(Text.width(TextRole.CAPTION, by), (right - textX) * 0.45f);
			Text.drawEllipsized(c.g, TextRole.CAPTION, by, right - byW, ty + 5, byW + 0.5f, Tokens.TEXT_MUTED);
			Text.drawEllipsized(c.g, TextRole.STRONG, item.name(), textX, ty + 5, right - byW - 6 - textX, Tokens.TEXT);
			String desc = item.description().isEmpty() ? "No description." : item.description();
			Text.drawEllipsized(c.g, TextRole.SMALL, desc, textX, ty + 17, right - textX, item.description().isEmpty() ? Tokens.TEXT_FAINT : Tokens.TEXT_LABEL);
			// Likes and installs next to the heart.
			float mid = heart.y + heart.h / 2f;
			float sx = heart.right() + 2;
			String likes = Integer.toString(item.likes());
			Text.drawMid(c.g, TextRole.CAPTION, likes, sx, mid, item.liked() ? Tokens.TEXT_BODY : Tokens.TEXT_MUTED);
			sx += Text.width(TextRole.CAPTION, likes) + 10;
			Icons.draw(c.g, "package", Icons.Weight.BOLD, sx, mid - Tokens.ICON_SM / 2f, Tokens.ICON_SM, Tokens.TEXT_MUTED);
			Text.drawMid(c.g, TextRole.CAPTION, item.downloads() + (item.downloads() == 1 ? " install" : " installs"), sx + Tokens.ICON_SM + 3, mid,
				Tokens.TEXT_MUTED);
		}
	}

	/** Offline, loading or nothing to show. */
	private final class EmptyState extends Node {
		@Override
		protected void draw(Ctx c) {
			boolean online = SocialClient.online();
			String icon;
			String head;
			String body;
			if (!online) {
				icon = "cloud-slash";
				head = SocialClient.unavailableText();
				body = "The Workshop needs it to browse and share. Try again later.";
			} else if (Workshop.loading) {
				icon = "hourglass-medium";
				head = "Loading...";
				body = "";
			} else if (mine) {
				icon = icon(kind);
				head = "Nothing shared yet";
				body = "You haven't shared any " + kindNoun() + "s yet.";
			} else {
				icon = icon(kind);
				head = "Nothing here yet";
				body = search.value().isBlank() ? "Be the first to share one!" : "Nothing matches your search.";
			}
			float cx = x + w / 2f, cy = y + h / 2f - 6;
			Paint.circle(c.g, cx, cy - 14, 14, Tokens.RAISED);
			Icons.drawCentered(c.g, icon, Icons.Weight.FILL, cx, cy - 14, Tokens.ICON_LG, Tokens.TEXT_MUTED);
			Text.drawCentered(c.g, TextRole.SUBTITLE, head, cx, cy + 10, Tokens.TEXT);
			if (!body.isEmpty()) Text.drawCentered(c.g, TextRole.SMALL, body, cx, cy + 22, Tokens.TEXT_LABEL);
		}
	}
}
