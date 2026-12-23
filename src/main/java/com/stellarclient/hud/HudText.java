package com.stellarclient.hud;

import com.stellarclient.ui.text.Text;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;
//? if >=26.1 {
import java.util.Objects;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
//?}

/**
 * HUD text in Minecraft's own font that costs next to nothing while it stays the same. {@code g.text} orders,
 * lays out and measures a string again every frame; here the laid out text is kept and handed to the game again
 * as long as the string, place, scale, colour, shadow and scissor are the same.
 *
 * <p>That is safe because the game only reads such a text once it is laid out: the glyphs it holds stay valid
 * until a font is loaded again. Everything is dropped when that happens (resource packs, the font options, the
 * language), and because a frame can be drawn in the middle of a resource reload, a text whose glyph picture has
 * been closed is never used again either. Text with formatting codes (it may be obfuscated, so different every
 * frame) is not kept, nor is anything before 26.1, where this draws like {@code g.text}.
 */
public final class HudText {
	/** Most strings kept; the ones not used for the longest time go first. */
	private static final int LINES = 256;
	/** Most places on screen kept per string (three keys may all say "W"). */
	private static final int PLACES = 4;

	private static final Map<String, Line> CACHE = new LinkedHashMap<>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Line> eldest) {
			return size() > LINES;
		}
	};

	private static Font known;
	private static Language language;
	private static boolean unicode, japanese;
	private static int fonts;
	private static int generation;

	private HudText() {
	}

	/** One string: its width and, from 26.1 on, its laid out forms. */
	private static final class Line {
		int width = -1;
		//? if >=26.1 {
		FormattedCharSequence order;
		final Placed[] placed = new Placed[PLACES];
		int next;
		//?}
	}

	/** Goes up whenever kept measurements stop being right; compare it to know when to measure again. */
	public static int generation() {
		return generation;
	}

	/** The start of a frame: forgets everything if the fonts or the language changed since the last one. */
	static void frame(Minecraft mc) {
		Language now = Language.getInstance();
		boolean uni = mc.options.forceUnicodeFont().get(), ja = mc.options.japaneseGlyphVariants().get();
		int loaded = Text.generation();
		if (now == language && uni == unicode && ja == japanese && loaded == fonts && mc.font == known) return;
		language = now;
		unicode = uni;
		japanese = ja;
		fonts = loaded;
		known = mc.font;
		clear();
	}

	private static void clear() {
		CACHE.clear();
		generation++;
	}

	private static Line line(String text) {
		Line l = CACHE.get(text);
		if (l == null) CACHE.put(text, l = new Line());
		return l;
	}

	/** {@code font.width(text)}, remembered. */
	public static int width(Font font, String text) {
		if (text.isEmpty()) return 0;
		if (font != known) return font.width(text);
		Line l = line(text);
		if (l.width < 0) l.width = font.width(text);
		return l.width;
	}

	/** Like {@code g.centeredText}: centred on x, with a shadow. */
	public static void centered(GuiGraphicsExtractor g, Font font, String text, int x, int y, int color) {
		draw(g, font, text, x - width(font, text) / 2, y, color, true);
	}

	/** Like {@code g.text}. */
	public static void draw(GuiGraphicsExtractor g, Font font, String text, int x, int y, int color, boolean shadow) {
		if (text == null || text.isEmpty()) return;
		//? if >=26.1 {
		if ((color >>> 24) == 0) return;
		if (font == known && text.indexOf('§') < 0) {
			// The HUD style can take the shadow away; g.text gets this from GuiGraphicsExtractorMixin.
			place(g, line(text), text, x, y, color, HudStyle.shadow(shadow));
			return;
		}
		//?}
		g.text(font, text, x, y, color, shadow);
	}

	//? if >=26.1 {
	/** A laid out text and what it was laid out for. */
	private record Placed(int x, int y, int color, boolean shadow, Matrix3x2f pose, ScreenRectangle scissor,
		GuiTextRenderState state, TextRenderable glyph) {
		boolean fits(int x, int y, int color, boolean shadow, Matrix3x2fc m, ScreenRectangle scissor) {
			return this.x == x && this.y == y && this.color == color && this.shadow == shadow
				&& pose.m00 == m.m00() && pose.m01 == m.m01() && pose.m10 == m.m10() && pose.m11 == m.m11()
				&& pose.m20 == m.m20() && pose.m21 == m.m21() && Objects.equals(this.scissor, scissor);
		}
	}

	private static void place(GuiGraphicsExtractor g, Line l, String text, int x, int y, int color, boolean shadow) {
		Matrix3x2fc m = g.pose();
		ScreenRectangle scissor = g.scissorStack.peek();
		for (Placed p : l.placed) {
			if (p == null || !p.fits(x, y, color, shadow, m, scissor)) continue;
			if (p.glyph.textureView().isClosed()) {
				// The fonts were just loaded again (a reload in progress): nothing kept is any good now.
				clear();
				l = line(text);
				break;
			}
			g.guiRenderState.addText(p.state);
			return;
		}
		if (l.order == null) l.order = Language.getInstance().getVisualOrder(FormattedText.of(text));
		Matrix3x2f pose = new Matrix3x2f(m);
		GuiTextRenderState state = new GuiTextRenderState(known, l.order, pose, x, y, color, 0, shadow, false, scissor);
		// Laying it out now changes nothing: adding it below would do it anyway, to know its bounds.
		FIRST.glyph = null;
		state.ensurePrepared().visit(FIRST);
		// Nothing visible (spaces only): not worth keeping, and there is no glyph to tell when it goes stale.
		if (FIRST.glyph != null) {
			l.placed[l.next] = new Placed(x, y, color, shadow, pose, scissor, state, FIRST.glyph);
			l.next = (l.next + 1) % PLACES;
			FIRST.glyph = null;
		}
		g.guiRenderState.addText(state);
	}

	/** Finds the first glyph. A plain string's glyphs all come from one font, whose pictures are closed together. */
	private static final class First implements Font.GlyphVisitor {
		TextRenderable glyph;

		@Override
		public void acceptGlyph(TextRenderable.Styled g) {
			if (glyph == null) glyph = g;
		}
	}

	private static final First FIRST = new First();
	//?}
}
