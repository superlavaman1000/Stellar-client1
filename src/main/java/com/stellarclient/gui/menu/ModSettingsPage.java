package com.stellarclient.gui.menu;

import com.stellarclient.config.StellarConfig;
import com.stellarclient.data.ServerRules;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.Theme;
import com.stellarclient.input.Keybind;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.setting.Setting;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Ease;
import com.stellarclient.ui.anim.Tween;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.ScrollPanel;
import com.stellarclient.ui.core.Stack;
import com.stellarclient.ui.core.UiRoot;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Label;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.CollapsibleSection;
import com.stellarclient.ui.widgets.ColorSwatch;
import com.stellarclient.ui.widgets.Dropdown;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.KeybindField;
import com.stellarclient.ui.widgets.Modal;
import com.stellarclient.ui.widgets.Segmented;
import com.stellarclient.ui.widgets.SettingRow;
import com.stellarclient.ui.widgets.Slider;
import com.stellarclient.ui.widgets.Toast;
import com.stellarclient.ui.widgets.Toggle;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;

/**
 * One mod's settings page (Feather v2): a header with back, the mod's name and description, and on the
 * right "Edit position" (HUD mods), "Preview" and "Reset Settings"; below it collapsible sections of
 * setting rows (two columns when there is room) and, for mods that can show one, a live preview pane.
 * Every setting type has its control: toggle, slider, colour swatch (picker with Chroma), segmented
 * buttons or a dropdown, and the mod's key in a keybind field with its Toggle / Hold choice.
 */
public final class ModSettingsPage extends Node {
	/** Remembered while the game runs: the preview pane can be hidden. */
	static boolean showPreview = true;
	private static final float PREVIEW_MIN_W = 150;
	private static final float TWO_COLUMN_MIN = 210;

	public final Module module;
	private final Runnable back;
	private final Label name;
	private final String description;
	private final boolean blocked;
	/** The whole mod is commonly disallowed: the description line starts with {@link ServerRules#CAUTION}. */
	private final boolean caution;
	private final IconButton backButton;
	private final List<Node[]> actions = new ArrayList<>();
	private final Button previewButton;
	private final IconButton previewIcon;
	private final ScrollPanel scroll;
	private final Stack stack;
	private final List<CollapsibleSection> sections = new ArrayList<>();
	private final Map<Setting<?>, SettingRow> rows = new IdentityHashMap<>();
	private final PreviewPane preview;
	private final SettingRow conflictRow;
	private final Label conflictText = new Label("", TextRole.CAPTION);
	private SettingRow highlight;
	private final Tween pulse = new Tween(0);
	private boolean revealPending;

	/**
	 * @param highlightSetting name of a setting to scroll to and flash (from a search), or null
	 * @param editPosition     opens the HUD editor on this mod (HUD mods)
	 * @param openPage         opens the mod's own screen, for mods that have one (else null)
	 */
	public ModSettingsPage(Module m, String highlightSetting, Runnable back, Runnable editPosition, Runnable openPage) {
		this.module = m;
		this.back = back;
		this.name = new Label(m.name(), TextRole.TITLE);
		String note = ServerRules.blockedNote(m);
		this.blocked = note != null;
		this.caution = !blocked && ServerRules.caution(m);
		this.description = note != null ? note : m.description();
		this.backButton = add(new IconButton(Icons.BACK, back).iconScale(0.6f).tooltip("Back (Esc)"));

		if (openPage != null) {
			action(Button.secondary("Open", openPage).icon(Icons.EXTERNAL), new IconButton(Icons.EXTERNAL, openPage).tooltip("Open " + m.name()));
		}
		if (m instanceof HudModule && editPosition != null) {
			action(Button.secondary("Edit position", editPosition).icon(Icons.MOVE),
				new IconButton(Icons.MOVE, editPosition).tooltip("Edit position in the HUD editor"));
		}
		if (PreviewPane.supports(m)) {
			previewButton = Button.secondary("Preview", this::togglePreview).icon("eye");
			previewIcon = new IconButton("eye", this::togglePreview).tooltip("Show or hide the preview");
			action(previewButton, previewIcon);
		} else {
			previewButton = null;
			previewIcon = null;
		}
		action(Button.ghost("Reset Settings", this::askReset).icon(Icons.RESET), new IconButton(Icons.RESET, this::askReset).tooltip("Reset Settings"));

		scroll = add(new ScrollPanel());
		scroll.autoFit = true;
		scroll.bottomPad = 12;
		stack = scroll.add(new Stack(10));
		preview = PreviewPane.supports(m) ? add(new PreviewPane(m)) : null;

		// General: on/off and the key.
		CollapsibleSection general = section("General");
		if (m.hasToggle()) {
			Toggle on = new Toggle(() -> m.enabled, v -> {
				m.setEnabled(v);
				StellarConfig.save();
			});
			SettingRow r = general.row("Enabled", on);
			if (blocked) r.tooltip(note);
		}
		Keybind bind = m.bind();
		// A page of options only (Customize) has nothing for a key to do.
		boolean keyed = m != com.stellarclient.module.Modules.CUSTOMIZE;
		general.visible = keyed;
		KeybindField key = new KeybindField(bind::key, k -> {
			bind.setKey(k);
			StellarConfig.save();
		});
		general.row("Keybind", key).tooltip(m.hasToggle() || !bind.hint().isEmpty() ? "The key " + bind.hint() : null);
		if (bind.modes().size() > 1) {
			List<String> labels = new ArrayList<>();
			for (Keybind.Mode mode : bind.modes()) labels.add(mode.label);
			general.row("Key mode", new Segmented(labels, () -> bind.mode().label, s -> {
				bind.setMode(Keybind.Mode.of(s));
				StellarConfig.save();
			})).tooltip("Toggle: press to switch on or off. Hold: on only while the key is held.");
		}
		conflictRow = general.row("", new ConflictNote(bind));
		conflictRow.visible = false;

		// The mod's own settings, then (for HUD mods) the look shared by every HUD element.
		List<Setting<?>> own = new ArrayList<>(m.pageSettings());
		List<Setting<?>> look = new ArrayList<>();
		if (m instanceof HudModule hud) {
			Set<Setting<?>> base = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
			List<Setting<?>> order = List.of(hud.scale, hud.accentColor, hud.locked, hud.ownStyle, hud.background, hud.backgroundColor,
				hud.backgroundOpacity, hud.border, hud.cornerRadius, hud.textColor, hud.textShadow);
			base.addAll(order);
			own.removeIf(base::contains);
			List<Setting<?>> has = m.settings();
			for (Setting<?> s : order) if (has.contains(s)) look.add(s);
		}
		// Settings with a group of their own (Item View's per-hand shield settings) get a section each, after the main one.
		List<Setting<?>> grouped = new ArrayList<>();
		for (Setting<?> s : own) if (s.group() != null) grouped.add(s);
		own.removeAll(grouped);
		if (!own.isEmpty()) {
			// Settings that name a heading get their own section, in the order the headings first appear.
			Map<String, CollapsibleSection> byTitle = new java.util.LinkedHashMap<>();
			String usual = m instanceof HudModule ? "Options" : "Settings";
			for (Setting<?> s : own) {
				String title = s.section() != null ? s.section() : usual;
				CollapsibleSection sec = byTitle.get(title);
				if (sec == null) byTitle.put(title, sec = section(title));
				addRow(sec, s);
			}
		}
		Map<String, CollapsibleSection> groups = new java.util.LinkedHashMap<>();
		for (Setting<?> s : grouped) addRow(groups.computeIfAbsent(s.group(), this::section), s);
		if (!look.isEmpty()) {
			CollapsibleSection appearance = section("Appearance");
			for (Setting<?> s : look) addRow(appearance, s);
		}

		if (highlightSetting != null) {
			for (Map.Entry<Setting<?>, SettingRow> e : rows.entrySet()) {
				if (e.getKey().name().equalsIgnoreCase(highlightSetting)) highlight = e.getValue();
			}
			if (highlight != null) {
				revealPending = true;
				pulse.from(1, 0, 1600, Ease.IN_OUT_SINE).delay(350);
			}
		}
	}

	private void action(Button full, IconButton icon) {
		add(full);
		add(icon);
		actions.add(new Node[] {full, icon});
	}

	private CollapsibleSection section(String title) {
		CollapsibleSection s = stack.add(new CollapsibleSection(title));
		sections.add(s);
		return s;
	}

	private void addRow(CollapsibleSection section, Setting<?> s) {
		Node control = control(s);
		if (control == null) return;
		SettingRow r = section.row(s.name(), control);
		if (s.hint() != null) r.tooltip(s.hint());
		else if (s.name().length() > 22) r.tooltip(s.name());
		if (ServerRules.caution(s)) r.caution(ServerRules.CAUTION + ".");
		rows.put(s, r);
	}

	/** The toolkit control for a setting type. */
	private static Node control(Setting<?> s) {
		if (s instanceof BooleanSetting b) return new Toggle(b::get, v -> {
			b.set(v);
			StellarConfig.save();
		});
		if (s instanceof NumberSetting n) {
			Slider sl = new Slider(n.min(), n.max(), n.step(), n::get, n::set);
			sl.format(v -> {
				String f = n.format();
				return f.length() > 7 ? f.substring(0, 7) : f;
			});
			return sl;
		}
		if (s instanceof ColorSetting c) {
			return new ColorSwatch(c::raw, c::set).withAlpha().chroma(c::chroma, c::setChroma);
		}
		if (s instanceof com.stellarclient.setting.ActionSetting a) return Button.secondary(a.label(), a::run);
		if (s instanceof ModeSetting mode) {
			Segmented seg = Segmented.of(mode);
			if (mode.options().size() <= 3 && seg.prefWidth() <= 120) return seg;
			return Dropdown.of(mode);
		}
		return null;
	}

	/** The row a setting sits on (for tests), or null. */
	public SettingRow rowFor(Setting<?> s) {
		return rows.get(s);
	}

	/** The first control of a type on the page, in page order (for tests), or null. */
	public <T extends Node> T firstControl(Class<T> type) {
		for (CollapsibleSection s : sections) {
			for (SettingRow r : s.rows()) if (type.isInstance(r.control())) return type.cast(r.control());
		}
		return null;
	}

	/** Scrolls so a row is in view (instantly). */
	public void reveal(Node n) {
		scroll.scrollTo(n.y - scroll.y - 20, true);
	}

	private void togglePreview() {
		showPreview = !showPreview;
		layout();
	}

	/** Asks before putting every setting back to its default. */
	public void askReset() {
		UiRoot r = root();
		if (r == null) return;
		Modal.confirm(r, "Reset " + module.name() + "?",
			"Every setting of this mod goes back to its default. Your keybind and favourite stay.", "Reset", () -> {
				module.resetToDefaults();
				StellarConfig.save();
				r.toast(Toast.success("Settings reset", module.name() + " is back to its defaults."));
			});
	}

	// ------------------------------------------------------------------ layout

	private boolean previewShown() {
		return preview != null && showPreview && w * 0.34f >= PREVIEW_MIN_W;
	}

	@Override
	protected void layout() {
		float headerH = 30;
		backButton.bounds(x, y, Tokens.H_CONTROL, Tokens.H_CONTROL);

		// Header buttons, right to left: full labels when they fit beside the title, icons otherwise.
		float titleRight = x + Tokens.H_CONTROL + 8 + name.width() + 16;
		float full = 0;
		for (Node[] a : actions) if (a[0] != previewButton || w * 0.34f >= PREVIEW_MIN_W) full += a[0].prefWidth() + 4;
		boolean compact = x + w - full < titleRight + 40;
		float rx = x + w;
		boolean paneFits = w * 0.34f >= PREVIEW_MIN_W;
		for (int i = actions.size() - 1; i >= 0; i--) {
			Node[] a = actions.get(i);
			Node shown = compact ? a[1] : a[0];
			Node hidden = compact ? a[0] : a[1];
			hidden.visible = false;
			if (a[0] == previewButton && !paneFits) {
				// No room for the pane in this window: no button for it either.
				shown.visible = false;
				continue;
			}
			shown.visible = true;
			float bw = compact ? Tokens.H_CONTROL : shown.prefWidth();
			shown.bounds(rx - bw, y, bw, Tokens.H_CONTROL);
			rx -= bw + 4;
		}

		float bodyY = y + headerH + 6;
		float bodyH = y + h - bodyY;
		boolean pane = previewShown();
		float paneW = pane ? Math.max(PREVIEW_MIN_W, Math.round(w * 0.34f)) : 0;
		if (preview != null) {
			preview.visible = pane;
			if (pane) preview.bounds(x + w - paneW, bodyY, paneW, bodyH);
		}
		float listW = w - (pane ? paneW + 14 : 0);
		scroll.bounds(x - 2, bodyY, listW + 10, bodyH);
		float sectionW = listW - 6;
		int cols = sectionW / 2 >= TWO_COLUMN_MIN ? 2 : 1;
		for (CollapsibleSection s : sections) s.columns(cols);
		stack.bounds(x + 2, bodyY + 2, sectionW - 4, stack.prefHeight());
	}

	@Override
	public void render(Ctx c) {
		if (previewButton != null) previewButton.selected(showPreview && previewShown());
		Minecraft mc = Minecraft.getInstance();
		List<String> clash = Keybinds.conflicts(mc, module.bind().mapping);
		boolean showClash = !clash.isEmpty();
		for (Map.Entry<Setting<?>, SettingRow> e : rows.entrySet()) e.getValue().control().enabled = e.getKey().usable();
		if (showClash) conflictText.set("Also used by " + clash.getFirst() + (clash.size() > 1 ? " +" + (clash.size() - 1) : ""));
		if (conflictRow.visible != showClash) conflictRow.visible = showClash;
		if (revealPending && highlight != null && highlight.h > 0) {
			revealPending = false;
			// Measure first: on the page's first frame the scroll area doesn't know its height yet and would stay at the top.
			scroll.fitContent();
			scroll.scrollTo(highlight.y - scroll.y - scroll.h / 3f, false);
		}
		super.render(c);
	}

	@Override
	protected void draw(Ctx c) {
		float mid = y + Tokens.H_CONTROL / 2f;
		float tx = x + Tokens.H_CONTROL + 8;
		Icons.drawCentered(c.g, Icons.module(module), Icons.Weight.FILL, tx + 6, mid, 12, module.enabled || !module.hasToggle() ? Tokens.TEXT : Tokens.g(0xFF8A8D90));
		float nameX = tx + 16;
		float maxName = actionsLeft() - 8 - nameX;
		name.drawEllipsized(c.g, nameX, mid, maxName, Tokens.TEXT);
		float dy = y + Tokens.H_CONTROL + 7;
		int col = blocked ? Tokens.WARNING : Tokens.TEXT_LABEL;
		if (caution) {
			// "May not be allowed on some servers." in the warning colour, then the description.
			String tag = ServerRules.CAUTION + ".  ";
			Icons.drawCentered(c.g, Icons.WARNING, Icons.Weight.FILL, x + 5, dy, 8, Tokens.WARNING);
			Text.drawEllipsized(c.g, TextRole.SMALL, tag, x + 13, dy, w - 13, Tokens.WARNING);
			float tw = Text.width(TextRole.SMALL, tag);
			if (13 + tw < w - 20) Text.drawEllipsized(c.g, TextRole.SMALL, description, x + 13 + tw, dy, w - 13 - tw, col);
		} else {
			Icons.drawCentered(c.g, blocked ? Icons.WARNING : Icons.INFO, Icons.Weight.BOLD, x + 5, dy, 8, col);
			Text.drawEllipsized(c.g, TextRole.SMALL, description, x + 13, dy, w - 13, col);
		}
		Paint.hline(c.g, x, y + 30, w, 1, Tokens.HAIRLINE);
	}

	private float actionsLeft() {
		float left = x + w;
		for (Node[] a : actions) for (Node n : a) if (n.visible) left = Math.min(left, n.x);
		return left;
	}

	@Override
	protected void renderChildren(Ctx c) {
		super.renderChildren(c);
		// Flash the row a search led to.
		float p = pulse.update(c.dt);
		if (highlight != null && p > 0.01f && highlight.h > 0) {
			float sy = highlight.y - scroll.scrollY();
			if (sy + highlight.h > scroll.y && sy < scroll.y + scroll.h) {
				c.g.enableScissor((int) scroll.x, (int) scroll.y, (int) (scroll.x + scroll.w), (int) (scroll.y + scroll.h));
				float px = highlight.x - 4;
				float pw = highlight.w + 8;
				Paint.rect(c.g, px, sy, pw, highlight.h, Tokens.R_CONTROL, Theme.withAlpha(Tokens.accent(), Math.round(0x30 * p)));
				Paint.outline(c.g, px, sy, pw, highlight.h, Tokens.R_CONTROL, 1, Theme.withAlpha(Tokens.accent(), Math.round(0xC0 * p)));
				c.g.disableScissor();
			}
		}
	}

	/** Esc on this page always goes back to the grid. */
	public void goBack() {
		back.run();
	}

	/** Red "Also used by ..." line under the key when another key shares it. */
	private final class ConflictNote extends Node {
		ConflictNote(Keybind bind) {
			this.h = 10;
		}

		@Override
		public float prefWidth() {
			return conflictText.width() + 12;
		}

		@Override
		public float prefHeight() {
			return 10;
		}

		@Override
		protected void draw(Ctx c) {
			Icons.draw(c.g, Icons.WARNING, Icons.Weight.FILL, x, y + h / 2f - 3.5f, 7, Tokens.DANGER);
			conflictText.drawMid(c.g, x + 10, y + h / 2f, Tokens.DANGER);
		}
	}
}
