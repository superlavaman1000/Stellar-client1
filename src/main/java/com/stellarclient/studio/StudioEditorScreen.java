package com.stellarclient.studio;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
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
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/**
 * The Studio screenshot editor: crop, blur (pixelate) and draw on a screenshot, then save it as
 * a copy. The original file is never changed.
 */
public class StudioEditorScreen extends Screen {
	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	public enum Tool {
		CROP("Crop"), BLUR("Blur"), DRAW("Draw");

		final String label;

		Tool(String label) {
			this.label = label;
		}
	}

	private static final int[] COLORS = {0xFFFFFFFF, 0xFFF87171, 0xFFFACC15, 0xFF4ADE80, 0xFF22D3EE, 0xFF8B5CF6, 0xFF000000};
	private static final int MAX_UNDO = 6;
	private static int counter;

	private final Screen parent;
	private final File file;
	private final List<Hit> hits = new ArrayList<>();
	private final Deque<NativeImage> undo = new ArrayDeque<>();
	private NativeImage image;
	private DynamicTexture texture;
	private Identifier textureId;
	private Tool tool = Tool.DRAW;
	private int color = COLORS[1];
	private int brush = 2;
	private boolean edited;
	private String status = "";
	private long statusAt;

	// Where the image is on screen, and the drag in progress (image pixels).
	private int ix, iy, iw, ih;
	private boolean dragging;
	private double startX, startY, lastX, lastY, nowX, nowY;

	public StudioEditorScreen(Screen parent, File file) {
		super(Component.literal("Edit screenshot"));
		this.parent = parent;
		this.file = file;
	}

	@Override
	protected void init() {
		if (image != null) return;
		try (InputStream in = Files.newInputStream(file.toPath())) {
			setImage(NativeImage.read(in));
		} catch (Exception e) {
			StellarClient.LOGGER.warn("Couldn't open {} for editing", file.getName(), e);
			say("Couldn't open this screenshot");
		}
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

	private void say(String text) {
		status = text;
		statusAt = System.currentTimeMillis();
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
		say("Saving…");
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
					say("Couldn't save the copy");
					return;
				}
				ShotLocations.copy(file.getName(), target.getName());
				edited = false;
				say("Saved as " + target.getName());
				lastSaved = target;
			});
		});
	}

	/** The copy saved most recently, or null. */
	public File lastSaved;

	// ---- drawing ----

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hits.clear();
		int pw = width - 16, ph = height - 16, px = 8, py = 8;
		Theme.rounded(g, px, py, pw, ph, 3, 0xF00E0E18);
		g.fillGradient(px + 3, py, px + pw - 3, py + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));

		// Toolbar.
		int x = px + 8, y = py + 7;
		x = button(g, mx, my, x, y, "‹ Back", false, this::onClose) + 10;
		for (Tool t : Tool.values()) x = button(g, mx, my, x, y, t.label, tool == t, () -> tool = t) + 3;
		x += 7;
		if (tool == Tool.DRAW) {
			for (int c : COLORS) {
				int cx = x;
				boolean sel = c == color;
				g.fill(cx, y + 2, cx + 10, y + 12, c);
				g.outline(cx - 1, y + 1, 12, 12, sel ? 0xFFFFFFFF : 0x55FFFFFF);
				hits.add(new Hit(cx, y, 10, 14, () -> color = c));
				x += 12;
			}
			x += 4;
			x = button(g, mx, my, x, y, "−", false, () -> brush = Math.max(1, brush - 1)) + 1;
			String size = String.valueOf(brush);
			g.centeredText(font, size, x + 6, y + 3, Theme.TEXT_DIM);
			x += 12;
			x = button(g, mx, my, x, y, "+", false, () -> brush = Math.min(10, brush + 1)) + 3;
		}
		int right = px + pw - 8;
		int saveW = font.width("Save copy") + 12;
		button(g, mx, my, right - saveW, y, "Save copy", true, this::save);

		// The image, fitted into the space below.
		int top = py + 28, bottom = py + ph - 16, left = px + 8, w = pw - 16, h = bottom - top;
		if (image != null) {
			double s = Math.min(w / (double) image.getWidth(), h / (double) image.getHeight());
			iw = (int) (image.getWidth() * s);
			ih = (int) (image.getHeight() * s);
			ix = left + (w - iw) / 2;
			iy = top + (h - ih) / 2;
			g.blit(RenderPipelines.GUI_TEXTURED, textureId, ix, iy, 0, 0, iw, ih, image.getWidth(), image.getHeight(), image.getWidth(), image.getHeight());
			g.outline(ix - 1, iy - 1, iw + 2, ih + 2, 0x33FFFFFF);
			if (dragging && tool != Tool.DRAW) {
				int ax = toScreenX(startX), ay = toScreenY(startY), bx = toScreenX(nowX), by = toScreenY(nowY);
				int x0 = Math.min(ax, bx), y0 = Math.min(ay, by), x1 = Math.max(ax, bx), y1 = Math.max(ay, by);
				if (tool == Tool.CROP) {
					// Darken what the crop removes.
					g.fill(ix, iy, ix + iw, y0, 0x99000000);
					g.fill(ix, y1, ix + iw, iy + ih, 0x99000000);
					g.fill(ix, y0, x0, y1, 0x99000000);
					g.fill(x1, y0, ix + iw, y1, 0x99000000);
				} else {
					g.fill(x0, y0, x1, y1, 0x44FFFFFF);
				}
				g.outline(x0, y0, x1 - x0, y1 - y0, Theme.CYAN);
			}
		}

		String hint = System.currentTimeMillis() - statusAt < 3000 ? status : switch (tool) {
			case CROP -> "Drag over the part to keep";
			case BLUR -> "Drag over names or anything private to blur it";
			case DRAW -> "Drag to draw · Ctrl+Z to undo";
		};
		String info = image == null ? "" : image.getWidth() + " × " + image.getHeight() + (edited ? "  ·  unsaved" : "");
		int undoW = undo.isEmpty() ? 0 : font.width("Undo") + 12;
		if (undoW > 0) button(g, mx, my, px + pw - 8 - font.width(info) - 6 - undoW, py + ph - 15, "Undo", false, this::undo);
		g.text(font, Ui.ellipsize(font, hint, pw - 30 - font.width(info) - undoW), px + 8, py + ph - 12,
			System.currentTimeMillis() - statusAt < 3000 ? Theme.CYAN : Theme.TEXT_FAINT, false);
		g.text(font, info, px + pw - 8 - font.width(info), py + ph - 12, Theme.TEXT_FAINT, false);
	}

	private int button(GuiGraphicsExtractor g, int mx, int my, int x, int y, String label, boolean selected, Runnable action) {
		int w = font.width(label) + 12, h = 14;
		boolean hover = Ui.inside(mx, my, x, y, w, h);
		int bg = selected ? (hover ? Theme.PRIMARY_HOVER : Theme.PRIMARY) : (hover ? 0x33FFFFFF : 0x1AFFFFFF);
		Theme.rounded(g, x, y, w, h, 2, bg);
		g.centeredText(font, label, x + w / 2, y + 3, selected || hover ? Theme.TEXT : Theme.TEXT_DIM);
		hits.add(new Hit(x, y, w, h, action));
		return x + w;
	}

	private double toImageX(double sx) {
		return (sx - ix) * image.getWidth() / (double) iw;
	}

	private double toImageY(double sy) {
		return (sy - iy) * image.getHeight() / (double) ih;
	}

	private int toScreenX(double px) {
		return ix + (int) Math.round(Math.max(0, Math.min(image.getWidth(), px)) * iw / image.getWidth());
	}

	private int toScreenY(double py) {
		return iy + (int) Math.round(Math.max(0, Math.min(image.getHeight(), py)) * ih / image.getHeight());
	}

	// ---- input ----

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit hit = hits.get(i);
			if (Ui.inside(event.x(), event.y(), hit.x(), hit.y(), hit.w(), hit.h())) {
				Ui.click();
				hit.action().run();
				return true;
			}
		}
		if (image != null && Ui.inside(event.x(), event.y(), ix, iy, iw, ih)) {
			dragging = true;
			startX = lastX = nowX = toImageX(event.x());
			startY = lastY = nowY = toImageY(event.y());
			if (tool == Tool.DRAW) {
				remember();
				stroke(startX, startY, startX, startY);
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (!dragging) return super.mouseDragged(event, dx, dy);
		nowX = toImageX(event.x());
		nowY = toImageY(event.y());
		if (tool == Tool.DRAW) {
			stroke(lastX, lastY, nowX, nowY);
			lastX = nowX;
			lastY = nowY;
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (!dragging) return super.mouseReleased(event);
		dragging = false;
		nowX = toImageX(event.x());
		nowY = toImageY(event.y());
		int x0 = (int) Math.round(startX), y0 = (int) Math.round(startY), x1 = (int) Math.round(nowX), y1 = (int) Math.round(nowY);
		if (tool == Tool.CROP) crop(x0, y0, x1, y1);
		else if (tool == Tool.BLUR) blur(x0, y0, x1, y1);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_Z && Ui.ctrl(event)) {
			undo();
			return true;
		}
		if (event.key() == InputConstants.KEY_S && Ui.ctrl(event)) {
			save();
			return true;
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
		minecraft.gui.setScreen(parent instanceof StudioScreen studio && lastSaved != null ? studio.select(lastSaved).refresh() : parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
