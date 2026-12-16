package com.stellarclient.stats;

import com.stellarclient.hud.Stats;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Spring;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.ScrollPanel;
import com.stellarclient.ui.core.Stack;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Modal;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.Segmented;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.Toast;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Stellar Statistics: this session or all-time, with a week of playtime and your most played servers. */
public class StatisticsScreen extends UiScreen {
	private static final float SIDE_W = 150;

	private final Screen parent;
	private boolean allTime;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("STATISTICS", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final Segmented mode;
	private final Node divider = root.tree.add(new Divider());
	private final ScrollPanel scroll = root.tree.add(new ScrollPanel());
	private final Stack stack = scroll.add(new Stack(5));
	private final StatGrid pvp;
	private final StatGrid general;
	private final TextBlock hint = new TextBlock("Join a world to start a session.", TextRole.SMALL, Tokens.TEXT_MUTED);
	private final TextBlock note = new TextBlock("~ estimated from what your client can see", TextRole.CAPTION, Tokens.TEXT_FAINT);

	private final Panel side = root.tree.add(new Panel(Panel.Style.CARD));
	private final TextBlock weekTitle = root.tree.add(new TextBlock("LAST 7 DAYS", TextRole.CAPTION, Tokens.TEXT_MUTED).tracking(0.6f));
	private final WeekChart week = root.tree.add(new WeekChart());
	private final TextBlock serversTitle = root.tree.add(new TextBlock("MOST PLAYED", TextRole.CAPTION, Tokens.TEXT_MUTED).tracking(0.6f));
	private final ServerList servers = root.tree.add(new ServerList());
	private final Button reset = root.tree.add(Button.danger("Reset statistics", this::confirmReset).icon(Icons.RESET));

	public StatisticsScreen(Screen parent) {
		super(Component.literal("Stellar Statistics"));
		this.parent = parent;
		mode = root.tree.add(new Segmented(List.of("Session", "All time"), () -> allTime ? "All time" : "Session", v -> allTime(v.equals("All time"))));
		scroll.autoFit = true;
		scroll.bottomPad = 2;
		stack.add(new TextBlock("PVP", TextRole.CAPTION, Tokens.TEXT_MUTED).tracking(0.6f));
		pvp = stack.add(new StatGrid(() -> StatCards.pvp(block()), 4));
		stack.add(new Node().size(0, 4));
		stack.add(new TextBlock("GENERAL", TextRole.CAPTION, Tokens.TEXT_MUTED).tracking(0.6f));
		general = stack.add(new StatGrid(() -> StatCards.general(block()), 4));
		stack.add(note);
		stack.add(hint);
	}

	public StatisticsScreen allTime(boolean on) {
		if (on != allTime) {
			allTime = on;
			pvp.replay();
			general.replay();
			if (width > 0) layout(width, height);
		}
		return this;
	}

	private StatBlock block() {
		return allTime ? StellarStats.total() : StellarStats.session();
	}

	/** Asks before clearing every statistic (the Reset button; public for the game test). */
	public void confirmReset() {
		Modal.confirmDanger(root, "Reset statistics?", "This clears every all-time statistic, your playtime history and most played servers. "
			+ "You can't undo this.", "Reset", () -> {
				StellarStats.reset();
				root.toast(Toast.success("Statistics reset", "Every counter starts from zero."));
			});
	}

	@Override
	protected void layout(int w, int h) {
		float pw = Math.min(w - 20, 520);
		float ph = Math.min(h - 16, 320);
		panel.bounds(Math.round((w - pw) / 2f), Math.round((h - ph) / 2f), pw, ph);
		float px = panel.x + Tokens.PAD_PANEL;
		float cw = pw - Tokens.PAD_PANEL * 2;
		float hy = panel.y + 10;
		back.bounds(px, hy, Tokens.H_CONTROL, Tokens.H_CONTROL);
		title.bounds(back.right() + 8, hy + (Tokens.H_CONTROL - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		mode.bounds(px + cw - mode.prefWidth(), hy + (Tokens.H_CONTROL - Tokens.H_SMALL) / 2f, mode.prefWidth(), Tokens.H_SMALL);
		divider.bounds(panel.x, hy + Tokens.H_CONTROL + 8, pw, 1);

		float top = divider.y + 9;
		float footer = panel.bottom() - 4;
		hint.visible = !allTime && minecraft != null && minecraft.level == null;

		boolean sideOn = allTime;
		float leftW = sideOn ? cw - SIDE_W - 10 : cw;
		int cols = Math.max(2, (int) ((leftW + StatGrid.GAP) / (68 + StatGrid.GAP)));
		pvp.columns = Math.min(4, cols);
		general.columns = Math.min(4, cols);
		// The scroll area reaches into the padding on the right so its scrollbar never covers a tile.
		scroll.bounds(px - 4, top, leftW + 12, footer - 6 - top);
		stack.bounds(px, top, leftW, stack.prefHeight());

		side.visible = weekTitle.visible = week.visible = serversTitle.visible = servers.visible = reset.visible = sideOn;
		if (sideOn) {
			float sx = px + cw - SIDE_W;
			float sh = footer - 6 - top;
			side.bounds(sx, top, SIDE_W, sh);
			float ix = sx + 10;
			float iw = SIDE_W - 20;
			weekTitle.bounds(ix, top + 8, iw, TextRole.CAPTION.lineHeight());
			week.bounds(ix, weekTitle.bottom() + 4, iw, 62);
			serversTitle.bounds(ix, week.bottom() + 10, iw, TextRole.CAPTION.lineHeight());
			reset.bounds(ix, side.bottom() - 8 - Tokens.H_CONTROL, iw, Tokens.H_CONTROL);
			servers.bounds(ix, serversTitle.bottom() + 3, iw, Math.max(0, reset.y - 6 - serversTitle.bottom() - 3));
		}
	}

	@Override
	public void onClose() {
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	/** A hairline across the panel under the header. */
	static final class Divider extends Node {
		@Override
		protected void draw(Ctx c) {
			Paint.hline(c.g, x, y, w, 1, Tokens.HAIRLINE);
		}
	}

	/** Seven days of playtime as rounded bars; today in the accent; hover a bar for its time. */
	static final class WeekChart extends Node {
		private final Spring[] bars = new Spring[7];

		WeekChart() {
			for (int i = 0; i < 7; i++) bars[i] = Spring.smooth();
		}

		@Override
		protected void draw(Ctx c) {
			long[] days = StellarStats.lastWeek();
			long max = 1;
			for (long v : days) max = Math.max(max, v);
			float labelH = TextRole.CAPTION.lineHeight();
			float chartH = h - labelH - 2;
			float gap = 4;
			float bw = (w - gap * 6) / 7;
			LocalDate today = LocalDate.now();
			float mx = c.mouseX(this);
			float my = c.mouseY(this);
			int hover = -1;
			for (int i = 0; i < 7; i++) {
				float bx = x + i * (bw + gap);
				if (mx >= bx - gap / 2 && mx < bx + bw + gap / 2 && my >= y && my < y + h) hover = i;
			}
			for (int i = 0; i < 7; i++) {
				float bx = x + i * (bw + gap);
				float target = (float) days[i] / max;
				float f = bars[i].update(target, c.dt);
				Paint.rect(c.g, bx, y, bw, chartH, Tokens.R_CONTROL, 0x0DFFFFFF);
				float bh = Math.max(days[i] > 0 ? 2 : 0, (chartH) * f);
				int color = i == 6 ? Tokens.accent() : Theme.withAlpha(Tokens.accent(), i == hover ? 0xCC : 0x66);
				if (bh > 0) Paint.rect(c.g, bx, y + chartH - bh, bw, bh, Tokens.R_CONTROL, color);
				String day = today.minusDays(6 - i).getDayOfWeek().getDisplayName(TextStyle.NARROW, Locale.ROOT);
				Text.drawCentered(c.g, TextRole.CAPTION, day, bx + bw / 2f, y + chartH + 2 + labelH / 2f, i == 6 || i == hover ? Tokens.TEXT : Tokens.TEXT_FAINT);
			}
			if (hover >= 0) {
				String t = Stats.duration(days[hover]);
				float tw = Text.width(TextRole.CAPTION, t) + 8;
				float bx = x + hover * (bw + gap) + bw / 2f;
				float tx = Math.max(x, Math.min(x + w - tw, bx - tw / 2f));
				Paint.rect(c.g, tx, y + 2, tw, 11, Tokens.R_CONTROL, Tokens.TOOLTIP);
				Text.drawCentered(c.g, TextRole.CAPTION, t, tx + tw / 2f, y + 7.5f, Tokens.TEXT);
			}
		}
	}

	/** The most played servers, name left and time right. */
	static final class ServerList extends Node {
		@Override
		protected void draw(Ctx c) {
			List<Map.Entry<String, Long>> list = new ArrayList<>(StellarStats.servers().entrySet());
			list.sort(Map.Entry.<String, Long>comparingByValue().reversed());
			boolean hide = Modules.STREAMER.hidesServer();
			float rowH = 13;
			int rows = Math.min(list.size(), Math.max(0, (int) (h / rowH)));
			if (list.isEmpty()) {
				Text.drawMid(c.g, TextRole.SMALL, "Nothing yet.", x, y + rowH / 2f, Tokens.TEXT_FAINT);
				return;
			}
			for (int i = 0; i < Math.min(4, rows); i++) {
				var e = list.get(i);
				float ry = y + i * rowH;
				String key = e.getKey();
				String name = key.equalsIgnoreCase("singleplayer") ? "Singleplayer" : hide ? "Server " + (i + 1) : key;
				String time = Stats.duration(e.getValue());
				float tw = Text.width(TextRole.SMALL, time);
				Text.drawEllipsized(c.g, TextRole.SMALL, name, x, ry + rowH / 2f, w - tw - 6, Tokens.TEXT_BODY);
				Text.drawRight(c.g, TextRole.SMALL, time, x + w, ry + rowH / 2f, Tokens.TEXT_MUTED);
				if (i < Math.min(4, rows) - 1) Paint.hline(c.g, x, ry + rowH, w, 1, Tokens.HAIRLINE);
			}
		}
	}
}
