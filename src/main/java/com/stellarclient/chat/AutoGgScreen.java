package com.stellarclient.chat;

import com.stellarclient.config.StellarConfig;
import com.stellarclient.module.Modules;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Modal;
import com.stellarclient.ui.widgets.TextField;
import com.stellarclient.ui.widgets.Toast;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;

/**
 * Auto GG's message and the end-of-game lines it watches for (regular expressions, matched against server
 * messages only). Lines that don't compile are marked red and ignored.
 */
public final class AutoGgScreen extends MacroListScreen {
	private static final int MAX_LINES = 30;
	private static final float LABEL_W = 70;

	private final TextField message = root.tree.add(new TextField("gg"));
	private final MessageLabel messageLabel = root.tree.add(new MessageLabel());
	private final Button restore = root.tree.add(Button.ghost("Defaults", this::askRestore).icon(Icons.RESET));

	public AutoGgScreen(Screen parent) {
		super(parent, Modules.AUTO_GG, "AUTO GG", "Says it once when a game ends", "Add line");
		message.maxLength(ChatMacros.MAX_LENGTH);
		message.setValue(gg().message.get());
		message.onChange(s -> gg().message.set(ChatMacros.clean(s)));
		message.onEnter(() -> root.focus(null));
		restore.tooltip("Put the end-of-game lines back to Stellar's defaults");
	}

	private static AutoGgModule gg() {
		return Modules.AUTO_GG;
	}

	@Override
	protected List<Node> headerButtons() {
		return List.of(restore);
	}

	@Override
	protected float extraHeight() {
		return Tokens.H_CONTROL + 6;
	}

	@Override
	protected void layoutExtra(float x, float y, float w) {
		// Lined up with the rows below: they end at the remove button.
		messageLabel.bounds(x + 2, y, LABEL_W, Tokens.H_CONTROL);
		message.bounds(x + LABEL_W, y, w - 6 - Tokens.H_CONTROL - 6 - LABEL_W, Tokens.H_CONTROL);
	}

	@Override
	protected List<Node> buildRows() {
		List<Node> out = new ArrayList<>();
		List<String> lines = gg().patterns.get();
		for (int i = 0; i < lines.size(); i++) out.add(new Row(i));
		return out;
	}

	@Override
	protected void addItem() {
		List<String> lines = new ArrayList<>(gg().patterns.get());
		if (lines.size() >= MAX_LINES) {
			root.toast(Toast.error("That's the limit", MAX_LINES + " lines at most."));
			return;
		}
		lines.add("");
		gg().patterns.set(lines);
		rebuild();
		list.scrollTo(list.maxScroll(), false);
		if (rows.getLast() instanceof Row r) root.focus(r.field);
	}

	private void askRestore() {
		Modal.confirm(root, "Restore the default lines?", "Your own end-of-game lines are replaced by Stellar's defaults for Hypixel and other minigame servers.",
			"Restore", () -> {
				gg().patterns.reset();
				StellarConfig.save();
				rebuild();
				root.toast(Toast.success("Lines restored", "Auto GG watches for the default end-of-game lines again."));
			});
	}

	@Override
	protected String hint() {
		return "Lines are regular expressions, matched against server messages (not player chat)  ·  " + gg().cooldown.format() + " cooldown";
	}

	@Override
	protected String emptyTitle() {
		return "No end-of-game lines";
	}

	@Override
	protected String emptyBody() {
		return "Add one, like ^Winner: or ^1st Killer, or restore the defaults.";
	}

	/** For tests: scrolls to the last line. */
	public void testScrollToEnd() {
		list.scrollTo(list.maxScroll(), true);
	}

	/** For tests: how many lines the list shows. */
	public int testRowCount() {
		return rows.size();
	}

	/** "Message" beside its field. */
	private static final class MessageLabel extends Node {
		@Override
		protected void draw(Ctx c) {
			Text.drawMid(c.g, TextRole.LABEL, "Message", x, y + h / 2f, Tokens.TEXT_LABEL);
		}
	}

	/** One end-of-game line: the pattern (red when it doesn't compile) and remove. */
	private final class Row extends Node {
		final int index;
		final TextField field;
		final IconButton remove;

		Row(int index) {
			this.index = index;
			field = add(new TextField("A line that ends a game, like ^VICTORY"));
			field.maxLength(200);
			field.setValue(gg().patterns.get().get(index));
			field.onChange(s -> {
				List<String> lines = new ArrayList<>(gg().patterns.get());
				if (index < lines.size()) lines.set(index, s);
				gg().patterns.set(lines);
			});
			field.onEnter(() -> root.focus(null));
			remove = add(new IconButton(Icons.CLOSE, () -> {
				List<String> lines = new ArrayList<>(gg().patterns.get());
				if (index < lines.size()) lines.remove(index);
				gg().patterns.set(lines);
				StellarConfig.save();
				rebuild();
			}).style(IconButton.Style.GHOST).tooltip("Remove this line"));
		}

		@Override
		protected void layout() {
			remove.bounds(x + w - Tokens.H_CONTROL, y + (h - Tokens.H_CONTROL) / 2f, Tokens.H_CONTROL, Tokens.H_CONTROL);
			field.bounds(x, y + (h - Tokens.H_CONTROL) / 2f, remove.x - 6 - x, Tokens.H_CONTROL);
		}

		@Override
		protected void draw(Ctx c) {
			rowBackground(c, this);
		}

		@Override
		protected void drawOver(Ctx c) {
			boolean bad = !field.value().isBlank() && !AutoGgModule.valid(field.value());
			field.tooltip(bad ? "This isn't a valid regular expression, so it is ignored" : null);
			if (bad) Paint.outline(c.g, field.x, field.y, field.w, field.h, Tokens.R_CONTROL, 1, Tokens.DANGER);
		}
	}
}
