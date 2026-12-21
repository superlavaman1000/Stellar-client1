package com.stellarclient.gui.wardrobe;

import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.CosmeticIcons;
import com.stellarclient.cosmetics.Stardust;
import com.stellarclient.hud.Theme;
import com.stellarclient.social.SocialClient;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.UiRoot;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.Modal;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * Shared pieces of the Stellar Store and the Wardrobe: the Stardust symbol and prices (a Phosphor sparkle,
 * not a font glyph), the wallet chip, an item's picture (cape art or the 3D item's baked icon) and the
 * "Buy X?" dialog.
 */
public final class StoreUi {
	/** Stardust's colour: a pale lavender, so prices read as currency without shouting. */
	public static final int STARDUST = 0xFFD8C8FF;
	public static final int STARDUST_DIM = 0xFFA898C8;
	/** On the button for an earned cosmetic you don't have: it has no price. */
	public static final String EARNED_ONLY = "Earned, not sold";

	private StoreUi() {
	}

	public static String amount(int n) {
		return String.format(Locale.ROOT, "%,d", n);
	}

	public static String singular(Cosmetic.Slot s) {
		return switch (s) {
			case CAPE -> "Cape";
			case HAT -> "Hat";
			case BACK -> "Back item";
			case PET -> "Pet";
			case AURA -> "Aura";
			case SHIELD -> "Shield skin";
			case SWORD -> "Sword skin";
			case AXE -> "Axe skin";
			case PICKAXE -> "Pickaxe skin";
			case MACE -> "Mace skin";
			case ELYTRA -> "Elytra skin";
			case TRIM -> "Armor trim";
			case SKY -> "Sky";
			case EMOTE -> "Emote";
		};
	}

	/** The sparkle and a number, vertically centred on midY; returns the width drawn. */
	public static float price(GuiGraphicsExtractor g, TextRole role, int value, float x, float midY, int color) {
		float s = role == TextRole.CAPTION || role == TextRole.SMALL ? 6.5f : 7.5f;
		Icons.drawCentered(g, Icons.SPARKLE, Icons.Weight.FILL, x + s / 2f, midY, s, color);
		String t = amount(value);
		Text.drawMid(g, role, t, x + s + 2, midY, color);
		return s + 2 + Text.width(role, t);
	}

	public static float priceWidth(TextRole role, int value) {
		float s = role == TextRole.CAPTION || role == TextRole.SMALL ? 6.5f : 7.5f;
		return s + 2 + Text.width(role, amount(value));
	}

	/**
	 * An item's picture in a rounded box: a cape's outside art (cropped to the box), the 3D item's baked icon,
	 * or a rarity gradient while the icon is still building.
	 */
	public static void art(GuiGraphicsExtractor g, Cosmetic c, float x, float y, float w, float h, float r) {
		int rc = c.rarity.color();
		if (c.art != null) {
			// Cape art is 160 x 256 (the outside is the top 10 x 16 of a 64 x 32 cape); crop to the box.
			float vSpan = Math.min(1f, (h / w) * (160f / 256f));
			float v0 = (1 - vSpan) / 2f;
			Paint.image(g, c.artTexture(), x, y, w, h, r, 0, v0, 1, v0 + vSpan, 0xFFFFFFFF);
			return;
		}
		if (c.slot == Cosmetic.Slot.SKY && cover(g, com.stellarclient.cosmetics.sky.SkyIcons.card(c), 1, x, y, w, h, r)) return;
		Paint.gradientV(g, x, y, w, h, r, Theme.withAlpha(rc, 0x14), Theme.withAlpha(rc, 0x40));
		Paint.glow(g, x + w / 2f, y + h * 0.55f, w * 0.38f, h * 0.38f, Theme.withAlpha(rc, 0x30));
		Identifier icon = CosmeticIcons.icon(c);
		if (icon != null) {
			float s = Math.min(w, h) - 2;
			Paint.image(g, icon, x + (w - s) / 2f, y + (h - s) / 2f, s, s, 0, 0, 0, 1, 1, 0xFFFFFFFF);
		} else {
			Icons.drawCentered(g, Icons.SPARKLE, Icons.Weight.FILL, x + w / 2f, y + h / 2f, Math.min(w, h) * 0.3f, Theme.withAlpha(rc, 0x90));
		}
	}

	/** Fills the box with a picture of the given aspect (width / height), cropped to fit; false if it isn't ready. */
	private static boolean cover(GuiGraphicsExtractor g, Identifier picture, float aspect, float x, float y, float w, float h, float r) {
		if (picture == null) return false;
		float box = w / h;
		float u0 = 0, u1 = 1, v0 = 0, v1 = 1;
		if (box > aspect) {
			float span = aspect / box;
			v0 = (1 - span) / 2f;
			v1 = v0 + span;
		} else {
			float span = box / aspect;
			u0 = (1 - span) / 2f;
			u1 = u0 + span;
		}
		Paint.image(g, picture, x, y, w, h, r, u0, v0, u1, v1, 0xFFFFFFFF);
		return true;
	}

	/**
	 * The stage behind your player when a sky is on show: the sky's tall picture, darkened at the foot so the
	 * player stands out. False (draw the usual stage) for anything else, or while the picture is being drawn.
	 */
	public static boolean skyStage(GuiGraphicsExtractor g, Cosmetic c, float x, float y, float w, float h, float r) {
		if (c == null || c.slot != Cosmetic.Slot.SKY) return false;
		Identifier picture = com.stellarclient.cosmetics.sky.SkyIcons.stage(c);
		if (!cover(g, picture, com.stellarclient.cosmetics.sky.SkyIcons.STAGE_W / (float) com.stellarclient.cosmetics.sky.SkyIcons.STAGE_H, x, y, w, h, r)) return false;
		Paint.gradientV(g, x, y + h * 0.55f, w, h * 0.45f, r, 0x00000000, 0x70000000);
		return true;
	}

	/** A cosmetic's hover text: its description, and for an earned one how it's earned (and your note on it). */
	public static String describe(Cosmetic c) {
		return c.earned == null ? c.description : c.description + " " + Stardust.earnedLine(c) + ".";
	}

	/** What stops you buying c right now, or null when you can. */
	public static String cantBuy(Cosmetic c) {
		if (Stardust.owns(c)) return "Owned";
		if (c.earned != null) return EARNED_ONLY;
		if (!SocialClient.online()) return "Store offline";
		int missing = Stardust.price(c) - Math.max(0, Stardust.balance());
		if (missing > 0) return "Need " + amount(missing) + " more";
		return null;
	}

	/** "Buy X?" with its picture, price and what you'll have left; Buy asks the server. */
	public static Modal confirmBuy(UiRoot root, Cosmetic c, Runnable onBought) {
		int price = Stardust.price(c);
		int bal = Math.max(0, Stardust.balance());
		Modal m = new Modal("Buy " + c.displayName + "?", null).width(240);
		m.content(new BuyCard(c, price, bal), 46);
		m.button(Button.secondary("Cancel", m::close).back());
		Button ok = Button.primary("Buy for " + amount(price), null).icon(Icons.SPARKLE);
		ok.onClick(() -> {
			m.close();
			if (Stardust.buy(c) && onBought != null) onBought.run();
		});
		m.button(ok);
		return root.open(m);
	}

	/** The dialog's body: the item, its rarity and slot, then price and balance after. */
	private static final class BuyCard extends Node {
		private final Cosmetic item;
		private final int price;
		private final int balance;

		BuyCard(Cosmetic item, int price, int balance) {
			this.item = item;
			this.price = price;
			this.balance = balance;
		}

		@Override
		protected void draw(Ctx c) {
			float s = h;
			Paint.rect(c.g, x, y, s, s, Tokens.R_CONTROL, Tokens.SURFACE);
			art(c.g, item, x + 2, y + 2, s - 4, s - 4, Tokens.R_CONTROL);
			Paint.outline(c.g, x, y, s, s, Tokens.R_CONTROL, 1, Theme.withAlpha(item.rarity.color(), 0x80));
			float tx = x + s + 10;
			int rc = item.rarity.color();
			Text.drawMid(c.g, TextRole.LABEL, item.rarity.displayName + " " + singular(item.slot).toLowerCase(Locale.ROOT), tx, y + 6, rc);
			Text.drawMid(c.g, TextRole.SMALL, "Price", tx, y + 20, Tokens.TEXT_LABEL);
			price(c.g, TextRole.LABEL, price, tx + 44, y + 20, STARDUST);
			Text.drawMid(c.g, TextRole.SMALL, "After", tx, y + 33, Tokens.TEXT_LABEL);
			price(c.g, TextRole.LABEL, Math.max(0, balance - price), tx + 44, y + 33, Tokens.TEXT_MUTED);
		}
	}

	/** Your Stardust as a small pill; hover for today's earnings. */
	public static final class WalletChip extends Node {
		@Override
		public float prefWidth() {
			if (Stardust.devUnlocked()) return 8 + Text.width(TextRole.LABEL, Stardust.DEV_LABEL) + 8;
			int bal = Stardust.balance();
			return 8 + (bal < 0 ? 7.5f + 2 + Text.width(TextRole.LABEL, "—") : priceWidth(TextRole.LABEL, bal)) + 8;
		}

		@Override
		public String tooltip() {
			if (Stardust.devUnlocked()) return "Started from a developer-mode launcher: every cosmetic is yours in this game. Other players only see what you really own.";
			if (!SocialClient.online()) return "Stardust: " + SocialClient.unavailableText() + ", so it can't be earned or spent";
			return "Stardust: " + Stardust.earnedToday() + " / " + Stardust.dailyCap() + " earned today by playing, plus a daily bonus";
		}

		@Override
		protected void draw(Ctx c) {
			Paint.pill(c.g, x, y, w, h, Theme.withAlpha(Tokens.accent(), 0x30));
			Paint.outline(c.g, x, y, w, h, h / 2f, 1, Theme.withAlpha(Tokens.accent(), 0x70));
			if (Stardust.devUnlocked()) {
				Text.drawMid(c.g, TextRole.LABEL, Stardust.DEV_LABEL, x + 8, y + h / 2f, Tokens.WARNING);
				return;
			}
			int bal = Stardust.balance();
			float mid = y + h / 2f;
			if (bal < 0) {
				Icons.drawCentered(c.g, Icons.SPARKLE, Icons.Weight.FILL, x + 8 + 3.75f, mid, 7.5f, STARDUST);
				Text.drawMid(c.g, TextRole.LABEL, "—", x + 8 + 9.5f, mid, STARDUST);
			} else {
				price(c.g, TextRole.LABEL, bal, x + 8, mid, STARDUST);
			}
		}
	}
}
