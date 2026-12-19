package com.stellarclient.social.ui;

import com.stellarclient.hud.Theme;
import com.stellarclient.social.SocialClient;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.util.FormattedCharSequence;

/**
 * A conversation as chat bubbles: yours on the right in the accent, theirs on the left with the sender's
 * name over each run. A message that arrives while it's on screen rises in and the older ones glide up;
 * someone else's message plays the notify sound. Hover a bubble for its time; the wheel scrolls back.
 */
public final class ChatLog extends Node {
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());
	private static final float ARRIVE_MS = 260f;
	private static final float PAD = 6;

	private final Supplier<Collection<SocialClient.ChatLine>> log;
	private final Supplier<String> empty;
	/** When each line was first drawn; lines already there when the view opened count as old (0). */
	private final Map<SocialClient.ChatLine, Long> seen = new IdentityHashMap<>();
	private Collection<SocialClient.ChatLine> shownLog;
	private float back;
	private float backTarget;
	private float maxBack;
	/** When the log was last drawn: a hidden node isn't drawn, so lines that came in meanwhile aren't new. */
	private long lastDrawn;

	public ChatLog(Supplier<Collection<SocialClient.ChatLine>> log, Supplier<String> empty) {
		this.log = log;
		this.empty = empty;
	}

	@Override
	public boolean scroll(float lx, float ly, double sx, double sy) {
		if (maxBack <= 0) return false;
		backTarget = Math.max(0, Math.min(maxBack, backTarget + (float) sy * 20));
		return true;
	}

	@Override
	protected void draw(Ctx c) {
		Collection<SocialClient.ChatLine> lines = log.get();
		long now = System.currentTimeMillis();
		boolean resumed = now - lastDrawn > 250;
		lastDrawn = now;
		if (lines != shownLog) {
			// A different conversation: everything in it counts as already read.
			shownLog = lines;
			seen.clear();
			for (SocialClient.ChatLine l : lines) seen.put(l, 0L);
			back = backTarget = 0;
		} else if (resumed) {
			for (SocialClient.ChatLine l : lines) seen.putIfAbsent(l, 0L);
		}
		if (lines.isEmpty()) {
			Icons.drawCentered(c.g, Icons.MESSAGES, Icons.Weight.FILL, x + w / 2f, y + h / 2f - 10, 16, Tokens.TEXT_FAINT);
			Text.drawCentered(c.g, TextRole.SMALL, Text.ellipsize(TextRole.SMALL, empty.get(), w - 16), x + w / 2f, y + h / 2f + 8, Tokens.TEXT_LABEL);
			return;
		}
		back += (backTarget - back) * (Tokens.motion() ? 1f - (float) Math.exp(-c.dt / 70f) : 1f);
		List<SocialClient.ChatLine> list = new ArrayList<>(lines);
		float maxBubble = Math.max(40, w * 0.74f);
		float lh = TextRole.BODY.lineHeight();
		c.g.enableScissor((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + w), (int) Math.ceil(y + h));
		float ly = y + h - 2 + back;
		String hoverTime = null;
		float hx = 0;
		float hy = 0;
		boolean hoverMine = false;
		float mx = c.mouseX(this);
		float my = c.mouseY(this);
		boolean newFromOthers = false;
		float total = 0;
		for (int i = list.size() - 1; i >= 0; i--) {
			SocialClient.ChatLine line = list.get(i);
			Long firstSeen = seen.get(line);
			if (firstSeen == null) {
				firstSeen = now;
				seen.put(line, now);
				if (!line.mine()) newFromOthers = true;
				backTarget = 0; // jump to the newest
			}
			float e = firstSeen == 0 || !Tokens.motion() ? 1 : Math.min(1, (now - firstSeen) / ARRIVE_MS);
			e = 1 - (1 - e) * (1 - e) * (1 - e);
			boolean showName = !line.mine() && (i == 0 || list.get(i - 1).mine() || !list.get(i - 1).from().equals(line.from()));
			List<FormattedCharSequence> wrapped = Text.wrap(TextRole.BODY, line.text(), maxBubble - PAD * 2);
			float textW = 0;
			for (FormattedCharSequence s : wrapped) textW = Math.max(textW, Text.width(s));
			float bw = textW + PAD * 2;
			float bh = wrapped.size() * lh + 6;
			float nameH = showName ? TextRole.CAPTION.lineHeight() + 1 : 0;
			float blockH = bh + nameH + 4;
			total += blockH;
			if (ly < y - blockH) continue; // above the view (still counted for scrolling)
			// A new block takes its room gradually, so everything above glides up instead of jumping.
			ly -= blockH * e;
			float top = ly + nameH;
			float slide = (1 - e) * 8;
			float bx = line.mine() ? x + w - bw - 2 + slide : x + 2 - slide;
			Paint.pushAlpha(e);
			if (showName) Text.draw(c.g, TextRole.CAPTION, line.from(), x + 4, ly, Theme.mix(Tokens.accent2(), Tokens.TEXT_BODY, 0.2f));
			int fill = line.mine() ? Tokens.accent() : Tokens.RAISED;
			// The newest bubble glows briefly as it lands.
			float glow = firstSeen == 0 || !Tokens.motion() ? 0 : Math.max(0, 1 - (now - firstSeen) / 700f);
			if (glow > 0) fill = Theme.mix(fill, 0xFFFFFFFF, 0.18f * glow);
			Paint.rect(c.g, bx, top, bw, bh, 4, fill);
			Text.drawWrapped(c.g, TextRole.BODY, wrapped, bx + PAD, top + 3, line.mine() ? Tokens.TEXT : Tokens.TEXT_BODY);
			Paint.popAlpha();
			if (mx >= bx && mx < bx + bw && my >= top && my < top + bh && my >= y && my < y + h && line.at() > 0) {
				hoverTime = TIME.format(Instant.ofEpochMilli(line.at()));
				hoverMine = line.mine();
				hx = line.mine() ? bx - 4 : bx + bw + 4;
				hy = top + bh / 2f;
			}
		}
		if (hoverTime != null) {
			if (hoverMine) Text.drawRight(c.g, TextRole.CAPTION, hoverTime, hx, hy, Tokens.TEXT_FAINT);
			else Text.drawMid(c.g, TextRole.CAPTION, hoverTime, hx, hy, Tokens.TEXT_FAINT);
		}
		c.g.disableScissor();
		maxBack = Math.max(0, total - h + 4);
		backTarget = Math.min(backTarget, maxBack);
		// Older messages fade under the top edge instead of being cut off hard.
		if (total > h || back > 0.5f) Paint.gradientV(c.g, x, y, w, 16, 0, Tokens.SURFACE, Tokens.SURFACE & 0x00FFFFFF);
		if (newFromOthers && !com.stellarclient.module.Modules.SOCIAL.doNotDisturb()) com.stellarclient.social.Notifications.chime(false);
		if (seen.size() > 3000) {
			seen.clear();
			for (SocialClient.ChatLine l : lines) seen.put(l, 0L);
		}
	}
}
