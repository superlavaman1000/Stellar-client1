package com.stellarclient.movement;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.hud.Theme;
import com.stellarclient.input.Keybind;
import com.stellarclient.input.Keybinds;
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
import com.stellarclient.ui.widgets.Modal;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.SearchField;
import com.stellarclient.ui.widgets.Segmented;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Every keybind in one searchable list: Minecraft's, Stellar's, and each module's own key, with conflicts
 * marked. Click a key to rebind it (Esc unbinds), right-click to reset it. Keys that can act in more than one
 * way have a Hold / Toggle switch next to them. A keyboard beside the list (in place of it on small windows)
 * shows which keys are taken.
 */
public class KeybindsScreen extends UiScreen {
	/**
	 * One row. At most one of bind / toggle is used for the mode switch: bind for Stellar keys with modes,
	 * toggle for Minecraft's own hold-or-toggle options (Attack, Use, Sprint, Sneak).
	 */
	private record Entry(String category, String name, KeyMapping mapping, Keybind bind, OptionInstance<Boolean> toggle) {
		boolean hasModes() {
			return toggle != null || bind != null && bind.modes().size() > 1;
		}

		String modeLabel() {
			if (toggle != null) return toggle.get() ? "Toggle" : "Hold";
			return bind.mode().label;
		}

		List<String> modeLabels() {
			if (toggle != null) return List.of("Hold", "Toggle");
			return bind.modes().stream().map(m -> m.label).toList();
		}
	}

	private static final float HEADER = 18;
	private static final float ROW_H = 18;
	private static final float CATEGORY_H = 20;
	private static final float KEY_W = 78;
	private static final float KEY_H = 13;

	private final Screen parent;
	private String query = "";
	private boolean conflictsOnly;
	private Entry editing;
	private KeyMapping[] mappings = new KeyMapping[0];
	private int conflictCount;
	private boolean built;
	/** When a key was last bound from the keyboard: the character that key types right after is not a search. */
	private long boundKeyAt;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("KEYBINDS", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final TextBlock subtitle = root.tree.add(new TextBlock("Minecraft, Stellar and module keys", TextRole.SMALL, Tokens.TEXT_MUTED));
	private final Button conflictsButton = root.tree.add(Button.secondary("Conflicts", this::toggleConflicts).icon(Icons.WARNING));
	private final Button resetAll = root.tree.add(Button.ghost("Reset all", this::confirmReset).icon(Icons.RESET));
	private final SearchField search = root.tree.add(new SearchField("Search keybinds"));
	private final ScrollPanel list = root.tree.add(new ScrollPanel());
	private final List<Node> rows = new ArrayList<>();
	private final Footer footer = root.tree.add(new Footer());
	private final KeyboardMap keyboard = root.tree.add(new KeyboardMap());
	private final IconButton keyboardButton = root.tree.add(new IconButton(Icons.KEYBOARD, this::toggleKeyboard));
	/** The keyboard sits beside the list (the window is wide enough). */
	private boolean side;
	/** Small windows: the keyboard shows in place of the list. */
	private boolean keyboardOnly;
	/** Only binds on this key are listed (a key name such as "key.keyboard.r"), or null. */
	private String keyFilter;

	public KeybindsScreen(Screen parent) {
		super(Component.literal("Keybinds"));
		this.parent = parent;
		search.maxLength(40);
		search.onChange(s -> {
			query = s;
			rebuild();
		});
		conflictsButton.tooltip("Show only keys that clash");
		resetAll.tooltip("Put every key back to its default");
		list.bottomPad = 4;
		keyboard.onClick = this::keyClicked;
		keyboardButton.selected(() -> keyboardOnly);
	}

	public KeybindsScreen query(String q) {
		this.query = q;
		search.setValue(q);
		if (built) rebuild();
		return this;
	}

	public KeybindsScreen conflictsOnly(boolean on) {
		this.conflictsOnly = on;
		if (built) rebuild();
		return this;
	}

	/**
	 * The other keybinds that share this one's key. Like vanilla, two keys that are both still on
	 * their defaults don't count, and F3 debug combos never clash with normal keys.
	 */
	public static List<KeyMapping> conflicts(KeyMapping[] all, KeyMapping mapping) {
		List<KeyMapping> out = new ArrayList<>();
		if (mapping.isUnbound() || mapping.getCategory() == KeyMapping.Category.DEBUG) return out;
		for (KeyMapping other : all) {
			if (other != mapping && other.getCategory() != KeyMapping.Category.DEBUG && mapping.same(other)
				&& (!other.isDefault() || !mapping.isDefault())) {
				out.add(other);
			}
		}
		return out;
	}

	private static OptionInstance<Boolean> toggleOption(Options o, KeyMapping k) {
		//? if >=1.21.2 {
		//? if !=1.21.4 && !=1.21.6 {
		if (k == o.keyAttack) return o.toggleAttack();
		if (k == o.keyUse) return o.toggleUse();
		//?}
		//?}
		if (k == o.keySprint) return o.toggleSprint();
		if (k == o.keyShift) return o.toggleCrouch();
		return null;
	}

	/** Minecraft's keys (Stellar's actions among them), then every module's key. */
	private List<Entry> entries() {
		List<Entry> out = new ArrayList<>();
		KeyMapping[] vanilla = minecraft.options.keyMappings.clone();
		java.util.Arrays.sort(vanilla);
		for (KeyMapping k : vanilla) {
			//? if <1.21.2 {
			/*out.add(new Entry(Component.translatable(k.getCategory()).getString(), Component.translatable(k.getName()).getString(), k,
			*///?} else
			out.add(new Entry(k.getCategory().label().getString(), Component.translatable(k.getName()).getString(), k,
				Keybinds.actionFor(k), toggleOption(minecraft.options, k)));
		}
		//? if !=1.21.4 {
		//? if <1.21.2 {
		/*String modules = Component.translatable(Keybinds.MODULES).getString();
		*///?} else
		String modules = Keybinds.MODULES.label().getString();
		//?} else {
		/*String modules = com.stellarclient.compat.KeyCategory.label(Keybinds.MODULES).getString();
		*///?}
		for (Module m : Keybinds.bindableModules()) out.add(new Entry(modules, m.name(), m.bind().mapping, m.bind(), null));
		return out;
	}

	private List<Entry> matches(List<Entry> all, KeyMapping[] mappings) {
		String q = query.toLowerCase(Locale.ROOT).trim();
		List<Entry> out = new ArrayList<>();
		for (Entry e : all) {
			if (conflictsOnly && conflicts(mappings, e.mapping()).isEmpty()) continue;
			if (keyFilter != null && (e.mapping().isUnbound() || !e.mapping().saveString().equals(keyFilter))) continue;
			if (q.isEmpty() || e.name().toLowerCase(Locale.ROOT).contains(q)
				|| e.category().toLowerCase(Locale.ROOT).contains(q)
				|| e.mapping().getTranslatedKeyMessage().getString().toLowerCase(Locale.ROOT).contains(q)) {
				out.add(e);
			}
		}
		return out;
	}

	// ------------------------------------------------------------------ rows

	/** Rebuilds the list for the search and the conflicts filter. */
	private void rebuild() {
		if (minecraft == null) return;
		built = true;
		editing = null;
		for (Node n : rows) list.remove(n);
		rows.clear();
		mappings = Keybinds.allMappings(minecraft);
		String lastCategory = null;
		boolean grouped = !conflictsOnly && query.isBlank() && keyFilter == null;
		for (Entry e : matches(entries(), mappings)) {
			if (grouped && !e.category().equals(lastCategory)) {
				lastCategory = e.category();
				rows.add(list.add(new CategoryHeader(e.category())));
			}
			rows.add(list.add(new Row(e)));
		}
		layoutRows();
		list.scrollTo(0, true);
	}

	private void layoutRows() {
		float y = list.y;
		for (Node n : rows) {
			float h = n instanceof CategoryHeader ? CATEGORY_H : ROW_H;
			n.bounds(list.x, y, list.w - 6, h);
			y += h;
		}
		list.fitContent();
	}

	// ------------------------------------------------------------------ layout

	@Override
	public boolean themeAware() {
		return true;
	}

	@Override
	protected void layout(int w, int h) {
		title.color = Tokens.TEXT;
		subtitle.color = Tokens.TEXT_MUTED;
		if (!built) rebuild();
		side = w - 20 >= 600;
		float pw = side ? Math.min(w - 20, 780) : Math.min(w - 20, 480);
		float ph = Math.min(h - 16, side ? 380 : 360);
		panel.bounds(Math.round((w - pw) / 2f), Math.round((h - ph) / 2f), pw, ph);
		float px = panel.x + Tokens.PAD_PANEL;
		float cw = pw - Tokens.PAD_PANEL * 2;
		float hy = panel.y + 10;
		back.bounds(px, hy, HEADER, HEADER);
		title.bounds(back.right() + 8, hy + (HEADER - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		updateConflictButton();
		float rw = resetAll.prefWidth();
		resetAll.bounds(px + cw - rw, hy, rw, HEADER);
		float cbw = Math.max(70, conflictsButton.prefWidth());
		conflictsButton.bounds(resetAll.x - 4 - cbw, hy, cbw, HEADER);
		placeHeaderLeft();

		float sy = hy + HEADER + 8;
		float kw = side ? Math.max(220, Math.min(330, cw * 0.44f)) : 0;
		float lw = side ? cw - kw - 14 : cw;
		search.bounds(px, sy, lw, Tokens.H_CONTROL);
		float footerH = 10;
		float top = sy + Tokens.H_CONTROL + 6;
		float bottom = panel.bottom() - Tokens.PAD_PANEL - footerH - 4;
		list.bounds(px - 4, top, lw + 8, bottom - top);
		list.edgeFade = inWorld() ? Tokens.PANEL : 0;
		footer.bounds(px, panel.bottom() - Tokens.PAD_PANEL - footerH + 2, lw, footerH);
		if (side) {
			keyboard.bounds(px + lw + 14, sy, kw, panel.bottom() - Tokens.PAD_PANEL - sy);
		} else {
			// The search box is hidden while the keyboard shows, so the keyboard starts where it would be.
			keyboard.bounds(px, sy, cw, bottom - sy);
		}
		showKeyboard();
		layoutRows();
	}

	/** The keyboard button (small windows only) left of Conflicts, and the subtitle in the room left over. */
	private void placeHeaderLeft() {
		keyboardButton.visible = !side;
		float right = conflictsButton.x;
		if (!side) {
			keyboardButton.bounds(conflictsButton.x - 4 - HEADER, conflictsButton.y, HEADER, HEADER);
			right = keyboardButton.x;
		}
		float hy = conflictsButton.y;
		subtitle.bounds(title.right() + 8, hy + (HEADER - TextRole.SMALL.lineHeight()) / 2f + 1,
			Math.max(0, right - 8 - title.right() - 8), TextRole.SMALL.lineHeight());
	}

	/** Beside the list on wide windows; on small ones, the keyboard or the list, as the button picks. */
	private void showKeyboard() {
		keyboard.visible = side || keyboardOnly;
		list.visible = side || !keyboardOnly;
		search.visible = list.visible;
		keyboardButton.tooltip(keyboardOnly ? "Show the list" : "Show the keyboard");
	}

	private void updateConflictButton() {
		String text = conflictsOnly ? "Showing conflicts" : conflictCount == 0 ? "No conflicts" : conflictCount + (conflictCount == 1 ? " conflict" : " conflicts");
		conflictsButton.setText(text);
		conflictsButton.icon(conflictCount == 0 && !conflictsOnly ? Icons.CHECK : Icons.WARNING);
		conflictsButton.selected(conflictsOnly);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		mappings = Keybinds.allMappings(minecraft);
		int count = 0;
		for (KeyMapping k : mappings) if (!conflicts(mappings, k).isEmpty()) count++;
		if (count != conflictCount) {
			conflictCount = count;
			updateConflictButton();
			float old = conflictsButton.w;
			float cbw = Math.max(70, conflictsButton.prefWidth());
			conflictsButton.bounds(conflictsButton.x + old - cbw, conflictsButton.y, cbw, HEADER);
			placeHeaderLeft();
		}
		updateKeyboard();
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	/** What the keyboard shows this frame: the binds on each key, the clashes and the key to ring. */
	private void updateKeyboard() {
		java.util.Map<String, List<String>> uses = new java.util.HashMap<>();
		java.util.Set<String> clashing = new java.util.HashSet<>();
		for (KeyMapping k : mappings) {
			if (k.isUnbound()) continue;
			uses.computeIfAbsent(k.saveString(), x -> new ArrayList<>()).add(Keybinds.displayName(k));
			if (!conflicts(mappings, k).isEmpty()) clashing.add(k.saveString());
		}
		// Keys made in Ability Keys and Auto Text (they keep their own lists, so they are not rows here).
		if (com.stellarclient.module.Modules.ABILITY_KEYS.enabled) {
			for (com.stellarclient.chat.AbilityKeysModule.Key a : com.stellarclient.module.Modules.ABILITY_KEYS.keys.get()) {
				if (a.unbound()) continue;
				List<String> cmds = a.commands();
				String what = cmds.isEmpty() ? "Ability Keys" : "Ability Keys " + cmds.getFirst() + (cmds.size() > 1 ? " +" + (cmds.size() - 1) : "");
				uses.computeIfAbsent(a.key().getName(), x -> new ArrayList<>()).add(a.modifier.equals("None") ? what : what + " (" + a.modifier + ")");
			}
		}
		if (com.stellarclient.module.Modules.AUTO_TEXT.enabled) {
			for (com.stellarclient.chat.AutoTextModule.Entry a : com.stellarclient.module.Modules.AUTO_TEXT.entries.get()) {
				if (!a.unbound()) uses.computeIfAbsent(a.key().getName(), x -> new ArrayList<>()).add("Auto Text " + a.text);
			}
		}
		keyboard.uses = uses;
		keyboard.clashing = clashing;
		keyboard.selected = keyFilter;
		keyboard.listening = editing != null;
		KeyMapping ring = null;
		if (editing != null) {
			ring = editing.mapping();
		} else {
			float best = 0.5f;
			for (Node n : rows) {
				if (n instanceof Row r && r.hoverAmount() > best) {
					best = r.hoverAmount();
					ring = r.entry.mapping();
				}
			}
		}
		keyboard.ringed = ring == null || ring.isUnbound() ? null : ring.saveString();
	}

	// ------------------------------------------------------------------ actions

	/** A key on the keyboard was clicked: list only the binds on it (click it again to list all). */
	private void keyClicked(InputConstants.Key key) {
		keyFilter = key.getName().equals(keyFilter) ? null : key.getName();
		if (keyFilter != null && keyboardOnly) {
			keyboardOnly = false;
			showKeyboard();
		}
		Sfx.click();
		rebuild();
	}

	private void toggleKeyboard() {
		keyboardOnly = !keyboardOnly;
		editing = null;
		showKeyboard();
	}

	/** For tests: the keyboard's cap for a key name, as a screen point (GUI px), or null when it is hidden. */
	public float[] testKeyboardKey(String keyName) {
		return keyboard.visible ? keyboard.centreOf(keyName) : null;
	}

	/** For tests: presses the keyboard button (small windows). */
	public void testToggleKeyboard() {
		toggleKeyboard();
	}

	/** For tests: the key the list is narrowed to, or null. */
	public String testKeyFilter() {
		return keyFilter;
	}

	private void toggleConflicts() {
		conflictsOnly = !conflictsOnly;
		updateConflictButton();
		rebuild();
	}

	private void bind(Entry e, InputConstants.Key key) {
		if (e.bind() != null) {
			e.bind().setKey(key);
		} else {
			e.mapping().setKey(key);
			KeyMapping.resetMapping();
		}
		minecraft.options.save();
		StellarConfig.save();
		editing = null;
		if (key == InputConstants.UNKNOWN) Sfx.back();
		else Sfx.success();
	}

	private void setMode(Entry e, String label) {
		if (e.toggle() != null) {
			e.toggle().set(label.equals("Toggle"));
			minecraft.options.save();
		} else {
			Keybind.Mode m = Keybind.Mode.of(label);
			if (m != null) e.bind().setMode(m);
			StellarConfig.save();
		}
	}

	private void confirmReset() {
		Modal.confirmDanger(root, "Reset all keybinds?", "Every Minecraft, Stellar and module key goes back to its default. You can't undo this.",
			"Reset all", this::resetAllKeys);
	}

	private void resetAllKeys() {
		for (Entry e : entries()) {
			if (e.bind() != null) e.bind().setKey(e.mapping().getDefaultKey());
			else e.mapping().setKey(e.mapping().getDefaultKey());
		}
		KeyMapping.resetMapping();
		minecraft.options.save();
		StellarConfig.save();
		rebuild();
		root.toast(Toast.success("Keybinds reset", "Every key is back to its default."));
	}

	/** For tests: the screen position (GUI px) of the key pill of the first row with this name, or null. */
	public float[] testKeyCentre(String name) {
		for (Node n : rows) {
			if (n instanceof Row r && r.entry.name().equals(name)) {
				return new float[] {r.key.x + r.key.w / 2f, r.key.y - list.scrollY() + r.key.h / 2f};
			}
		}
		return null;
	}

	/** For tests: asks to reset every key (the dialog stays open). */
	public void testConfirmReset() {
		confirmReset();
	}

	// ------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (editing != null && !root.hasOverlay()) {
			// While listening, a key clicked on the keyboard becomes the key; any other click, that mouse button.
			InputConstants.Key onBoard = event.button() == InputConstants.MOUSE_BUTTON_LEFT ? keyboard.hoveredKey() : null;
			bind(editing, onBoard != null ? onBoard : InputConstants.Type.MOUSE.getOrCreate(event.button()));
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (editing != null && !root.hasOverlay()) {
			//? if !=1.21.6
			bind(editing, event.key() == InputConstants.KEY_ESCAPE ? InputConstants.UNKNOWN : InputConstants.getKey(event));
			//? else
			//bind(editing, event.key() == InputConstants.KEY_ESCAPE ? InputConstants.UNKNOWN : InputConstants.getKey(event.key(), event.scancode()));
			boundKeyAt = System.currentTimeMillis();
			return true;
		}
		if (event.isEscape() && !root.hasOverlay()) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	/** Keeps the window's text input on so letters reach the search from anywhere (not while a key is listening). */
	@Override
	protected boolean typeAnywhere() {
		return editing == null && !root.hasOverlay();
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (System.currentTimeMillis() - boundKeyAt < 150) return true; // the key just bound
		// Typing anywhere goes to the search box.
		if (editing == null && !root.hasOverlay() && root.focused() != search && event.isAllowedChatCharacter()) root.focus(search);
		return super.charTyped(event);
	}

	@Override
	public void onClose() {
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	// ------------------------------------------------------------------ nodes

	/** A category name above its keys. */
	private static final class CategoryHeader extends Node {
		private final String text;

		CategoryHeader(String text) {
			this.text = text.toUpperCase(Locale.ROOT);
		}

		@Override
		protected void draw(Ctx c) {
			float mid = y + h / 2f + 2;
			Paint.rect(c.g, x + 4, mid - 4, 2, 8, 1, Tokens.accent());
			Text.drawTracked(c.g, TextRole.CAPTION, text, x + 10, mid, 0.6f, Tokens.TEXT_BODY);
		}
	}

	/** One key: its name, a clash note, the Hold/Toggle switch and the key itself. */
	private final class Row extends Node {
		final Entry entry;
		private final Segmented mode;
		private final KeyChip key;

		Row(Entry entry) {
			this.entry = entry;
			this.mode = entry.hasModes() ? add(new Segmented(entry.modeLabels(), entry::modeLabel, s -> setMode(entry, s))) : null;
			this.key = add(new KeyChip(entry));
			if (mode != null) mode.tooltip("How the key acts: held down, or pressed once to switch");
		}

		@Override
		protected void layout() {
			float kx = x + w - 4 - KEY_W;
			key.bounds(kx, y + (h - KEY_H) / 2f, KEY_W, KEY_H);
			if (mode != null) {
				float mw = mode.prefWidth();
				mode.bounds(kx - 6 - mw, y + (h - Tokens.H_SMALL) / 2f, mw, Tokens.H_SMALL);
			}
		}

		@Override
		protected void draw(Ctx c) {
			float hv = hoverAmount();
			if (hv > 0.01f || entry == editing) {
				Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL, Theme.withAlpha(0xFFFFFF, Math.round(0x0E * Math.max(hv, entry == editing ? 1 : 0))));
			}
			float mid = y + h / 2f;
			float nameRight = (mode != null ? mode.x : key.x) - 8;
			List<KeyMapping> clash = conflicts(mappings, entry.mapping());
			float nameW = Text.width(TextRole.LABEL, entry.name());
			if (!clash.isEmpty()) {
				String with = "Also " + Keybinds.displayName(clash.getFirst()) + (clash.size() > 1 ? " +" + (clash.size() - 1) : "");
				float room = nameRight - (x + 8 + Math.min(nameW, (nameRight - x - 8) * 0.55f) + 8);
				float ww = Math.min(Text.width(TextRole.CAPTION, with), room);
				if (ww > 20) {
					Text.drawEllipsized(c.g, TextRole.CAPTION, with, nameRight - ww, mid, ww + 0.5f, Tokens.DANGER);
					nameRight -= ww + 8;
				}
			}
			Text.drawEllipsized(c.g, TextRole.LABEL, entry.name(), x + 8, mid, nameRight - x - 8, Tokens.TEXT_BODY);
		}
	}

	/** The key: an outlined pill; click to listen, right-click to reset. Red when it clashes. */
	private final class KeyChip extends Node {
		final Entry entry;

		KeyChip(Entry entry) {
			this.entry = entry;
		}

		@Override
		public boolean interactive() {
			return true;
		}

		@Override
		public boolean mouseDown(float lx, float ly, int button) {
			return button == 0 || button == 1;
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			if (!inside) return;
			if (button == 1) {
				bind(entry, entry.mapping().getDefaultKey());
			} else {
				editing = entry;
				Sfx.click();
			}
		}

		@Override
		protected void draw(Ctx c) {
			KeyMapping k = entry.mapping();
			boolean listening = entry == editing;
			boolean clash = !listening && !conflicts(mappings, k).isEmpty();
			float hv = hoverAmount();
			float r = h / 2f;
			String text;
			int color;
			int rim;
			if (listening) {
				float pulse = 0.55f + 0.45f * (float) Math.sin(c.time * 6);
				Paint.pill(c.g, x, y, w, h, Tokens.accentDim());
				rim = Theme.withAlpha(Tokens.accent(), Math.round(255 * pulse));
				text = "PRESS A KEY";
				color = Tokens.TEXT;
			} else {
				if (hv > 0.01f) Paint.pill(c.g, x, y, w, h, Theme.withAlpha(0xFFFFFF, Math.round(0x10 * hv)));
				boolean none = k.isUnbound();
				text = none ? "NONE" : k.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
				if (clash) {
					rim = Tokens.DANGER;
					color = Tokens.DANGER;
				} else {
					rim = Theme.mix(Tokens.KEYBIND_OUTLINE, 0xFF5A5E62, hv);
					color = none ? Tokens.TEXT_FAINT : k.isDefault() ? Theme.mix(Tokens.TEXT_BODY, Tokens.TEXT, hv) : Tokens.accentHover();
				}
			}
			Paint.outline(c.g, x, y, w, h, r, 1, rim);
			Text.drawCentered(c.g, TextRole.CAPTION, Text.ellipsize(TextRole.CAPTION, text, w - 8), x + w / 2f, y + h / 2f, color);
		}
	}

	/** What you can do, or what to press while listening; the empty-list message. */
	private final class Footer extends Node {
		@Override
		protected void draw(Ctx c) {
			float mid = y + h / 2f;
			String hint = editing != null ? "Press a key or mouse button  ·  Esc to unbind"
				: keyFilter != null ? "Binds on " + InputConstants.getKey(keyFilter).getDisplayName().getString() + "  ·  click the key again to show all"
				: "Click a key to change it  ·  right-click to reset  ·  Hold/Toggle sets how it acts";
			Icons.draw(c.g, Icons.INFO, Icons.Weight.BOLD, x, mid - Tokens.ICON_SM / 2f, Tokens.ICON_SM, editing != null ? Tokens.accent() : Tokens.TEXT_FAINT);
			Text.drawEllipsized(c.g, TextRole.SMALL, hint, x + Tokens.ICON_SM + 4, mid, w - Tokens.ICON_SM - 4, editing != null ? Tokens.TEXT_BODY : Tokens.TEXT_LABEL);
			if (rows.isEmpty() && list.visible) {
				float cx = list.x + list.w / 2f, cy = list.y + list.h / 2f - 6;
				Paint.circle(c.g, cx, cy - 14, 14, Tokens.RAISED);
				Icons.drawCentered(c.g, conflictsOnly ? Icons.CHECK : Icons.SEARCH, Icons.Weight.BOLD, cx, cy - 14, Tokens.ICON_LG, Tokens.TEXT_MUTED);
				Text.drawCentered(c.g, TextRole.SUBTITLE, conflictsOnly ? "No conflicts. Nice." : keyFilter != null ? "Nothing is on that key" : "No keybinds match", cx, cy + 10, Tokens.TEXT);
			}
		}
	}
}
