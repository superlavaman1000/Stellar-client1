package com.stellarclient.social;

import com.stellarclient.config.Profiles;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.social.ui.ChatLog;
import com.stellarclient.social.ui.Presence;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Ease;
import com.stellarclient.ui.anim.Tween;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.ScrollPanel;
import com.stellarclient.ui.core.Stack;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.FilterTabs;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Modal;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.TextField;
import com.stellarclient.ui.widgets.Toast;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Friends, requests, direct messages and your party, Feather style: a list of roomy cards on the left
 * (requests first, then friends with presence dots), the conversation on the right, an add-friend field on
 * top. Rows rise in one after another; accepting a request flashes it green and folds it away; a new
 * message rises into the chat with the notify sound. When Stellar Social can't be reached the whole body
 * becomes a calm offline card.
 */
public class SocialScreen extends UiScreen {
	private static final String FRIENDS = "Friends";
	private static final String PARTY = "Party";
	private static final float ROW_H = 30;
	private static final long FOLD_MS = 560;

	private final Screen parent;
	private boolean partyTab;
	private String selected;
	private long seenReplyAt = SocialClient.lastReplyAt;
	private String signature = "";
	private final Set<String> shownKeys = new HashSet<>();
	private boolean firstBuild = true;
	/** Requests you just answered, kept on screen while they fold away. */
	private final Map<String, Row> dismissing = new LinkedHashMap<>();
	private final Map<String, Boolean> wasOnline = new HashMap<>();
	private final Map<String, Long> cameOnline = new HashMap<>();

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("FRIENDS", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final StatusChip status = root.tree.add(new StatusChip());
	private final FilterTabs tabs = root.tree.add(new FilterTabs(List.of(FRIENDS, PARTY), () -> partyTab ? PARTY : FRIENDS, t -> switchTab(t.equals(PARTY)))
		.icon(FRIENDS, Icons.FRIENDS).icon(PARTY, "sword"));
	private final Badge requestsBadge = root.tree.add(new Badge(() -> SocialClient.online() ? SocialClient.incoming.size() : 0));
	private final Badge partyBadge = root.tree.add(new Badge(() -> SocialClient.online() && SocialClient.party == null ? SocialClient.partyInvites.size() : 0));
	private final Node divider = root.tree.add(new Divider());

	// Left column.
	private final TextField addField = root.tree.add(new TextField("Add a friend by name").icon(Icons.FRIEND_ADD).maxLength(16));
	private final Button addButton = root.tree.add(Button.secondary("Add", this::addFriend));
	private final ScrollPanel list = root.tree.add(new ScrollPanel());
	private final Stack rows = list.add(new Stack(5));
	private final TextBlock footer = root.tree.add(new TextBlock("", TextRole.CAPTION, Tokens.TEXT_FAINT));
	private final Button warp = root.tree.add(Button.secondary("Warp here", () -> {
		String here = Profiles.currentKey(minecraft);
		if (here != null) SocialClient.send("party_warp", "server", here);
	}).icon("arrow-up-right"));
	private final Button leave = root.tree.add(Button.danger("Leave party", () -> Modal.confirmDanger(root, "Leave the party?",
		"You can rejoin if someone invites you again.", "Leave", () -> SocialClient.send("party_leave"))));

	// Right pane.
	private final Panel pane = root.tree.add(new Panel(Panel.Style.CARD));
	private final PaneHeader paneHeader = root.tree.add(new PaneHeader());
	private final IconButton star = root.tree.add(new IconButton(Icons.STAR, this::toggleFavourite)
		.style(IconButton.Style.GHOST).toggleIcon(Icons.STAR, 0xFFFACC15, () -> current() != null && current().favorite()).tooltip("Favourite"));
	private final Button join = root.tree.add(Button.primary("Join", () -> {
		SocialClient.Friend f = current();
		if (f != null && f.server() != null) SocialCommands.join(minecraft, f.server());
	}).icon("arrow-up-right"));
	private final IconButton invite = root.tree.add(new IconButton(Icons.FRIEND_ADD, () -> {
		SocialClient.Friend f = current();
		if (f != null) SocialClient.send("party_invite", "uuid", f.uuid());
	}).style(IconButton.Style.GHOST).tooltip("Invite to your party"));
	private final IconButton ask = root.tree.add(new IconButton("hand", () -> {
		SocialClient.Friend f = current();
		if (f != null) SocialClient.send("join_request", "to", f.uuid());
	}).style(IconButton.Style.GHOST).tooltip("Ask to join them"));
	private final IconButton remove = root.tree.add(new IconButton("heart-break", this::confirmRemove).style(IconButton.Style.GHOST).tooltip("Remove friend"));
	private final IconButton block = root.tree.add(new IconButton("eye-slash", this::confirmBlock).style(IconButton.Style.GHOST).tooltip("Block"));
	private final Node paneRule = root.tree.add(new Divider());
	private final ChatLog dmLog = root.tree.add(new ChatLog(this::dmLines, () -> {
		SocialClient.Friend f = current();
		return f == null ? "" : f.online() ? "No messages yet. Say hi!" : f.name() + " is offline.";
	}));
	private final ChatLog partyLog = root.tree.add(new ChatLog(() -> SocialClient.PARTY_CHAT,
		() -> SocialClient.party == null ? "Join or start a party to chat." : "No messages yet."));
	private final TextField message = root.tree.add(new TextField("Message").maxLength(256));
	private final IconButton send = root.tree.add(new IconButton("arrow-up-right", this::sendMessage).tooltip("Send"));
	private final NoSelection noSelection = root.tree.add(new NoSelection());

	// Offline.
	private final Offline offline = root.tree.add(new Offline());
	private final Button retry = root.tree.add(Button.secondary("Try again", () -> {
		SocialClient.stop();
		SocialClient.start();
	}).icon(Icons.RESET));

	public SocialScreen(Screen parent) {
		super(Component.literal("Stellar Social"));
		this.parent = parent;
		SocialClient.friends.forEach(f -> wasOnline.put(f.uuid(), f.online()));
		addField.onEnter(this::addFriend);
		message.onEnter(this::sendMessage);
		list.edgeFade = Tokens.PANEL;
	}

	/** Used by the game test to open a given tab and friend. */
	public SocialScreen show(boolean party, String friendUuid) {
		partyTab = party;
		selected = friendUuid;
		signature = "";
		return this;
	}

	/** Accepts or declines a request exactly as its buttons do; used by the game test. */
	public void answerForTest(String uuid, boolean accept) {
		SocialClient.incoming.stream().filter(p -> p.uuid().equals(uuid)).findFirst().ifPresent(p -> answer(p, accept));
	}

	@Override
	protected void onOpened() {
		focusField();
	}

	private void focusField() {
		if (!SocialClient.online()) return;
		if (partyTab) root.focus(SocialClient.party != null ? message : null);
		else if (selected != null) root.focus(current() != null && current().online() ? message : null);
		else root.focus(addField);
	}

	private SocialClient.Friend current() {
		return selected == null ? null : SocialClient.friend(selected);
	}

	private Collection<SocialClient.ChatLine> dmLines() {
		return selected == null ? List.of() : SocialClient.dms(selected);
	}

	private void switchTab(boolean party) {
		if (partyTab == party) return;
		partyTab = party;
		signature = "";
		shownKeys.clear();
		firstBuild = true;
		list.scrollTo(0, true);
		focusField();
	}

	// ------------------------------------------------------------------ actions

	private void addFriend() {
		String name = addField.value().trim();
		if (name.isEmpty()) return;
		SocialClient.send("friend_add", "name", name);
		addField.setValue("");
		Sfx.click();
	}

	private void sendMessage() {
		String text = message.value().trim();
		if (text.isEmpty()) return;
		if (partyTab) {
			if (SocialClient.party == null) return;
			SocialClient.send("party_chat", "text", text);
		} else {
			SocialClient.Friend f = current();
			if (f == null || !f.online()) return;
			SocialClient.send("dm", "to", f.uuid(), "text", text);
		}
		message.setValue("");
		Sfx.click();
	}

	private void toggleFavourite() {
		SocialClient.Friend f = current();
		if (f == null) return;
		SocialClient.send("friend_favorite", "uuid", f.uuid(), "on", !f.favorite());
		Sfx.toggle(!f.favorite());
	}

	private void confirmRemove() {
		SocialClient.Friend f = current();
		if (f == null) return;
		Modal.confirmDanger(root, "Remove " + f.name() + "?", "You'll stop seeing each other online. You can add them again later.", "Remove", () -> {
			SocialClient.send("friend_remove", "uuid", f.uuid());
			selected = null;
			signature = "";
		});
	}

	private void confirmBlock() {
		SocialClient.Friend f = current();
		if (f == null) return;
		Modal.confirmDanger(root, "Block " + f.name() + "?", "They're removed from your friends and can't message you or send requests.", "Block", () -> {
			SocialClient.send("block", "uuid", f.uuid());
			selected = null;
			signature = "";
		});
	}

	private void answer(SocialClient.Person p, boolean accept) {
		SocialClient.send(accept ? "friend_accept" : "friend_decline", "uuid", p.uuid());
		Row row = null;
		for (Node n : rows.children()) if (n instanceof Row r && r.key.equals("in." + p.uuid())) row = r;
		if (row == null) row = requestRow(p);
		row.dismiss(accept);
		dismissing.put(p.uuid(), row);
		if (accept) Sfx.success();
		else Sfx.toggle(false);
		signature = "";
	}

	private void select(String uuid) {
		if (!uuid.equals(selected)) Sfx.click();
		selected = uuid;
		SocialClient.Friend f = SocialClient.friend(uuid);
		root.focus(f != null && f.online() ? message : null);
	}

	// ------------------------------------------------------------------ list building

	/** A string that changes whenever what the left list shows changes. */
	private String currentSignature() {
		StringBuilder s = new StringBuilder(partyTab ? "P|" : "F|");
		dismissing.values().removeIf(Row::folded);
		dismissing.keySet().forEach(k -> s.append("d").append(k).append(','));
		if (partyTab) {
			SocialClient.Party party = SocialClient.party;
			if (party != null) {
				s.append(party.leader()).append('|');
				party.members().forEach(m -> s.append(m.uuid()).append(m.online()).append(m.server()).append(','));
				party.invites().forEach(p -> s.append('i').append(p.uuid()).append(','));
			}
			SocialClient.partyInvites.forEach(i -> s.append('v').append(i.id()).append(','));
			if (party == null || SocialClient.isLeader()) SocialClient.friends.forEach(f -> s.append('c').append(f.uuid()).append(f.online()).append(f.server()).append(f.status()).append(','));
		} else {
			SocialClient.incoming.forEach(p -> s.append('r').append(p.uuid()).append(','));
			SocialClient.outgoing.forEach(p -> s.append('o').append(p.uuid()).append(','));
			SocialClient.friends.forEach(f -> s.append(f.uuid()).append(f.online()).append(f.server()).append(f.status()).append(f.favorite()).append(','));
		}
		return s.toString();
	}

	private void rebuildIfChanged() {
		long now = System.currentTimeMillis();
		for (SocialClient.Friend f : SocialClient.friends) {
			Boolean before = wasOnline.put(f.uuid(), f.online());
			if (before != null && !before && f.online()) cameOnline.put(f.uuid(), now);
		}
		String sig = currentSignature();
		if (sig.equals(signature)) return;
		signature = sig;
		rows.clearChildren();
		List<Node> out = new ArrayList<>();
		if (partyTab) buildParty(out);
		else buildFriends(out);
		int i = 0;
		Set<String> keys = new HashSet<>();
		for (Node n : out) {
			rows.add(n);
			String key = n instanceof Row r ? r.key : n instanceof Section sec ? "s." + sec.text : null;
			if (key != null) {
				keys.add(key);
				if (!shownKeys.contains(key)) {
					// Rows there when the list first shows come in one after another; later arrivals rise in and glint.
					n.enter(firstBuild ? Math.min(i * Tokens.STAGGER_MS, Tokens.STAGGER_MAX_MS) : 0);
					if (!firstBuild && n instanceof Row r) r.glint = now;
				}
			}
			i++;
		}
		shownKeys.clear();
		shownKeys.addAll(keys);
		firstBuild = false;
	}

	private Row requestRow(SocialClient.Person p) {
		Row r = new Row("in." + p.uuid(), p.name(), p.uuid(), () -> null, () -> p.name(), () -> "Wants to be friends", () -> Tokens.TEXT_LABEL);
		r.highlight = true;
		r.action(new IconButton(Icons.CLOSE, () -> answer(p, false)).style(IconButton.Style.GHOST).tooltip("Decline"));
		r.action(new IconButton(Icons.CHECK, () -> answer(p, true)).color(Tokens.SUCCESS).tooltip("Accept"));
		return r;
	}

	private void buildFriends(List<Node> out) {
		List<Row> requests = new ArrayList<>(dismissing.values());
		for (SocialClient.Person p : SocialClient.incoming) if (!dismissing.containsKey(p.uuid())) requests.add(requestRow(p));
		if (!requests.isEmpty()) {
			out.add(new Section("REQUESTS", requests.size() - dismissing.size()));
			out.addAll(requests);
		}
		if (!SocialClient.outgoing.isEmpty()) {
			out.add(new Section("SENT", SocialClient.outgoing.size()));
			for (SocialClient.Person p : SocialClient.outgoing) {
				Row r = new Row("out." + p.uuid(), p.name(), p.uuid(), () -> null, () -> p.name(), () -> "Request sent", () -> Tokens.TEXT_FAINT);
				r.dim = true;
				r.action(Button.ghost("Cancel", () -> {
					SocialClient.send("friend_cancel", "uuid", p.uuid());
					Sfx.toggle(false);
				}));
				out.add(r);
			}
		}
		out.add(new Section("FRIENDS", SocialClient.friends.size()));
		if (SocialClient.friends.isEmpty()) {
			out.add(new Hint("No friends yet. Type a name above to add one."));
		}
		List<SocialClient.Friend> sorted = new ArrayList<>(SocialClient.friends);
		sorted.sort((a, b) -> {
			if (a.online() != b.online()) return a.online() ? -1 : 1;
			if (a.favorite() != b.favorite()) return a.favorite() ? -1 : 1;
			return a.name().compareToIgnoreCase(b.name());
		});
		for (SocialClient.Friend f : sorted) {
			String uuid = f.uuid();
			Row r = new Row("f." + uuid, f.name(), uuid, () -> kindOf(SocialClient.friend(uuid)),
				() -> {
					SocialClient.Friend now = SocialClient.friend(uuid);
					return now == null ? f.name() : now.name();
				},
				() -> whereShort(SocialClient.friend(uuid)),
				() -> {
					SocialClient.Friend now = SocialClient.friend(uuid);
					return now != null && now.online() && now.server() != null ? Theme.mix(Tokens.accent2(), Tokens.TEXT_BODY, 0.25f) : Tokens.TEXT_LABEL;
				});
			r.favourite = f::favorite;
			r.onClick = () -> select(uuid);
			r.selected = () -> uuid.equals(selected);
			out.add(r);
		}
	}

	private void buildParty(List<Node> out) {
		SocialClient.Party party = SocialClient.party;
		if (party == null) {
			if (!SocialClient.partyInvites.isEmpty()) {
				out.add(new Section("INVITES", SocialClient.partyInvites.size()));
				for (SocialClient.Invite inv : SocialClient.partyInvites) {
					Row r = new Row("pi." + inv.id(), inv.from().name(), inv.from().uuid(), () -> null,
						() -> inv.from().name() + "'s party", () -> inv.size() + (inv.size() == 1 ? " player" : " players"), () -> Tokens.TEXT_LABEL);
					r.highlight = true;
					r.action(new IconButton(Icons.CLOSE, () -> {
						SocialClient.send("party_decline", "id", inv.id());
						Sfx.toggle(false);
					}).style(IconButton.Style.GHOST).tooltip("Decline"));
					r.action(new IconButton(Icons.CHECK, () -> {
						SocialClient.send("party_accept", "id", inv.id());
						Sfx.success();
					}).color(Tokens.SUCCESS).tooltip("Join the party"));
					out.add(r);
				}
			}
			out.add(new Hint("You're not in a party. Invite a friend to start one."));
		} else {
			boolean leader = SocialClient.isLeader();
			out.add(new Section("MEMBERS", -1, party.members().size() + "/8"));
			for (SocialClient.PartyMember m : party.members()) {
				boolean isLeader = m.uuid().equals(party.leader());
				boolean me = SocialClient.self != null && m.uuid().equals(SocialClient.self.uuid());
				Presence.Kind kind = !m.online() ? Presence.Kind.OFFLINE : m.server() != null ? Presence.Kind.IN_GAME : Presence.Kind.ONLINE;
				Row r = new Row("m." + m.uuid(), m.name(), m.uuid(), () -> kind, () -> m.name() + (me ? " (you)" : ""),
					() -> m.server() != null ? m.server() : m.online() ? "Online" : "Offline", () -> Tokens.TEXT_LABEL);
				r.chip = isLeader ? "LEADER" : null;
				if (leader && !me) {
					r.action(Button.ghost("Kick", () -> SocialClient.send("party_kick", "uuid", m.uuid())));
					r.action(Button.ghost("Lead", () -> SocialClient.send("party_promote", "uuid", m.uuid())).tooltip("Make party leader"));
				}
				out.add(r);
			}
			for (SocialClient.Person p : party.invites()) {
				Row r = new Row("inv." + p.uuid(), p.name(), p.uuid(), () -> null, () -> p.name(), () -> "Invited", () -> Tokens.TEXT_FAINT);
				r.dim = true;
				if (leader) r.action(Button.ghost("Cancel", () -> SocialClient.send("party_kick", "uuid", p.uuid())));
				out.add(r);
			}
		}
		if (party == null || SocialClient.isLeader()) {
			List<SocialClient.Friend> can = new ArrayList<>();
			for (SocialClient.Friend f : SocialClient.friends) {
				if (!f.online()) continue;
				if (party != null && (party.members().stream().anyMatch(m -> m.uuid().equals(f.uuid()))
					|| party.invites().stream().anyMatch(p -> p.uuid().equals(f.uuid())))) continue;
				can.add(f);
			}
			out.add(new Section("INVITE FRIENDS", can.size()));
			if (can.isEmpty()) out.add(new Hint("No friends online right now."));
			for (SocialClient.Friend f : can) {
				Row r = new Row("can." + f.uuid(), f.name(), f.uuid(), () -> kindOf(f), f::name, () -> whereShort(f), () -> Tokens.TEXT_LABEL);
				r.action(Button.ghost("Invite", () -> {
					SocialClient.send("party_invite", "uuid", f.uuid());
					Sfx.click();
				}).icon("user-plus"));
				out.add(r);
			}
		}
	}

	static Presence.Kind kindOf(SocialClient.Friend f) {
		if (f == null || !f.online()) return Presence.Kind.OFFLINE;
		if ("busy".equals(f.status())) return Presence.Kind.BUSY;
		return f.server() != null ? Presence.Kind.IN_GAME : Presence.Kind.ONLINE;
	}

	private static String whereShort(SocialClient.Friend f) {
		if (f == null || !f.online()) return "Offline";
		if ("busy".equals(f.status())) return "Do not disturb";
		return f.server() != null ? f.server() : "Online";
	}

	private static String whereLong(SocialClient.Friend f) {
		if (!f.online()) return "Offline";
		if ("busy".equals(f.status())) return "Do not disturb";
		return f.server() != null ? "Playing on " + f.server() : "Online in the launcher";
	}

	private static float phase(String uuid) {
		return (uuid.hashCode() & 0xFF) / 255f;
	}

	// ------------------------------------------------------------------ frame

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		// Replies to what we asked for ("Friend request sent", errors) come up as toasts.
		if (SocialClient.lastReply != null && SocialClient.lastReplyAt != seenReplyAt) {
			seenReplyAt = SocialClient.lastReplyAt;
			root.toast(SocialClient.lastReplyError ? Toast.error("Stellar Social", SocialClient.lastReply) : Toast.info("Stellar Social", SocialClient.lastReply));
		}
		boolean online = SocialClient.online();
		if (online) rebuildIfChanged();
		updateVisibility(online);
		if (width > 0) layout(width, height);
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	private void updateVisibility(boolean online) {
		SocialClient.Friend f = online && !partyTab ? current() : null;
		if (online && !partyTab && selected != null && f == null && !SocialClient.friends.isEmpty()) selected = null;
		title.setText(partyTab ? "PARTY" : "FRIENDS");
		for (Node n : List.of(addField, addButton, list, footer, pane, paneHeader, paneRule, message, send)) n.visible = online;
		addField.visible = addButton.visible = online && !partyTab;
		boolean inParty = SocialClient.party != null;
		warp.visible = online && partyTab && inParty && canWarp();
		leave.visible = online && partyTab && inParty;
		offline.visible = retry.visible = !online;
		retry.visible = !online && (SocialClient.status() == SocialClient.Status.OFFLINE || SocialClient.status() == SocialClient.Status.AUTH_FAILED);
		boolean chatOn = online && (partyTab || f != null);
		noSelection.visible = online && !partyTab && f == null;
		paneHeader.visible = paneRule.visible = chatOn;
		message.visible = send.visible = chatOn;
		dmLog.visible = online && !partyTab && f != null;
		partyLog.visible = online && partyTab;
		star.visible = remove.visible = block.visible = f != null;
		boolean inParty2 = f != null && SocialClient.party != null && SocialClient.party.members().stream().anyMatch(m -> m.uuid().equals(f.uuid()));
		invite.visible = f != null && f.online() && !inParty2 && (SocialClient.party == null || SocialClient.isLeader());
		ask.visible = f != null && f.online() && f.server() == null && !"busy".equals(f.status());
		join.visible = f != null && f.online() && f.server() != null && !f.server().equalsIgnoreCase("Singleplayer")
			&& !f.server().equals(Profiles.currentKey(minecraft));
		boolean canSend = partyTab ? inParty : f != null && f.online();
		message.enabled = send.enabled = canSend;
		if (!canSend && root.focused() == message) root.focus(null);
		message.setPlaceholder(partyTab ? (inParty ? "Message your party" : "Not in a party")
			: f == null ? "Message" : f.online() ? "Message " + f.name() : "Can't message offline friends");
		long onlineCount = SocialClient.friends.stream().filter(SocialClient.Friend::online).count();
		footer.setText(partyTab ? (inParty ? "Party chat also works in game with /spc <message>" : "Party invites show up here and in chat")
			: onlineCount + " of " + SocialClient.friends.size() + " friends online");
	}

	private boolean canWarp() {
		String here = Profiles.currentKey(minecraft);
		return SocialClient.isLeader() && here != null && !here.equals(Profiles.SINGLEPLAYER);
	}

	@Override
	protected void layout(int w, int h) {
		float pw = Math.min(w - 20, 620);
		float ph = Math.min(h - 16, 350);
		panel.bounds(Math.round((w - pw) / 2f), Math.round((h - ph) / 2f), pw, ph);
		float pad = Tokens.PAD_PANEL;
		float px = panel.x + pad;
		float inner = pw - pad * 2;
		float hy = panel.y + 9;
		back.bounds(px, hy, Tokens.H_CONTROL, Tokens.H_CONTROL);
		title.bounds(back.right() + 8, hy + (Tokens.H_CONTROL - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		status.bounds(title.right() + 10, hy + (Tokens.H_CONTROL - 12) / 2f, status.prefWidth(), 12);
		float tw = tabs.prefWidth();
		tabs.bounds(panel.right() - pad - tw, hy, tw, Tokens.H_CONTROL);
		var pills = tabs.pills();
		requestsBadge.bounds(pills.get(0).right() - 5, pills.get(0).y - 3, 10, 10);
		partyBadge.bounds(pills.get(1).right() - 5, pills.get(1).y - 3, 10, 10);
		divider.bounds(panel.x, hy + Tokens.H_CONTROL + 8, pw, 1);

		float top = divider.y + 10;
		float bottom = panel.bottom() - pad;
		offline.bounds(px, top, inner, bottom - top - 30);
		float rw = retry.prefWidth();
		retry.bounds(px + (inner - rw) / 2f, offline.bottom() - 14, rw, Tokens.H_CONTROL);

		// Left column.
		float lw = Math.max(150, Math.min(230, Math.round(inner * 0.40f)));
		float y = top;
		if (addField.visible) {
			float bw = Math.max(40, addButton.prefWidth());
			addButton.bounds(px + lw - bw, y, bw, Tokens.H_CONTROL);
			addField.bounds(px, y, lw - bw - 4, Tokens.H_CONTROL);
			y += Tokens.H_CONTROL + 8;
		}
		float listBottom = bottom - TextRole.CAPTION.lineHeight() - 6;
		if (leave.visible) {
			float by = bottom - Tokens.H_CONTROL;
			if (warp.visible) {
				float half = (lw - 4) / 2f;
				warp.bounds(px, by, half, Tokens.H_CONTROL);
				leave.bounds(px + half + 4, by, lw - half - 4, Tokens.H_CONTROL);
			} else {
				leave.bounds(px, by, lw, Tokens.H_CONTROL);
			}
			footer.bounds(px, by - 6 - TextRole.CAPTION.lineHeight(), lw, TextRole.CAPTION.lineHeight());
			listBottom = footer.y - 6;
		} else {
			footer.bounds(px, bottom - TextRole.CAPTION.lineHeight(), lw, TextRole.CAPTION.lineHeight());
		}
		list.bounds(px - 2, y, lw + 6, listBottom - y);
		rows.bounds(px, y + 1, lw - 4, rows.prefHeight());
		list.setContentHeight(rows.prefHeight() + 4);

		// Right pane.
		float rx = px + lw + 12;
		float rwid = panel.right() - pad - rx;
		pane.bounds(rx, top, rwid, bottom - top);
		float ip = 8;
		float headH = 30;
		paneHeader.bounds(rx + ip, top + ip, rwid - ip * 2, headH - 4);
		float bx = pane.right() - ip;
		for (Node n : List.of(block, remove, ask, invite)) {
			if (!n.visible) continue;
			n.bounds(bx - Tokens.H_CONTROL, top + ip + 2, Tokens.H_CONTROL, Tokens.H_CONTROL);
			bx -= Tokens.H_CONTROL + 2;
		}
		if (join.visible) {
			float bw = join.prefWidth();
			join.bounds(bx - 4 - bw, top + ip + 2, bw, Tokens.H_CONTROL);
			bx -= bw + 8;
		}
		paneHeader.actionsLeft = bx;
		star.bounds(paneHeader.nameRight() + 2, top + ip + 2 + (Tokens.H_CONTROL - 16) / 2f, 16, 16);
		paneRule.bounds(rx, top + ip + headH, rwid, 1);
		float sendS = Tokens.H_CONTROL;
		send.bounds(pane.right() - ip - sendS, pane.bottom() - ip - sendS, sendS, sendS);
		message.bounds(rx + ip, send.y, send.x - 4 - rx - ip, Tokens.H_CONTROL);
		float logTop = partyTab || paneHeader.visible ? paneRule.y + 4 : top + 4;
		dmLog.bounds(rx + 4, logTop, rwid - 8, message.y - 6 - logTop);
		partyLog.bounds(rx + 4, logTop, rwid - 8, message.y - 6 - logTop);
		noSelection.bounds(rx, top, rwid, bottom - top);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		// Esc goes straight back, even while the (auto-focused) add or message field has focus.
		if (event.isEscape() && !root.hasOverlay()) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	// ------------------------------------------------------------------ nodes

	private static final class Divider extends Node {
		@Override
		protected void draw(Ctx c) {
			Paint.hline(c.g, x, y, w, 1, Tokens.HAIRLINE);
		}
	}

	/** A round initial-letter avatar in a colour from the player's id, with an optional presence dot. */
	static void avatar(GuiGraphicsExtractor g, float x, float y, float size, String name, String uuid, Presence.Kind kind, long cameOnlineAt, int surface, boolean dim) {
		float hue = ((uuid == null ? name : uuid).hashCode() & 0xFFFF) / 65535f;
		int base = java.awt.Color.HSBtoRGB(hue, 0.42f, 0.55f) | 0xFF000000;
		int fill = dim ? Theme.mix(base, Tokens.RAISED, 0.6f) : base;
		Paint.rect(g, x, y, size, size, size * 0.3f, fill);
		String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
		Text.drawCentered(g, TextRole.STRONG, initial, x + size / 2f, y + size / 2f, dim ? Tokens.TEXT_MUTED : Tokens.TEXT);
		if (kind != null) Presence.draw(g, x + size - 1.5f, y + size - 1.5f, 2.6f, kind, phase(uuid == null ? name : uuid), cameOnlineAt, surface);
	}

	/** "Connected as Name" with a dot, next to the title. */
	private static final class StatusChip extends Node {
		private String label() {
			SocialClient.Status s = SocialClient.status();
			return s == SocialClient.Status.ONLINE && SocialClient.self != null ? Modules.STREAMER.accountName(SocialClient.self.name()) : s.label;
		}

		@Override
		public float prefWidth() {
			return Math.min(200, Text.width(TextRole.CAPTION, label()) + 18);
		}

		@Override
		protected void draw(Ctx c) {
			SocialClient.Status s = SocialClient.status();
			int color = switch (s) {
				case ONLINE -> Tokens.SUCCESS;
				case CONNECTING -> Tokens.WARNING;
				case NOT_CONFIGURED, OFF, DISABLED -> Tokens.TEXT_FAINT;
				default -> Tokens.DANGER;
			};
			if (s == SocialClient.Status.CONNECTING && Tokens.motion()) {
				float p = 0.5f + 0.5f * (float) Math.sin(c.time * 4.5);
				color = Theme.mix(Theme.withAlpha(color, 0x60), color, p);
			}
			Paint.pill(c.g, x, y, w, h, Tokens.CHIP);
			Paint.circle(c.g, x + 7, y + h / 2f, 2.2f, color);
			Text.drawEllipsized(c.g, TextRole.CAPTION, label(), x + 12, y + h / 2f, w - 16, Tokens.TEXT_BODY);
		}
	}

	/** A small accent count bubble on a tab. */
	private static final class Badge extends Node {
		private final Supplier<Integer> count;

		Badge(Supplier<Integer> count) {
			this.count = count;
		}

		@Override
		protected void draw(Ctx c) {
			int n = count.get();
			if (n <= 0) return;
			String s = n > 9 ? "9+" : String.valueOf(n);
			float bw = Math.max(h, Text.width(TextRole.CAPTION, s) + 5);
			Paint.pill(c.g, x + w - bw, y, bw, h, Tokens.DANGER);
			Text.drawCentered(c.g, TextRole.CAPTION, s, x + w - bw / 2f, y + h / 2f, Tokens.TEXT);
		}
	}

	/** A caps label with a count, between groups of rows. */
	private static final class Section extends Node {
		final String text;
		private final int count;
		private final String right;

		Section(String text, int count) {
			this(text, count, null);
		}

		Section(String text, int count, String right) {
			this.text = text;
			this.count = count;
			this.right = right;
		}

		@Override
		public float prefHeight() {
			return 14;
		}

		@Override
		protected void draw(Ctx c) {
			float mid = y + h / 2f + 1;
			String label = count > 0 ? text + "  " + count : text;
			Text.drawTracked(c.g, TextRole.CAPTION, label, x + 2, mid, 0.5f, Tokens.TEXT_LABEL);
			if (right != null) Text.drawRight(c.g, TextRole.CAPTION, right, x + w - 2, mid, Tokens.TEXT_FAINT);
		}
	}

	/** A quiet line of help text in the list. */
	private static final class Hint extends Node {
		private final String text;

		Hint(String text) {
			this.text = text;
		}

		@Override
		public float prefHeight() {
			return Math.max(1, Text.wrap(TextRole.SMALL, text, Math.max(40, w - 4)).size()) * TextRole.SMALL.lineHeight() + 6;
		}

		@Override
		protected void draw(Ctx c) {
			Text.drawWrapped(c.g, TextRole.SMALL, Text.wrap(TextRole.SMALL, text, Math.max(40, w - 4)), x + 2, y + 2, Tokens.TEXT_FAINT);
		}
	}

	/** One person card: avatar with presence, name, a status line, and action buttons on the right. */
	private final class Row extends Node {
		final String key;
		private final String name;
		private final String uuid;
		private final Supplier<Presence.Kind> kind;
		private final Supplier<String> titleText;
		private final Supplier<String> sub;
		private final Supplier<Integer> subColor;
		private final List<Node> actions = new ArrayList<>();
		Runnable onClick;
		Supplier<Boolean> selected = () -> false;
		Supplier<Boolean> favourite = () -> false;
		boolean highlight;
		boolean dim;
		String chip;
		long glint;
		private Tween fold;
		private boolean accepted;
		private long dismissedAt;

		Row(String key, String name, String uuid, Supplier<Presence.Kind> kind, Supplier<String> titleText, Supplier<String> sub, Supplier<Integer> subColor) {
			this.key = key;
			this.name = name;
			this.uuid = uuid;
			this.kind = kind;
			this.titleText = titleText;
			this.sub = sub;
			this.subColor = subColor;
		}

		Row action(Node n) {
			actions.add(add(n));
			return this;
		}

		void dismiss(boolean accepted) {
			this.accepted = accepted;
			dismissedAt = System.currentTimeMillis();
			fold = new Tween(1).from(1, 0, FOLD_MS - 220, Ease.OUT_CUBIC).delay(220);
			for (Node a : actions) a.visible = false;
		}

		boolean folded() {
			return fold != null && (fold.done() || !Tokens.motion()) && System.currentTimeMillis() - dismissedAt >= FOLD_MS;
		}

		@Override
		public float prefHeight() {
			return fold == null ? ROW_H : ROW_H * fold.value();
		}

		@Override
		public boolean interactive() {
			return onClick != null;
		}

		@Override
		public boolean focusable() {
			return onClick != null;
		}

		@Override
		public boolean mouseDown(float lx, float ly, int button) {
			return onClick != null && button == 0;
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			if (inside) activate();
		}

		@Override
		public void activate() {
			if (onClick != null) onClick.run();
		}

		@Override
		protected void layout() {
			float bx = x + w - 6;
			for (Node a : actions) {
				float aw = a instanceof Button b ? b.prefWidth() : Tokens.H_CONTROL;
				a.bounds(bx - aw, y + (ROW_H - Tokens.H_CONTROL) / 2f, aw, Tokens.H_CONTROL);
				bx -= aw + 3;
			}
		}

		@Override
		public void render(Ctx c) {
			if (fold != null) fold.update(c.dt);
			super.render(c);
		}

		@Override
		protected void draw(Ctx c) {
			layout();
			float r = Tokens.R_PANEL;
			if (fold != null) {
				// Answered: flash (green for accept), then fold the row shut.
				float age = System.currentTimeMillis() - dismissedAt;
				float flash = Math.max(0, 1 - age / 320f);
				float f = fold.value();
				c.g.enableScissor((int) x - 1, (int) y, (int) Math.ceil(x + w + 1), (int) Math.ceil(y + Math.max(0, h)));
				Paint.pushAlpha(f);
				int accent = accepted ? Tokens.SUCCESS : Tokens.TEXT_FAINT;
				float slide = accepted ? 0 : (1 - f) * 20;
				Paint.rect(c.g, x + slide, y, w, ROW_H, r, Theme.mix(Tokens.SURFACE, accent, 0.18f + 0.30f * flash));
				avatar(c.g, x + slide + 7, y + 7, ROW_H - 14, name, uuid, null, 0, Tokens.SURFACE, false);
				float tx = x + slide + ROW_H + 1;
				Text.drawEllipsized(c.g, TextRole.STRONG, name, tx, y + ROW_H / 2f - 4.5f, w - (tx - x) - 8, Tokens.TEXT);
				Text.drawEllipsized(c.g, TextRole.SMALL, accepted ? "You're now friends" : "Request declined", tx, y + ROW_H / 2f + 5, w - (tx - x) - 8, accent);
				Paint.popAlpha();
				c.g.disableScissor();
				return;
			}
			boolean sel = selected.get();
			float hv = onClick != null ? hoverAmount() : 0;
			int bg = Theme.mix(Tokens.SURFACE, Tokens.CARD_HOVER, hv);
			if (highlight) {
				float p = Tokens.motion() ? 0.5f + 0.5f * (float) Math.sin(c.time * 2.0) : 0.5f;
				bg = Theme.mix(bg, Tokens.accent2(), 0.07f + 0.04f * p);
			}
			if (sel) bg = Theme.mix(bg, Tokens.accent(), 0.16f);
			Paint.rect(c.g, x, y, w, h, r, bg);
			if (sel) Paint.outline(c.g, x, y, w, h, r, 1, Theme.withAlpha(Tokens.accent(), 0xB0));
			else if (highlight) Paint.outline(c.g, x, y, w, h, r, 1, Theme.withAlpha(Tokens.accent2(), 0x60));
			else Paint.outline(c.g, x, y, w, h, r, 1, hv > 0.02f ? Tokens.CARD_OUTLINE_HOVER : Tokens.CARD_OUTLINE);
			float g0 = glint == 0 || !Tokens.motion() ? 0 : Math.max(0, 1 - (System.currentTimeMillis() - glint) / 1300f);
			if (g0 > 0) Paint.rect(c.g, x, y, w, h, r, Theme.withAlpha(Tokens.SUCCESS, Math.round(0x40 * g0)));

			Presence.Kind k = kind.get();
			int surface = Theme.mix(bg, 0xFF000000, 0);
			avatar(c.g, x + 7, y + 7, ROW_H - 14, name, uuid, k, uuid == null ? 0 : cameOnline.getOrDefault(uuid, 0L), surface | 0xFF000000, dim || k == Presence.Kind.OFFLINE);
			float tx = x + ROW_H + 1;
			float right = actions.isEmpty() ? x + w - 8 : actions.get(actions.size() - 1).x - 6;
			float maxW = right - tx;
			String t = titleText.get();
			boolean fav = favourite.get();
			float nameW = Math.min(Text.width(TextRole.STRONG, t), maxW - (fav ? 10 : 0) - (chip != null ? 36 : 0));
			int nameColor = dim || k == Presence.Kind.OFFLINE ? Tokens.TEXT_MUTED : Tokens.TEXT;
			Text.drawEllipsized(c.g, TextRole.STRONG, t, tx, y + ROW_H / 2f - 4.5f, nameW + 0.5f, nameColor);
			float after = tx + nameW + 4;
			if (fav) {
				Icons.drawCentered(c.g, Icons.STAR, Icons.Weight.FILL, after + 3, y + ROW_H / 2f - 4.5f, 7, 0xFFFACC15);
				after += 10;
			}
			if (chip != null) {
				float cw = Text.width(TextRole.CAPTION, chip) + 8;
				Paint.pill(c.g, after, y + ROW_H / 2f - 9.5f, cw, 10, Theme.withAlpha(Tokens.WARNING, 0x30));
				Text.drawCentered(c.g, TextRole.CAPTION, chip, after + cw / 2f, y + ROW_H / 2f - 4.5f, Tokens.WARNING);
			}
			Text.drawEllipsized(c.g, TextRole.SMALL, sub.get(), tx, y + ROW_H / 2f + 5, maxW, subColor.get());
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.accent());
		}
	}

	/** The selected friend's name, presence and where they are, at the top of the chat pane (or "Party chat"). */
	private final class PaneHeader extends Node {
		float actionsLeft;

		float nameRight() {
			SocialClient.Friend f = current();
			if (partyTab || f == null) return x;
			float tx = x + 26;
			return tx + Math.min(Text.width(TextRole.SUBTITLE, f.name()), Math.max(20, actionsLeft - tx - 24));
		}

		@Override
		protected void draw(Ctx c) {
			if (partyTab) {
				Icons.drawCentered(c.g, Icons.MESSAGES, Icons.Weight.FILL, x + 10, y + h / 2f, 12, Tokens.TEXT_MUTED);
				Text.drawMid(c.g, TextRole.SUBTITLE, "Party chat", x + 26, y + h / 2f - 4, Tokens.TEXT);
				SocialClient.Party p = SocialClient.party;
				Text.drawMid(c.g, TextRole.SMALL, p == null ? "Not in a party" : p.members().size() + " in the party", x + 26, y + h / 2f + 6, Tokens.TEXT_LABEL);
				return;
			}
			SocialClient.Friend f = current();
			if (f == null) return;
			avatar(c.g, x, y + (h - 20) / 2f, 20, f.name(), f.uuid(), kindOf(f), cameOnline.getOrDefault(f.uuid(), 0L), Tokens.SURFACE, !f.online());
			float tx = x + 26;
			float nameW = nameRight() - tx;
			Text.drawEllipsized(c.g, TextRole.SUBTITLE, f.name(), tx, y + h / 2f - 4, nameW + 0.5f, Tokens.TEXT);
			int wc = f.online() && f.server() != null ? Theme.mix(Tokens.accent2(), Tokens.TEXT_BODY, 0.25f) : f.online() ? Tokens.SUCCESS : Tokens.TEXT_LABEL;
			Text.drawEllipsized(c.g, TextRole.SMALL, whereLong(f), tx, y + h / 2f + 6, Math.max(20, actionsLeft - tx - 4), wc);
		}
	}

	/** The empty chat pane before you pick someone. */
	private final class NoSelection extends Node {
		@Override
		protected void draw(Ctx c) {
			float cx = x + w / 2f;
			float cy = y + h / 2f;
			Paint.circle(c.g, cx, cy - 16, 13, Tokens.RAISED);
			Icons.drawCentered(c.g, Icons.MESSAGES, Icons.Weight.FILL, cx, cy - 16, 13, Tokens.TEXT_MUTED);
			String head = SocialClient.friends.isEmpty() ? "Add your first friend" : "Pick a friend";
			Text.drawCentered(c.g, TextRole.SUBTITLE, head, cx, cy + 6, Tokens.TEXT_BODY);
			String body = SocialClient.friends.isEmpty() ? "Type their Minecraft name on the left." : "Message them, invite them or join their server.";
			Text.drawCentered(c.g, TextRole.SMALL, Text.ellipsize(TextRole.SMALL, body, w - 16), cx, cy + 18, Tokens.TEXT_LABEL);
		}
	}

	/** The body when Stellar Social isn't reachable: an icon, what's wrong and what to do. */
	private static final class Offline extends Node {
		@Override
		protected void draw(Ctx c) {
			SocialClient.Status s = SocialClient.status();
			float cx = x + w / 2f;
			float cy = y + h / 2f - 12;
			boolean connecting = s == SocialClient.Status.CONNECTING;
			float pulse = connecting && Tokens.motion() ? 0.5f + 0.5f * (float) Math.sin(c.time * 3) : 0;
			Paint.circle(c.g, cx, cy - 18, 18 + pulse * 2, Theme.mix(Tokens.RAISED, Tokens.accent(), 0.10f + 0.1f * pulse));
			Icons.drawCentered(c.g, connecting ? "wifi-high" : "cloud-slash", Icons.Weight.FILL, cx, cy - 18, 16, Tokens.TEXT_MUTED);
			Text.drawCentered(c.g, TextRole.TITLE, s.label, cx, cy + 10, Tokens.TEXT);
			String detail = switch (s) {
				case NOT_CONFIGURED -> "Friends, parties and messages turn on when Stellar servers launch.";
				case OFF -> "Turn on Stellar Social in the Multiplayer section of the Stellar menu.";
				case AUTH_FAILED -> "Sign in with a Microsoft account in the Stellar Launcher to use Social.";
				case DISABLED -> "Switch it back on in the Stellar Launcher's settings to use friends, parties and messages.";
				case SERVER_OUTDATED -> "Stellar Social needs an update before you can sign in. Friends come back once it's updated.";
				case CONNECTING -> "Your friends list appears as soon as you're connected.";
				default -> "Friends, parties and messages need it. They come back by themselves when it's reachable again.";
			};
			var lines = Text.wrap(TextRole.SMALL, detail, Math.min(w - 20, 260));
			float ty = cy + 20;
			for (var line : lines) {
				Text.drawMid(c.g, TextRole.SMALL, line, cx - Text.width(line) / 2f, ty + TextRole.SMALL.lineHeight() / 2f, Tokens.TEXT_LABEL);
				ty += TextRole.SMALL.lineHeight();
			}
		}
	}
}
