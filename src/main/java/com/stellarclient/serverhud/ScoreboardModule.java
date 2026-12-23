package com.stellarclient.serverhud;

import com.stellarclient.setting.BooleanSetting;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
// TeamColor arrived in 26.2.
//? if >=26.2
import net.minecraft.world.scores.TeamColor;

/**
 * The server's sidebar scoreboard, drawn the way Minecraft draws it (same order, colours and 15-line limit)
 * but movable and resizable in the HUD editor, with the red score numbers and the background optional.
 */
public class ScoreboardModule extends VanillaHudElement {
	private static final int LINE = 9;
	private static final int MAX_LINES = 15;
	/** Minecraft's order: highest score first, then by name. */
	private static final Comparator<PlayerScoreEntry> ORDER = Comparator.comparing(PlayerScoreEntry::value).reversed()
		.thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER);

	public final BooleanSetting hideNumbers = add(new BooleanSetting("hide_numbers", "Hide red numbers", false));
	public final BooleanSetting textShadow = add(new BooleanSetting("text_shadow", "Text shadow", false));

	private record Line(Component name, Component score, int scoreWidth) {
	}

	/** This frame's lines, so width, height and drawing agree. */
	private record Board(Component title, List<Line> lines, int width) {
	}

	public ScoreboardModule() {
		super("scoreboard", "Scoreboard", "The server's sidebar scoreboard: move it, resize it, hide the red numbers. Turn off to hide it.");
	}

	/** The objective Minecraft would show: your team colour's sidebar first, then the normal one. */
	public static Objective objective(Minecraft mc) {
		if (mc.level == null || mc.player == null) return null;
		Scoreboard scoreboard = mc.level.getScoreboard();
		PlayerTeam team = scoreboard.getPlayersTeam(mc.player.getScoreboardName());
		if (team != null) {
			//? if >=26.2 {
			java.util.Optional<TeamColor> color = team.getColor();
			if (color.isPresent()) {
				Objective teamObjective = scoreboard.getDisplayObjective(color.get().displaySlot());
				if (teamObjective != null) return teamObjective;
			}
			//?} else {
			/*DisplaySlot slot = DisplaySlot.teamColorToSlot(team.getColor());
			if (slot != null) {
				Objective teamObjective = scoreboard.getDisplayObjective(slot);
				if (teamObjective != null) return teamObjective;
			}
			*///?}
		}
		return scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
	}

	/** The board of the drawing going on, once it has been worked out. */
	private Board kept;

	@Override
	protected void forget() {
		kept = null;
	}

	/** Asked for the width, the height, the place and the drawing: built once for all of them. */
	private Board board(Minecraft mc) {
		if (!holding()) return build(mc);
		if (kept == null) kept = build(mc);
		return kept;
	}

	private Board build(Minecraft mc) {
		Objective objective = objective(mc);
		if (objective == null) return null;
		Font font = mc.font;
		Scoreboard scoreboard = objective.getScoreboard();
		NumberFormat format = objective.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);
		boolean numbers = !hideNumbers.get();
		List<PlayerScoreEntry> entries = new ArrayList<>();
		for (PlayerScoreEntry e : scoreboard.listPlayerScores(objective)) if (!e.isHidden()) entries.add(e);
		entries.sort(ORDER);
		int count = Math.min(MAX_LINES, entries.size());
		List<Line> lines = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			PlayerScoreEntry e = entries.get(i);
			Component name = PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(e.owner()), e.ownerName());
			Component score = numbers ? e.formatValue(format) : Component.empty();
			lines.add(new Line(name, score, numbers ? font.width(score) : 0));
		}
		Component title = objective.getDisplayName();
		int width = font.width(title);
		int colon = font.width(": ");
		for (Line l : lines) width = Math.max(width, font.width(l.name()) + (l.scoreWidth() > 0 ? colon + l.scoreWidth() : 0));
		return new Board(title, lines, width);
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return objective(mc) != null;
	}

	@Override
	public int width(Minecraft mc) {
		Board b = board(mc);
		return b == null ? 0 : b.width() + 4;
	}

	@Override
	public int height(Minecraft mc) {
		Board b = board(mc);
		return b == null ? 0 : b.lines().size() * LINE + LINE + 1;
	}

	/** Minecraft's place: against the right edge, a little below the middle (it grows upwards from there). */
	@Override
	protected int vanillaLeft(Minecraft mc, int screenW, int w) {
		return screenW - 1 - w;
	}

	@Override
	protected int vanillaTop(Minecraft mc, int screenH, int h) {
		Board b = board(mc);
		int lines = b == null ? 0 : b.lines().size();
		int unscaled = unscaledHeight(mc);
		int bottom = screenH / 2 + lines * LINE / 3;
		// Scaled about the middle of where Minecraft would draw it.
		return Math.round(bottom - unscaled / 2f - h / 2f);
	}

	/** Background alpha (0..255): 60% (the default) is Minecraft's own 30% body and 40% title bar; 100% is solid. */
	private int alpha(boolean titleBar) {
		if (!background.get()) return 0;
		double v = backgroundOpacity.get() / 100.0;
		double body = v <= 0.6 ? v * 0.5 : 0.3 + (v - 0.6) / 0.4 * 0.7;
		double a = titleBar ? Math.min(1, body + 0.1 * Math.min(1, v / 0.6)) : body;
		return (int) Math.round(a * 255);
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		Board b = board(mc);
		if (b == null) return;
		Font font = mc.font;
		boolean shadow = textShadow.get();
		int n = b.lines().size();
		int textLeft = left + 2;
		int right = left + b.width() + 4;
		int bodyTop = top + LINE + 1;
		int bottom = bodyTop + n * LINE;
		int head = alpha(true) << 24;
		int body = alpha(false) << 24;
		if (head != 0) g.fill(left, top, right, bodyTop - 1, head);
		if (body != 0) g.fill(left, bodyTop - 1, right, bottom, body);
		g.text(font, b.title(), textLeft + b.width() / 2 - font.width(b.title()) / 2, top + 1, 0xFFFFFFFF, shadow);
		for (int i = 0; i < n; i++) {
			Line l = b.lines().get(i);
			int y = bottom - (n - i) * LINE;
			g.text(font, l.name(), textLeft, y, 0xFFFFFFFF, shadow);
			if (l.scoreWidth() > 0) g.text(font, l.score(), right - l.scoreWidth(), y, 0xFFFFFFFF, shadow);
		}
	}
}
