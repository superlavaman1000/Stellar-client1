package com.stellarclient.chat;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Modules;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.KeybindField;
import com.stellarclient.ui.widgets.TextField;
import com.stellarclient.ui.widgets.Toast;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;

/** Auto Text's hotkeys: one row per key, with the message it sends. Add, rebind, edit or remove them. */
public final class AutoTextScreen extends MacroListScreen {
	private static final float KEY_W = 78;

	public AutoTextScreen(Screen parent) {
		super(parent, Modules.AUTO_TEXT, "AUTO TEXT", "One message per key press", "Add hotkey");
		addButton.icon(Icons.KEYBOARD);
	}

	private static AutoTextModule auto() {
		return Modules.AUTO_TEXT;
	}

	@Override
	protected List<Node> buildRows() {
		List<Node> out = new ArrayList<>();
		for (AutoTextModule.Entry e : auto().entries.get()) out.add(new Row(e));
		return out;
	}

	@Override
	protected void addItem() {
		if (auto().entries.get().size() >= AutoTextModule.MAX_ENTRIES) {
			root.toast(Toast.error("That's the limit", AutoTextModule.MAX_ENTRIES + " hotkeys at most."));
			return;
		}
		auto().entries.add(InputConstants.UNKNOWN, "");
		StellarConfig.save();
		rebuild();
		list.scrollTo(list.maxScroll(), false);
		// Start typing the message of the new row straight away.
		if (rows.getLast() instanceof Row r) root.focus(r.text);
	}

	@Override
	protected String hint() {
		String cd = auto().cooldownLabel();
		return "Click a key to bind it (Esc clears)  ·  one message per press, " + cd + " cooldown  ·  start with / for a command";
	}

	@Override
	protected String emptyTitle() {
		return "No hotkeys yet";
	}

	@Override
	protected String emptyBody() {
		return "Add one, pick its key and type a message like gg or /rq.";
	}

	/** For tests: how many rows the list shows. */
	public int testRowCount() {
		return rows.size();
	}

	/** One hotkey: its key, the message, and remove. */
	private final class Row extends Node {
		final AutoTextModule.Entry entry;
		final KeybindField key;
		final TextField text;
		final IconButton remove;

		Row(AutoTextModule.Entry entry) {
			this.entry = entry;
			key = add(new KeybindField(entry::key, k -> {
				entry.setKey(k);
				StellarConfig.save();
			}));
			text = add(new TextField("Message or /command, like gg or /rq"));
			text.maxLength(ChatMacros.MAX_LENGTH);
			text.setValue(entry.text);
			text.onChange(s -> entry.text = ChatMacros.clean(s));
			text.onEnter(() -> root.focus(null));
			remove = add(new IconButton(Icons.CLOSE, () -> {
				auto().entries.remove(entry);
				StellarConfig.save();
				rebuild();
			}).style(IconButton.Style.GHOST).tooltip("Remove this hotkey"));
		}

		@Override
		protected void layout() {
			key.bounds(x + 4, y + (h - 14) / 2f, KEY_W, 14);
			remove.bounds(x + w - Tokens.H_CONTROL, y + (h - Tokens.H_CONTROL) / 2f, Tokens.H_CONTROL, Tokens.H_CONTROL);
			float tx = key.right() + 8;
			text.bounds(tx, y + (h - Tokens.H_CONTROL) / 2f, remove.x - 6 - tx, Tokens.H_CONTROL);
		}

		@Override
		protected void draw(Ctx c) {
			rowBackground(c, this);
		}

		@Override
		protected void drawOver(Ctx c) {
			// Another key already on this one: a red rim, and the tooltip says which.
			List<String> clash = entry.unbound() || minecraft == null || key.listening() ? List.of() : Keybinds.conflicts(minecraft, entry.mapping());
			key.tooltip(clash.isEmpty() ? null : "Also used by " + String.join(", ", clash));
			if (!clash.isEmpty()) Paint.outline(c.g, key.x, key.y, key.w, key.h, Tokens.R_CONTROL, 1, Tokens.DANGER);
		}
	}
}
