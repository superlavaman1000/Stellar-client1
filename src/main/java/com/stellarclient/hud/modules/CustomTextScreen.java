package com.stellarclient.hud.modules;

import com.stellarclient.config.StellarConfig;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.TextField;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Where Custom Text's line is written: the text, and a button for each placeholder. Changes show on the HUD as you type. */
public final class CustomTextScreen extends UiScreen {
	private final Screen parent;
	private final CustomTextModule module;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.PANEL));
	private final TextBlock title = root.tree.add(new TextBlock("CUSTOM TEXT", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final IconButton close = root.tree.add(new IconButton(Icons.CLOSE, this::onClose).style(IconButton.Style.CLOSE).tooltip("Done"));
	private final TextField field = root.tree.add(new TextField("Your text").maxLength(CustomTextModule.MAX_LENGTH));
	private final TextBlock insertLabel = root.tree.add(new TextBlock("LIVE VALUES (CLICK TO ADD)", TextRole.CAPTION, Tokens.TEXT_LABEL).tracking(0.6f));
	private final List<Button> placeholders = new ArrayList<>();
	private final Button reset = root.tree.add(Button.ghost("Reset", this::reset));
	private final Button done = root.tree.add(Button.primary("Done", this::onClose).icon(Icons.CHECK));

	public CustomTextScreen(Screen parent, CustomTextModule module) {
		super(Component.literal("Custom Text"));
		this.parent = parent;
		this.module = module;
		field.setValue(module.text.get());
		field.onChange(module.text::set);
		field.onEnter(this::onClose);
		for (String p : CustomTextModule.PLACEHOLDERS) placeholders.add(root.tree.add(Button.secondary(p, () -> insert(p))));
	}

	@Override
	protected void onOpened() {
		root.focus(field);
	}

	private void insert(String placeholder) {
		if (field.value().length() + placeholder.length() <= CustomTextModule.MAX_LENGTH) set(field.value() + placeholder);
		root.focus(field);
	}

	private void reset() {
		set(module.text.defaultValue());
		root.focus(field);
	}

	private void set(String text) {
		field.setValue(text);
		module.text.set(field.value());
	}

	@Override
	protected void layout(int w, int h) {
		float pw = Math.min(320, w - 12);
		float cw = pw - Tokens.PAD_PANEL * 2;
		float gap = 4;
		// The buttons wrap onto as many rows as this width needs.
		int rows = 1;
		float bx = 0;
		for (Button b : placeholders) {
			if (bx > 0 && bx + b.prefWidth() > cw) {
				rows++;
				bx = 0;
			}
			bx += b.prefWidth() + gap;
		}
		float capH = TextRole.CAPTION.lineHeight();
		float ph = 10 + 18 + 8 + Tokens.H_CONTROL + 8 + capH + 3 + rows * (Tokens.H_CONTROL + gap) + 6 + Tokens.H_CONTROL + Tokens.PAD_PANEL;
		panel.bounds(Math.round((w - pw) / 2f), Math.max(4, Math.round((h - ph) / 2f)), pw, ph);
		float x0 = panel.x + Tokens.PAD_PANEL;
		float y = panel.y + 10;
		title.bounds(x0, y + (18 - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		close.bounds(panel.right() - Tokens.PAD_PANEL - 18, y, 18, 18);
		y += 18 + 8;
		field.bounds(x0, y, cw, Tokens.H_CONTROL);
		y = field.bottom() + 8;
		insertLabel.bounds(x0, y, insertLabel.prefWidth(), capH);
		y += capH + 3;
		bx = 0;
		for (Button b : placeholders) {
			if (bx > 0 && bx + b.prefWidth() > cw) {
				y += Tokens.H_CONTROL + gap;
				bx = 0;
			}
			b.bounds(x0 + bx, y, b.prefWidth(), Tokens.H_CONTROL);
			bx += b.prefWidth() + gap;
		}
		y += Tokens.H_CONTROL + gap + 6;
		reset.bounds(x0, y, reset.prefWidth(), Tokens.H_CONTROL);
		done.bounds(x0 + cw - done.prefWidth(), y, done.prefWidth(), Tokens.H_CONTROL);
	}

	@Override
	public void onClose() {
		StellarConfig.save();
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}
}
