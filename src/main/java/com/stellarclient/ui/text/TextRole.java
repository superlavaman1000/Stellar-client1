package com.stellarclient.ui.text;

import com.stellarclient.StellarClient;
//? if !=1.21.4 && !=1.21.6 {
import net.minecraft.network.chat.FontDescription;
//?}
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * The text styles of Stellar's UI: Nunito Sans at fixed sizes (em size in GUI px). Each role has one font
 * JSON per GUI scale ({@code assets/stellar/font/ui_<role>_<scale>.json}, made by tools/ui/make_ui_assets.py)
 * so glyphs are rasterised at exactly the size they appear. Keep this table in sync with that script.
 */
public enum TextRole {
	/** 6.5 SemiBold: chips, badges, keybind caps, tiny counters. */
	CAPTION("caption", 6.5f),
	/** 7 Regular: descriptions, tooltips, the version line. */
	SMALL("small", 7f),
	/** 8 Regular: body text, field input. */
	BODY("body", 8f),
	/** 7.5 SemiBold: control labels, pills, small buttons, setting names. */
	LABEL("label", 7.5f),
	/** 7.5 Bold: active tab, emphasis, UPPERCASE chip labels. */
	STRONG("strong", 7.5f),
	/** 8.5 SemiBold: large buttons (title-screen column). */
	BUTTON("button", 8.5f),
	/** 8.5 Bold: section headers, card names in lists. */
	SUBTITLE("subtitle", 8.5f),
	/** 10 Bold: mod-card names, popover titles. */
	TITLE("title", 10f),
	/** 12 Bold: page titles ("MOD MENU"). */
	HEADING("heading", 12f),
	/** 18 ExtraBold: big numbers and hero text. */
	DISPLAY("display", 18f);

	/** Highest GUI scale with its own font files; larger scales reuse it (slightly soft). */
	public static final int MAX_SCALE = 6;
	/** Nunito Sans cap height and descender, as a fraction of the em size. */
	static final float CAP = 0.705f;
	static final float DESCENT = 0.19f;

	public final String id;
	/** Em size in GUI pixels. */
	public final float size;
	private final Style[] styles = new Style[MAX_SCALE + 1];

	TextRole(String id, float size) {
		this.id = id;
		this.size = size;
		for (int s = 1; s <= MAX_SCALE; s++) {
			//? if !=1.21.4 && !=1.21.6 {
			styles[s] = Style.EMPTY.withFont(new FontDescription.Resource(
				Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "ui_" + id + "_" + s)));
			//?} else {
			/*styles[s] = Style.EMPTY.withFont(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "ui_" + id + "_" + s));
			*///?}
		}
	}

	/** The style for text drawn at the given GUI scale. */
	public Style style(int guiScale) {
		return styles[Math.max(1, Math.min(MAX_SCALE, guiScale))];
	}

	/** Height of capital letters in GUI px. */
	public float capHeight() {
		return size * CAP;
	}

	/** Comfortable line pitch for this role in GUI px (use for multi-line text and row layout). */
	public float lineHeight() {
		return (float) Math.ceil(size * 1.35f);
	}
}
