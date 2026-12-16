package com.stellarclient.social;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.Profiles;
import com.stellarclient.gui.ClickFx;
import com.stellarclient.gui.Starfield;
import com.stellarclient.gui.StellarSounds;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.social.ui.ChatView;
import com.stellarclient.social.ui.Presence;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Friends, requests, direct messages and your party, in one screen.
 * Rows fly in one after another, presence dots breathe (online) or ping (in a game), accepting a request
 * flashes the row green and folds it away, and messages rise into the chat as bubbles.
 */
public class SocialScreen extends Screen {
	private static final int ROW_H = 22;
	private static final long DISMISS_MS = 560;

	private enum Field { NONE, ADD, DM, PARTY }

	private record Hit(int x, int y, int w, int h, Runnable action, boolean quiet) {
	}

	/** A request you just answered, kept on screen while it folds away. */
	private record Dismiss(SocialClient.Person person, boolean accepted, long at) {
	}

	private final Screen parent;
	private final List<Hit> hits = new ArrayList<>();
	private final ChatView chat = new ChatView();
	private final Map<String, Long> rowSeen = new HashMap<>();
	private final Map<String, Dismiss> dismissing = new LinkedHashMap<>();
	private final Map<String, Boolean> wasOnline = new HashMap<>();
	private final Map<String, Long> cameOnline = new HashMap<>();
	private boolean partyTab;
	private String selected; // friend uuid
	private Field focus = Field.ADD;
	private String addText = "";
	private String dmText = "";
	private String partyText = "";
	private String confirmRemove;
	private String confirmBlock;
	private double scroll, scrollTarget;
	private int maxScroll;
	private long openedAt = System.currentTimeMillis();
	private long frameAt = System.nanoTime();
	private float frameDt;
	private float tabX = Float.NaN;
	private float selY = Float.NaN;
	private String selFor;
	/** Alpha for whatever row is being drawn, so its buttons fade in with it. */
	private float ink = 1;
	private String hoverKey, frameHover;
	private long seenReplyAt = SocialClient.lastReplyAt;
	private double clickX, clickY;
	// The message you just sent, lifting off the field.
	private String sentText;
	private Field sentFrom;
	private long sentAt;

	public SocialScreen(Screen parent) {
		super(Component.literal("Stellar Social"));
		this.parent = parent;
		SocialClient.friends.forEach(f -> wasOnline.put(f.uuid(), f.online()));
	}

	/** Used by the game test to open a given tab and friend. */
	public SocialScreen show(boolean party, String friendUuid) {
		partyTab = party;
		selected = friendUuid;
		focus = party ? Field.PARTY : friendUuid != null ? Field.DM : Field.ADD;
		return this;
	}

	/** Accepts or declines a request exactly as its buttons do; used by the game test. */
	public void answerForTest(String uuid, boolean accept) {
		clickX = width / 2.0;
		clickY = height / 2.0;
		SocialClient.incoming.stream().filter(p -> p.uuid().equals(uuid)).findFirst().ifPresent(p -> answer(p, accept));
	}

	@Override
	protected void init() {
		openedAt = System.currentTimeMillis();
		rowSeen.clear();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hits.clear();
		frameHover = null;
		long nowNs = System.nanoTime();
		frameDt = Math.min(100f, (nowNs - frameAt) / 1_000_000f);
		frameAt = nowNs;
		if (Ui.animations()) {
			scroll += (scrollTarget - scroll) * (1f - Math.exp(-frameDt / 70f));
			if (Math.abs(scrollTarget - scroll) < 0.3) scroll = scrollTarget;
		} else {
			scroll = scrollTarget;
		}
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 0.9f);

		int pw = Math.min(width - 24, 480);
		int ph = Math.min(height - 24, 300);
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Ui.shadow(g, px, py, pw, ph);
		Theme.rounded(g, px, py, pw, ph, 3, 0xEB0E0E18);
		g.fillGradient(px + 3, py, px + pw - 3, py + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));

		int cx = px + 12;
		int cw = pw - 24;
		button(g, mx, my, cx, py + 9, 40, 14, "‹ Back", false, this::onClose);
		g.text(font, "Social", cx + 48, py + 12, Theme.TEXT, true);
		drawStatus(g, cx + 48 + font.width("Social") + 10, py + 12);

		int tabW = 64;
		int requests = SocialClient.incoming.size();
		String friendsLabel = requests > 0 ? "Friends (" + requests + ")" : "Friends";
		String partyLabel = SocialClient.party != null ? "Party (" + SocialClient.party.members().size() + ")"
			: SocialClient.partyInvites.isEmpty() ? "Party" : "Party (!)";
		int tabsX = cx + cw - tabW * 2 - 4;
		// The highlight glides between the two tabs.
		float target = partyTab ? tabsX + tabW + 4 : tabsX;
		tabX = Float.isNaN(tabX) || !Ui.animations() ? target : tabX + (target - tabX) * (1f - (float) Math.exp(-frameDt / 55f));
		Theme.rounded(g, Math.round(tabX), py + 8, tabW, 16, 2, Theme.withAlpha(Theme.PRIMARY, 0x55));
		g.fill(Math.round(tabX) + 6, py + 23, Math.round(tabX) + tabW - 6, py + 24, Theme.withAlpha(Theme.LAVENDER, 0xD0));
		tab(g, mx, my, tabsX, py + 8, tabW, friendsLabel, !partyTab, requests > 0, () -> switchTab(false));
		tab(g, mx, my, tabsX + tabW + 4, py + 8, tabW, partyLabel, partyTab, SocialClient.party == null && !SocialClient.partyInvites.isEmpty(), () -> switchTab(true));

		int top = py + 32;
		int bodyH = ph - 40;
		if (!SocialClient.online()) {
			drawOffline(g, cx, top, cw, bodyH);
		} else if (partyTab) {
			drawParty(g, mx, my, cx, top, cw, bodyH);
		} else {
			drawFriends(g, mx, my, cx, top, cw, bodyH);
		}

		drawReply(g, py + ph);
		if (frameHover != null && !frameHover.equals(hoverKey)) StellarSounds.hover();
		hoverKey = frameHover;
		ClickFx.draw(g);
	}

	/** Replies to what we asked for ("Friend request sent", errors): a pill that rises in, then fades. */
	private void drawReply(GuiGraphicsExtractor g, int panelBottom) {
		if (SocialClient.lastReply == null) return;
		if (SocialClient.lastReplyAt != seenReplyAt) {
			seenReplyAt = SocialClient.lastReplyAt;
			if (SocialClient.lastReplyError) StellarSounds.play(StellarSounds.TOGGLE_OFF, 0.7f, 0.6f);
			else StellarSounds.play(StellarSounds.NOTIFY, 1.25f, 0.35f);
		}
		long age = System.currentTimeMillis() - SocialClient.lastReplyAt;
		if (age >= 3000) return;
		boolean anim = Ui.animations();
		float in = anim ? Ui.ease(age / 220f) : 1;
		float out = anim && age > 2600 ? 1 - (age - 2600) / 400f : 1;
		float a = Math.max(0, Math.min(in, out));
		String msg = SocialClient.lastReply;
		boolean error = SocialClient.lastReplyError;
		int tw = font.width(msg) + 22;
		int y = panelBottom - 22 + Math.round((1 - in) * 10);
		int x = (width - tw) / 2;
		int color = error ? 0xE6B91C1C : Theme.withAlpha(Theme.PRIMARY, 0xE6);
		Theme.rounded(g, x, y, tw, 16, 2, fade(color, a));
		g.text(font, error ? "!" : "✓", x + 6, y + 4, fade(error ? 0xFFFECACA : Theme.TEXT, a), false);
		if (a > 0.05f) g.text(font, msg, x + 16, y + 4, fade(Theme.TEXT, a), false);
	}

	private void switchTab(boolean party) {
		if (partyTab != party) {
			rowSeen.clear();
			openedAt = System.currentTimeMillis();
		}
		partyTab = party;
		scroll = scrollTarget = 0;
		focus = party ? Field.PARTY : selected != null ? Field.DM : Field.ADD;
	}

	private void drawStatus(GuiGraphicsExtractor g, int x, int y) {
		SocialClient.Status s = SocialClient.status();
		int color = switch (s) {
			case ONLINE -> Theme.GOOD;
			case CONNECTING -> Theme.WARN;
			case NOT_CONFIGURED, OFF -> Theme.TEXT_FAINT;
			default -> Theme.BAD;
		};
		if (s == SocialClient.Status.CONNECTING && Ui.animations()) {
			// Breathes while it connects.
			float p = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 220.0);
			color = Theme.mix(Theme.withAlpha(color, 0x60), color, p);
		}
		Theme.panel(g, x, y + 1, 5, 5, color);
		String label = s == SocialClient.Status.ONLINE && SocialClient.self != null ? Modules.STREAMER.accountName(SocialClient.self.name()) : s.label;
		g.text(font, label, x + 9, y, Theme.TEXT_DIM, false);
	}

	private void drawOffline(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		int cy = y + h / 2 - 24;
		SocialClient.Status s = SocialClient.status();
		g.centeredText(font, s.label, x + w / 2, cy, Theme.TEXT);
		String detail = switch (s) {
			case NOT_CONFIGURED -> "Friends, parties and messages turn on when Stellar servers launch.";
			case OFF -> "Turn on Stellar Social in the Multiplayer section of the Stellar menu.";
			case AUTH_FAILED -> "Sign in with a Microsoft account in the Stellar Launcher to use Social.";
			default -> "Your friends list will appear as soon as you're connected.";
		};
		g.centeredText(font, detail, x + w / 2, cy + 14, Theme.TEXT_FAINT);
	}

	// ---- row animation ----

	/**
	 * How far a row has flown in (0..1). Rows there when the screen opens come in one after another;
	 * rows that turn up later (a new request, a new friend) fly in when they arrive.
	 */
	private float appear(String key, int index) {
		long now = System.currentTimeMillis();
		Long t = rowSeen.get(key);
		if (t == null) {
			t = now - openedAt < 150 ? openedAt + Math.min(index, 12) * 30L : now;
			rowSeen.put(key, t);
		}
		if (!Ui.animations()) return 1;
		return Ui.ease((now - t) / 260f);
	}

	/** How brightly a row that turned up after the screen opened still glints (1 fading to 0). */
	private float arrivalGlint(String key) {
		Long t = rowSeen.get(key);
		if (t == null || t - openedAt < 400 || !Ui.animations()) return 0;
		return Math.max(0, 1 - (System.currentTimeMillis() - t) / 1300f);
	}

	private static Presence.Kind kind(SocialClient.Friend f) {
		if (!f.online()) return Presence.Kind.OFFLINE;
		if ("busy".equals(f.status())) return Presence.Kind.BUSY;
		return f.server() != null ? Presence.Kind.IN_GAME : Presence.Kind.ONLINE;
	}

	private static float phase(String uuid) {
		return (uuid.hashCode() & 0xFF) / 255f * 1.2f;
	}

	// ---- friends tab ----

	private void drawFriends(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		long now = System.currentTimeMillis();
		int listW = Math.min(200, w / 2 - 4);
		// Add friend.
		int addW = 36;
		field(g, mx, my, x, y, listW - addW - 4, addText, "Add a friend by name…", Field.ADD);
		button(g, mx, my, x + listW - addW, y, addW, 16, "Add", true, this::addFriend);

		// Requests, pending, then friends, in one scrolling list.
		int top = y + 22;
		int areaH = h - 22 - 22;
		boolean inArea = my >= top && my < top + areaH;
		g.enableScissor(x - 2, top, x + listW + 2, top + areaH);
		int ry = top - (int) Math.round(scroll);
		int index = 0;

		// Requests you've just answered stay a moment to fold away, then the live ones.
		dismissing.values().removeIf(d -> now - d.at() >= DISMISS_MS);
		List<SocialClient.Person> requests = new ArrayList<>();
		for (Dismiss d : dismissing.values()) {
			if (SocialClient.incoming.stream().noneMatch(p -> p.uuid().equals(d.person().uuid()))) requests.add(d.person());
		}
		requests.addAll(SocialClient.incoming);
		for (SocialClient.Person p : requests) {
			ry = requestRow(g, mx, my, x, ry, listW, top, areaH, p, index++, now);
		}
		for (SocialClient.Person p : SocialClient.outgoing) {
			float e = appear("out." + p.uuid(), index++);
			ink = e;
			int rx = x - Math.round((1 - e) * 12);
			boolean visible = e >= 1 && rowVisible(ry, top, areaH);
			Theme.rounded(g, rx, ry, listW, ROW_H, 2, fade(0x80161624, e));
			g.text(font, Ui.ellipsize(font, p.name(), listW - 70), rx + 8, ry + 3, fade(Theme.TEXT_DIM, e), false);
			// Three dots that wait for an answer.
			String dots = ".".repeat(1 + (int) ((now / 450) % 3));
			g.text(font, "request sent" + (Ui.animations() ? dots : ""), rx + 8, ry + 12, fade(Theme.TEXT_FAINT, e), false);
			rowButton(g, mx, my, rx + listW - 4, ry + 4, "Cancel", visible, () -> {
				SocialClient.send("friend_cancel", "uuid", p.uuid());
				StellarSounds.play(StellarSounds.TOGGLE_OFF, 0.85f, 0.5f);
			});
			ink = 1;
			ry += ROW_H + 3;
		}
		if (SocialClient.friends.isEmpty() && requests.isEmpty() && SocialClient.outgoing.isEmpty()) {
			g.text(font, "No friends yet.", x + 4, ry + 4, Theme.TEXT_FAINT, false);
			g.text(font, "Type a name above to add one.", x + 4, ry + 16, Theme.TEXT_FAINT, false);
		}
		int selRowY = Integer.MIN_VALUE;
		for (SocialClient.Friend f : SocialClient.friends) {
			Boolean before = wasOnline.put(f.uuid(), f.online());
			if (before != null && !before && f.online()) cameOnline.put(f.uuid(), now);
			String key = "f." + f.uuid();
			float e = appear(key, index++);
			int rx = x - Math.round((1 - e) * 12);
			boolean visible = rowVisible(ry, top, areaH);
			boolean isSel = f.uuid().equals(selected);
			boolean hover = visible && e >= 1 && inArea && Ui.inside(mx, my, x, ry, listW, ROW_H);
			if (hover) frameHover = key;
			float hl = Ui.approach("social.row." + f.uuid(), hover, 120);
			float sl = Ui.approach("social.sel." + f.uuid(), isSel, 180);
			int bg = Theme.mix(Theme.mix(0xE0161624, 0xF0202034, hl), Theme.mix(0xE0161624, Theme.withAlpha(Theme.PRIMARY, 0xE0), 0.3f), sl);
			Theme.rounded(g, rx, ry, listW, ROW_H, 2, fade(bg, e));
			float glint = arrivalGlint(key);
			if (glint > 0) Theme.rounded(g, rx, ry, listW, ROW_H, 2, Theme.withAlpha(Theme.GOOD, Math.round(0x45 * glint)));
			Long came = cameOnline.get(f.uuid());
			Presence.draw(g, rx + 8, ry + 10, kind(f), phase(f.uuid()), came == null ? 0 : came, e);
			g.text(font, Ui.ellipsize(font, (f.favorite() ? "★ " : "") + f.name(), listW - 20), rx + 15, ry + 3, fade(f.online() ? Theme.TEXT : Theme.TEXT_DIM, e), false);
			String sub = !f.online() ? "Offline" : "busy".equals(f.status()) ? "Do not disturb" : f.server() != null ? f.server() : "Online";
			g.text(font, Ui.ellipsize(font, sub, listW - 20), rx + 15, ry + 12, fade(f.server() != null && f.online() ? Theme.LAVENDER : Theme.TEXT_FAINT, e), false);
			if (isSel) selRowY = ry + (int) Math.round(scroll) - top;
			if (visible && e >= 1) {
				int clipTop = Math.max(ry, top);
				hits.add(new Hit(x, clipTop, listW, Math.min(ry + ROW_H, top + areaH) - clipTop, () -> {
					if (!f.uuid().equals(selected)) StellarSounds.play(StellarSounds.CLICK, 1.1f, 0.6f);
					selected = f.uuid();
					focus = Field.DM;
					confirmRemove = null;
				}, true));
			}
			ry += ROW_H + 3;
		}
		// The selection marker glides from row to row.
		if (selRowY != Integer.MIN_VALUE) {
			if (Float.isNaN(selY) || selFor == null || !Ui.animations()) selY = selRowY;
			else selY += (selRowY - selY) * (1f - (float) Math.exp(-frameDt / 60f));
			selFor = selected;
			int sy = top - (int) Math.round(scroll) + Math.round(selY);
			g.fill(x, sy + 3, x + 2, sy + ROW_H - 3, Theme.LAVENDER);
			g.outline(x, sy, listW, ROW_H, Theme.withAlpha(Theme.PRIMARY, 0x90));
		} else {
			selFor = null;
		}
		g.disableScissor();
		maxScroll = Math.max(0, ry + (int) Math.round(scroll) - top - areaH);
		scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		// Edges fade so rows slide under them.
		if (scroll > 0.5) g.fillGradient(x - 2, top, x + listW + 2, top + 6, 0x800E0E18, 0x000E0E18);
		if (scroll < maxScroll - 0.5) g.fillGradient(x - 2, top + areaH - 6, x + listW + 2, top + areaH, 0x000E0E18, 0x800E0E18);

		long online = SocialClient.friends.stream().filter(SocialClient.Friend::online).count();
		g.text(font, online + " of " + SocialClient.friends.size() + " online", x + 2, y + h - 14, Theme.TEXT_FAINT, false);

		// Detail pane for the selected friend.
		int dx = x + listW + 10;
		int dw = w - listW - 10;
		SocialClient.Friend f = selected == null ? null : SocialClient.friend(selected);
		Theme.rounded(g, dx, y, dw, h - 4, 2, 0x80000000);
		if (f == null) {
			g.centeredText(font, "Pick a friend to message them,", dx + dw / 2, y + h / 2 - 12, Theme.TEXT_FAINT);
			g.centeredText(font, "invite them or join their server.", dx + dw / 2, y + h / 2, Theme.TEXT_FAINT);
			return;
		}
		// The pane eases in when you pick someone.
		float pe = appear("detail." + f.uuid(), 0);
		int ox = Math.round((1 - pe) * 8);
		Presence.draw(g, dx + 10, y + 10, kind(f), phase(f.uuid()), cameOnline.getOrDefault(f.uuid(), 0L), pe);
		g.text(font, f.name(), dx + 17 + ox, y + 7, fade(Theme.TEXT, pe), true);
		int starX = dx + 17 + ox + font.width(f.name()) + 5;
		boolean starHover = Ui.inside(mx, my, starX - 2, y + 5, 12, 12);
		if (starHover) frameHover = "star";
		g.text(font, f.favorite() ? "★" : "☆", starX, y + 7, fade(f.favorite() ? 0xFFFACC15 : starHover ? Theme.TEXT : Theme.TEXT_FAINT, pe), false);
		hits.add(new Hit(starX - 2, y + 5, 12, 12, () -> {
			SocialClient.send("friend_favorite", "uuid", f.uuid(), "on", !f.favorite());
			StellarSounds.toggle(!f.favorite());
			ClickFx.spawn(starX + 3, y + 10, f.favorite() ? 0.6f : 1.2f);
		}, true));
		String where = !f.online() ? "Offline" : "busy".equals(f.status()) ? "Do not disturb" : f.server() != null ? "Playing on " + f.server() : "Online in the launcher";
		g.text(font, Ui.ellipsize(font, where, dw - 16), dx + 8 + ox, y + 19, fade(f.online() ? Theme.LAVENDER : Theme.TEXT_FAINT, pe), false);

		int bx = dx + dw - 6;
		boolean blockSure = f.uuid().equals(confirmBlock);
		bx = rowButton(g, mx, my, bx, y + 6, blockSure ? "Block?" : "Block", true, blockSure, () -> {
			if (f.uuid().equals(confirmBlock)) {
				SocialClient.send("block", "uuid", f.uuid());
				StellarSounds.play(StellarSounds.TOGGLE_OFF, 0.7f, 0.6f);
				selected = null;
				confirmBlock = null;
			} else {
				confirmBlock = f.uuid();
			}
		});
		boolean sure = f.uuid().equals(confirmRemove);
		bx = rowButton(g, mx, my, bx, y + 6, sure ? "Sure?" : "Remove", true, sure, () -> {
			if (f.uuid().equals(confirmRemove)) {
				SocialClient.send("friend_remove", "uuid", f.uuid());
				StellarSounds.play(StellarSounds.TOGGLE_OFF, 0.8f, 0.6f);
				selected = null;
				confirmRemove = null;
			} else {
				confirmRemove = f.uuid();
			}
		});
		boolean inParty = SocialClient.party != null && SocialClient.party.members().stream().anyMatch(m -> m.uuid().equals(f.uuid()));
		if (f.online() && !inParty && (SocialClient.party == null || SocialClient.isLeader())) {
			bx = rowButton(g, mx, my, bx, y + 6, "Invite", true, () -> SocialClient.send("party_invite", "uuid", f.uuid()));
		}
		if (f.online() && f.server() == null && !"busy".equals(f.status())) {
			bx = rowButton(g, mx, my, bx, y + 6, "Ask to join", true, () -> SocialClient.send("join_request", "to", f.uuid()));
		}
		if (f.online() && f.server() != null && !f.server().equalsIgnoreCase("Singleplayer") && !f.server().equals(Profiles.currentKey(minecraft))) {
			rowButton(g, mx, my, bx, y + 6, "Join", true, () -> SocialCommands.join(minecraft, f.server()));
		}

		chat.draw(g, font, mx, my, dx + 6, y + 32, dw - 12, h - 4 - 32 - 6, SocialClient.dms(f.uuid()),
			f.online() ? "No messages yet. Say hi!" : f.name() + " is offline.");
		field(g, mx, my, dx + 6, y + h - 4 - 22, dw - 12, dmText, f.online() ? "Message " + f.name() + "…" : "Can't message offline friends", Field.DM);
	}

	/** One incoming friend request; answered ones flash and fold away. Returns the next row's y. */
	private int requestRow(GuiGraphicsExtractor g, int mx, int my, int x, int ry, int listW, int top, int areaH, SocialClient.Person p, int index, long now) {
		Dismiss d = dismissing.get(p.uuid());
		float e = appear("in." + p.uuid(), index);
		if (d == null) {
			ink = e;
			int rx = x - Math.round((1 - e) * 12);
			boolean visible = e >= 1 && rowVisible(ry, top, areaH);
			// New requests pulse gently until you answer.
			float pulse = Ui.animations() ? 0.5f + 0.5f * (float) Math.sin(now / 500.0) : 0.5f;
			Theme.rounded(g, rx, ry, listW, ROW_H, 2, fade(Theme.withAlpha(Theme.CYAN, 0x1A + Math.round(0x14 * pulse)), e));
			g.fill(rx, ry + 3, rx + 2, ry + ROW_H - 3, fade(Theme.withAlpha(Theme.CYAN, 0x90 + Math.round(0x50 * pulse)), e));
			g.text(font, Ui.ellipsize(font, p.name(), listW - 90), rx + 8, ry + 3, fade(Theme.TEXT, e), false);
			g.text(font, "wants to be friends", rx + 8, ry + 12, fade(Theme.TEXT_FAINT, e), false);
			int bx = answerButton(g, mx, my, rx + listW - 4, ry + 4, "✕", visible, () -> answer(p, false));
			answerButton(g, mx, my, bx, ry + 4, "Accept", visible, () -> answer(p, true));
			ink = 1;
			return ry + ROW_H + 3;
		}
		// Answered: flash (green for accept), then fold the row shut.
		long age = now - d.at();
		float flash = Math.max(0, 1 - age / 300f);
		float fold = age < 220 ? 1 : 1 - Ui.ease((age - 220) / (float) (DISMISS_MS - 220));
		int rowH = Math.max(0, Math.round(ROW_H * fold));
		if (rowH <= 0) return ry;
		int slide = d.accepted() ? 0 : Math.round((1 - fold) * 24);
		int accent = d.accepted() ? Theme.GOOD : Theme.TEXT_FAINT;
		g.enableScissor(x - 2, ry, x + listW + 2, ry + rowH);
		Theme.rounded(g, x + slide, ry, listW, ROW_H, 2, fade(Theme.mix(0xE0161624, Theme.withAlpha(accent, 0xE0), 0.25f + 0.35f * flash), fold));
		g.text(font, Ui.ellipsize(font, p.name(), listW - 90), x + 8 + slide, ry + 3, fade(Theme.TEXT, fold), false);
		g.text(font, d.accepted() ? "✓ You're now friends" : "Request declined", x + 8 + slide, ry + 12, fade(accent, fold), false);
		g.disableScissor();
		return ry + Math.round((ROW_H + 3) * fold);
	}

	private void answer(SocialClient.Person p, boolean accept) {
		dismissing.put(p.uuid(), new Dismiss(p, accept, System.currentTimeMillis()));
		SocialClient.send(accept ? "friend_accept" : "friend_decline", "uuid", p.uuid());
		if (accept) {
			StellarSounds.play(StellarSounds.FRIEND, 1.0f, 0.75f);
			ClickFx.spawn(clickX, clickY, 1.5f);
		} else {
			StellarSounds.play(StellarSounds.TOGGLE_OFF, 0.8f, 0.6f);
			ClickFx.spawn(clickX, clickY, 0.5f);
		}
	}

	// ---- party tab ----

	private void drawParty(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		int listW = Math.min(200, w / 2 - 4);
		SocialClient.Party party = SocialClient.party;
		int ry = y;
		int index = 0;
		if (party == null) {
			g.text(font, "You're not in a party.", x + 2, ry + 2, Theme.TEXT, false);
			g.text(font, "Invite a friend to start one.", x + 2, ry + 13, Theme.TEXT_FAINT, false);
			ry += 28;
			long now = System.currentTimeMillis();
			for (SocialClient.Invite inv : SocialClient.partyInvites) {
				float e = appear("pi." + inv.id(), index++);
				ink = e;
				int rx = x - Math.round((1 - e) * 12);
				float pulse = Ui.animations() ? 0.5f + 0.5f * (float) Math.sin(now / 500.0) : 0.5f;
				Theme.rounded(g, rx, ry, listW, ROW_H, 2, fade(Theme.withAlpha(Theme.LAVENDER, 0x1A + Math.round(0x14 * pulse)), e));
				g.fill(rx, ry + 3, rx + 2, ry + ROW_H - 3, fade(Theme.withAlpha(Theme.LAVENDER, 0x90 + Math.round(0x50 * pulse)), e));
				g.text(font, Ui.ellipsize(font, inv.from().name() + "'s party", listW - 90), rx + 8, ry + 3, fade(Theme.TEXT, e), false);
				g.text(font, inv.size() + (inv.size() == 1 ? " player" : " players"), rx + 8, ry + 12, fade(Theme.TEXT_FAINT, e), false);
				int bx = answerButton(g, mx, my, rx + listW - 4, ry + 4, "✕", e >= 1, () -> {
					SocialClient.send("party_decline", "id", inv.id());
					StellarSounds.play(StellarSounds.TOGGLE_OFF, 0.8f, 0.6f);
					ClickFx.spawn(clickX, clickY, 0.5f);
				});
				answerButton(g, mx, my, bx, ry + 4, "Join", e >= 1, () -> {
					SocialClient.send("party_accept", "id", inv.id());
					StellarSounds.play(StellarSounds.FRIEND, 1.1f, 0.75f);
					ClickFx.spawn(clickX, clickY, 1.4f);
				});
				ink = 1;
				ry += ROW_H + 3;
			}
		} else {
			boolean leader = SocialClient.isLeader();
			g.text(font, "Members " + party.members().size() + "/8", x + 2, ry + 2, Theme.TEXT_DIM, false);
			ry += 13;
			for (SocialClient.PartyMember m : party.members()) {
				String key = "m." + m.uuid();
				float e = appear(key, index++);
				ink = e;
				int rx = x - Math.round((1 - e) * 12);
				boolean isLeader = m.uuid().equals(party.leader());
				boolean me = SocialClient.self != null && m.uuid().equals(SocialClient.self.uuid());
				Theme.rounded(g, rx, ry, listW, ROW_H, 2, fade(0xE0161624, e));
				float glint = arrivalGlint(key);
				if (glint > 0) Theme.rounded(g, rx, ry, listW, ROW_H, 2, Theme.withAlpha(Theme.GOOD, Math.round(0x45 * glint)));
				Presence.Kind kind = !m.online() ? Presence.Kind.OFFLINE : m.server() != null ? Presence.Kind.IN_GAME : Presence.Kind.ONLINE;
				Presence.draw(g, rx + 8, ry + 10, kind, phase(m.uuid()), 0, e);
				g.text(font, (isLeader ? "♛ " : "") + Ui.ellipsize(font, m.name() + (me ? " (you)" : ""), listW - 90), rx + 15, ry + 3,
					fade(isLeader ? Theme.WARN : Theme.TEXT, e), false);
				g.text(font, Ui.ellipsize(font, m.server() != null ? m.server() : "Online", listW - 90), rx + 15, ry + 12, fade(Theme.TEXT_FAINT, e), false);
				if (leader && !me) {
					int bx = rowButton(g, mx, my, rx + listW - 4, ry + 4, "Kick", e >= 1, () -> SocialClient.send("party_kick", "uuid", m.uuid()));
					rowButton(g, mx, my, bx, ry + 4, "Lead", e >= 1, () -> SocialClient.send("party_promote", "uuid", m.uuid()));
				}
				ink = 1;
				ry += ROW_H + 3;
			}
			for (SocialClient.Person p : party.invites()) {
				float e = appear("inv." + p.uuid(), index++);
				ink = e;
				int rx = x - Math.round((1 - e) * 12);
				Theme.rounded(g, rx, ry, listW, ROW_H, 2, fade(0x80161624, e));
				g.text(font, Ui.ellipsize(font, p.name(), listW - 70), rx + 15, ry + 3, fade(Theme.TEXT_DIM, e), false);
				g.text(font, "invited", rx + 15, ry + 12, fade(Theme.TEXT_FAINT, e), false);
				if (leader) rowButton(g, mx, my, rx + listW - 4, ry + 4, "Cancel", e >= 1, () -> SocialClient.send("party_kick", "uuid", p.uuid()));
				ink = 1;
				ry += ROW_H + 3;
			}
		}

		// Friends you can invite.
		if (party == null || SocialClient.isLeader()) {
			ry += 4;
			g.text(font, "Invite friends", x + 2, ry, Theme.TEXT_DIM, false);
			ry += 12;
			int shown = 0;
			for (SocialClient.Friend f : SocialClient.friends) {
				if (!f.online()) continue;
				if (party != null && (party.members().stream().anyMatch(m -> m.uuid().equals(f.uuid()))
					|| party.invites().stream().anyMatch(p -> p.uuid().equals(f.uuid())))) continue;
				if (ry + 16 > y + h - 26) break;
				float e = appear("can." + f.uuid(), index++);
				ink = e;
				int rx = x - Math.round((1 - e) * 12);
				Presence.draw(g, rx + 4, ry + 7, kind(f), phase(f.uuid()), 0, e);
				g.text(font, Ui.ellipsize(font, f.name(), listW - 60), rx + 11, ry + 4, fade(Theme.TEXT, e), false);
				rowButton(g, mx, my, rx + listW - 4, ry, "Invite", e >= 1, () -> SocialClient.send("party_invite", "uuid", f.uuid()));
				ink = 1;
				ry += 18;
				shown++;
			}
			if (shown == 0) g.text(font, "No friends online right now.", x + 6, ry + 2, Theme.TEXT_FAINT, false);
		}

		// Bottom-left: warp and leave.
		if (party != null) {
			int by = y + h - 20;
			String here = Profiles.currentKey(minecraft);
			boolean canWarp = SocialClient.isLeader() && here != null && !here.equals(Profiles.SINGLEPLAYER);
			int half = (listW - 4) / 2;
			if (canWarp) button(g, mx, my, x, by, half, 16, "Warp here", true, () -> SocialClient.send("party_warp", "server", here));
			button(g, mx, my, canWarp ? x + half + 4 : x, by, canWarp ? listW - half - 4 : half, 16, "Leave", false, () -> SocialClient.send("party_leave"));
		}

		// Party chat.
		int dx = x + listW + 10;
		int dw = w - listW - 10;
		Theme.rounded(g, dx, y, dw, h - 4, 2, 0x80000000);
		g.text(font, "Party chat", dx + 8, y + 7, Theme.TEXT, true);
		g.text(font, "or /spc <message> in game", dx + 8, y + 19, Theme.TEXT_FAINT, false);
		chat.draw(g, font, mx, my, dx + 6, y + 32, dw - 12, h - 4 - 32 - 6, SocialClient.PARTY_CHAT,
			party == null ? "Join or start a party to chat." : "No messages yet.");
		field(g, mx, my, dx + 6, y + h - 4 - 22, dw - 12, partyText, party == null ? "Not in a party" : "Message your party…", Field.PARTY);
	}

	// ---- widgets ----

	private void field(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String text, String placeholder, Field which) {
		boolean focused = focus == which;
		boolean hover = Ui.inside(mx, my, x, y, w, 16);
		if (hover) frameHover = "field." + which;
		float fl = Ui.approach("social.field." + which, focused, 160);
		long now = System.currentTimeMillis();
		// A send flashes the field's border.
		float sent = which == sentFrom && Ui.animations() ? Math.max(0, 1 - (now - sentAt) / 450f) : 0;
		Theme.rounded(g, x, y, w, 16, 2, 0x80000000);
		int border = Theme.mix(hover ? 0x33FFFFFF : 0x1FFFFFFF, Theme.withAlpha(Theme.PRIMARY, 0x99), fl);
		if (sent > 0) border = Theme.mix(border, Theme.LAVENDER, sent);
		g.outline(x, y, w, 16, border);
		if (fl > 0.02f) g.fill(x + 2, y + 15, x + 2 + Math.round((w - 4) * fl), y + 16, Theme.withAlpha(Theme.LAVENDER, Math.round(0xC0 * fl)));
		String shown = text.isEmpty() ? placeholder : text;
		// Keep the end of long text visible.
		while (!text.isEmpty() && font.width(shown) > w - 12 && shown.length() > 1) shown = shown.substring(1);
		String drawn = text.isEmpty() ? Ui.ellipsize(font, shown, w - 10) : shown;
		g.text(font, drawn, x + 5, y + 4, text.isEmpty() ? Theme.TEXT_FAINT : Theme.TEXT, false);
		if (focused) {
			// A caret that fades in and out instead of blinking hard.
			float c = Ui.animations() ? 0.5f + 0.5f * (float) Math.cos(now / 530.0 * Math.PI) : (now / 500) % 2 == 0 ? 1 : 0;
			int cx = x + 5 + (text.isEmpty() ? 0 : font.width(drawn) + 1);
			g.fill(cx, y + 3, cx + 1, y + 13, Theme.withAlpha(Theme.LAVENDER, Math.round(255 * Math.min(1, c * 1.4f))));
		}
		// The message you just sent lifts off the field and fades.
		if (which == sentFrom && sentText != null && Ui.animations()) {
			float t = (now - sentAt) / 260f;
			if (t < 1) {
				int lift = Math.round(Ui.ease(t) * 14);
				int alpha = Math.round(255 * (1 - t));
				if (alpha > 10) g.text(font, Ui.ellipsize(font, sentText, w - 10), x + 5, y + 4 - lift, Theme.withAlpha(Theme.LAVENDER, alpha), false);
			}
		}
		hits.add(new Hit(x, y, w, 16, () -> focus = which, false));
	}

	private boolean rowVisible(int ry, int top, int areaH) {
		return ry + ROW_H > top && ry < top + areaH;
	}

	private int rowButton(GuiGraphicsExtractor g, int mx, int my, int right, int y, String label, boolean clickable, Runnable action) {
		return rowButton(g, mx, my, right, y, label, clickable, false, false, action);
	}

	private int rowButton(GuiGraphicsExtractor g, int mx, int my, int right, int y, String label, boolean clickable, boolean warn, Runnable action) {
		return rowButton(g, mx, my, right, y, label, clickable, warn, false, action);
	}

	/** Accept / decline / join: these play their own sound and sparks instead of the plain click. */
	private int answerButton(GuiGraphicsExtractor g, int mx, int my, int right, int y, String label, boolean clickable, Runnable action) {
		return rowButton(g, mx, my, right, y, label, clickable, false, true, action);
	}

	/** A small row button; warn tints it red (a "Sure?" step). Returns the x to put the next button left of it. */
	private int rowButton(GuiGraphicsExtractor g, int mx, int my, int right, int y, String label, boolean clickable, boolean warn, boolean quiet, Runnable action) {
		int bw = font.width(label) + 10;
		int bx = right - bw;
		boolean hover = clickable && Ui.inside(mx, my, bx, y, bw, 14);
		if (hover) frameHover = "btn." + label + bx + "," + y;
		int bg = warn ? (hover ? 0x80B91C1C : 0x55B91C1C) : hover ? 0x33FFFFFF : 0x1AFFFFFF;
		Theme.rounded(g, bx, y, bw, 14, 2, fade(bg, ink));
		g.centeredText(font, label, bx + bw / 2, y + 3, fade(hover || warn ? Theme.TEXT : Theme.TEXT_DIM, ink));
		if (clickable) hits.add(new Hit(bx, y, bw, 14, action, quiet));
		return bx - 3;
	}

	private void button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, String label, boolean primary, Runnable action) {
		boolean hover = Ui.inside(mx, my, x, y, w, h);
		if (hover) frameHover = "button." + label;
		float hl = Ui.approach("social.btn." + label, hover, 120);
		int color = primary ? Theme.mix(Theme.PRIMARY, Theme.PRIMARY_HOVER, hl) : Theme.mix(0x1AFFFFFF, 0x33FFFFFF, hl);
		Theme.rounded(g, x, y, w, h, 2, color);
		g.centeredText(font, label, x + w / 2, y + (h - 8) / 2, primary ? Theme.TEXT : Theme.mix(Theme.TEXT_DIM, Theme.TEXT, hl));
		hits.add(new Hit(x, y, w, h, action, false));
	}

	private void tab(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String label, boolean selected, boolean alert, Runnable action) {
		boolean hover = Ui.inside(mx, my, x, y, w, 16);
		if (hover) frameHover = "tab." + label;
		float hl = Ui.approach("social.tab." + x, hover && !selected, 120);
		if (hl > 0.02f) Theme.rounded(g, x, y, w, 16, 2, Theme.withAlpha(0xFFFFFFFF, Math.round(0x1A * hl)));
		int color = selected ? Theme.TEXT : Theme.mix(Theme.TEXT_DIM, Theme.TEXT, hl);
		if (alert && !selected && Ui.animations()) {
			// Something waiting there: the label glows on and off.
			float p = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 400.0);
			color = Theme.mix(color, Theme.CYAN, p * 0.8f);
		}
		g.centeredText(font, label, x + w / 2, y + 4, color);
		hits.add(new Hit(x, y, w, 16, action, false));
	}

	/** Multiplies a color's alpha by a (0..1). */
	private static int fade(int color, float a) {
		return Theme.withAlpha(color, Math.round((color >>> 24) * Math.max(0, Math.min(1, a))));
	}

	// ---- input ----

	private void addFriend() {
		if (addText.isBlank()) return;
		SocialClient.send("friend_add", "name", addText.trim());
		markSent(addText.trim(), Field.ADD);
		addText = "";
	}

	private void markSent(String text, Field from) {
		sentText = text;
		sentFrom = from;
		sentAt = System.currentTimeMillis();
		StellarSounds.play(StellarSounds.WHOOSH, 1.6f, 0.3f);
	}

	private void submit() {
		switch (focus) {
			case ADD -> addFriend();
			case DM -> {
				if (selected != null && !dmText.isBlank()) {
					SocialClient.send("dm", "to", selected, "text", dmText.trim());
					markSent(dmText.trim(), Field.DM);
					dmText = "";
				}
			}
			case PARTY -> {
				if (SocialClient.party != null && !partyText.isBlank()) {
					SocialClient.send("party_chat", "text", partyText.trim());
					markSent(partyText.trim(), Field.PARTY);
					partyText = "";
				}
			}
			default -> {
			}
		}
	}

	private String text() {
		return switch (focus) {
			case ADD -> addText;
			case DM -> dmText;
			case PARTY -> partyText;
			default -> null;
		};
	}

	private void setText(String value) {
		switch (focus) {
			case ADD -> addText = value;
			case DM -> dmText = value;
			case PARTY -> partyText = value;
			default -> {
			}
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		String text = text();
		if (text != null && SocialClient.online()) {
			if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
				submit();
				return true;
			}
			if (event.key() == InputConstants.KEY_BACKSPACE && !text.isEmpty()) {
				setText(Ui.ctrl(event) ? "" : text.substring(0, text.length() - 1));
				return true;
			}
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		String text = text();
		if (text != null && SocialClient.online() && event.isAllowedChatCharacter()) {
			int max = focus == Field.ADD ? 16 : 256;
			if (text.length() < max) setText(text + event.codepointAsString());
			return true;
		}
		return super.charTyped(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
		clickX = event.x();
		clickY = event.y();
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit hit = hits.get(i);
			if (Ui.inside(event.x(), event.y(), hit.x(), hit.y(), hit.w(), hit.h())) {
				hit.action().run();
				if (!hit.quiet()) Ui.click();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget - scrollY * 22));
		return true;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
