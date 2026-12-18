package com.stellarclient.sync;

import com.stellarclient.config.StellarConfig;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.social.SocialClient;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Spring;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Modal;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.Toggle;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Stellar Sync: back up now, restore, and automatic backups. */
public class SyncScreen extends UiScreen {
	private static final SimpleDateFormat WHEN = new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.ROOT);

	private final Screen parent;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("SYNC", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final Node divider = root.tree.add(new Divider());
	private final TextBlock intro = root.tree.add(new TextBlock("Your settings, HUD layout, profiles, waypoints, wardrobe and statistics, "
		+ "saved to your Stellar account. Restore them on any PC you play on.", TextRole.BODY, Tokens.TEXT_LABEL).wrap());
	private final StatusCard status = root.tree.add(new StatusCard());
	private final Button backup = root.tree.add(Button.primary("Back up now", () -> StellarSync.push(false)).icon("cloud-arrow-up"));
	private final Button restore = root.tree.add(Button.secondary("Restore from cloud", this::confirmRestore).icon(Icons.RESET));
	private final AutoRow auto = root.tree.add(new AutoRow());
	private final TextBlock message = root.tree.add(new TextBlock("", TextRole.SMALL, Tokens.accent2()));

	public SyncScreen(Screen parent) {
		super(Component.literal("Stellar Sync"));
		this.parent = parent;
	}

	@Override
	protected void onOpened() {
		StellarSync.refresh();
		status.enter(0);
		backup.enter(Tokens.STAGGER_MS * 2);
		restore.enter(Tokens.STAGGER_MS * 3);
		auto.enter(Tokens.STAGGER_MS * 4);
	}

	/** Asks before replacing the settings with the cloud copy (the Restore button; public for the game test). */
	public void confirmRestore() {
		Modal.confirm(root, "Replace your settings?", "Your current settings, HUD layout, profiles, waypoints, wardrobe and statistics "
			+ "are replaced with the cloud copy.", "Restore", StellarSync::restore);
	}

	@Override
	protected void layout(int w, int h) {
		float pw = Math.min(w - 20, 360);
		float px0 = Math.round((w - pw) / 2f);
		float px = px0 + Tokens.PAD_PANEL;
		float cw = pw - Tokens.PAD_PANEL * 2;
		intro.bounds(px, 0, cw, 0);
		float introH = intro.prefHeight();
		float headH = 10 + Tokens.H_CONTROL + 8;
		float ph = headH + 1 + 10 + introH + 10 + 38 + 10 + Tokens.H_CONTROL + 12 + 22 + 6 + TextRole.SMALL.lineHeight() + 8;
		ph = Math.min(ph, h - 20);
		panel.bounds(px0, Math.round((h - ph) / 2f), pw, ph);
		float hy = panel.y + 10;
		back.bounds(px, hy, Tokens.H_CONTROL, Tokens.H_CONTROL);
		title.bounds(back.right() + 8, hy + (Tokens.H_CONTROL - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		divider.bounds(panel.x, panel.y + headH, pw, 1);
		float y = divider.y + 11;
		intro.bounds(px, y, cw, introH);
		y = intro.bottom() + 10;
		status.bounds(px, y, cw, 38);
		y = status.bottom() + 10;
		float bw = (cw - 6) / 2f;
		backup.bounds(px, y, bw, Tokens.H_CONTROL);
		restore.bounds(px + bw + 6, y, bw, Tokens.H_CONTROL);
		y = backup.bottom() + 12;
		auto.bounds(px, y, cw, 22);
		message.bounds(px, auto.bottom() + 6, cw, TextRole.SMALL.lineHeight());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		boolean online = SocialClient.online();
		backup.enabled = online;
		restore.enabled = online;
		if (!StellarSync.status.equals(message.text())) message.setText(StellarSync.status);
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	@Override
	public void onClose() {
		StellarConfig.save();
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	// ------------------------------------------------------------------ nodes

	static final class Divider extends Node {
		@Override
		protected void draw(Ctx c) {
			Paint.hline(c.g, x, y, w, 1, Tokens.HAIRLINE);
		}
	}

	/** Connection state and the time of the last backup. */
	static final class StatusCard extends Node {
		private final Spring pulse = Spring.slow();

		@Override
		protected void draw(Ctx c) {
			boolean online = SocialClient.online();
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Tokens.RAISED);
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
			int tint = online ? Tokens.SUCCESS : Tokens.DANGER;
			float ix = x + 8;
			float is = h - 16;
			Paint.rect(c.g, ix, y + 8, is, is, Tokens.R_CONTROL, Theme.withAlpha(tint, 0x24));
			Icons.drawCentered(c.g, online ? "cloud-arrow-up" : "cloud-slash", Icons.Weight.BOLD, ix + is / 2f, y + h / 2f, 12, tint);
			float tx = ix + is + 9;
			String head = online ? "Connected to Stellar Social" : SocialClient.unavailableText();
			Text.drawEllipsized(c.g, TextRole.STRONG, head, tx, y + h / 2f - 5, w - (tx - x) - 20, Tokens.TEXT);
			String last = StellarSync.cloudAt > 0 ? "Last backup: " + WHEN.format(new Date(StellarSync.cloudAt))
				: online ? "No backup yet" : "Connect to back up or restore";
			Text.drawEllipsized(c.g, TextRole.SMALL, last, tx, y + h / 2f + 6, w - (tx - x) - 20, Tokens.TEXT_LABEL);
			float glow = pulse.update(online ? 1 : 0, c.dt);
			float dx = x + w - 12;
			if (glow > 0.01f) Paint.glow(c.g, dx, y + h / 2f, 6, 6, Theme.withAlpha(Tokens.SUCCESS, Math.round(0x50 * glow)));
			Paint.circle(c.g, dx, y + h / 2f, 2.5f, tint);
		}
	}

	/** "Back up automatically" with a switch; the whole row toggles. */
	static final class AutoRow extends Node {
		private final Toggle toggle = add(Toggle.of(Modules.SYNC.auto));

		@Override
		protected void layout() {
			toggle.bounds(x + w - Tokens.TOGGLE_W - 8, y, Tokens.TOGGLE_W, h);
		}

		@Override
		protected void draw(Ctx c) {
			Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL, Tokens.CHIP);
			Icons.drawCentered(c.g, "clock-countdown", Icons.Weight.BOLD, x + 12, y + h / 2f, 9, Tokens.TEXT_MUTED);
			Text.drawEllipsized(c.g, TextRole.LABEL, "Back up automatically every few minutes", x + 22, y + h / 2f, w - 22 - Tokens.TOGGLE_W - 16, Tokens.TEXT_BODY);
		}
	}
}
