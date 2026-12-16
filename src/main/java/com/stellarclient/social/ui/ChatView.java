package com.stellarclient.social.ui;

import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.social.SocialClient;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A conversation drawn as chat bubbles: yours on the right in purple, theirs on the left with the sender's
 * name over each run of messages. A message that arrives while the screen is open rises in from the bottom
 * and the older ones glide up to make room. Hover a bubble for its time.
 */
public final class ChatView {
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());
	private static final float ARRIVE_MS = 280f;

	/** When each line was first drawn; lines already there when the screen opened count as old (0). */
	private final Map<SocialClient.ChatLine, Long> seen = new HashMap<>();

	public ChatView() {
		markAllSeen();
	}

	/** Treats every message there is now as already shown (no arrival animation). */
	public void markAllSeen() {
		seen.clear();
		SocialClient.DMS.values().forEach(log -> log.forEach(l -> seen.put(l, 0L)));
		SocialClient.PARTY_CHAT.forEach(l -> seen.put(l, 0L));
	}

	/** Draws the log in the box, newest at the bottom; the last 22 pixels are left for the message field. */
	public void draw(GuiGraphicsExtractor g, Font font, int mx, int my, int x, int y, int w, int h, Deque<SocialClient.ChatLine> log, String empty) {
		int bottom = y + h - 22;
		if (log.isEmpty()) {
			g.centeredText(font, empty, x + w / 2, y + (bottom - y) / 2 - 4, Theme.TEXT_FAINT);
			return;
		}
		long now = System.currentTimeMillis();
		List<SocialClient.ChatLine> lines = new ArrayList<>(log);
		int maxBubble = Math.max(40, Math.round(w * 0.78f));
		g.enableScissor(x, y, x + w, bottom);
		float ly = bottom - 2;
		String hoverTime = null;
		int hoverTx = 0, hoverTy = 0;
		boolean hoverMine = false;
		for (int i = lines.size() - 1; i >= 0 && ly > y; i--) {
			SocialClient.ChatLine line = lines.get(i);
			long first = seen.computeIfAbsent(line, k -> now);
			float e = first == 0 || !Ui.animations() ? 1 : Ui.ease((now - first) / ARRIVE_MS);
			boolean showName = !line.mine() && (i == 0 || lines.get(i - 1).mine() || !lines.get(i - 1).from().equals(line.from()));
			List<String> wrapped = wrap(font, line.text(), maxBubble - 10);
			int textW = 0;
			for (String s : wrapped) textW = Math.max(textW, font.width(s));
			int bw = textW + 10;
			int bh = wrapped.size() * 10 + 4;
			int blockH = bh + (showName ? 10 : 0) + 3;
			// A new block takes its room gradually, so everything above glides up instead of jumping.
			ly -= blockH * e;
			float top = ly + (showName ? 10 : 0);
			int alpha = Math.round(255 * e);
			int slide = Math.round((1 - e) * 8);
			int bx = line.mine() ? x + w - bw - 2 + slide : x + 2 - slide;
			int by = Math.round(top);
			if (showName) g.text(font, line.from(), x + 4, Math.round(ly), Presence.fade(Theme.CYAN, e), false);
			int fill = line.mine() ? Theme.withAlpha(Theme.mix(0xFF161624, Theme.PRIMARY, 0.55f), 0xE6) : 0xE6202034;
			// The newest bubble glows briefly as it lands.
			float glow = first == 0 || !Ui.animations() ? 0 : Math.max(0, 1 - (now - first) / 700f);
			if (glow > 0) fill = Theme.mix(fill, line.mine() ? Theme.withAlpha(Theme.LAVENDER, 0xF0) : Theme.withAlpha(Theme.CYAN, 0xB0), 0.35f * glow);
			Theme.rounded(g, bx, by, bw, bh, 2, Presence.fade(fill, e));
			if (!line.mine()) g.fill(bx, by + 2, bx + 1, by + bh - 2, Presence.fade(Theme.withAlpha(Theme.CYAN, 0x90), e));
			if (alpha > 10) {
				for (int k = 0; k < wrapped.size(); k++) {
					g.text(font, wrapped.get(k), bx + 5, by + 3 + k * 10, Theme.withAlpha(Theme.TEXT, alpha), false);
				}
			}
			if (Ui.inside(mx, my, bx, by, bw, bh) && my < bottom && line.at() > 0) {
				hoverTime = TIME.format(Instant.ofEpochMilli(line.at()));
				hoverMine = line.mine();
				hoverTx = line.mine() ? bx - 3 : bx + bw + 3;
				hoverTy = by + (bh - 8) / 2;
			}
		}
		if (hoverTime != null) {
			int tw = font.width(hoverTime);
			g.text(font, hoverTime, hoverMine ? hoverTx - tw : hoverTx, hoverTy, Theme.TEXT_FAINT, false);
		}
		g.disableScissor();
		// Older messages fade under the top edge instead of being cut off hard.
		g.fillGradient(x, y, x + w, y + 8, 0x66000000, 0x00000000);
		if (seen.size() > 3000) markAllSeen();
	}

	/** Splits text into lines no wider than width (long words are cut). */
	public static List<String> wrap(Font font, String text, int width) {
		List<String> out = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			while (font.width(word) > width && word.length() > 1) {
				// A word too long for a line: break it.
				int cut = word.length() - 1;
				while (cut > 1 && font.width(word.substring(0, cut)) > width) cut--;
				if (!line.isEmpty()) {
					out.add(line.toString());
					line = new StringBuilder();
				}
				out.add(word.substring(0, cut));
				word = word.substring(cut);
			}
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
}
