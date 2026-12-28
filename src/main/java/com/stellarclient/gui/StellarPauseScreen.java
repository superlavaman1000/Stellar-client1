package com.stellarclient.gui;

import com.stellarclient.gui.title.AccountChip;
import com.stellarclient.gui.title.LogoLockup;
import com.stellarclient.gui.title.MenuLinks;
import com.stellarclient.social.SocialScreen;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.IconButton;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
//? if >=26.1
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
//? if >=26.2
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.CommonLinks;
//? if >1.21.2 {
//? if !=1.21.4 {
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
//? if !=1.21.5 {
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.Dialogs;
import net.minecraft.tags.DialogTags;
//?}
//?}
//?}

/**
 * Stellar's Esc menu, in the same language as the title screen: the logo over a centred column of icon +
 * label buttons (Back to Game, the accent Stellar Settings, Edit HUD, Options, any server links, Save and
 * Quit / Disconnect), a row of quiet links underneath for Minecraft's other pause-menu pages (Advancements,
 * Statistics, World Options, Friends, Player Reporting, Feedback, Report Bugs), your account top right, and a
 * huge faint Stellar mark on the left, all over the blurred, darkened world.
 *
 * <p>Everything Minecraft's own pause menu offers stays reachable, with the same actions. Replaces
 * {@code PauseScreen} (only the full menu, not the F3+Esc "paused" overlay) while "Stellar pause menu" is on.
 */
public class StellarPauseScreen extends UiScreen {
	/** The darkening over the blurred world (also used by the fade into vanilla screens). */
	public static final int DIM = 0xB8050608;

	private final List<Node> rows = new ArrayList<>();
	private final List<Node> links = new ArrayList<>();
	private final List<Node> toolbar = new ArrayList<>();
	private final Watermark watermark = root.tree.add(new Watermark());
	private final LogoLockup logo = root.tree.add(new LogoLockup());
	private final Button disconnect;
	private final AccountChip account;

	public StellarPauseScreen() {
		super(Component.translatable("menu.game"));
		worldDim = 0; // drawn in extractBackground with a vignette instead
		fadeOnReturn = true;

		row(Button.ghost("Back to Game", this::onClose).icon("person-simple-run").large());
		row(MenuLinks.featherPrimary("Stellar Settings", () -> minecraft.gui.setScreen(new StellarMenuScreen(null))).icon(Icons.GRID).large());
		com.stellarclient.settings.CustomizeModule cm = com.stellarclient.module.Modules.CUSTOMIZE;
		if (cm.pauseEditHud.get()) row(Button.ghost("Edit HUD", () -> minecraft.gui.setScreen(new HudEditorScreen(this, null))).icon(Icons.EDIT_HUD).large());
		row(Button.ghost("Options", () -> minecraft.gui.setScreen(com.stellarclient.compat.Screens.options(this))).icon(Icons.SETTINGS).large());
		//? if <=1.21.2 || =1.21.5 {
		/*// 1.21.2 and 1.21.5 have no server dialogs; a server's links get their own page, as in its pause menu.
		if (minecraft.player != null && !minecraft.player.connection.serverLinks().isEmpty()) {
			row(Button.ghost(Component.translatable("menu.server_links").getString(), () -> minecraft.gui.setScreen(
				new net.minecraft.client.gui.screens.multiplayer.ServerLinksScreen(this, minecraft.player.connection.serverLinks()))).icon(Icons.EXTERNAL).large());
		}
		disconnect = row(Button.ghost((minecraft.isLocalServer() ? Component.translatable("menu.returnToMenu") : CommonComponents.GUI_DISCONNECT).getString(), this::leave)
			.icon(Icons.ARROW_LEFT).large());
		*///?} else {
		//? if !=1.21.4 {
		customDialog().ifPresent(dialog -> row(Button.ghost(dialog.value().common().computeExternalTitle().getString(),
			() -> minecraft.player.connection.showDialog(dialog, this)).icon(Icons.EXTERNAL).large())
			.tooltip(Component.translatable("menu.custom_options.tooltip").getString()));
		disconnect = row(Button.ghost(CommonComponents.disconnectButtonLabel(minecraft.isLocalServer()).getString(), this::leave)
		//?} else {
		/*if (minecraft.player != null && !minecraft.player.connection.serverLinks().isEmpty()) {
			row(Button.ghost(Component.translatable("menu.server_links").getString(), () -> minecraft.gui.setScreen(
				new net.minecraft.client.gui.screens.multiplayer.ServerLinksScreen(this, minecraft.player.connection.serverLinks()))).icon(Icons.EXTERNAL).large());
		}
		disconnect = row(Button.ghost((minecraft.isLocalServer() ? Component.translatable("menu.returnToMenu") : CommonComponents.GUI_DISCONNECT).getString(), this::leave)
		*///?}
			.icon(Icons.ARROW_LEFT).large());
		//?}

		if (cm.pauseLinks.get()) {
		link("gui.advancements", () -> minecraft.gui.setScreen(new AdvancementsScreen(minecraft.player.connection.getAdvancements(), this)));
		link("gui.stats", () -> minecraft.gui.setScreen(new StatsScreen(this, minecraft.player.getStats())));
		//? if <=1.21.2 {
		/*// 1.21.2: no World Options page or Friends list; singleplayer offers Open to LAN instead of Player Reporting.
		if (minecraft.hasSingleplayerServer() && !minecraft.getSingleplayerServer().isPublished()) {
			link("menu.shareToLan", () -> minecraft.gui.setScreen(new net.minecraft.client.gui.screens.ShareToLanScreen(this)));
		} else {
			link("menu.playerReporting", () -> minecraft.gui.setScreen(new SocialInteractionsScreen(this)));
		}
		link("menu.sendFeedback", () -> ConfirmLinkScreen.confirmLinkNow(this,
			SharedConstants.getCurrentVersion().isStable() ? CommonLinks.RELEASE_FEEDBACK : CommonLinks.SNAPSHOT_FEEDBACK));
		if (!SharedConstants.getCurrentVersion().getDataVersion().isSideSeries()) {
		*///?} else {
		//? if >=26.1
		link("options.worldOptions.button", () -> minecraft.gui.setScreen(new WorldOptionsScreen(this, minecraft.level)));
		//? if >=26.2 {
		if (!minecraft.isDemo() && !minecraft.isOfflineDeveloperMode()) {
			link("Friends", () -> OnlineOptionsScreen.confirmFriendsListEnabled(minecraft,
				//? if >=26.4 {
				/*() -> minecraft.gui.setScreen(new FriendsOverlayScreen(minecraft, this)), this));
				*///?} else
				() -> minecraft.gui.setScreen(new FriendsOverlayScreen(this)), this));
		}
		//?}
		//? if =1.21.5 {
		/*// 1.21.5: Open to LAN is on the pause menu itself (no World Options page, no friends list).
		if (minecraft.hasSingleplayerServer() && !minecraft.getSingleplayerServer().isPublished()) {
			link("menu.shareToLan", () -> minecraft.gui.setScreen(new net.minecraft.client.gui.screens.ShareToLanScreen(this)));
		}
		*///?}
		//? if !=1.21.4 {
		//? if >=26.4 {
		/*Button report = link("menu.other_players", () -> minecraft.gui.setScreen(new SocialInteractionsScreen(this)));
		*///?} else
		Button report = link("menu.playerReporting", () -> minecraft.gui.setScreen(new SocialInteractionsScreen(this)));
		//? if >=1.21.9 {
		if (minecraft.getSingleplayerServer() != null && minecraft.player != null
			//? if !=1.21.6
			&& minecraft.player.connection.getSeenPlayers().keySet().stream().allMatch(id -> id.equals(minecraft.player.getUUID()))) {
		//?} else {
		/*if (minecraft.getSingleplayerServer() != null && minecraft.player != null
			&& minecraft.player.connection.getOnlinePlayerIds().stream().allMatch(id -> id.equals(minecraft.player.getUUID()))) {
		*///?}
			report.enabled = false;
			//? if >=26.4 {
			/*report.tooltip(Component.translatable("menu.other_players.no_players").getString());
			*///?} else
			report.tooltip(Component.translatable("menu.playerReporting.no_players").getString());
		//?} else {
		/*if (minecraft.hasSingleplayerServer() && !minecraft.getSingleplayerServer().isPublished()) {
			link("menu.shareToLan", () -> minecraft.gui.setScreen(new net.minecraft.client.gui.screens.ShareToLanScreen(this)));
		} else {
			link("menu.playerReporting", () -> minecraft.gui.setScreen(new SocialInteractionsScreen(this)));
		*///?}
		}
		link("menu.sendFeedback", () -> ConfirmLinkScreen.confirmLinkNow(this,
			//? if !=1.21.4 {
			SharedConstants.getCurrentVersion().stable() ? CommonLinks.RELEASE_FEEDBACK : CommonLinks.SNAPSHOT_FEEDBACK));
		if (!SharedConstants.getCurrentVersion().dataVersion().isSideSeries()) {
			//?} else {
			/*SharedConstants.getCurrentVersion().isStable() ? CommonLinks.RELEASE_FEEDBACK : CommonLinks.SNAPSHOT_FEEDBACK));
		if (!SharedConstants.getCurrentVersion().getDataVersion().isSideSeries()) {
			*///?}
		//?}
			link("menu.reportBugs", () -> ConfirmLinkScreen.confirmLinkNow(this, CommonLinks.SNAPSHOT_BUGS_FEEDBACK));
		}
		}

		// Buttons other mods add to Minecraft's pause menu (Flashback's recording controls, Mod Menu...).
		for (com.stellarclient.gui.title.ModButtons.Entry e : com.stellarclient.gui.title.ModButtons.fromPause()) {
			Button b = root.tree.add(MenuLinks.muted(e.label(), () -> {
				e.press().run();
				// still here (e.g. recording started or paused): show the buttons' new state
				if (minecraft.gui.screen() == this) minecraft.gui.setScreen(new StellarPauseScreen());
			}));
			links.add(b);
		}

		account = tool(new AccountChip(() -> minecraft.gui.setScreen(new SocialScreen(this))));
		if (cm.pauseQuick.get()) {
		tool(icon(Icons.COSMETICS, "Cosmetics", () -> minecraft.gui.setScreen(new WardrobeScreen(this))));
		tool(icon(Icons.FRIENDS, "Stellar friends", () -> minecraft.gui.setScreen(new SocialScreen(this))));
		tool(icon(Icons.PROFILES, "Profiles", () -> minecraft.gui.setScreen(new ProfilesScreen(this))));
		tool(icon("sliders-horizontal", "Configs", () -> minecraft.gui.setScreen(new com.stellarclient.configs.ConfigsScreen(this))));
		tool(icon("sword", "PvP Styles", () -> minecraft.gui.setScreen(new com.stellarclient.pvpstyles.PvpStylesScreen(this))));
		}
	}

	private Button row(Button b) {
		rows.add(root.tree.add(b));
		return b;
	}

	/** A quiet link; {@code key} is a translation key, or plain text. */
	private Button link(String key, Runnable action) {
		Button b = root.tree.add(MenuLinks.muted(Component.translatable(key).getString(), action));
		links.add(b);
		return b;
	}

	private <T extends Node> T tool(T node) {
		toolbar.add(root.tree.add(node));
		return node;
	}

	private static IconButton icon(String name, String tip, Runnable onClick) {
		return new IconButton(name, onClick).style(IconButton.Style.GHOST).weight(Icons.Weight.REGULAR).iconScale(0.62f).tooltip(tip);
	//? if !=1.21.4 {
	}

	//? if >1.21.2 && !=1.21.5 {
	/** The server's extra pause-menu page (a custom dialog or its links), exactly as vanilla picks it. */
	private Optional<? extends Holder<Dialog>> customDialog() {
		if (minecraft.player == null) return Optional.empty();
		Registry<Dialog> dialogs = minecraft.player.connection.registryAccess().lookupOrThrow(Registries.DIALOG);
		Optional<? extends HolderSet<Dialog>> additions = dialogs.get(DialogTags.PAUSE_SCREEN_ADDITIONS);
		if (additions.isPresent() && additions.get().size() > 0) {
			return additions.get().size() == 1 ? Optional.of(additions.get().get(0)) : dialogs.get(Dialogs.CUSTOM_OPTIONS);
		}
		return minecraft.player.connection.serverLinks().isEmpty() ? Optional.empty() : dialogs.get(Dialogs.SERVER_LINKS);
	}
	//?}
	//?} else {
	/*}
	*///?}

	/** Save and Quit / Disconnect, through vanilla's draft-report check; on a server, Smart Disconnect asks first. */
	private void leave() {
		if (com.stellarclient.module.Modules.SMART_DISCONNECT.shouldAsk(minecraft)) {
			com.stellarclient.module.Modules.SMART_DISCONNECT.confirm(root, this::leaveNow);
			return;
		}
		leaveNow();
	}

	private void leaveNow() {
		disconnect.enabled = false;
		minecraft.getReportingContext().draftReportHandled(minecraft, this,
			() -> minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE), true);
	}

	// ------------------------------------------------------------------ layout

	@Override
	protected void layout(int w, int h) {
		float m = clamp(w * 0.025f, 8, 22);
		float barY = clamp(h * 0.045f, 6, 20);
		float ib = Tokens.H_CONTROL;
		float x = w - m;
		for (int i = toolbar.size() - 1; i >= 1; i--) {
			x -= ib;
			toolbar.get(i).bounds(x, barY + (AccountChip.H - ib) / 2f, ib, ib);
			x -= 3;
		}
		account.compact = false;
		float chipW = account.prefWidth();
		if (x - 4 - chipW < w * 0.5f) {
			account.compact = true;
			chipW = account.prefWidth();
		}
		account.bounds(x - 4 - chipW, barY, chipW, AccountChip.H);
		float barBottom = barY + AccountChip.H;

		// Feather's pause proportions: logo ~32% down, rows from ~40% at 5.6% of the height, links below.
		float colW = Math.min(clamp(w * 0.16f, 150, 200), w - m * 2);
		float colX = (w - colW) / 2f;
		float rowH = Tokens.H_LARGE;
		int n = rows.size();
		logo.compact(h < 380);
		float logoH = logo.markSize();
		float p = clamp(h * 0.056f, rowH + 2, 32);
		float g1 = clamp(h * 0.05f, 8, 26);
		float g2 = clamp(h * 0.06f, 8, 30);
		float linkH = Tokens.H_SMALL;
		float bottomPad = clamp(h * 0.05f, 6, 30);
		float minRow1 = barBottom + 8 + logoH + g1 + rowH / 2f;
		float row1 = Math.max(h * 0.405f, minRow1);
		boolean showLogo = true;
		for (int pass = 0; pass < 4; pass++) {
			float bottom = row1 + (n - 1) * p + rowH / 2f + g2 + linkRowsHeight(w - 2 * m, linkH);
			float excess = bottom - (h - bottomPad);
			if (excess <= 0) break;
			if (pass == 0) row1 = Math.max(minRow1, row1 - excess);
			else if (pass == 1) {
				g2 = Math.max(6, g2 - excess);
				p = Math.max(rowH + 1, p - excess / Math.max(1, n - 1));
			} else if (pass == 2) {
				g1 = Math.max(6, g1 - excess);
				minRow1 = barBottom + 8 + logoH + g1 + rowH / 2f;
				row1 = Math.max(minRow1, row1 - excess);
			} else {
				showLogo = false;
				row1 = Math.max(barBottom + 8 + rowH / 2f, row1 - excess);
			}
		}
		for (int i = 0; i < n; i++) rows.get(i).bounds(colX, row1 + i * p - rowH / 2f, colW, rowH);
		logo.visible = showLogo;
		logo.bounds(colX - 40, row1 - rowH / 2f - g1 - logoH, colW + 80, logoH);

		// Quiet links, centred under the column, wrapping onto a second line on narrow windows.
		float ly = row1 + (n - 1) * p + rowH / 2f + g2;
		layoutLinks(w, ly, w - 2 * m, linkH);

		// The watermark: a giant, faint, tilted mark on the left (x 13-38%, y 13-60%).
		float size = Math.min(w * 0.27f, h * 0.5f);
		watermark.bounds(w * 0.255f - size / 2f, h * 0.365f - size / 2f, size, size);
		watermark.visible = size > 40 && com.stellarclient.module.Modules.CUSTOMIZE.pauseMark.get();
	}

	private float linkRowsHeight(float maxW, float linkH) {
		float rowW = 0;
		int lines = 1;
		for (Node l : links) {
			float lw = l.prefWidth();
			if (rowW > 0 && rowW + 6 + lw > maxW) {
				lines++;
				rowW = lw;
			} else {
				rowW += (rowW > 0 ? 6 : 0) + lw;
			}
		}
		return lines * linkH + (lines - 1) * 2;
	}

	private void layoutLinks(int w, float y, float maxW, float linkH) {
		int start = 0;
		while (start < links.size()) {
			float rowW = 0;
			int end = start;
			while (end < links.size()) {
				float lw = links.get(end).prefWidth();
				if (end > start && rowW + 6 + lw > maxW) break;
				rowW += (end > start ? 6 : 0) + lw;
				end++;
			}
			float x = (w - rowW) / 2f;
			for (int i = start; i < end; i++) {
				Node l = links.get(i);
				float lw = l.prefWidth();
				l.bounds(x, y, lw, linkH);
				x += lw + 6;
			}
			y += linkH + 2;
			start = end;
		}
	}

	private static float clamp(float v, float lo, float hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		// Near-black over the blurred world, a little deeper on the left where the watermark sits.
		int dim = (int) Math.round(com.stellarclient.module.Modules.CUSTOMIZE.pauseDim.get() * 2.55);
		Paint.rect(g, 0, 0, width, height, (dim << 24) | (DIM & 0xFFFFFF));
		Paint.gradientH(g, 0, 0, width * 0.45f, height, 0, 0x66000000, 0x00000000);
		Paint.gradientV(g, 0, height * 0.7f, width, height * 0.3f, 0, 0x00000000, 0x4D000000);
	}

	/** For the game test: the centre (GUI px) of a row button or link, by its label. */
	public float[] centreOf(String label) {
		for (Node n : rows) if (n instanceof Button b && b.text().equals(label)) return new float[] {n.x + n.w / 2f, n.y + n.h / 2f};
		for (Node n : links) if (n instanceof Button b && b.text().equals(label)) return new float[] {n.x + n.w / 2f, n.y + n.h / 2f};
		throw new IllegalArgumentException("No button " + label);
	}

	@Override
	public boolean isPauseScreen() {
		// Pauses singleplayer like Minecraft's own Esc menu (multiplayer can't pause anyway).
		return true;
	}

	/** A giant, faint, slightly tilted Stellar mark (Feather keeps its own huge logo there). */
	private static final class Watermark extends Node {
		@Override
		protected void draw(Ctx c) {
			c.g.pose().pushMatrix();
			c.g.pose().translate(x + w / 2f, y + h / 2f);
			c.g.pose().rotate((float) Math.toRadians(-10));
			Paint.image(c.g, LogoLockup.MARK, -w / 2f, -h / 2f, w, h, 0, 0, 0, 1, 1, 0x0BFFFFFF);
			c.g.pose().popMatrix();
		}
	}
}
