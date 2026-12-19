package com.stellarclient.connection;

import com.stellarclient.hud.Theme;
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
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.TextBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;

/**
 * The version picker: Auto across the top, then one tile per Minecraft version (newest first). For a server
 * (from Add/Edit Server) it sets that server's own choice; without one (the Stellar menu, the multiplayer and
 * Direct Connect screens) it sets the default. Picking closes it. Without ViaFabricPlus the tiles are greyed
 * out and the footer says where to get it.
 */
public final class ServerVersionScreen extends UiScreen {
	private static final int COLUMNS = 4;
	private static final float HEADER = 18;
	private static final float AUTO_H = 30;
	private static final float TILE_H = 22;
	private static final float GAP = 4;

	private final Screen parent;
	private final ServerData server;
	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("SERVER VERSION", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final TextBlock subtitle;
	private final Tile auto;
	private final List<Tile> tiles = new ArrayList<>();
	private final Footer footer = root.tree.add(new Footer());

	/** server: the server whose own choice this sets, or null for the default. */
	public ServerVersionScreen(Screen parent, ServerData server) {
		super(Component.literal("Server version"));
		this.parent = parent;
		this.server = server;
		String sub = server == null ? "The default: for servers on Auto and for Direct Connect"
			: "For " + (server.name == null || server.name.isBlank() ? "this server" : server.name);
		subtitle = root.tree.add(new TextBlock(sub, TextRole.SMALL, Tokens.TEXT_MUTED));
		auto = root.tree.add(new Tile(ServerVersions.AUTO, autoCaption()));
		for (ServerVersions.Version v : ServerVersions.versions()) {
			String caption = v.name().equals(ServerVersions.gameVersion()) ? "Stellar's own" : null;
			tiles.add(root.tree.add(new Tile(v.name(), caption)));
		}
		boolean ok = ServerVersions.available();
		auto.enabled = ok;
		auto.tooltip(server == null ? "Stellar asks each server for its version and joins with that one"
			: "Use the default (" + ServerVersions.defaultChoice() + ")");
	}

	private String autoCaption() {
		if (server == null) return "Finds each server's version from the server list";
		String def = ServerVersions.defaultChoice();
		if (!ServerVersions.AUTO.equals(def)) return "Uses the default: " + def;
		String found = ServerVersions.detected(server);
		return found != null ? "Finds the server's version: " + found + " now" : "Finds the server's version when you join";
	}

	/** The choice this screen shows as picked. */
	private String current() {
		return server == null ? ServerVersions.defaultChoice() : ServerVersions.choiceFor(server);
	}

	private void choose(String choice) {
		if (!ServerVersions.available()) return;
		if (server == null) ServerVersions.setDefaultChoice(choice);
		else ServerVersions.setChoice(server, choice);
		Sfx.click();
		onClose();
	}

	/** For tests: picks a choice as a click would. */
	public void testPick(String choice) {
		choose(choice);
	}

	/** For tests: the choices the screen lists, in order. */
	public List<String> testChoices() {
		List<String> out = new ArrayList<>();
		out.add(auto.choice);
		for (Tile t : tiles) out.add(t.choice);
		return out;
	}

	@Override
	protected void layout(int w, int h) {
		int rows = (tiles.size() + COLUMNS - 1) / COLUMNS;
		float footerH = 22;
		float pw = Math.min(w - 20, 340);
		float body = AUTO_H + GAP * 2 + rows * TILE_H + Math.max(0, rows - 1) * GAP;
		float ph = Math.min(h - 16, 10 + HEADER + 10 + body + 8 + footerH + Tokens.PAD_PANEL);
		panel.bounds(Math.round((w - pw) / 2f), Math.round((h - ph) / 2f), pw, ph);
		float px = panel.x + Tokens.PAD_PANEL;
		float cw = pw - Tokens.PAD_PANEL * 2;
		float hy = panel.y + 10;
		back.bounds(px, hy, HEADER, HEADER);
		title.bounds(back.right() + 8, hy + (HEADER - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		subtitle.bounds(title.right() + 8, hy + (HEADER - TextRole.SMALL.lineHeight()) / 2f + 1,
			Math.max(0, px + cw - title.right() - 8), TextRole.SMALL.lineHeight());

		float y = hy + HEADER + 10;
		auto.bounds(px, y, cw, AUTO_H);
		y += AUTO_H + GAP * 2;
		float tw = (cw - GAP * (COLUMNS - 1)) / COLUMNS;
		for (int i = 0; i < tiles.size(); i++) {
			int col = i % COLUMNS;
			int row = i / COLUMNS;
			tiles.get(i).bounds(px + col * (tw + GAP), y + row * (TILE_H + GAP), tw, TILE_H);
		}
		footer.bounds(px, panel.bottom() - Tokens.PAD_PANEL - footerH + 4, cw, footerH);
	}

	@Override
	public void onClose() {
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	/** One choice: Auto (wide, with a line under it) or a version. */
	private final class Tile extends Node {
		final String choice;
		final String caption;
		private final Spring sel = Spring.toggle();

		Tile(String choice, String caption) {
			this.choice = choice;
			this.caption = caption;
		}

		@Override
		public boolean interactive() {
			return enabled;
		}

		@Override
		public boolean focusable() {
			return enabled;
		}

		@Override
		public boolean mouseDown(float lx, float ly, int button) {
			return button == 0;
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			if (inside) activate();
		}

		@Override
		public void activate() {
			choose(choice);
		}

		@Override
		protected void draw(Ctx c) {
			boolean on = enabled && choice.equals(current());
			float s = sel.update(on ? 1 : 0, c.dt);
			float hv = hoverAmount();
			if (!enabled) Paint.pushAlpha(0.4f);
			float r = Tokens.R_CONTROL;
			Paint.rect(c.g, x, y, w, h, r, Theme.mix(Tokens.RAISED, Tokens.RAISED_HOVER, Math.max(hv, s * 0.5f)));
			if (s > 0.01f) Paint.outline(c.g, x, y, w, h, r, 1, Theme.withAlpha(Tokens.accent(), Math.round(0xE0 * s)));
			int text = Theme.mix(Theme.mix(Tokens.TEXT_BODY, Tokens.TEXT, hv), Tokens.TEXT, s);
			if (choice.equals(ServerVersions.AUTO)) {
				Icons.draw(c.g, Icons.SPARKLE, s > 0.5f ? Icons.Weight.FILL : Icons.Weight.BOLD,
					x + 8, y + (h - Tokens.ICON_MD) / 2f, Tokens.ICON_MD, Theme.mix(Tokens.TEXT_MUTED, Tokens.accent(), Math.max(s, hv * 0.5f)));
				float tx = x + 8 + Tokens.ICON_MD + 7;
				Text.drawMid(c.g, TextRole.STRONG, "Auto", tx, y + h / 2f - 4.5f, text);
				Text.drawEllipsized(c.g, TextRole.SMALL, caption, tx, y + h / 2f + 5f, w - (tx - x) - 20, Tokens.TEXT_MUTED);
			} else {
				float mid = y + h / 2f;
				if (caption != null) {
					Text.drawCentered(c.g, TextRole.LABEL, choice, x + w / 2f, mid - 3.5f, text);
					Text.drawCentered(c.g, TextRole.CAPTION, caption, x + w / 2f, mid + 5f, Theme.mix(Tokens.TEXT_FAINT, Tokens.accent(), 0.5f));
				} else {
					Text.drawCentered(c.g, TextRole.LABEL, choice, x + w / 2f, mid, text);
				}
			}
			if (s > 0.5f) Icons.drawCentered(c.g, Icons.CHECK, Icons.Weight.BOLD, x + w - 7, y + 7, 6, Tokens.accent());
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.accent());
			if (!enabled) Paint.popAlpha();
		}
	}

	/** What the picker does, or why it can't. */
	private final class Footer extends Node {
		@Override
		protected void draw(Ctx c) {
			String why = ServerVersions.unavailableReason();
			boolean warn = why != null;
			String text = warn ? why
				: "Stellar runs on Minecraft " + ServerVersions.gameVersion() + " and joins older servers through ViaFabricPlus, installed by the Stellar Launcher. Every Stellar feature comes along.";
			int col = warn ? Tokens.WARNING : Tokens.TEXT_LABEL;
			Icons.draw(c.g, warn ? Icons.WARNING : Icons.INFO, Icons.Weight.BOLD, x, y + 1, Tokens.ICON_SM, warn ? Tokens.WARNING : Tokens.TEXT_FAINT);
			Text.drawWrapped(c.g, TextRole.SMALL, Text.wrap(TextRole.SMALL, text, w - Tokens.ICON_SM - 5), x + Tokens.ICON_SM + 5, y, col);
		}
	}
}
