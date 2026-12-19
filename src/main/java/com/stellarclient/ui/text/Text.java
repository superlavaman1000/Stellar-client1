package com.stellarclient.ui.text;

import com.stellarclient.ui.render.Paint;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;

/**
 * Smooth UI text (Nunito Sans through Minecraft's TTF font provider). Strings are styled, measured and
 * cached per role and GUI scale, so drawing the same label every frame allocates nothing.
 *
 * <p>Vertical placement: {@code draw(.., x, y, ..)} takes the top of a line box {@link TextRole#lineHeight()}
 * tall with the capitals centred in it; {@code drawMid(.., x, midY, ..)} centres the capitals on midY, which
 * is what controls want. Positions are snapped to physical pixels so glyphs stay crisp.
 *
 * <p>Always measure with these methods: {@code font.width(String)} measures the vanilla font, not Nunito.
 * HUD text drawn in the world stays in the vanilla font and should not use this class.
 */
public final class Text {
	/** Minecraft puts the baseline 7 GUI px below the y it is given, for every font. */
	private static final float MC_BASELINE = 7f;
	private static final int CACHE = 512;
	/** Float rounding slack when deciding whether text fits (widths are sums of fractional advances). */
	public static final float FIT_SLACK = 0.02f;

	private static int generation;
	/**
	 * Test hook for the layout game test: told about every string drawn (its box in screen GUI px and the
	 * clip in force). Null in normal play.
	 */
	public static Probe probe;

	/** See {@link #probe}. */
	public interface Probe {
		void drawn(String text, float x0, float y0, float x1, float y1, ScreenRectangle clip, int argb);
	}
	@SuppressWarnings("unchecked")
	private static final Map<String, Entry>[] CACHES = new Map[TextRole.values().length * (TextRole.MAX_SCALE + 1)];
	private static final Map<EllipsisKey, String> ELLIPSIS = lru(CACHE);

	private record Entry(FormattedCharSequence seq, float width) {
	}

	private record EllipsisKey(int bucket, String text, int maxWidth) {
	}

	private Text() {
	}

	/** Drops every cached string (fonts reloaded, F3+T). */
	public static void clearCaches() {
		generation++;
		for (Map<String, Entry> m : CACHES) {
			if (m != null) m.clear();
		}
		ELLIPSIS.clear();
	}

	/** Bumped whenever fonts reload; {@link Label} uses it to refresh. */
	public static int generation() {
		return generation;
	}

	public static Font font() {
		return Minecraft.getInstance().font;
	}

	/** The current GUI scale (1, 2, 3...). Read every frame; "Auto" changes with the window size. */
	public static int guiScale() {
		return com.stellarclient.ui.UiScale.textScale();
	}

	/** The style for a role at the current GUI scale: use it to build your own Components. */
	public static Style style(TextRole role) {
		return role.style(guiScale());
	}

	/** A Component in the given role's font (for vanilla APIs such as tooltips or buttons). */
	public static Component component(TextRole role, String text) {
		return Component.literal(text).withStyle(style(role));
	}

	// ------------------------------------------------------------------ measuring

	/** Width in GUI px (fractional). */
	public static float width(TextRole role, String text) {
		return entry(role, text).width;
	}

	/** Width of a pre-styled sequence. */
	public static float width(FormattedCharSequence seq) {
		return font().getSplitter().stringWidth(seq);
	}

	/** The styled sequence for a string (cached). */
	public static FormattedCharSequence seq(TextRole role, String text) {
		return entry(role, text).seq;
	}

	/** The text cut to fit maxWidth with an ellipsis "…" (cached). */
	public static String ellipsize(TextRole role, String text, float maxWidth) {
		if (width(role, text) <= maxWidth + FIT_SLACK) return text;
		EllipsisKey key = new EllipsisKey(bucket(role), text, (int) Math.floor(maxWidth));
		String cached = ELLIPSIS.get(key);
		if (cached != null) return cached;
		Style style = style(role);
		Font font = font();
		int lo = 0;
		int hi = text.length();
		while (lo < hi) { // largest prefix that fits with the ellipsis
			int mid = (lo + hi + 1) >>> 1;
			String candidate = text.substring(0, mid).stripTrailing() + "…";
			if (font.getSplitter().stringWidth(FormattedCharSequence.forward(candidate, style)) <= maxWidth + FIT_SLACK) lo = mid;
			else hi = mid - 1;
		}
		String result = lo == 0 ? "…" : text.substring(0, lo).stripTrailing() + "…";
		ELLIPSIS.put(key, result);
		return result;
	}

	/** Splits into lines no wider than maxWidth. Not cached: call it on layout, not every frame. */
	public static List<FormattedCharSequence> wrap(TextRole role, String text, float maxWidth) {
		List<FormattedCharSequence> out = new ArrayList<>();
		out.addAll(font().split(FormattedText.of(text, style(role)), Math.max(1, (int) Math.floor(maxWidth))));
		return out;
	}

	// ------------------------------------------------------------------ drawing

	/** Draws with y = top of the line box. */
	public static void draw(GuiGraphicsExtractor g, TextRole role, String text, float x, float y, int argb) {
		drawBaseline(g, entry(role, text).seq, x, y + (role.lineHeight() + role.capHeight()) / 2f, argb);
	}

	/** Draws with the capitals vertically centred on midY. */
	public static void drawMid(GuiGraphicsExtractor g, TextRole role, String text, float x, float midY, int argb) {
		drawBaseline(g, entry(role, text).seq, x, midY + role.capHeight() / 2f, argb);
	}

	/** Centred horizontally on cx and vertically on midY. */
	public static void drawCentered(GuiGraphicsExtractor g, TextRole role, String text, float cx, float midY, int argb) {
		Entry e = entry(role, text);
		drawBaseline(g, e.seq, cx - e.width / 2f, midY + role.capHeight() / 2f, argb);
	}

	/** Right-aligned to rightX, vertically centred on midY. */
	public static void drawRight(GuiGraphicsExtractor g, TextRole role, String text, float rightX, float midY, int argb) {
		Entry e = entry(role, text);
		drawBaseline(g, e.seq, rightX - e.width, midY + role.capHeight() / 2f, argb);
	}

	/** Draws cut to maxWidth with an ellipsis, vertically centred on midY. */
	public static void drawEllipsized(GuiGraphicsExtractor g, TextRole role, String text, float x, float midY, float maxWidth, int argb) {
		drawMid(g, role, ellipsize(role, text, maxWidth), x, midY, argb);
	}

	/** Draws a pre-styled sequence (e.g. with highlighted parts) with its capitals centred on midY. */
	public static void drawMid(GuiGraphicsExtractor g, TextRole role, FormattedCharSequence seq, float x, float midY, int argb) {
		drawBaseline(g, seq, x, midY + role.capHeight() / 2f, argb);
	}

	/** Word-wrapped paragraph; returns the height used. y = top of the first line. */
	public static float drawWrapped(GuiGraphicsExtractor g, TextRole role, List<FormattedCharSequence> lines, float x, float y, int argb) {
		float lh = role.lineHeight();
		for (int i = 0; i < lines.size(); i++) {
			drawBaseline(g, lines.get(i), x, y + i * lh + (lh + role.capHeight()) / 2f, argb);
		}
		return lines.size() * lh;
	}

	/**
	 * UPPERCASE-style heading with extra letter spacing ({@code tracking} GUI px between letters).
	 * Draws letter by letter, so keep it to short headings.
	 */
	public static void drawTracked(GuiGraphicsExtractor g, TextRole role, String text, float x, float midY, float tracking, int argb) {
		float baseline = midY + role.capHeight() / 2f;
		float cx = x;
		for (int i = 0; i < text.length(); ) {
			int cp = text.codePointAt(i);
			String ch = new String(Character.toChars(cp));
			Entry e = entry(role, ch);
			drawBaseline(g, e.seq, cx, baseline, argb);
			cx += e.width + tracking;
			i += Character.charCount(cp);
		}
	}

	/** Width of {@link #drawTracked} text. */
	public static float widthTracked(TextRole role, String text, float tracking) {
		int n = text.codePointCount(0, text.length());
		return width(role, text) + Math.max(0, n - 1) * tracking;
	}

	private static void drawBaseline(GuiGraphicsExtractor g, FormattedCharSequence seq, float x, float baseline, int argb) {
		int color = Paint.fade(argb);
		if (ARGB.alpha(color) == 0) return;
		float y = baseline - MC_BASELINE;
		//? if !=1.21.5
		Matrix3x2f m = g.pose();
		//? if =1.21.5
		/*Matrix3x2f m = com.stellarclient.compat.GuiPose.of(g);*/
		float sx = m.m00();
		if (m.m01() == 0f && m.m10() == 0f && ((sx == 1f && m.m11() == 1f) || com.stellarclient.ui.UiScale.isFactor(sx, m.m11()))) {
			// Snap to the physical pixel grid (in screen space) so the 1:1 glyph bitmaps stay sharp. The pose
			// is either plain or scaled by the "Stellar menu size" factor; the window's real scale gives pixels.
			float s = com.stellarclient.ui.UiScale.real();
			x = (Math.round((m.m20() + x * sx) * s) / s - m.m20()) / sx;
			y = (Math.round((m.m21() + y * sx) * s) / s - m.m21()) / sx;
		}
		if (probe != null) probe(g, seq, x, y, color);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.text(font(), seq, 0, 0, color, false);
		g.pose().popMatrix();
	}

	private static void probe(GuiGraphicsExtractor g, FormattedCharSequence seq, float x, float y, int color) {
		StringBuilder sb = new StringBuilder();
		seq.accept((i, style, cp) -> {
			sb.appendCodePoint(cp);
			return true;
		});
		// Roughly the glyphs' box: from the top of the capitals to just below the baseline.
		//? if !=1.21.5
		Matrix3x2f m = g.pose();
		//? if =1.21.5
		/*Matrix3x2f m = com.stellarclient.compat.GuiPose.of(g);*/
		float w = width(seq);
		float top = y + 1f, bottom = y + MC_BASELINE + 1.5f;
		float x0 = m.m00() * x + m.m10() * top + m.m20(), y0 = m.m01() * x + m.m11() * top + m.m21();
		float x1 = m.m00() * (x + w) + m.m10() * bottom + m.m20(), y1 = m.m01() * (x + w) + m.m11() * bottom + m.m21();
		//? if !=1.21.4 {
		//? if !=1.21.5
		probe.drawn(sb.toString(), Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1), Math.max(y0, y1), g.scissorStack.peek(), color);
		//? if =1.21.5
		/*probe.drawn(sb.toString(), Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1), Math.max(y0, y1), g.stellar$scissor(), color);*/
		//?} else {
		/*ScreenRectangle clip = null; // no scissor query before 1.21.5 (only the QA probe asks)
		probe.drawn(sb.toString(), Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1), Math.max(y0, y1), clip, color);
		*///?}
	}

	// ------------------------------------------------------------------ cache

	private static int bucket(TextRole role) {
		return role.ordinal() * (TextRole.MAX_SCALE + 1) + Math.min(TextRole.MAX_SCALE, guiScale());
	}

	private static Entry entry(TextRole role, String text) {
		int b = bucket(role);
		Map<String, Entry> map = CACHES[b];
		if (map == null) map = CACHES[b] = lru(CACHE);
		Entry e = map.get(text);
		if (e == null) {
			FormattedCharSequence seq = FormattedCharSequence.forward(text, style(role));
			e = new Entry(seq, font().getSplitter().stringWidth(seq));
			map.put(text, e);
		}
		return e;
	}

	private static <K, V> Map<K, V> lru(int max) {
		return new LinkedHashMap<>(64, 0.75f, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
				return size() > max;
			}
		};
	}
}
