package com.stellarclient.social;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.Profiles;
import com.stellarclient.gui.Starfield;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Friends, requests, direct messages and your party, in one screen. */
public class SocialScreen extends Screen {
	private static final int ROW_H = 22;

	private enum Field { NONE, ADD, DM, PARTY }

	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private final Screen parent;
	private final List<Hit> hits = new ArrayList<>();
	private boolean partyTab;
	private String selected; // friend uuid
	private Field focus = Field.ADD;
	private String addText = "";
	private String dmText = "";
	private String partyText = "";
	private String confirmRemove;
	private String confirmBlock;
	private double scroll;
	private int maxScroll;

	public SocialScreen(Screen parent) {
		super(Component.literal("Stellar Social"));
		this.parent = parent;
	}

	/** Used by the game test to open a given tab and friend. */
	public SocialScreen show(boolean party, String friendUuid) {
		partyTab = party;
		selected = friendUuid;
		focus = party ? Field.PARTY : friendUuid != null ? Field.DM : Field.ADD;
		return this;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hits.clear();
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 0.9f);

		int pw = Math.min(width - 24, 480);
		int ph = Math.min(height - 24, 300);
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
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
		tab(g, mx, my, cx + cw - tabW * 2 - 4, py + 8, tabW, friendsLabel, !partyTab, () -> switchTab(false));
		tab(g, mx, my, cx + cw - tabW, py + 8, tabW, partyLabel, partyTab, () -> switchTab(true));

		int top = py + 32;
		int bodyH = ph - 40;
		if (!SocialClient.online()) {
			drawOffline(g, cx, top, cw, bodyH);
		} else if (partyTab) {
			drawParty(g, mx, my, cx, top, cw, bodyH);
		} else {
			drawFriends(g, mx, my, cx, top, cw, bodyH);
		}

		// Replies to what we asked for ("Friend request sent", errors).
		if (SocialClient.lastReply != null && System.currentTimeMillis() - SocialClient.lastReplyAt < 3000) {
			String msg = SocialClient.lastReply;
			int tw = font.width(msg) + 16;
			int color = SocialClient.lastReplyError ? 0xE6B91C1C : Theme.withAlpha(Theme.PRIMARY, 0xE6);
			Theme.rounded(g, (width - tw) / 2, py + ph - 22, tw, 16, 2, color);
			g.centeredText(font, msg, width / 2, py + ph - 18, Theme.TEXT);
		}
		com.stellarclient.gui.ClickFx.draw(g);
	}

	private void switchTab(boolean party) {
		partyTab = party;
		scroll = 0;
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
		g.fill(x, y + 2, x + 4, y + 6, color);
		String label = s == SocialClient.Status.ONLINE && SocialClient.self != null ? Modules.STREAMER.accountName(SocialClient.self.name()) : s.label;
		g.text(font, label, x + 8, y, Theme.TEXT_DIM, false);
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

	// ---- friends tab ----

	private void drawFriends(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		int listW = Math.min(200, w / 2 - 4);
		// Add friend.
		int addW = 36;
		field(g, mx, my, x, y, listW - addW - 4, addText, "Add a friend by name…", Field.ADD);
		button(g, mx, my, x + listW - addW, y, addW, 16, "Add", true, this::addFriend);

		// Requests, pending, then friends, in one scrolling list.
		int top = y + 22;
		int areaH = h - 22 - 22;
		g.enableScissor(x - 2, top, x + listW + 2, top + areaH);
		int ry = top - (int) scroll;
		for (SocialClient.Person p : SocialClient.incoming) {
			boolean visible = rowVisible(ry, top, areaH);
			Theme.rounded(g, x, ry, listW, ROW_H, 2, Theme.withAlpha(Theme.CYAN, 0x22));
			g.text(font, Ui.ellipsize(font, p.name(), listW - 90), x + 8, ry + 3, Theme.TEXT, false);
			g.text(font, "wants to be friends", x + 8, ry + 12, Theme.TEXT_FAINT, false);
			int bx = rowButton(g, mx, my, x + listW - 4, ry + 4, "✕", visible, () -> SocialClient.send("friend_decline", "uuid", p.uuid()));
			rowButton(g, mx, my, bx, ry + 4, "Accept", visible, () -> SocialClient.send("friend_accept", "uuid", p.uuid()));
			ry += ROW_H + 3;
		}
		for (SocialClient.Person p : SocialClient.outgoing) {
			boolean visible = rowVisible(ry, top, areaH);
			Theme.rounded(g, x, ry, listW, ROW_H, 2, 0x80161624);
			g.text(font, Ui.ellipsize(font, p.name(), listW - 70), x + 8, ry + 3, Theme.TEXT_DIM, false);
			g.text(font, "request sent", x + 8, ry + 12, Theme.TEXT_FAINT, false);
			rowButton(g, mx, my, x + listW - 4, ry + 4, "Cancel", visible, () -> SocialClient.send("friend_cancel", "uuid", p.uuid()));
			ry += ROW_H + 3;
		}
		if (SocialClient.friends.isEmpty() && SocialClient.incoming.isEmpty() && SocialClient.outgoing.isEmpty()) {
			g.text(font, "No friends yet.", x + 4, ry + 4, Theme.TEXT_FAINT, false);
			g.text(font, "Type a name above to add one.", x + 4, ry + 16, Theme.TEXT_FAINT, false);
		}
		for (SocialClient.Friend f : SocialClient.friends) {
			boolean visible = rowVisible(ry, top, areaH);
			boolean isSel = f.uuid().equals(selected);
			boolean hover = visible && my >= top && my < top + areaH && Ui.inside(mx, my, x, ry, listW, ROW_H);
			Theme.rounded(g, x, ry, listW, ROW_H, 2, isSel ? Theme.withAlpha(Theme.PRIMARY, 0x40) : hover ? 0xF0202034 : 0xE0161624);
			g.fill(x + 6, ry + 8, x + 10, ry + 12, !f.online() ? 0xFF3F3F46 : "busy".equals(f.status()) ? Theme.BAD : Theme.GOOD);
			g.text(font, Ui.ellipsize(font, (f.favorite() ? "★ " : "") + f.name(), listW - 20), x + 15, ry + 3, f.online() ? Theme.TEXT : Theme.TEXT_DIM, false);
			String sub = !f.online() ? "Offline" : "busy".equals(f.status()) ? "Do not disturb" : f.server() != null ? f.server() : "Online";
			g.text(font, Ui.ellipsize(font, sub, listW - 20), x + 15, ry + 12, f.server() != null ? Theme.LAVENDER : Theme.TEXT_FAINT, false);
			if (visible) {
				int clipTop = Math.max(ry, top);
				hits.add(new Hit(x, clipTop, listW, Math.min(ry + ROW_H, top + areaH) - clipTop, () -> {
					selected = f.uuid();
					focus = Field.DM;
					confirmRemove = null;
				}));
			}
			ry += ROW_H + 3;
		}
		g.disableScissor();
		maxScroll = Math.max(0, ry + (int) scroll - top - areaH);
		scroll = Math.max(0, Math.min(maxScroll, scroll));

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
		g.text(font, f.name(), dx + 8, y + 7, Theme.TEXT, true);
		int starX = dx + 8 + font.width(f.name()) + 5;
		boolean starHover = Ui.inside(mx, my, starX - 2, y + 5, 12, 12);
		g.text(font, f.favorite() ? "★" : "☆", starX, y + 7, f.favorite() ? 0xFFFACC15 : starHover ? Theme.TEXT : Theme.TEXT_FAINT, false);
		hits.add(new Hit(starX - 2, y + 5, 12, 12, () -> SocialClient.send("friend_favorite", "uuid", f.uuid(), "on", !f.favorite())));
		String where = !f.online() ? "Offline" : f.server() != null ? "Playing on " + f.server() : "Online in the launcher";
		g.text(font, Ui.ellipsize(font, where, dw - 16), dx + 8, y + 19, f.online() ? Theme.LAVENDER : Theme.TEXT_FAINT, false);

		int bx = dx + dw - 6;
		boolean blockSure = f.uuid().equals(confirmBlock);
		bx = rowButton(g, mx, my, bx, y + 6, blockSure ? "Block?" : "Block", true, () -> {
			if (f.uuid().equals(confirmBlock)) {
				SocialClient.send("block", "uuid", f.uuid());
				selected = null;
				confirmBlock = null;
			} else {
				confirmBlock = f.uuid();
			}
		});
		boolean sure = f.uuid().equals(confirmRemove);
		bx = rowButton(g, mx, my, bx, y + 6, sure ? "Sure?" : "Remove", true, () -> {
			if (f.uuid().equals(confirmRemove)) {
				SocialClient.send("friend_remove", "uuid", f.uuid());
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

		drawChat(g, mx, my, dx + 6, y + 32, dw - 12, h - 4 - 32 - 6, SocialClient.dms(f.uuid()),
			f.online() ? "No messages yet. Say hi!" : f.name() + " is offline.");
		field(g, mx, my, dx + 6, y + h - 4 - 22, dw - 12, dmText, f.online() ? "Message " + f.name() + "…" : "Can't message offline friends", Field.DM);
	}

	// ---- party tab ----

	private void drawParty(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		int listW = Math.min(200, w / 2 - 4);
		SocialClient.Party party = SocialClient.party;
		int ry = y;
		if (party == null) {
			g.text(font, "You're not in a party.", x + 2, ry + 2, Theme.TEXT, false);
			g.text(font, "Invite a friend to start one.", x + 2, ry + 13, Theme.TEXT_FAINT, false);
			ry += 28;
			for (SocialClient.Invite inv : SocialClient.partyInvites) {
				Theme.rounded(g, x, ry, listW, ROW_H, 2, Theme.withAlpha(Theme.LAVENDER, 0x22));
				g.text(font, Ui.ellipsize(font, inv.from().name() + "'s party", listW - 90), x + 8, ry + 3, Theme.TEXT, false);
				g.text(font, inv.size() + (inv.size() == 1 ? " player" : " players"), x + 8, ry + 12, Theme.TEXT_FAINT, false);
				int bx = rowButton(g, mx, my, x + listW - 4, ry + 4, "✕", true, () -> SocialClient.send("party_decline", "id", inv.id()));
				rowButton(g, mx, my, bx, ry + 4, "Join", true, () -> SocialClient.send("party_accept", "id", inv.id()));
				ry += ROW_H + 3;
			}
		} else {
			boolean leader = SocialClient.isLeader();
			g.text(font, "Members " + party.members().size() + "/8", x + 2, ry + 2, Theme.TEXT_DIM, false);
			ry += 13;
			for (SocialClient.PartyMember m : party.members()) {
				boolean isLeader = m.uuid().equals(party.leader());
				boolean me = SocialClient.self != null && m.uuid().equals(SocialClient.self.uuid());
				Theme.rounded(g, x, ry, listW, ROW_H, 2, 0xE0161624);
				g.fill(x + 6, ry + 8, x + 10, ry + 12, m.online() ? Theme.GOOD : 0xFF3F3F46);
				g.text(font, (isLeader ? "♛ " : "") + Ui.ellipsize(font, m.name() + (me ? " (you)" : ""), listW - 90), x + 15, ry + 3,
					isLeader ? Theme.WARN : Theme.TEXT, false);
				g.text(font, Ui.ellipsize(font, m.server() != null ? m.server() : "Online", listW - 90), x + 15, ry + 12, Theme.TEXT_FAINT, false);
				if (leader && !me) {
					int bx = rowButton(g, mx, my, x + listW - 4, ry + 4, "Kick", true, () -> SocialClient.send("party_kick", "uuid", m.uuid()));
					rowButton(g, mx, my, bx, ry + 4, "Lead", true, () -> SocialClient.send("party_promote", "uuid", m.uuid()));
				}
				ry += ROW_H + 3;
			}
			for (SocialClient.Person p : party.invites()) {
				Theme.rounded(g, x, ry, listW, ROW_H, 2, 0x80161624);
				g.text(font, Ui.ellipsize(font, p.name(), listW - 70), x + 15, ry + 3, Theme.TEXT_DIM, false);
				g.text(font, "invited", x + 15, ry + 12, Theme.TEXT_FAINT, false);
				if (leader) rowButton(g, mx, my, x + listW - 4, ry + 4, "Cancel", true, () -> SocialClient.send("party_kick", "uuid", p.uuid()));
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
				g.text(font, Ui.ellipsize(font, f.name(), listW - 60), x + 6, ry + 4, Theme.TEXT, false);
				rowButton(g, mx, my, x + listW - 4, ry, "Invite", true, () -> SocialClient.send("party_invite", "uuid", f.uuid()));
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
		drawChat(g, mx, my, dx + 6, y + 32, dw - 12, h - 4 - 32 - 6, SocialClient.PARTY_CHAT,
			party == null ? "Join or start a party to chat." : "No messages yet.");
		field(g, mx, my, dx + 6, y + h - 4 - 22, dw - 12, partyText, party == null ? "Not in a party" : "Message your party…", Field.PARTY);
	}

	// ---- widgets ----

	private void drawChat(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, Deque<SocialClient.ChatLine> log, String empty) {
		int bottom = y + h - 22;
		if (log.isEmpty()) {
			g.centeredText(font, empty, x + w / 2, y + (bottom - y) / 2 - 4, Theme.TEXT_FAINT);
			return;
		}
		g.enableScissor(x, y, x + w, bottom);
		int ly = bottom - 2;
		var it = log.descendingIterator();
		while (it.hasNext() && ly > y) {
			SocialClient.ChatLine line = it.next();
			List<String> wrapped = wrap(font, line.text(), w - 8);
			int blockH = 10 + wrapped.size() * 10;
			ly -= blockH;
			g.text(font, line.from(), x + 4, ly, line.mine() ? Theme.LAVENDER : Theme.CYAN, false);
			for (int i = 0; i < wrapped.size(); i++) g.text(font, wrapped.get(i), x + 4, ly + 10 + i * 10, Theme.TEXT, false);
			ly -= 4;
		}
		g.disableScissor();
	}

	private static List<String> wrap(Font font, String text, int width) {
		List<String> out = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			String next = line.isEmpty() ? word : line + " " + word;
			if (font.width(next) > width && !line.isEmpty()) {
				out.add(line.toString());
				line = new StringBuilder(word);
			} else {
				line = new StringBuilder(next);
			}
		}
		if (!line.isEmpty()) out.add(line.toString());
		return out;
	}

	private void field(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String text, String placeholder, Field which) {
		boolean focused = focus == which;
		Theme.rounded(g, x, y, w, 16, 2, 0x80000000);
		g.outline(x, y, w, 16, focused ? Theme.withAlpha(Theme.PRIMARY, 0x99) : 0x1FFFFFFF);
		boolean caret = focused && (System.currentTimeMillis() / 500) % 2 == 0;
		String shown = text.isEmpty() ? placeholder : text + (caret ? "_" : "");
		// Keep the end of long text visible.
		while (!text.isEmpty() && font.width(shown) > w - 10 && shown.length() > 1) shown = shown.substring(1);
		g.text(font, text.isEmpty() ? Ui.ellipsize(font, shown, w - 10) : shown, x + 5, y + 4, text.isEmpty() ? Theme.TEXT_FAINT : Theme.TEXT, false);
		hits.add(new Hit(x, y, w, 16, () -> focus = which));
	}

	private boolean rowVisible(int ry, int top, int areaH) {
		return ry + ROW_H > top && ry < top + areaH;
	}

	private int rowButton(GuiGraphicsExtractor g, int mx, int my, int right, int y, String label, boolean clickable, Runnable action) {
		int bw = font.width(label) + 10;
		int bx = right - bw;
		boolean hover = clickable && Ui.inside(mx, my, bx, y, bw, 14);
		Theme.rounded(g, bx, y, bw, 14, 2, hover ? 0x33FFFFFF : 0x1AFFFFFF);
		g.centeredText(font, label, bx + bw / 2, y + 3, hover ? Theme.TEXT : Theme.TEXT_DIM);
		if (clickable) hits.add(new Hit(bx, y, bw, 14, action));
		return bx - 3;
	}

	private void button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, String label, boolean primary, Runnable action) {
		boolean hover = Ui.inside(mx, my, x, y, w, h);
		int color = primary ? (hover ? Theme.PRIMARY_HOVER : Theme.PRIMARY) : (hover ? 0x33FFFFFF : 0x1AFFFFFF);
		Theme.rounded(g, x, y, w, h, 2, color);
		g.centeredText(font, label, x + w / 2, y + (h - 8) / 2, primary || hover ? Theme.TEXT : Theme.TEXT_DIM);
		hits.add(new Hit(x, y, w, h, action));
	}

	private void tab(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String label, boolean selected, Runnable action) {
		boolean hover = Ui.inside(mx, my, x, y, w, 16);
		Theme.rounded(g, x, y, w, 16, 2, selected ? Theme.withAlpha(Theme.PRIMARY, 0x55) : hover ? 0x1AFFFFFF : 0);
		g.centeredText(font, label, x + w / 2, y + 4, selected ? Theme.TEXT : Theme.TEXT_DIM);
		hits.add(new Hit(x, y, w, 16, action));
	}

	// ---- input ----

	private void addFriend() {
		if (addText.isBlank()) return;
		SocialClient.send("friend_add", "name", addText.trim());
		addText = "";
	}

	private void submit() {
		switch (focus) {
			case ADD -> addFriend();
			case DM -> {
				if (selected != null && !dmText.isBlank()) {
					SocialClient.send("dm", "to", selected, "text", dmText.trim());
					dmText = "";
				}
			}
			case PARTY -> {
				if (SocialClient.party != null && !partyText.isBlank()) {
					SocialClient.send("party_chat", "text", partyText.trim());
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
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit hit = hits.get(i);
			if (Ui.inside(event.x(), event.y(), hit.x(), hit.y(), hit.w(), hit.h())) {
				hit.action().run();
				Ui.click();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		scroll = Math.max(0, Math.min(maxScroll, scroll - scrollY * 18));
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
