package com.stellarclient.practice;

import com.stellarclient.config.StellarConfig;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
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
import com.stellarclient.ui.widgets.Toast;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Stellar Practice: opens Combat Hub (the Stellar Orbit map), and inside it offers shortcuts to its kits, arenas, bot and courses. */
public class PracticeScreen extends UiScreen {
	private static final String[][] FEATURES = {
		{"backpack", "32 kits", "A gallery of chests you can edit"},
		{"map-trifold", "4 arenas + 3 maps", "City, oasis and dojo, all restored"},
		{"person-arms-spread", "Sparring bot", "Wears your skin, shows its health"},
		{"timer", "7 courses, 7 drills", "Ice races, parkour, mace and aim drills"},
	};
	/** Inside Stellar Orbit. */
	private static final String[][][] ORBIT_SHORTCUTS = {
		{{"Kits"}, {"Kit menu", "kits", "backpack"}, {"Kit gallery", "kitroom", "storefront"}, {"Supplies", "supplies", "package"},
			{"Back to hub", "hub", "arrow-counter-clockwise"}},
		{{"Arenas"}, {"Netherite", "arena netherite", "fire"}, {"Mushroom", "arena mushroom", "drop"}, {"Sand", "arena sand", "sun-horizon"},
			{"Forest", "arena forest", "tree-evergreen"}},
		{{"Maps"}, {"City", "arena city", "train-simple"}, {"Desert oasis", "arena oasis", "sun-dim"}, {"Dojo", "arena dojo", "hand-fist"}},
		{{"Bot"}, {"Spawn bot", "spawnbot", "user-plus"}, {"Remove bot", "removebot", "x"}, {"Reset arena", "resetarena", "arrow-counter-clockwise"},
			{"Session stats", "bot stats", "chart-bar"}},
		{{"Parkour"}, {"Starfall", "parkour", "sparkle"}, {"Outer space", "parkour space", "rocket-launch"}, {"Rooftops", "parkour rooftops", "sneaker-move"},
			{"Ancient city", "parkour ancient", "skull"}},
		{{"Races"}, {"Nova circuit", "ice", "flag"}, {"Sakura circuit", "ice sakura", "flag"}, {"Summit descent", "ice summit", "tree-evergreen"},
			{"Concourse", "concourse", "map-pin-area"}},
		// Three drills here; All drills opens the drill menu with all of them (lunge swap, breach swap, aim tracking...).
		{{"Drills"}, {"Stun slam", "drill stunslam", "shield-warning"}, {"Elytra mace", "drill elytramace", "airplane-tilt"},
			{"Aim trainer", "drill aim", "crosshair"}, {"All drills", "drills", "squares-four"}},
		// Practice settings for all of Orbit: ping practice and the info text. The two in the middle change it in place.
		{{"Practice"}, {"Settings", "orbitsettings", "sliders-horizontal"}, {"Ping", "orbitsettings ping next", "cell-signal-high"},
			{"Info text", "orbitsettings info next", "chat-centered-text"}, {"Drill settings", "drill settings", "gear-six"}},
	};
	/** Inside an older Combat Hub map. */
	private static final String[][][] SHORTCUTS = {
		{{"Kits"}, {"Kit menu", "kits", "backpack"}, {"Kit room", "kitroom", "storefront"}, {"Top up held", "more", "stack"},
			{"Back to hub", "hub", "arrow-counter-clockwise"}},
		{{"Arenas"}, {"Netherite", "arena netherite", "fire"}, {"Mushroom", "arena mushroom", "drop"}, {"Sand", "arena sand", "sun-horizon"},
			{"Forest", "arena forest", "tree-evergreen"}},
		{{"Maps"}, {"City", "arena city", "train-simple"}, {"Desert oasis", "arena oasis", "sun-dim"}, {"Dojo", "arena dojo", "hand-fist"}},
		{{"Bot"}, {"Spawn bot", "spawnbot", "user-plus"}, {"Remove bot", "removebot", "x"}, {"Bot options", "bot", "sliders-horizontal"},
			{"Session stats", "bot stats", "chart-bar"}},
		{{"Arena"}, {"Reset arena", "resetarena", "arrow-counter-clockwise"}, {"Resistance on", "resistance on", "shield-plus"},
			{"Resistance off", "resistance off", "shield"}, {"Dummy bot", "bot dummy", "target"}},
	};

	private final Screen parent;
	private boolean here;
	private boolean previewShortcuts;
	private String status = "";

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("PRACTICE", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final Chip chip = root.tree.add(new Chip("Stellar Orbit"));
	private final Node divider = root.tree.add(new Divider());

	// Outside Combat Hub.
	private final Hero hero = root.tree.add(new Hero());
	private final TextBlock intro = root.tree.add(new TextBlock("Stellar Orbit, a practice world of its own: your survival inventory stays safe "
		+ "and arenas reset after every fight.", TextRole.BODY, Tokens.TEXT_LABEL).wrap());
	private final List<Feature> features = new ArrayList<>();
	private final Button playButton = root.tree.add(Button.primary("Play Combat Hub", this::play).icon("sword"));
	private final Button resetButton = root.tree.add(Button.secondary("Reset map", this::confirmReset).icon(Icons.RESET));
	private final TextBlock statusText = root.tree.add(new TextBlock("", TextRole.SMALL, Tokens.SUCCESS));
	private final TextBlock tip = root.tree.add(new TextBlock("Tip: the launcher's Practice button opens it straight away.", TextRole.CAPTION, Tokens.TEXT_FAINT));

	// Inside Combat Hub.
	private final List<TextBlock> rowLabels = new ArrayList<>();
	private final List<List<Button>> rowButtons = new ArrayList<>();
	private final List<TextBlock> orbitLabels = new ArrayList<>();
	private final List<List<Button>> orbitButtons = new ArrayList<>();
	private final TextBlock hint = root.tree.add(new TextBlock("Bot settings are the buttons on the hub's east wall. Kits: /kit 1-32 or /kit uhc.",
		TextRole.CAPTION, Tokens.TEXT_FAINT));
	private final TextBlock orbitHint = root.tree.add(new TextBlock("Bot settings: the hub's east wall. /orbit lists every command. Kits: /kit 1-32.",
		TextRole.CAPTION, Tokens.TEXT_FAINT));
	private boolean orbit;

	public PracticeScreen(Screen parent) {
		super(Component.literal("Stellar Practice"));
		this.parent = parent;
		for (String[] f : FEATURES) features.add(root.tree.add(new Feature(f[0], f[1], f[2])));
		addRows(SHORTCUTS, rowLabels, rowButtons);
		addRows(ORBIT_SHORTCUTS, orbitLabels, orbitButtons);
	}

	private void addRows(String[][][] rows, List<TextBlock> labels, List<List<Button>> buttonRows) {
		for (String[][] row : rows) {
			labels.add(root.tree.add(new TextBlock(row[0][0].toUpperCase(java.util.Locale.ROOT), TextRole.CAPTION, Tokens.TEXT_MUTED).tracking(0.6f)));
			List<Button> buttons = new ArrayList<>();
			for (int i = 1; i < row.length; i++) {
				String command = row[i][1];
				// A drill this Minecraft lacks (Lunge Swap below 1.21.11: no spears) gets no button.
				if (command.startsWith("drill ") && !com.stellarclient.practice.dojo.OrbitDrills.available(command.substring(6))) continue;
				Button b = root.tree.add(Button.secondary(row[i][0], () -> run(command)).icon(row[i][2]));
				buttons.add(b);
			}
			buttonRows.add(buttons);
		}
	}

	/** Shows the Combat Hub shortcuts even outside it (game test screenshots; the buttons still need the hub). */
	public PracticeScreen previewShortcuts() {
		this.previewShortcuts = true;
		return this;
	}

	private void play() {
		StellarConfig.save();
		minecraft.gui.setScreen(null);
		PracticeWorld.open(minecraft);
	}

	private void run(String command) {
		// The ping and info text buttons change the setting and stay here, showing the new value.
		if (command.endsWith(" next")) {
			PracticeWorld.command(minecraft, command);
			return;
		}
		minecraft.gui.setScreen(null);
		PracticeWorld.command(minecraft, command);
	}

	@Override
	public void tick() {
		super.tick();
		prefs();
	}

	/** The ping and info text buttons show what is set now. */
	private void prefs() {
		if (minecraft == null) return;
		var server = minecraft.getSingleplayerServer();
		for (List<Button> row : orbitButtons) for (Button b : row) {
			String t = b.text();
			if (t.startsWith("Ping")) {
				int ms = com.stellarclient.practice.dojo.OrbitPrefs.pingMs(server);
				b.setText(ms == 0 ? "Ping: off" : "Ping: " + ms + " ms");
			} else if (t.startsWith("Info")) {
				b.setText("Info: " + new String[] {"bar", "panel", "off"}[com.stellarclient.practice.dojo.OrbitPrefs.info(server)]);
			}
		}
	}

	/** Asks before installing a fresh Combat Hub (the Reset map button; public for the game test). */
	public void confirmReset() {
		Modal.confirm(root, "Reset Combat Hub?", "Builds a fresh copy of the practice map next time you play. Your current one is kept as a backup world.",
			"Reset map", () -> {
				try {
					String backup = PracticeWorld.reset(minecraft);
					status = backup == null ? "A fresh copy is built when you press Play." : "Old one saved as \"" + backup + "\". A fresh copy is built when you press Play.";
					statusText.color = Tokens.SUCCESS;
					root.toast(Toast.success("Combat Hub reset", "A fresh copy is built when you press Play."));
				} catch (java.io.IOException e) {
					status = "Couldn't reset: " + e.getMessage();
					statusText.color = Tokens.DANGER;
					root.toast(Toast.error("Couldn't reset", String.valueOf(e.getMessage())));
				}
				statusText.setText(status);
				layout(width, height);
			});
	}

	@Override
	protected void onOpened() {
		for (int i = 0; i < features.size(); i++) features.get(i).enter(Math.min(i * Tokens.STAGGER_MS * 2, Tokens.STAGGER_MAX_MS));
		int k = 0;
		for (List<Button> row : rowButtons) for (Button b : row) b.enter(Math.min(k++ * Tokens.STAGGER_MS / 2f, Tokens.STAGGER_MAX_MS));
		k = 0;
		for (List<Button> row : orbitButtons) for (Button b : row) b.enter(Math.min(k++ * Tokens.STAGGER_MS / 2f, Tokens.STAGGER_MAX_MS));
	}

	@Override
	protected void layout(int w, int h) {
		here = previewShortcuts || minecraft != null && PracticeWorld.inPracticeWorld(minecraft);
		prefs();
		boolean installed = minecraft != null && PracticeWorld.installed(minecraft);
		orbit = previewShortcuts || minecraft != null && PracticeWorld.inOrbit(minecraft);
		float pw = Math.min(w - 20, 460);
		// Four rows of shortcuts fit the usual height; each one more adds a row's height.
		int rows = (orbit ? orbitLabels : rowLabels).size();
		float rowH = TextRole.CAPTION.lineHeight() + 3 + Tokens.H_CONTROL + 9;
		float ph = Math.min(h - 16, here ? Math.max(orbit ? 288 : 236, 236 + Math.max(0, rows - 4) * rowH) : 250);
		panel.bounds(Math.round((w - pw) / 2f), Math.round((h - ph) / 2f), pw, ph);
		float px = panel.x + Tokens.PAD_PANEL;
		float cw = pw - Tokens.PAD_PANEL * 2;
		float hy = panel.y + 10;
		back.bounds(px, hy, Tokens.H_CONTROL, Tokens.H_CONTROL);
		title.bounds(back.right() + 8, hy + (Tokens.H_CONTROL - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		chip.bounds(title.right() + 8, hy + (Tokens.H_CONTROL - 13) / 2f, chip.prefWidth(), 13);
		divider.bounds(panel.x, hy + Tokens.H_CONTROL + 8, pw, 1);
		float top = divider.y + 10;

		boolean out = !here;
		hero.visible = intro.visible = playButton.visible = tip.visible = out;
		for (Feature f : features) f.visible = out;
		resetButton.visible = out && installed;
		statusText.visible = out && !status.isEmpty();
		hint.visible = here && !orbit;
		orbitHint.visible = here && orbit;
		for (TextBlock t : rowLabels) t.visible = here && !orbit;
		for (List<Button> row : rowButtons) for (Button b : row) b.visible = here && !orbit;
		for (TextBlock t : orbitLabels) t.visible = here && orbit;
		for (List<Button> row : orbitButtons) for (Button b : row) b.visible = here && orbit;

		if (out) {
			hero.bounds(px, top, 34, 34);
			intro.bounds(hero.right() + 10, top + 1, cw - 44, 0);
			intro.bounds(intro.x, intro.y, intro.w, intro.prefHeight());
			float fy = Math.max(hero.bottom(), intro.bottom()) + 10;
			float gap = 6;
			float fw = (cw - gap) / 2f;
			for (int i = 0; i < features.size(); i++) {
				features.get(i).bounds(px + (i % 2) * (fw + gap), fy + (i / 2) * (30 + gap), fw, 30);
			}
			float by = fy + 2 * (30 + gap) + 6;
			playButton.setText(installed ? "Play Combat Hub" : "Install & play");
			float bw = Math.max(110, playButton.prefWidth());
			playButton.bounds(px, by, bw, Tokens.H_CONTROL);
			resetButton.bounds(playButton.right() + 6, by, resetButton.prefWidth(), Tokens.H_CONTROL);
			statusText.bounds(px, playButton.bottom() + 6, cw, TextRole.SMALL.lineHeight());
			tip.bounds(px, panel.bottom() - 8 - TextRole.CAPTION.lineHeight(), cw, TextRole.CAPTION.lineHeight());
		} else {
			float gap = 6;
			float y = top;
			List<TextBlock> labels = orbit ? orbitLabels : rowLabels;
			List<List<Button>> buttonRows = orbit ? orbitButtons : rowButtons;
			// Rows close up on a short window (five rows in Orbit) so the last one stays above the hint.
			float room = panel.bottom() - 10 - TextRole.CAPTION.lineHeight() - top;
			int n = labels.size();
			float stacked = n * (TextRole.CAPTION.lineHeight() + 3 + Tokens.H_CONTROL + 3);
			// Too short even then (seven rows in Orbit on a small window): each label goes left of its buttons.
			boolean inline = stacked > room;
			if (inline && n * (Tokens.H_CONTROL + 2) > room) {
				hint.visible = orbitHint.visible = false;
				room = panel.bottom() - 8 - top;
			}
			float lw = 0;
			if (inline) for (TextBlock t : labels) lw = Math.max(lw, t.prefWidth() + 8);
			float rowW = (cw - lw - gap * 3) / 4f;
			float after = inline ? Math.max(2, Math.min(9, room / n - Tokens.H_CONTROL))
				: Math.max(3, Math.min(9, room / n - TextRole.CAPTION.lineHeight() - 3 - Tokens.H_CONTROL));
			for (int r = 0; r < n; r++) {
				TextBlock label = labels.get(r);
				if (inline) {
					label.bounds(px, y + (Tokens.H_CONTROL - TextRole.CAPTION.lineHeight()) / 2f, lw, TextRole.CAPTION.lineHeight());
				} else {
					label.bounds(px, y, cw, TextRole.CAPTION.lineHeight());
					y = label.bottom() + 3;
				}
				List<Button> row = buttonRows.get(r);
				for (int i = 0; i < row.size(); i++) row.get(i).bounds(px + lw + i * (rowW + gap), y, rowW, Tokens.H_CONTROL);
				y += Tokens.H_CONTROL + after;
			}
			hint.bounds(px, panel.bottom() - 8 - TextRole.CAPTION.lineHeight(), cw, TextRole.CAPTION.lineHeight());
			orbitHint.bounds(hint.x, hint.y, hint.w, hint.h);
		}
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

	/** A small accent pill next to the title. */
	static final class Chip extends Node {
		private final String text;

		Chip(String text) {
			this.text = text;
		}

		@Override
		public float prefWidth() {
			return (float) Math.ceil(Text.width(TextRole.CAPTION, text) + 12);
		}

		@Override
		protected void draw(Ctx c) {
			Paint.pill(c.g, x, y, w, h, Tokens.accentDim());
			Paint.outline(c.g, x, y, w, h, h / 2f, 1, com.stellarclient.hud.Theme.withAlpha(Tokens.accent(), 0x88));
			Text.drawCentered(c.g, TextRole.CAPTION, text, x + w / 2f, y + h / 2f, Tokens.accentHover());
		}
	}

	/** The big sword badge left of the intro text. */
	static final class Hero extends Node {
		@Override
		protected void draw(Ctx c) {
			Paint.glow(c.g, x + w / 2f, y + h / 2f, w * 0.8f, h * 0.8f, com.stellarclient.hud.Theme.withAlpha(Tokens.accent(), 0x30));
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Tokens.accentDim());
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, com.stellarclient.hud.Theme.withAlpha(Tokens.accent(), 0x99));
			Icons.drawCentered(c.g, "sword", Icons.Weight.FILL, x + w / 2f, y + h / 2f, 18, Tokens.TEXT);
		}
	}

	/** One thing Combat Hub has: icon, name, one line. */
	static final class Feature extends Node {
		private final String icon;
		private final String name;
		private final String line;

		Feature(String icon, String name, String line) {
			this.icon = icon;
			this.name = name;
			this.line = line;
		}

		@Override
		protected void draw(Ctx c) {
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Tokens.RAISED);
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
			Paint.rect(c.g, x + 6, y + 6, h - 12, h - 12, Tokens.R_CONTROL, Tokens.CHIP);
			Icons.drawCentered(c.g, icon, Icons.Weight.BOLD, x + h / 2f, y + h / 2f, 10, Tokens.accentHover());
			float tx = x + h + 2;
			Text.drawEllipsized(c.g, TextRole.STRONG, name, tx, y + h / 2f - 4.5f, w - (tx - x) - 6, Tokens.TEXT);
			Text.drawEllipsized(c.g, TextRole.CAPTION, line, tx, y + h / 2f + 5f, w - (tx - x) - 6, Tokens.TEXT_LABEL);
		}
	}
}
