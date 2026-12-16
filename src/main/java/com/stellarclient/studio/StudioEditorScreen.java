package com.stellarclient.studio;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.stellarclient.StellarClient;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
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
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.Segmented;
import com.stellarclient.ui.widgets.Slider;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.Toast;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/**
 * The Studio screenshot editor: crop, blur (pixelate) and draw on a screenshot, then save it as
 * a copy. The original file is never changed.
 */
public class StudioEditorScreen extends UiScreen {
	public enum Tool {
		CROP("Crop"), BLUR("Blur"), DRAW("Draw");

		final String label;

		Tool(String label) {
			this.label = label;
		}
	}

	private static final int[] COLORS = {0xFFFFFFFF, 0xFFF87171, 0xFFFACC15, 0xFF4ADE80, 0xFF22D3EE, 0xFF8B5CF6, 0xFF000000};
	private static final String[] COLOR_NAMES = {"White", "Red", "Yellow", "Green", "Cyan", "Purple", "Black"};
	private static final int MAX_UNDO = 6;
	private static final float HEADER = 18;
	private static int counter;

	private final Screen parent;
	private final File file;
	private final Deque<NativeImage> undo = new ArrayDeque<>();
	private NativeImage image;
	private DynamicTexture texture;
	private Identifier textureId;
	private Tool tool = Tool.DRAW;
	private int color = COLORS[1];
	private int brush = 2;
	private boolean edited;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back to Studio"));
	private final TextBlock title = root.tree.add(new TextBlock("EDIT SCREENSHOT", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final TextBlock name = root.tree.add(new TextBlock("", TextRole.SMALL, Tokens.TEXT_MUTED));
	private final Button undoButton = root.tree.add(Button.ghost("Undo", this::undo).icon(Icons.RESET));
	private final Button save = root.tree.add(Button.primary("Save copy", this::save).icon(Icons.CHECK));
	private final Segmented tools = root.tree.add(new Segmented(List.of("Crop", "Blur", "Draw"), () -> tool.label, s -> {
		for (Tool t : Tool.values()) if (t.label.equals(s)) tool = t;
	}));
	private final List<Dot> dots = new ArrayList<>();
	private final TextBlock sizeLabel = root.tree.add(new TextBlock("Size", TextRole.LABEL, Tokens.TEXT_LABEL));
	private final Slider size = root.tree.add(new Slider(1, 10, 1, () -> brush, v -> brush = (int) Math.round(v)));
	private final Canvas canvas = root.tree.add(new Canvas());
	private final Footer footer = root.tree.add(new Footer());

	public StudioEditorScreen(Screen parent, File file) {
		super(Component.literal("Edit screenshot"));
		this.parent = parent;
		this.file = file;
		name.setText(file.getName());
		for (int i = 0; i < COLORS.length; i++) {
			Dot d = root.tree.add(new Dot(COLORS[i]));
			d.tooltip(COLOR_NAMES[i]);
			dots.add(d);
		}
		undoButton.tooltip("Undo (Ctrl+Z)");
		save.tooltip("Save as a new file (Ctrl+S); the original stays as it is");
	}

	@Override
	protected void onOpened() {
		try (InputStream in = Files.newInputStream(file.toPath())) {
			setImage(NativeImage.read(in));
		} catch (Exception e) {
			StellarClient.LOGGER.warn("Couldn't open {} for editing", file.getName(), e);
			root.toast(Toast.error("Couldn't open", "This screenshot can't be read."));
		}
	}

	@Override
	protected void layout(int w, int h) {
		panel.bounds(8, 8, w - 16, h - 16);
		float px = panel.x + Tokens.PAD_PANEL;
		float cw = panel.w - Tokens.PAD_PANEL * 2;
		float hy = panel.y + 10;
		back.bounds(px, hy, HEADER, HEADER);
		title.bounds(back.right() + 8, hy + (HEADER - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		float sw = save.prefWidth();
		save.bounds(px + cw - sw, hy, sw, HEADER);
		float uw = undoButton.prefWidth();
		undoButton.bounds(save.x - 6 - uw, hy, uw, HEADER);
		name.bounds(title.right() + 8, hy + (HEADER - TextRole.SMALL.lineHeight()) / 2f + 1, Math.max(0, undoButton.x - 8 - title.right() - 8),
			TextRole.SMALL.lineHeight());

		// Tool row: the tool, then (for Draw) the colours and the brush size.
		float ty = hy + HEADER + 8;
		float rowMid = ty + Tokens.H_CONTROL / 2f;
		tools.bounds(px, rowMid - Tokens.H_SMALL / 2f, tools.prefWidth(), Tokens.H_SMALL);
		float dx = tools.right() + 14;
		for (Dot d : dots) {
			d.bounds(dx, rowMid - 6, 12, 12);
			dx += 15;
		}
		float slW = Math.min(Tokens.SLIDER_CHIP_W + 6 + 70, px + cw - dx - 40);
		sizeLabel.bounds(dx + 10, rowMid - TextRole.LABEL.lineHeight() / 2f, sizeLabel.prefWidth(), TextRole.LABEL.lineHeight());
		size.bounds(sizeLabel.right() + 6, rowMid - Tokens.H_SMALL / 2f, Math.max(40, slW), Tokens.H_SMALL);

		float footerH = 12;
		float top = ty + Tokens.H_CONTROL + 8;
		float bottom = panel.bottom() - Tokens.PAD_PANEL + 2 - footerH - 6;
		canvas.bounds(px, top, cw, bottom - top);
		footer.bounds(px, panel.bottom() - Tokens.PAD_PANEL + 2 - footerH, cw, footerH);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		boolean draw = tool == Tool.DRAW;
		for (Dot d : dots) d.visible = draw;
		sizeLabel.visible = size.visible = draw;
		undoButton.enabled = !undo.isEmpty();
		save.enabled = image != null;
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	public StudioEditorScreen tool(Tool tool) {
		this.tool = tool;
		return this;
	}

	public int imageWidth() {
		return image == null ? 0 : image.getWidth();
	}

	public int imageHeight() {
		return image == null ? 0 : image.getHeight();
	}

	public int pixel(int x, int y) {
		return image.getPixel(x, y);
	}

	private void setImage(NativeImage next) {
		if (textureId != null) minecraft.getTextureManager().release(textureId);
		image = next;
		textureId = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "studio/editor_" + counter++);
		texture = new DynamicTexture(() -> "Stellar Studio editor", image);
		minecraft.getTextureManager().register(textureId, texture);
	}

	private NativeImage copy(NativeImage src) {
		NativeImage out = new NativeImage(src.getWidth(), src.getHeight(), false);
		out.copyFrom(src);
		return out;
	}

	private void remember() {
		undo.push(copy(image));
		while (undo.size() > MAX_UNDO) undo.removeLast().close();
		edited = true;
	}

	private void undo() {
		if (undo.isEmpty()) return;
		NativeImage previous = undo.pop();
		if (previous.getWidth() == image.getWidth() && previous.getHeight() == image.getHeight()) {
			image.copyFrom(previous);
			previous.close();
			texture.upload();
		} else {
			setImage(previous);
		}
		edited = !undo.isEmpty();
	}

	// ---- the edits (image pixel coordinates) ----

	/** Crops to the rectangle between two corners. */
	public void crop(int x0, int y0, int x1, int y1) {
		int x = Math.max(0, Math.min(x0, x1)), y = Math.max(0, Math.min(y0, y1));
		int w = Math.min(image.getWidth(), Math.max(x0, x1)) - x, h = Math.min(image.getHeight(), Math.max(y0, y1)) - y;
		if (w < 8 || h < 8) return;
		remember();
		NativeImage out = new NativeImage(w, h, false);
		for (int yy = 0; yy < h; yy++) {
			for (int xx = 0; xx < w; xx++) out.setPixel(xx, yy, image.getPixel(x + xx, y + yy));
		}
		setImage(out);
	}

	/** Pixelates the rectangle between two corners so text in it can't be read. */
	public void blur(int x0, int y0, int x1, int y1) {
		int x = Math.max(0, Math.min(x0, x1)), y = Math.max(0, Math.min(y0, y1));
		int xe = Math.min(image.getWidth(), Math.max(x0, x1)), ye = Math.min(image.getHeight(), Math.max(y0, y1));
		if (xe - x < 2 || ye - y < 2) return;
		remember();
		int block = Math.max(6, image.getWidth() / 90);
		for (int by = y; by < ye; by += block) {
			for (int bx = x; bx < xe; bx += block) {
				int bw = Math.min(block, xe - bx), bh = Math.min(block, ye - by);
				long r = 0, g = 0, b = 0;
				for (int yy = by; yy < by + bh; yy++) {
					for (int xx = bx; xx < bx + bw; xx++) {
						int c = image.getPixel(xx, yy);
						r += c >> 16 & 0xFF;
						g += c >> 8 & 0xFF;
						b += c & 0xFF;
					}
				}
				int n = bw * bh;
				int avg = 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
				image.fillRect(bx, by, bw, bh, avg);
			}
		}
		texture.upload();
	}

	private int brushRadius() {
		return Math.max(1, brush * image.getWidth() / 480);
	}

	/** A round dab of paint; strokes are many dabs. */
	private void dab(double cx, double cy) {
		int r = brushRadius();
		for (int y = (int) cy - r; y <= (int) cy + r; y++) {
			for (int x = (int) cx - r; x <= (int) cx + r; x++) {
				if (x < 0 || y < 0 || x >= image.getWidth() || y >= image.getHeight()) continue;
				double dx = x - cx, dy = y - cy;
				if (dx * dx + dy * dy <= r * r) image.setPixel(x, y, color);
			}
		}
	}

	/** Paints a line from one point to another. */
	public void stroke(double x0, double y0, double x1, double y1) {
		double len = Math.hypot(x1 - x0, y1 - y0);
		int steps = Math.max(1, (int) (len / Math.max(1, brushRadius() / 2.0)));
		for (int i = 0; i <= steps; i++) dab(x0 + (x1 - x0) * i / steps, y0 + (y1 - y0) * i / steps);
		texture.upload();
	}

	private void save() {
		if (image == null) return;
		String base = file.getName().replaceFirst("\\.png$", "");
		File out = new File(file.getParentFile(), base + "-edited.png");
		for (int n = 2; out.exists(); n++) out = new File(file.getParentFile(), base + "-edited-" + n + ".png");
		File target = out;
		NativeImage snapshot = copy(image);
		Util.ioPool().execute(() -> {
			boolean ok;
			try {
				snapshot.writeToFile(target);
				ok = true;
			} catch (Exception e) {
				StellarClient.LOGGER.warn("Couldn't save {}", target.getName(), e);
				ok = false;
			} finally {
				snapshot.close();
			}
			boolean saved = ok;
			minecraft.execute(() -> {
				if (!saved) {
					root.toast(Toast.error("Couldn't save", "The copy couldn't be written."));
					return;
				}
				ShotLocations.copy(file.getName(), target.getName());
				edited = false;
				root.toast(Toast.success("Saved a copy", target.getName()));
				lastSaved = target;
			});
		});
	}

	/** The copy saved most recently, or null. */
	public File lastSaved;

	// ---- input ----

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (!root.hasOverlay()) {
			if (event.key() == InputConstants.KEY_Z && Ui.ctrl(event)) {
				undo();
				return true;
			}
			if (event.key() == InputConstants.KEY_S && Ui.ctrl(event)) {
				save();
				return true;
			}
		}
		return super.keyPressed(event);
	}

	@Override
	public void removed() {
		if (textureId != null) minecraft.getTextureManager().release(textureId);
		textureId = null;
		while (!undo.isEmpty()) undo.pop().close();
	}

	@Override
	public void onClose() {
		Sfx.close();
		minecraft.gui.setScreen(parent instanceof StudioScreen studio && lastSaved != null ? studio.select(lastSaved).refresh() : parent);
	}

	// ---- nodes ----

	/** A paint colour: a round chip with a ring when chosen. */
	private final class Dot extends Node {
		final int value;

		Dot(int value) {
			this.value = value;
		}

		@Override
		public boolean interactive() {
			return true;
		}

		@Override
		public boolean mouseDown(float lx, float ly, int button) {
			return button == 0;
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			if (inside) {
				if (color != value) Sfx.click();
				color = value;
			}
		}

		@Override
		protected void draw(Ctx c) {
			boolean on = color == value;
			float cx = x + w / 2f, cy = y + h / 2f;
			float r = 4.5f + hoverAmount() * 0.5f;
			if (on) Paint.ring(c.g, cx, cy, 6.5f, 1.2f, Tokens.TEXT);
			Paint.circle(c.g, cx, cy, r, value);
			if ((value & 0xFFFFFF) == 0) Paint.ring(c.g, cx, cy, r, 1, Tokens.KEYBIND_OUTLINE);
		}
	}

	/** The image: drag on it to crop, blur or draw. */
	private final class Canvas extends Node {
		private float ix, iy, iw, ih;
		private boolean dragging;
		private double startX, startY, lastX, lastY, nowX, nowY;

		private void fit() {
			if (image == null) return;
			float s = Math.min(w / image.getWidth(), h / (float) image.getHeight());
			iw = Math.round(image.getWidth() * s);
			ih = Math.round(image.getHeight() * s);
			ix = Math.round(x + (w - iw) / 2f);
			iy = Math.round(y + (h - ih) / 2f);
		}

		private double toImageX(float sx) {
			return (sx - ix) * image.getWidth() / (double) iw;
		}

		private double toImageY(float sy) {
			return (sy - iy) * image.getHeight() / (double) ih;
		}

		private float toScreenX(double px) {
			return ix + (float) (Math.max(0, Math.min(image.getWidth(), px)) * iw / image.getWidth());
		}

		private float toScreenY(double py) {
			return iy + (float) (Math.max(0, Math.min(image.getHeight(), py)) * ih / image.getHeight());
		}

		private boolean overImage(float lx, float ly) {
			return image != null && lx >= ix && ly >= iy && lx < ix + iw && ly < iy + ih;
		}

		@Override
		public boolean interactive() {
			return true;
		}

		@Override
		public CursorType cursor() {
			return CursorTypes.CROSSHAIR;
		}

		@Override
		public boolean mouseDown(float lx, float ly, int button) {
			fit();
			if (button != 0 || !overImage(lx, ly)) return false;
			dragging = true;
			startX = lastX = nowX = toImageX(lx);
			startY = lastY = nowY = toImageY(ly);
			if (tool == Tool.DRAW) {
				remember();
				stroke(startX, startY, startX, startY);
			}
			return true;
		}

		@Override
		public void mouseDrag(float lx, float ly, int button, double dx, double dy) {
			if (!dragging) return;
			nowX = toImageX(lx);
			nowY = toImageY(ly);
			if (tool == Tool.DRAW) {
				stroke(lastX, lastY, nowX, nowY);
				lastX = nowX;
				lastY = nowY;
			}
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			if (!dragging) return;
			dragging = false;
			nowX = toImageX(lx);
			nowY = toImageY(ly);
			int x0 = (int) Math.round(startX), y0 = (int) Math.round(startY), x1 = (int) Math.round(nowX), y1 = (int) Math.round(nowY);
			if (tool == Tool.CROP) crop(x0, y0, x1, y1);
			else if (tool == Tool.BLUR) blur(x0, y0, x1, y1);
		}

		@Override
		protected void draw(Ctx c) {
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Tokens.SURFACE);
			if (image == null || textureId == null) {
				Text.drawCentered(c.g, TextRole.SMALL, "Loading...", x + w / 2f, y + h / 2f, Tokens.TEXT_FAINT);
				return;
			}
			fit();
			Paint.image(c.g, textureId, ix, iy, iw, ih, 0, 0, 0, 1, 1, 0xFFFFFFFF);
			Paint.outline(c.g, ix - 1, iy - 1, iw + 2, ih + 2, 0, 1, Tokens.HAIRLINE);
			if (dragging && tool != Tool.DRAW) {
				float ax = toScreenX(startX), ay = toScreenY(startY), bx = toScreenX(nowX), by = toScreenY(nowY);
				float x0 = Math.min(ax, bx), y0 = Math.min(ay, by), x1 = Math.max(ax, bx), y1 = Math.max(ay, by);
				if (tool == Tool.CROP) {
					// Darken what the crop removes.
					Paint.rect(c.g, ix, iy, iw, y0 - iy, Tokens.SCRIM);
					Paint.rect(c.g, ix, y1, iw, iy + ih - y1, Tokens.SCRIM);
					Paint.rect(c.g, ix, y0, x0 - ix, y1 - y0, Tokens.SCRIM);
					Paint.rect(c.g, x1, y0, ix + iw - x1, y1 - y0, Tokens.SCRIM);
				} else {
					Paint.rect(c.g, x0, y0, x1 - x0, y1 - y0, Theme.withAlpha(Tokens.accent(), 0x40));
				}
				Paint.outline(c.g, x0, y0, x1 - x0, y1 - y0, 0, 1, Tokens.accent());
			}
			// Brush outline under the cursor.
			float mx = c.mouseX(this), my = c.mouseY(this);
			if (tool == Tool.DRAW && overImage(mx, my)) {
				float r = Math.max(1.5f, brushRadius() * iw / (float) image.getWidth());
				Paint.ring(c.g, mx, my, r + 0.5f, 1, Theme.withAlpha(0xFFFFFF, 0xB0));
			}
		}
	}

	/** A hint for the tool on the left, the size and saved state on the right. */
	private final class Footer extends Node {
		@Override
		protected void draw(Ctx c) {
			String hint = switch (tool) {
				case CROP -> "Drag over the part to keep";
				case BLUR -> "Drag over names or anything private to blur it";
				case DRAW -> "Drag to draw  ·  Ctrl+Z to undo  ·  Ctrl+S to save";
			};
			float mid = y + h / 2f;
			String info = image == null ? "" : image.getWidth() + " × " + image.getHeight();
			float infoW = Text.width(TextRole.SMALL, info);
			float right = x + w;
			if (image != null && edited) {
				String tag = "Unsaved";
				float tw = Text.width(TextRole.CAPTION, tag) + 10;
				Paint.pill(c.g, right - tw, mid - 5, tw, 10, Theme.withAlpha(Tokens.WARNING, 0x2A));
				Text.drawCentered(c.g, TextRole.CAPTION, tag, right - tw / 2f, mid, Tokens.WARNING);
				right -= tw + 6;
			}
			Text.drawRight(c.g, TextRole.SMALL, info, right, mid, Tokens.TEXT_MUTED);
			Icons.draw(c.g, Icons.INFO, Icons.Weight.BOLD, x, mid - Tokens.ICON_SM / 2f, Tokens.ICON_SM, Tokens.TEXT_FAINT);
			Text.drawEllipsized(c.g, TextRole.SMALL, hint, x + Tokens.ICON_SM + 4, mid, right - infoW - 12 - x - Tokens.ICON_SM - 4, Tokens.TEXT_LABEL);
		}
	}
}
