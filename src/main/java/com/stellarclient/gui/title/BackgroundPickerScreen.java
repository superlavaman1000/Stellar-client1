package com.stellarclient.gui.title;

import com.stellarclient.config.StellarConfig;
import com.stellarclient.module.Modules;
import com.stellarclient.settings.CustomizeModule;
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
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.Slider;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.Toggle;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Picks the title-screen picture: every PNG or JPG in {@code config/stellar/backgrounds} as a thumbnail (click
 * one to use it), Open folder and Refresh, and the slideshow, blur and darken options. The background behind
 * this screen is the live result.
 */
public class BackgroundPickerScreen extends UiScreen {
	private final Screen parent;
	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("TITLE SCREEN PICTURE", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final Button folder = root.tree.add(Button.secondary("Open folder", CustomBackgrounds::openFolder).icon(Icons.EXTERNAL));
	private final Button refresh = root.tree.add(Button.ghost("Refresh", this::reload).icon(Icons.RESET));
	private final Button useDefault = root.tree.add(Button.ghost("Use the default scenes", this::useDefault));
	private final TextBlock hint = root.tree.add(new TextBlock("", TextRole.SMALL, Tokens.TEXT_LABEL).wrap());
	private final ScrollPanel scroll = root.tree.add(new ScrollPanel());
	private final List<Tile> tiles = new ArrayList<>();
	private final Label slideLabel = root.tree.add(new Label("Slideshow"));
	private final Toggle slideshow = root.tree.add(Toggle.of(Modules.CUSTOMIZE.titleCustomSlideshow));
	private final Label blurLabel = root.tree.add(new Label("Blur"));
	private final Slider blur = root.tree.add(Slider.of(Modules.CUSTOMIZE.titleCustomBlur));
	private final Label dimLabel = root.tree.add(new Label("Darken"));
	private final Slider dim = root.tree.add(Slider.of(Modules.CUSTOMIZE.titleCustomDim));
	private List<String> shown = List.of();

	public BackgroundPickerScreen(Screen parent) {
		super(Component.literal("Title screen picture"));
		this.parent = parent;
		folder.tooltip(CustomBackgrounds.DIR.toAbsolutePath().toString());
		CustomBackgrounds.folder();
		CustomBackgrounds.rescan();
		rebuild();
	}

	private void reload() {
		CustomBackgrounds.rescan();
		rebuild();
		layout(width, height);
	}

	private void useDefault() {
		Modules.CUSTOMIZE.titleBackground.set(CustomizeModule.BG_ROTATE);
		StellarConfig.save();
	}

	private void rebuild() {
		shown = CustomBackgrounds.list();
		for (Tile t : tiles) scroll.remove(t);
		tiles.clear();
		for (String name : shown) tiles.add(scroll.add(new Tile(name)));
		hint.setText(shown.isEmpty()
			? "No pictures yet. Put PNG or JPG files in the folder (Open folder), then press Refresh."
			: "Click a picture to use it. Big pictures are scaled down; the original files are never changed.");
	}

	private void choose(String name) {
		CustomizeModule cm = Modules.CUSTOMIZE;
		cm.titleCustomImage.set(name);
		cm.titleBackground.set(CustomizeModule.BG_CUSTOM);
		StellarConfig.save();
		Sfx.click();
	}

	@Override
	public void tick() {
		super.tick();
		// Files added while the screen is open show up within a few seconds.
		if (!CustomBackgrounds.list().equals(shown)) {
			rebuild();
			layout(width, height);
		}
	}

	@Override
	protected void layout(int w, int h) {
		float pw = Math.min(w - 20, 460);
		float ph = Math.min(h - 16, 340);
		float px0 = Math.round((w - pw) / 2f);
		panel.bounds(px0, Math.round((h - ph) / 2f), pw, ph);
		float px = px0 + Tokens.PAD_PANEL;
		float inner = pw - Tokens.PAD_PANEL * 2;
		float hy = panel.y + 10;
		back.bounds(px, hy, Tokens.H_CONTROL, Tokens.H_CONTROL);
		title.bounds(back.right() + 8, hy + (Tokens.H_CONTROL - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		float bx = px0 + pw - Tokens.PAD_PANEL;
		refresh.bounds(bx - refresh.prefWidth(), hy, refresh.prefWidth(), Tokens.H_CONTROL);
		folder.bounds(refresh.x - 4 - folder.prefWidth(), hy, folder.prefWidth(), Tokens.H_CONTROL);
		float y = hy + Tokens.H_CONTROL + 8;
		hint.bounds(px, y, inner, 0);
		hint.bounds(px, y, inner, hint.prefHeight());
		y += hint.h + 6;

		// Options along the bottom.
		float oy = panel.y + ph - 10 - Tokens.H_CONTROL;
		float x = px;
		slideLabel.bounds(x, oy, slideLabel.prefWidth(), Tokens.H_CONTROL);
		x = slideLabel.right() + 4;
		slideshow.bounds(x, oy + (Tokens.H_CONTROL - slideshow.prefHeight()) / 2f, slideshow.prefWidth(), slideshow.prefHeight());
		x = slideshow.right() + 12;
		float sw = Math.max(50, (px0 + pw - Tokens.PAD_PANEL - x - blurLabel.prefWidth() - dimLabel.prefWidth() - 24 - useDefault.prefWidth()) / 2f);
		blurLabel.bounds(x, oy, blurLabel.prefWidth(), Tokens.H_CONTROL);
		blur.bounds(blurLabel.right() + 4, oy, sw, Tokens.H_CONTROL);
		dimLabel.bounds(blur.right() + 8, oy, dimLabel.prefWidth(), Tokens.H_CONTROL);
		dim.bounds(dimLabel.right() + 4, oy, sw, Tokens.H_CONTROL);
		useDefault.bounds(px0 + pw - Tokens.PAD_PANEL - useDefault.prefWidth(), oy, useDefault.prefWidth(), Tokens.H_CONTROL);

		float sy = y, sh = oy - 8 - sy;
		scroll.bounds(px0 + 4, sy, pw - 8, sh);
		int cols = Math.max(2, (int) ((inner + 6) / 112));
		float tw = (inner - (cols - 1) * 6) / cols, th = tw * 9 / 16f + 12;
		for (int i = 0; i < tiles.size(); i++) {
			tiles.get(i).bounds(px + (i % cols) * (tw + 6), sy + 2 + (i / cols) * (th + 6), tw, th);
		}
		int rows = (tiles.size() + cols - 1) / cols;
		scroll.setContentHeight(rows * (th + 6) + 4);
	}

	@Override
	public void onClose() {
		StellarConfig.save();
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	/** A small text label beside an option. */
	private static final class Label extends Node {
		private final String text;

		Label(String text) {
			this.text = text;
		}

		@Override
		public float prefWidth() {
			return Text.width(TextRole.SMALL, text);
		}

		@Override
		protected void draw(Ctx c) {
			Text.drawMid(c.g, TextRole.SMALL, text, x, y + h / 2f, Tokens.TEXT_LABEL);
		}
	}

	/** One picture: its thumbnail (cropped to 16:9), its name, and a ring when it is the one in use. */
	private final class Tile extends Node {
		private final String name;

		Tile(String name) {
			this.name = name;
			tooltip(name);
		}

		@Override
		public boolean interactive() {
			return true;
		}

		@Override
		public boolean focusable() {
			return true;
		}

		@Override
		public boolean mouseDown(float lx, float ly, int button) {
			return button == 0;
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			if (inside) choose(name);
		}

		@Override
		public void activate() {
			choose(name);
		}

		@Override
		protected void draw(Ctx c) {
			CustomizeModule cm = Modules.CUSTOMIZE;
			boolean chosen = cm.titleBackground.is(CustomizeModule.BG_CUSTOM) && name.equals(cm.titleCustomImage.get());
			float ih = h - 12;
			Paint.rect(c.g, x, y, w, ih, Tokens.R_PANEL, Tokens.RAISED);
			CustomBackgrounds.Picture pic = CustomBackgrounds.thumb(name);
			if (pic != null && pic.ready()) {
				// cover-crop the thumbnail into the 16:9 box
				float box = w / ih, img = pic.w / (float) pic.h;
				float u0 = 0, u1 = 1, v0 = 0, v1 = 1;
				if (img > box) {
					float keep = box / img;
					u0 = (1 - keep) / 2;
					u1 = 1 - u0;
				} else {
					float keep = img / box;
					v0 = (1 - keep) / 2;
					v1 = 1 - v0;
				}
				Paint.image(c.g, pic.thumb(), x, y, w, ih, Tokens.R_PANEL, u0, v0, u1, v1, 0xFFFFFFFF);
			} else {
				String state = pic == null ? "Missing" : pic.broken() ? "Can't read this file" : "Loading...";
				Text.drawCentered(c.g, TextRole.CAPTION, state, x + w / 2f, y + ih / 2f, pic != null && pic.broken() ? Tokens.DANGER : Tokens.TEXT_FAINT);
			}
			if (hoverAmount() > 0.01f) Paint.rect(c.g, x, y, w, ih, Tokens.R_PANEL, ((Math.round(0x22 * hoverAmount()) << 24) | 0xFFFFFF));
			if (chosen) Paint.outline(c.g, x - 1, y - 1, w + 2, ih + 2, Tokens.R_PANEL + 1, 1.5f, Tokens.accent());
			else if (isFocused()) Paint.outline(c.g, x - 1, y - 1, w + 2, ih + 2, Tokens.R_PANEL + 1, 1, Tokens.TEXT_MUTED);
			Text.drawEllipsized(c.g, TextRole.CAPTION, name, x, y + ih + 6, w, chosen ? Tokens.TEXT : Tokens.TEXT_LABEL);
		}
	}
}
