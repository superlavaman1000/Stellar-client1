package com.stellarclient.chat;

import com.stellarclient.config.StellarConfig;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Modules;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.widgets.Dropdown;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.KeybindField;
import com.stellarclient.ui.widgets.TextField;
import com.stellarclient.ui.widgets.Toast;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;

/**
 * Ability Keys' editor: one row per key with its key, an optional Ctrl / Shift / Alt, its mode and its commands
 * (several split with ";"). Add, rebind, edit or remove them.
 */
public final class AbilityKeysScreen extends MacroListScreen {
	private static final float KEY_W = 62, MOD_W = 50, MODE_W = 66;

	public AbilityKeysScreen(Screen parent) {
		super(parent, Modules.ABILITY_KEYS, "ABILITY KEYS", "Keys that run commands", "Add key");
		addButton.icon(Icons.KEYBOARD);
	}

	private static AbilityKeysModule keys() {
		return Modules.ABILITY_KEYS;
	}

	@Override
	protected List<Node> buildRows() {
		List<Node> out = new ArrayList<>();
		for (AbilityKeysModule.Key k : keys().keys.get()) out.add(new Row(k));
		return out;
	}

	@Override
	protected void addItem() {
		if (keys().keys.get().size() >= AbilityKeysModule.MAX_KEYS) {
			root.toast(Toast.error("That's the limit", AbilityKeysModule.MAX_KEYS + " keys at most."));
			return;
		}
		keys().keys.add();
		// Adding the first key means you want them working.
		if (!keys().enabled) keys().setEnabled(true);
		StellarConfig.save();
		rebuild();
		list.scrollTo(list.maxScroll(), false);
		if (rows.getLast() instanceof Row r) root.focus(r.text);
	}

	@Override
	protected String hint() {
		return "Split commands with ;  ·  Cycle sends the next each press  ·  %x% %y% %z% %name% %target%";
	}

	@Override
	protected String emptyTitle() {
		return "No ability keys yet";
	}

	@Override
	protected String emptyBody() {
		return "Add one, pick its key and type a command like /ability 1.";
	}

	/** For tests: how many rows the list shows. */
	public int testRowCount() {
		return rows.size();
	}

	/** One key: the key, its modifier, its mode, the commands, and remove. */
	private final class Row extends Node {
		final AbilityKeysModule.Key entry;
		final KeybindField key;
		final Dropdown modifier;
		final Dropdown mode;
		final TextField text;
		final IconButton remove;

		Row(AbilityKeysModule.Key entry) {
			this.entry = entry;
			key = add(new KeybindField(entry::key, k -> {
				entry.setKey(k);
				StellarConfig.save();
			}));
			modifier = add(new Dropdown(AbilityKeysModule.MODIFIERS, () -> entry.modifier, v -> {
				entry.modifier = v;
				StellarConfig.save();
			}));
			mode = add(new Dropdown(AbilityKeysModule.MODES, () -> entry.mode, v -> {
				entry.mode = v;
				StellarConfig.save();
			}));
			text = add(new TextField("/ability 1   (several: /a; /b)"));
			text.maxLength(ChatMacros.MAX_LENGTH * 2);
			text.setValue(entry.text);
			text.onChange(entry::setText);
			text.onEnter(() -> root.focus(null));
			remove = add(new IconButton(Icons.CLOSE, () -> {
				keys().keys.remove(entry);
				StellarConfig.save();
				rebuild();
			}).style(IconButton.Style.GHOST).tooltip("Remove this key"));
		}

		@Override
		protected void layout() {
			float cy = y + (h - Tokens.H_CONTROL) / 2f;
			key.bounds(x + 4, y + (h - 14) / 2f, KEY_W, 14);
			modifier.bounds(key.right() + 4, cy, MOD_W, Tokens.H_CONTROL);
			mode.bounds(modifier.right() + 4, cy, MODE_W, Tokens.H_CONTROL);
			remove.bounds(x + w - Tokens.H_CONTROL, cy, Tokens.H_CONTROL, Tokens.H_CONTROL);
			float tx = mode.right() + 6;
			text.bounds(tx, cy, remove.x - 6 - tx, Tokens.H_CONTROL);
		}

		@Override
		protected void draw(Ctx c) {
			rowBackground(c, this);
		}

		@Override
		protected void drawOver(Ctx c) {
			// A key Minecraft (or another Stellar key) already uses, without a modifier: a red rim and the tooltip says which.
			List<String> clash = entry.unbound() || minecraft == null || key.listening() || !entry.modifier.equals("None")
				? List.of() : Keybinds.conflicts(minecraft, entry.mapping());
			key.tooltip(clash.isEmpty() ? entry.label() : "Also used by " + String.join(", ", clash) + " — both happen");
			if (!clash.isEmpty()) Paint.outline(c.g, key.x, key.y, key.w, key.h, Tokens.R_CONTROL, 1, Tokens.DANGER);
		}
	}
}
