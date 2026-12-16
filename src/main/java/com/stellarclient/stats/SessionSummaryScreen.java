package com.stellarclient.stats;

import com.stellarclient.hud.Stats;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.TextBlock;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Shown when you leave a world or server: how the session went. */
public class SessionSummaryScreen extends UiScreen {
	private final Screen parent;
	private final StatBlock session;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final TextBlock title = root.tree.add(new TextBlock("SESSION SUMMARY", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final TextBlock subtitle;
	private final IconButton close = root.tree.add(new IconButton(Icons.CLOSE, this::onClose).style(IconButton.Style.CLOSE).tooltip("Close"));
	private final Node divider = root.tree.add(new StatisticsScreen.Divider());
	private final StatGrid grid;
	private final Button all = root.tree.add(Button.secondary("All statistics", this::openAll).icon("chart-bar"));
	private final Button done = root.tree.add(Button.primary("Continue", this::onClose));

	public SessionSummaryScreen(Screen parent, StatBlock session) {
		super(Component.literal("Session summary"));
		this.parent = parent;
		this.session = session;
		subtitle = root.tree.add(new TextBlock("You played for " + Stats.duration(session.playMs), TextRole.SMALL, Tokens.TEXT_LABEL));
		grid = root.tree.add(new StatGrid(() -> StatCards.summary(session), 3));
	}

	private void openAll() {
		minecraft.gui.setScreen(new StatisticsScreen(parent).allTime(true));
	}

	@Override
	protected void layout(int w, int h) {
		float pw = Math.min(w - 20, 360);
		float px0 = Math.round((w - pw) / 2f);
		float inner = pw - Tokens.PAD_PANEL * 2;
		float headH = 10 + TextRole.HEADING.lineHeight() + TextRole.SMALL.lineHeight() + 8;
		float ph = headH + 1 + 10 + grid.prefHeight() + 12 + Tokens.H_CONTROL + Tokens.PAD_PANEL;
		ph = Math.min(ph, h - 20);
		panel.bounds(px0, Math.round((h - ph) / 2f), pw, ph);
		float px = panel.x + Tokens.PAD_PANEL;
		title.bounds(px, panel.y + 10, inner - 24, TextRole.HEADING.lineHeight());
		subtitle.bounds(px, title.bottom(), inner - 24, TextRole.SMALL.lineHeight());
		close.bounds(panel.right() - Tokens.PAD_PANEL - Tokens.H_CONTROL, panel.y + 10, Tokens.H_CONTROL, Tokens.H_CONTROL);
		divider.bounds(panel.x, panel.y + headH, pw, 1);
		grid.bounds(px, divider.y + 11, inner, grid.prefHeight());
		float by = panel.bottom() - Tokens.PAD_PANEL - Tokens.H_CONTROL;
		float bw = (inner - 6) / 2f;
		all.bounds(px, by, bw, Tokens.H_CONTROL);
		done.bounds(px + bw + 6, by, bw, Tokens.H_CONTROL);
	}

	@Override
	public void onClose() {
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}
}
