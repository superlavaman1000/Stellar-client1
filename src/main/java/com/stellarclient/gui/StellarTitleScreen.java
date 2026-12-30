package com.stellarclient.gui;

import com.stellarclient.StellarClient;
import com.stellarclient.data.Links;
import com.stellarclient.gui.title.AccountChip;
import com.stellarclient.gui.title.LogoLockup;
import com.stellarclient.gui.title.MenuLinks;
import com.stellarclient.gui.title.MenuTransitions;
import com.stellarclient.hud.Theme;
import com.stellarclient.performance.BoostScreen;
import com.stellarclient.performance.StellarBoost;
import com.stellarclient.practice.PracticeWorld;
import com.stellarclient.social.SocialScreen;
import com.stellarclient.ui.Backdrop;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Ease;
import com.stellarclient.ui.anim.Tween;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Label;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.AvatarView;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.TextBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

/**
 * The Stellar title screen, in Feather's layout: the logo about 30% down above a narrow centred column of
 * icon + label buttons (no box until hovered), one accent button (Stellar Mods), and Quit Game as a glowing
 * text link. Your account and quick icons sit top right, the version bottom centre, your last server, the
 * Stellar Boost result and What's New bottom left, and your own player model stands on the right, following
 * the mouse (drag to spin it). Behind it all, the owner's End images slowly crossfade with a little parallax.
 *
 * <p>On a small window the account chip shrinks to your face, the corner cards drop out and the column
 * tightens; the player hides when there is no room beside the column. The first time the menu appears after
 * the game loads it fades up from black with a short staggered entrance and the launch sound.
 * Replaces Minecraft's title screen while "Stellar title screen" is on (see {@code GuiSetScreenMixin}).
 */
public class StellarTitleScreen extends UiScreen {
	/** Stands for the key bound to the Stellar menu (HUD editor) in a news headline; see {@link #newsTitle}. */
	private static final String MENU_KEY = "{menu}";
	/** The "What's new" carousel: a headline and one line about it. */
	private static final String[][] NEWS = {
		{"Skies that move", "Every custom sky is alive now, day and night"},
		{"Look At", "Names the block or mob you look at, and its tool"},
		{"Handy new extras", "Death timer, item pickups, light overlay and more"},
		{"PvP Styles", "Recommended mods and modules for every PvP mode"},
		{"Configs", "Save keys, packs and mods; try pro players' setups"},
		{"The Stellar Store", "3D hats, wings, pets and auras for Stardust"},
		{"A whole new look", "Every menu redone, smoother and cleaner"},
		{MENU_KEY + ": HUD editor", "Snap, resize, undo, then Stellar Settings"},
		{"New sounds", "Soft recorded clicks, quiet by default"},
		{"Waypoint editor", "36 colours, icons and beacon beams"},
		{"Slime chunks", "See them on the map and minimap"},
		{"Smarter search", "Find any mod or setting from one box"},
		{"Picture capes", "Preview them without joining a world"},
	};
	private static final float NEWS_S = 5f;

	/** The first-launch entrance has played (once per game session). */
	private static boolean introPlayed;

	private final List<Node> rows = new ArrayList<>();
	private final List<Node> toolbar = new ArrayList<>();
	private final List<Card> cards = new ArrayList<>();

	private final Node strip = root.tree.add(new ColumnStrip());
	private final AvatarGlow avatarGlow = root.tree.add(new AvatarGlow());
	private final AvatarView avatar = root.tree.add(avatarView());
	/** Under the player: your name with badges and rank, then Customize (the wardrobe). */
	private final NamePlate plate = root.tree.add(new NamePlate());
	private final Button customize;
	private final LogoLockup logo = root.tree.add(new LogoLockup());
	private final Button singleplayer;
	private final Button multiplayer;
	private final Button practice;
	private final Button cosmetics;
	private final Button mods;
	private final Button quit;
	private final TextBlock version;
	/** Always on screen (wrapped on narrow windows): Stellar isn't Mojang's or Microsoft's. */
	private final TextBlock disclaimer;
	public static final String DISCLAIMER = "Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.";
	private final AccountChip account;
	private final IconButton discord;
	private final IconButton optionsIcon;
	private final IconButton vanillaIcon;
	private final List<Node> modIcons = new ArrayList<>();
	private String layoutKey = "";

	private static String layoutKey(com.stellarclient.settings.CustomizeModule cm) {
		return "" + cm.titlePractice.get() + cm.titleStore.get() + cm.titleQuick.get() + cm.titlePlayer.get() + cm.titleServer.get() + cm.titleNews.get();
	}

	private final Card boostCard;
	private final Card serverCard;
	private final Card newsCard;
	private final Button undoBoost;
	private final Button applyBoost;
	private final Button skipBoost;
	private final Button joinServer;
	private final Button seeNews;

	private ServerData lastServer;
	private boolean introPending;
	private final Tween cover = new Tween(0);
	private final Tween avatarSlide = new Tween(0);

	/** You on the right: faces forward (it doesn't watch the cursor), drag to spin, and drawn with room around it
	 *  so a turned arm, cape or pet isn't cut off at the edges of its box. */
	private static AvatarView avatarView() {
		AvatarView v = new AvatarView().draggable();
		v.followMouse = false;
		v.bleed = 0.6f;
		return v;
	}
	private boolean avatarFits = true;

	public StellarTitleScreen() {
		super(Component.literal("Stellar Client"));
		sounds = false; // the title screen is "home": no open/close sound, the launch sound plays once instead
		fadeOnReturn = true;

		singleplayer = row(Button.ghost("Singleplayer", () -> minecraft.gui.setScreen(new SelectWorldScreen(this)))
			.icon("person-simple-walk").large());
		multiplayer = row(Button.ghost("Multiplayer", this::openMultiplayer).icon("globe-hemisphere-west").large());
		practice = row(Button.ghost("Practice Hub", () -> PracticeWorld.open(minecraft)).icon("target").large());
		cosmetics = row(Button.ghost("Stellar Store", () -> minecraft.gui.setScreen(new ShopScreen(this))).icon(Icons.STORE).large());
		mods = row(MenuLinks.featherPrimary("Stellar Mods", () -> minecraft.gui.setScreen(new StellarMenuScreen(null))).icon(Icons.GRID).large());
		quit = root.tree.add(MenuLinks.glowLink("QUIT GAME", () -> minecraft.stop()).back());
		version = root.tree.add(new TextBlock(versionText(true), TextRole.CAPTION, Tokens.TEXT_FAINT));
		disclaimer = root.tree.add(new TextBlock(DISCLAIMER, TextRole.CAPTION, Tokens.TEXT_FAINT).wrap());
		customize = root.tree.add(Button.secondary("Customize", () -> minecraft.gui.setScreen(new WardrobeScreen(this))).icon(Icons.COSMETICS));
		customize.tooltip("Wardrobe: wear your capes, hats, pets and auras");

		account = tool(new AccountChip(() -> minecraft.gui.setScreen(new SocialScreen(this))));
		tool(icon(Icons.GRID, "Stellar Mods", () -> minecraft.gui.setScreen(new StellarMenuScreen(null))));
		tool(icon(Icons.PROFILES, "Profiles", () -> minecraft.gui.setScreen(new ProfilesScreen(this))));
		tool(icon(Icons.FRIENDS, "Friends", () -> minecraft.gui.setScreen(new SocialScreen(this))));
		tool(icon("rocket-launch", "Stellar Boost", () -> minecraft.gui.setScreen(new BoostScreen(this))));
		optionsIcon = tool(icon(Icons.SETTINGS, "Options", () -> minecraft.gui.setScreen(com.stellarclient.compat.Screens.options(this))));
		vanillaIcon = tool(icon("arrows-left-right", "Minecraft title screen (its Stellar Menu button brings you back)",
			() -> MenuTransitions.openVanillaTitle(minecraft)));
		// Buttons other mods add to Minecraft's title screen (Replay Mod, Flashback, Mod Menu...).
		for (com.stellarclient.gui.title.ModButtons.Entry e : com.stellarclient.gui.title.ModButtons.fromTitle()) {
			modIcons.add(tool(icon(com.stellarclient.gui.title.ModButtons.iconFor(e.label()), e.label(), () -> {
				e.press().run();
				// still here (the button changed something but opened nothing): show its new state
				if (minecraft.gui.screen() == this) minecraft.gui.setScreen(new StellarTitleScreen());
			})));
		}
		discord = tool(icon(Icons.DISCORD, "Join our Discord", () -> Links.openDiscord(this)));

		// Bottom-left cards, top to bottom: Boost result, quick join, what's new.
		boostCard = card(new Card(this::drawBoost, () -> minecraft.gui.setScreen(new BoostScreen(this))));
		undoBoost = boostCard.add(Button.ghost("Undo", () -> {
			StellarBoost.undo(minecraft);
			StellarBoost.autoTuned = null;
			layout(width, height);
		}).back());
		undoBoost.h = Tokens.H_SMALL;
		// First launch: Boost only offers its preset; nothing changes until Apply.
		applyBoost = boostCard.add(Button.primary("Apply", () -> {
			StellarBoost.acceptOffer(minecraft);
			layout(width, height);
		}));
		applyBoost.h = Tokens.H_SMALL;
		skipBoost = boostCard.add(Button.ghost("No thanks", () -> {
			StellarBoost.declineOffer();
			layout(width, height);
		}));
		skipBoost.h = Tokens.H_SMALL;
		serverCard = card(new Card(this::drawServer, null));
		joinServer = serverCard.add(Button.secondary("Join", this::joinLastServer).icon("arrow-up-right"));
		joinServer.h = Tokens.H_SMALL;
		newsCard = card(new Card(this::drawNews, null));
		seeNews = newsCard.add(Button.link("See what's new", () -> minecraft.gui.setScreen(new StellarMenuScreen(null))));
		seeNews.h = Tokens.H_SMALL;

		introPending = !introPlayed;
		if (introPending) {
			root.tree.opacity = 0;
			cover.set(1);
		}
	}

	private Button row(Button b) {
		rows.add(root.tree.add(b));
		return b;
	}

	private <T extends Node> T tool(T node) {
		toolbar.add(root.tree.add(node));
		return node;
	}

	private Card card(Card c) {
		cards.add(root.tree.add(c));
		return c;
	}

	private static IconButton icon(String name, String tip, Runnable onClick) {
		return new IconButton(name, onClick).style(IconButton.Style.GHOST).weight(Icons.Weight.REGULAR).iconScale(0.62f).tooltip(tip);
	}

	/** The version line; the short form drops the Minecraft version when the window is narrow. */
	private static String versionText(boolean full) {
		String mc = SharedConstants.getCurrentVersion().name();
		return "Stellar Client " + StellarClient.VERSION + (full ? "  ·  Minecraft " + mc : "");
	}

	@Override
	protected void onOpened() {
		StellarBoost.checkOffer(minecraft);
		// The top of your server list: most people keep the server they play most up there.
		try {
			ServerList list = new ServerList(minecraft);
			list.load();
			lastServer = list.size() > 0 ? list.get(0) : null;
		} catch (RuntimeException e) {
			lastServer = null;
		}
		layout(width, height);
	}

	private void openMultiplayer() {
		minecraft.gui.setScreen(minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this));
	}

	private void joinLastServer() {
		ServerData server = lastServer;
		if (server == null) return;
		ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(server.ip), server, false, null);
	}

	// ------------------------------------------------------------------ layout

	@Override
	protected void layout(int w, int h) {
		float m = clamp(w * 0.025f, 8, 22);
		com.stellarclient.settings.CustomizeModule cm = com.stellarclient.module.Modules.CUSTOMIZE;
		layoutKey = layoutKey(cm);
		// What the Customize page leaves on: the two optional rows, and the quick icons (Options always stays,
		// it has no row of its own).
		practice.visible = cm.titlePractice.get();
		cosmetics.visible = cm.titleStore.get();
		List<Node> shown = new ArrayList<>();
		for (int i = 0; i < 4; i++) if (rows.get(i).visible) shown.add(rows.get(i));
		int count = shown.size();
		for (int i = 1; i < toolbar.size(); i++) {
			Node n = toolbar.get(i);
			n.visible = cm.titleQuick.get() || n == optionsIcon || n == vanillaIcon || modIcons.contains(n);
		}

		// Top-right: quick icons from the right edge, the account chip left of them.
		discord.visible = Links.hasDiscord() && cm.titleQuick.get();
		float barY = clamp(h * 0.045f, 6, 20);
		float ib = Tokens.H_CONTROL;
		float x = w - m;
		for (int i = toolbar.size() - 1; i >= 1; i--) {
			Node n = toolbar.get(i);
			if (!n.visible) continue;
			x -= ib;
			n.bounds(x, barY + (AccountChip.H - ib) / 2f, ib, ib);
			x -= 3;
		}
		account.compact = false;
		float chipW = account.prefWidth();
		if (x - 4 - chipW < w * 0.42f) {
			account.compact = true;
			chipW = account.prefWidth();
		}
		account.bounds(x - 4 - chipW, barY, chipW, AccountChip.H);
		float barBottom = barY + AccountChip.H;

		// Centre column. Feather's proportions (logo ~30% down, rows from 41%, pitch 7.4% of the height),
		// tightened step by step when the window is short.
		float colW = Math.min(clamp(w * 0.185f, 150, 220), w - m * 2);
		float colX = (w - colW) / 2f;
		float rowH = Tokens.H_LARGE;
		logo.compact(h < 340);
		float logoH = logo.markSize();
		float p = clamp(h * 0.074f, rowH + 3, 40);
		float g1 = clamp(h * 0.055f, 8, 30);
		float g2 = clamp(h * 0.014f, 3, 8);
		float g3 = clamp(h * 0.13f, 10, 72);
		float quitH = Tokens.H_CONTROL;
		float bottomPad = clamp(h * 0.035f, 4, 16);
		// The disclaimer across the bottom, centred on the window and wrapped when it doesn't fit on one line.
		float discMaxW = w - 2 * m;
		float discW = Math.min(discMaxW, Text.width(TextRole.CAPTION, DISCLAIMER) + 1);
		disclaimer.setText(DISCLAIMER);
		disclaimer.bounds((w - discW) / 2f, 0, discW, 0);
		float discH = disclaimer.prefHeight();
		float discY = h - Math.max(3, bottomPad * 0.5f) - discH;
		disclaimer.bounds((w - discW) / 2f, discY, discW, discH);
		disclaimer.visible = true;
		float floor = discY - 2;
		float verH = TextRole.CAPTION.lineHeight();
		float verY = floor - verH;
		float minRow1 = barBottom + 8 + logoH + g1 + rowH / 2f;
		float row1 = Math.max(h * 0.41f, minRow1);
		version.visible = true;
		for (int pass = 0; pass < 4; pass++) {
			float bottom = row1 + count * p + g2 + rowH / 2f + g3 + quitH;
			float excess = bottom - (verY - 4);
			if (excess <= 0) break;
			if (pass == 0) g3 = Math.max(10, g3 - excess);
			else if (pass == 1) row1 = Math.max(minRow1, row1 - excess);
			else if (pass == 2) {
				g1 = Math.max(6, g1 - excess / 2f);
				p = Math.max(rowH + 1, p - excess / Math.max(1, count));
				minRow1 = barBottom + 8 + logoH + g1 + rowH / 2f;
				row1 = Math.max(minRow1, row1 - excess);
			} else {
				version.visible = false;
				verY = floor + 2;
			}
		}
		for (int i = 0; i < count; i++) shown.get(i).bounds(colX, row1 + i * p - rowH / 2f, colW, rowH);
		float primary = row1 + count * p + g2;
		mods.bounds(colX, primary - rowH / 2f, colW, rowH);
		float quitW = quit.prefWidth();
		quit.bounds((w - quitW) / 2f, primary + rowH / 2f + g3, quitW, quitH);
		logo.bounds(colX - 40, row1 - rowH / 2f - g1 - logoH, colW + 80, logoH);
		strip.bounds(colX - 6, row1 - rowH / 2f - 10, colW + 12, (count - 1) * p + rowH + 20);

		// The player on the right (Feather keeps a promo card here; Stellar shows you).
		float colRight = colX + colW;
		// Under the feet: the name plate and Customize.
		float plateRoom = 4 + NamePlate.H + 4 + Tokens.H_CONTROL;
		float feet = Math.min(h * 0.86f, floor - plateRoom);
		float boxH = Math.min(Math.min(h * 0.56f, h - barBottom - 16), feet - barBottom - 6);
		float boxW = boxH * 0.62f;
		float cx = w * 0.78f;
		if (cx - boxW / 2f < colRight + 14) cx = colRight + 14 + boxW / 2f;
		if (cx + boxW / 2f > w - m) {
			float room = Math.min(w - m - (colRight + 14), boxW);
			boxW = room;
			boxH = boxW / 0.62f;
			cx = colRight + 14 + boxW / 2f;
		}
		avatarFits = boxH >= 90 && boxW > 40;
		avatar.visible = avatarFits && !introPending && cm.titlePlayer.get();
		avatarGlow.visible = avatar.visible;
		float boxY = Math.min(feet - boxH, floor - boxH);
		boxY = Math.max(boxY, barBottom + 6);
		// Whole pixels: the entity preview reallocates its texture whenever the box size changes.
		avatar.bounds(Math.round(cx - boxW / 2f), Math.round(boxY), Math.round(boxW), Math.round(boxH));
		avatarGlow.bounds(avatar.x, avatar.y, avatar.w, avatar.h);
		float plateW = Math.max(avatar.w + 40, 120);
		plate.bounds(Math.round(cx - plateW / 2f), Math.round(avatar.bottom() + 4), Math.round(plateW), NamePlate.H);
		float custW = customize.prefWidth();
		customize.bounds(Math.round(cx - custW / 2f), Math.round(plate.bottom() + 4), Math.round(custW), Tokens.H_CONTROL);
		plate.visible = customize.visible = avatar.visible;

		// Bottom-left cards, stacked up from the bottom; whatever doesn't fit beside the column is dropped.
		float cardW = clamp(w * 0.17f, 128, 190);
		boolean side = m + cardW + 12 <= colX;
		boolean offer = StellarBoost.offered != null;
		boostCard.visible = side && (offer || StellarBoost.autoTuned != null);
		serverCard.visible = side && lastServer != null && cm.titleServer.get();
		newsCard.visible = side && cm.titleNews.get();
		float cy = Math.min(h - m, floor - 2);
		float top = m;
		for (int i = cards.size() - 1; i >= 0; i--) {
			Card c = cards.get(i);
			if (!c.visible) continue;
			float ch = c == newsCard ? 78 : c == boostCard && offer ? 36 + Tokens.H_SMALL + 4 : 36;
			if (cy - ch < top) {
				c.visible = false;
				continue;
			}
			cy -= ch;
			c.bounds(m, cy, cardW, ch);
			cy -= 6;
		}
		// The version line above the disclaimer, centred under Quit and kept clear of the cards; shortened (or
		// left out) when there's no room. The disclaimer itself always shows.
		float clear = newsCard.visible || serverCard.visible || boostCard.visible ? Math.max(m, cards.stream()
			.filter(c -> c.visible).map(Node::right).reduce(0f, Math::max)) + 8 : m;
		String full = versionText(true);
		String shortText = versionText(false);
		float maxW = w - 2 * clear;
		if (version.visible) {
			String text = Text.width(TextRole.CAPTION, full) <= maxW ? full : shortText;
			version.setText(text);
			float vw = Text.width(TextRole.CAPTION, text);
			version.visible = vw <= maxW;
			version.bounds((w - vw) / 2f, verY, vw + 1, verH);
		}
		if (!version.visible) {
			// No room above: the short version goes in front of the disclaimer when both fit on its one line.
			String both = shortText + "  ·  " + DISCLAIMER;
			float bw = Text.width(TextRole.CAPTION, both) + 1;
			if (bw <= discMaxW && discH <= TextRole.CAPTION.lineHeight() + 0.5f) {
				disclaimer.setText(both);
				disclaimer.bounds((w - bw) / 2f, discY, bw, discH);
			}
		}

		float ux = Text.width(TextRole.LABEL, "Undo") + 16;
		undoBoost.visible = !offer;
		applyBoost.visible = skipBoost.visible = offer;
		undoBoost.bounds(boostCard.right() - ux - 8, boostCard.y + (boostCard.h - Tokens.H_SMALL) / 2f, ux, Tokens.H_SMALL);
		float aw = applyBoost.prefWidth();
		float nw = skipBoost.prefWidth();
		float by = boostCard.bottom() - Tokens.H_SMALL - 6;
		applyBoost.bounds(boostCard.right() - aw - 8, by, aw, Tokens.H_SMALL);
		skipBoost.bounds(applyBoost.x - 4 - nw, by, nw, Tokens.H_SMALL);
		float jw = joinServer.prefWidth();
		joinServer.bounds(serverCard.right() - jw - 8, serverCard.y + (serverCard.h - Tokens.H_SMALL) / 2f, jw, Tokens.H_SMALL);
		float sw = seeNews.prefWidth();
		seeNews.bounds(newsCard.right() - sw - 4, newsCard.bottom() - Tokens.H_SMALL - 5, sw, Tokens.H_SMALL);

		boolean mp = minecraft.allowsMultiplayer();
		multiplayer.enabled = mp;
		multiplayer.tooltip(mp ? null : "Multiplayer is disabled for this account");
	}

	private static float clamp(float v, float lo, float hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	// ------------------------------------------------------------------ frame

	@Override
	protected void drawBackdrop(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		if (!layoutKey.equals(layoutKey(com.stellarclient.module.Modules.CUSTOMIZE))) layout(width, height);
		super.drawBackdrop(g, mouseX, mouseY);
		// A soft vignette so the corners recede and the column reads (Feather darkens its edges too).
		Paint.gradientH(g, 0, 0, width * 0.3f, height, 0, 0x59000000, 0x00000000);
		Paint.gradientH(g, width * 0.7f, 0, width * 0.3f, height, 0, 0x00000000, 0x40000000);
		float a = cover.update(clock.dt);
		if (a > 0.002f) Paint.rect(g, 0, 0, width, height, Theme.withAlpha(0xFF020306, Math.round(a * 255)));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		if (introPending && minecraft.gui.overlay() == null) startIntro();
		avatar.offsetX = avatarSlide.update(clock.dt);
		avatarGlow.offsetX = plate.offsetX = customize.offsetX = avatar.offsetX;
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	/**
	 * The first appearance after loading: the backdrop fades up from black, the logo, buttons and chrome
	 * rise in one after another, the player slides in from the right, and the launch sound plays.
	 * Starts once Minecraft's loading overlay has gone, so it isn't hidden under it.
	 */
	private void startIntro() {
		introPending = false;
		introPlayed = true;
		root.tree.opacity = 1;
		cover.from(1, 0, 700, Ease.OUT_CUBIC);
		logo.enter(120);
		for (int i = 0; i < rows.size(); i++) rows.get(i).enter(220 + i * 40);
		quit.enter(460);
		version.enter(500);
		disclaimer.enter(500);
		for (int i = 0; i < toolbar.size(); i++) toolbar.get(i).enter(320 + i * 20);
		for (int i = 0; i < cards.size(); i++) cards.get(i).enter(400 + i * 40);
		avatar.visible = avatarFits;
		avatarGlow.visible = plate.visible = customize.visible = avatarFits;
		avatarSlide.from(36, 0, 650, Ease.OUT_CUBIC);
		Sfx.launch();
	}

	// ------------------------------------------------------------------ test hooks

	/** For the game test: the centre (GUI px) of a part of the screen, by name. */
	public float[] centreOf(String part) {
		Node n = switch (part) {
			case "singleplayer" -> singleplayer;
			case "multiplayer" -> multiplayer;
			case "practice" -> practice;
			case "cosmetics" -> cosmetics;
			case "mods" -> mods;
			case "quit" -> quit;
			case "account" -> account;
			case "avatar" -> avatar;
			case "store" -> cosmetics;
			case "customize" -> customize;
			case "join" -> joinServer;
			default -> toolbar.stream().filter(t -> part.equals(t.tooltip())).findFirst().orElseThrow();
		};
		return new float[] {n.x + n.w / 2f, n.y + n.h / 2f};
	}

	/** For the game test: the next title screen plays the first-launch entrance again. */
	public static void replayIntro() {
		introPlayed = false;
	}

	/** For the game test: whether a part is shown (cards and the player drop out on small windows). */
	public boolean shows(String part) {
		return switch (part) {
			case "avatar" -> avatar.visible;
			case "news" -> newsCard.visible;
			case "server" -> serverCard.visible;
			case "boost" -> boostCard.visible;
			case "disclaimer" -> disclaimer.visible && disclaimer.text().endsWith(DISCLAIMER) && disclaimer.y >= 0 && disclaimer.bottom() <= height + 0.5f;
			default -> false;
		};
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	// ------------------------------------------------------------------ cards

	/** Bottom-left: Stellar Boost's first-launch offer (Apply / No thanks), or what it changed, with Undo. */
	private void drawBoost(Ctx c, Card card) {
		float x = card.x;
		float y = card.y;
		if (StellarBoost.offered != null) {
			iconTile(c, x + 8, y + 8, "rocket-launch", Tokens.accent());
			float tx = x + 34;
			float maxW = card.right() - 8 - tx;
			String title = Text.width(TextRole.STRONG, "Optimize for your PC") <= maxW ? "Optimize for your PC" : "Optimize?";
			Text.drawEllipsized(c.g, TextRole.STRONG, title, tx, y + 13, maxW, Tokens.TEXT);
			Text.drawEllipsized(c.g, TextRole.CAPTION, StellarBoost.offered.displayName + " video settings", tx, y + 24, maxW, Tokens.TEXT_MUTED);
			return;
		}
		iconTile(c, x + 8, y + (card.h - 20) / 2f, "rocket-launch", Tokens.SUCCESS);
		float tx = x + 34;
		float maxW = undoBoost.x - 6 - tx;
		// The short title on narrow cards (big GUI scales), so it never ends in "...".
		String title = Text.width(TextRole.STRONG, "Tuned for your PC") <= maxW ? "Tuned for your PC" : "Auto-tuned";
		Text.drawEllipsized(c.g, TextRole.STRONG, title, tx, y + 13, maxW, Tokens.TEXT);
		String preset = StellarBoost.autoTuned == null ? "" : StellarBoost.autoTuned.displayName;
		Text.drawEllipsized(c.g, TextRole.CAPTION, preset, tx, y + 24, maxW, Tokens.SUCCESS);
	}

	/** Bottom-left: one-click join for the server at the top of your list. */
	private void drawServer(Ctx c, Card card) {
		if (lastServer == null) return;
		float x = card.x;
		float y = card.y;
		iconTile(c, x + 8, y + (card.h - 20) / 2f, "globe-hemisphere-west", Tokens.accent2());
		float tx = x + 34;
		float maxW = joinServer.x - 6 - tx;
		Text.drawEllipsized(c.g, TextRole.STRONG, lastServer.name, tx, y + 13, maxW, Tokens.TEXT);
		Text.drawEllipsized(c.g, TextRole.CAPTION, lastServer.ip, tx, y + 24, maxW, Tokens.TEXT_MUTED);
	}

	private final Label newsTitle = new Label("", TextRole.SUBTITLE);

	/** A news headline with {@link #MENU_KEY} replaced by the key actually bound to the Stellar menu. */
	private static String newsTitle(String s) {
		if (!s.contains(MENU_KEY)) return s;
		var menu = com.stellarclient.input.Keybinds.MENU;
		return menu.isUnbound() ? "The new HUD editor" : s.replace(MENU_KEY, menu.getTranslatedKeyMessage().getString());
	}

	/** Bottom-left: what's new, one headline at a time with a quick crossfade. */
	private void drawNews(Ctx c, Card card) {
		float x = card.x + Tokens.PAD_CARD;
		float y = card.y;
		float innerW = card.w - Tokens.PAD_CARD * 2;
		Text.drawTracked(c.g, TextRole.CAPTION, "WHAT'S NEW", x, y + 11, 1.2f, Tokens.accentHover());
		Text.drawRight(c.g, TextRole.CAPTION, StellarClient.VERSION, card.right() - Tokens.PAD_CARD, y + 11, Tokens.TEXT_FAINT);
		float t = c.time;
		int index = (int) (t / NEWS_S) % NEWS.length;
		float phase = (t % NEWS_S) / 0.35f;
		float a = Tokens.motion() ? Math.min(1f, phase) : 1f;
		Paint.pushAlpha(a);
		newsTitle.set(newsTitle(NEWS[index][0]));
		newsTitle.drawEllipsized(c.g, x, y + 27, innerW, Tokens.TEXT);
		Text.drawEllipsized(c.g, TextRole.SMALL, NEWS[index][1], x, y + 40, innerW, Tokens.TEXT_MUTED);
		Paint.popAlpha();
		float dotsY = card.bottom() - 5 - Tokens.H_SMALL / 2f;
		// Squeeze the dots so the last one never runs under "See what's new".
		float room = seeNews.x - 6 - x - 10;
		float step = Math.max(5f, Math.min(8f, room / Math.max(1, NEWS.length - 1)));
		for (int i = 0; i < NEWS.length; i++) {
			boolean on = i == index;
			Paint.pill(c.g, x + i * step, dotsY - 1.5f, on ? 10 : 3, 3, on ? Tokens.accent() : 0x40FFFFFF);
			if (on) x += 7;
		}
	}

	private static void iconTile(Ctx c, float x, float y, String icon, int color) {
		Paint.rect(c.g, x, y, 20, 20, Tokens.R_CONTROL, Theme.withAlpha(color, 0x26));
		Icons.drawCentered(c.g, icon, Icons.Weight.FILL, x + 10, y + 10, 11, color);
	}

	@FunctionalInterface
	private interface CardContent {
		void draw(Ctx c, Card card);
	}

	/** A frosted-glass card over the backdrop; clickable when it has an action. */
	private static final class Card extends Node {
		private final CardContent content;
		private final Runnable onClick;

		Card(CardContent content, Runnable onClick) {
			this.content = content;
			this.onClick = onClick;
		}

		@Override
		public boolean interactive() {
			return onClick != null;
		}

		@Override
		public boolean mouseDown(float lx, float ly, int button) {
			return onClick != null && button == 0;
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			if (inside && onClick != null) {
				Sfx.click();
				onClick.run();
			}
		}

		@Override
		protected void draw(Ctx c) {
			Paint.shadow(c.g, x, y, w, h, Tokens.R_PANEL, 12, 3, 0x40000000);
			Backdrop.shared().glass(c.g, x, y, w, h, Tokens.R_PANEL);
			float hv = hoverAmount();
			if (hv > 0.01f) Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Theme.withAlpha(0xFFFFFF, Math.round(0x0C * hv)));
			content.draw(c, this);
		}
	}

	/** Feather's faint vertical strip behind the button column, feathered at both ends. */
	private static final class ColumnStrip extends Node {
		@Override
		protected void draw(Ctx c) {
			float f = Math.min(22, h / 4f);
			int mid = 0x380D1316;
			Paint.gradientV(c.g, x, y, w, f, 0, 0x000D1316, mid);
			Paint.rect(c.g, x, y + f, w, h - 2 * f, 0, mid);
			Paint.gradientV(c.g, x, y + h - f, w, f, 0, mid, 0x000D1316);
		}
	}

	/** Your name under the player: Stellar badges (their own font), the name, and your rank when you have one. */
	private final class NamePlate extends Node {
		static final float H = 14;

		@Override
		protected void draw(Ctx c) {
			String name = minecraft.getUser().getName();
			java.util.UUID uuid = minecraft.getUser().getProfileId();
			Component icons = com.stellarclient.badges.Badges.icons(uuid, name);
			com.stellarclient.badges.Badges.Entry entry = com.stellarclient.badges.Badges.listed(uuid, name);
			String rank = entry == null ? "" : entry.rank().label;
			int rankColor = entry == null ? Tokens.TEXT_FAINT : 0xFF000000 | entry.rank().color;
			float iconsW = icons == null ? 0 : font.width(icons) + 3;
			float nameW = Text.width(TextRole.STRONG, name);
			float rankW = rank.isEmpty() ? 0 : 7 + Text.width(TextRole.CAPTION, rank);
			if (iconsW + nameW + rankW > w - 12) rankW = 0;
			float lineW = Math.min(w - 12, iconsW + nameW + rankW);
			float bx = Math.round(x + (w - lineW) / 2f - 6);
			Backdrop.shared().glass(c.g, bx, y, lineW + 12, h, Tokens.R_PANEL);
			Paint.rect(c.g, bx, y, lineW + 12, h, Tokens.R_PANEL, 0x40000000);
			float tx = bx + 6;
			float mid = y + h / 2f;
			if (icons != null) {
				c.g.text(font, icons, Math.round(tx), Math.round(mid - 4), 0xFFFFFFFF, false);
				tx += iconsW;
			}
			Text.drawEllipsized(c.g, TextRole.STRONG, name, tx, mid, lineW - iconsW - rankW, Tokens.TEXT);
			if (rankW > 0) Text.drawMid(c.g, TextRole.CAPTION, rank, tx + nameW + 7, mid, rankColor);
		}
	}

	/** An accent rim light behind the player and a soft shadow at its feet. */
	private static final class AvatarGlow extends Node {
		@Override
		protected void draw(Ctx c) {
			int accent = Tokens.accent();
			Paint.glow(c.g, x + w / 2f, y + h * 0.42f, w * 0.75f, h * 0.48f, Theme.withAlpha(accent, 0x22));
			Paint.glow(c.g, x + w / 2f, y + h - 3, w * 0.5f, 6, 0x66000000);
		}
	}
}
