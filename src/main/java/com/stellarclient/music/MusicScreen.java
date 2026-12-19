package com.stellarclient.music;

import com.stellarclient.config.StellarConfig;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.StringSetting;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.ScrollPanel;
import com.stellarclient.ui.core.Stack;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.CollapsibleSection;
import com.stellarclient.ui.widgets.Dropdown;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.KeybindField;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.Slider;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.Toggle;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Custom Music: what's playing, the music folder, how and where it plays, the keys, and the track list. */
public class MusicScreen extends UiScreen {
	private static final String ALL_MUSIC = "All music";
	private static final int MAX_ROWS = 400;

	private final Screen parent;
	private final int libraryVersion;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("CUSTOM MUSIC", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final Node divider = root.tree.add(new Divider());
	private final ScrollPanel scroll = root.tree.add(new ScrollPanel());
	private final Stack stack = scroll.add(new Stack(8));

	public MusicScreen(Screen parent) {
		this(parent, true);
	}

	private MusicScreen(Screen parent, boolean openSound) {
		super(Component.literal("Custom Music"));
		this.parent = parent;
		this.sounds = openSound;
		scroll.autoFit = true;
		CustomMusicModule m = Modules.CUSTOM_MUSIC;
		MusicLibrary.scan();
		libraryVersion = MusicLibrary.version();

		stack.add(new TextBlock("Plays your own .ogg, .mp3 and .wav files in place of Minecraft's background music. "
			+ "Folders inside the music folder are playlists. Nothing is downloaded or streamed.", TextRole.SMALL, Tokens.TEXT_LABEL).wrap());
		stack.add(new NowCard());
		stack.add(new FolderCard());

		CollapsibleSection play = stack.add(new CollapsibleSection("Playback"));
		play.row("Custom Music", new Toggle(() -> m.enabled, v -> m.setEnabled(v)));
		play.row("Volume", Slider.of(m.volume)).tooltip("On top of Minecraft's Music slider and the Stellar volume on the Sounds page");
		play.row("Play order", Dropdown.of(m.order));
		play.row("Crossfade", Slider.of(m.crossfade)).tooltip("How long one track fades into the next. 0 switches at once");
		play.row("Pause when the game is paused", Toggle.of(m.pauseWithGame));
		play.row("Announce each track", Toggle.of(m.toast)).tooltip("A \"Now playing\" toast when a track starts");

		CollapsibleSection where = stack.add(new CollapsibleSection("Where it plays"));
		where.row("Replace menu music", Toggle.of(m.menuMusic));
		where.row("Replace in-game music", Toggle.of(m.gameMusic));
		where.row("Playlist in menus", playlists(m.menuPlaylist));
		where.row("Playlist in singleplayer", playlists(m.singleplayerPlaylist));
		where.row("Playlist on servers", playlists(m.multiplayerPlaylist));

		CollapsibleSection keys = stack.add(new CollapsibleSection("Keys"));
		keys.row("Play or pause", key(CustomMusicModule.PLAY_PAUSE));
		keys.row("Next track", key(CustomMusicModule.NEXT));
		keys.row("Previous track", key(CustomMusicModule.PREVIOUS));

		List<Track> tracks = MusicLibrary.tracks();
		if (!tracks.isEmpty()) {
			stack.add(new TextBlock("Tracks", TextRole.SUBTITLE, Tokens.TEXT));
			Stack list = stack.add(new Stack(1));
			int n = 0;
			for (Track t : tracks) {
				if (n++ >= MAX_ROWS) break;
				list.add(new TrackRow(t));
			}
			if (tracks.size() > MAX_ROWS) {
				stack.add(new TextBlock("and " + (tracks.size() - MAX_ROWS) + " more", TextRole.SMALL, Tokens.TEXT_LABEL));
			}
		}
	}

	/** "All music" or one of the subfolders; a rule whose folder is gone still shows its name. */
	private static Dropdown playlists(StringSetting s) {
		List<String> options = new ArrayList<>();
		options.add(ALL_MUSIC);
		options.addAll(MusicLibrary.playlists());
		String now = s.get();
		if (!now.isEmpty() && options.stream().noneMatch(now::equalsIgnoreCase)) options.add(now);
		return new Dropdown(options, () -> s.get().isEmpty() ? ALL_MUSIC : s.get(), v -> s.set(v.equals(ALL_MUSIC) ? "" : v));
	}

	private static KeybindField key(KeyMapping mapping) {
		return new KeybindField(() -> KeyMappingHelper.getBoundKeyOf(mapping), k -> {
			mapping.setKey(k);
			KeyMapping.resetMapping();
			Minecraft.getInstance().options.save();
		});
	}

	private void rescan() {
		CustomMusic.rescan();
	}

	@Override
	protected void layout(int w, int h) {
		float pw = Math.min(w - 20, 380);
		float ph = Math.min(h - 16, 420);
		float px0 = Math.round((w - pw) / 2f);
		panel.bounds(px0, Math.round((h - ph) / 2f), pw, ph);
		float px = px0 + Tokens.PAD_PANEL;
		float hy = panel.y + 10;
		back.bounds(px, hy, Tokens.H_CONTROL, Tokens.H_CONTROL);
		title.bounds(back.right() + 8, hy + (Tokens.H_CONTROL - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		float headH = 10 + Tokens.H_CONTROL + 8;
		divider.bounds(panel.x, panel.y + headH, pw, 1);
		scroll.bounds(panel.x + 4, divider.y + 1, pw - 8, ph - headH - 1 - 6);
		stack.bounds(px, divider.y + 9, pw - Tokens.PAD_PANEL * 2, stack.prefHeight());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		// The folder changed (Rescan): build the page again so the playlists and the track list are current.
		if (libraryVersion != MusicLibrary.version() && minecraft.gui.screen() == this) {
			StellarConfig.save();
			minecraft.gui.setScreen(new MusicScreen(parent, false));
			return;
		}
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	@Override
	public void onClose() {
		StellarConfig.save();
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	// ------------------------------------------------------------------ nodes

	static final class Divider extends Node {
		@Override
		protected void draw(Ctx c) {
			Paint.hline(c.g, x, y, w, 1, Tokens.HAIRLINE);
		}
	}

	private static Button small(Button b) {
		b.size(b.prefWidth(), Tokens.H_SMALL);
		return b;
	}

	/** What's playing, its progress, and Previous / Play-Pause / Next. */
	final class NowCard extends Node {
		private final Button previous = add(small(Button.secondary("Previous", CustomMusic::previous)));
		private final Button toggle = add(small(Button.primary("Pause", CustomMusic::togglePause)));
		private final Button next = add(small(Button.secondary("Next", CustomMusic::next)));

		NowCard() {
			h = 52;
		}

		@Override
		protected void layout() {
			float bw = Math.max(Text.width(TextRole.LABEL, "Pause"), Text.width(TextRole.LABEL, "Play")) + 16;
			float by = y + 9;
			next.bounds(x + w - 8 - next.prefWidth(), by, next.prefWidth(), Tokens.H_SMALL);
			toggle.bounds(next.x - 4 - bw, by, bw, Tokens.H_SMALL);
			previous.bounds(toggle.x - 4 - previous.prefWidth(), by, previous.prefWidth(), Tokens.H_SMALL);
		}

		@Override
		protected void draw(Ctx c) {
			Track t = CustomMusic.nowPlaying();
			boolean playing = t != null;
			previous.enabled = playing;
			next.enabled = playing;
			toggle.enabled = playing;
			String want = CustomMusic.paused() ? "Play" : "Pause";
			if (!want.equals(toggle.text())) toggle.setText(want);

			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Tokens.RAISED);
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
			int tint = playing && !CustomMusic.paused() ? Tokens.accent() : Tokens.TEXT_MUTED;
			float is = 22;
			Paint.rect(c.g, x + 8, y + 7, is, is, Tokens.R_CONTROL, Theme.withAlpha(tint, 0x24));
			Icons.drawCentered(c.g, "music-notes", Icons.Weight.BOLD, x + 8 + is / 2f, y + 7 + is / 2f, 12, tint);
			float tx = x + 8 + is + 8;
			float room = previous.x - tx - 8;
			Text.drawEllipsized(c.g, TextRole.STRONG, playing ? t.title() : "Nothing playing", tx, y + 13, room, Tokens.TEXT);
			String sub = CustomMusic.status(Minecraft.getInstance());
			if (playing && !t.playlist().isEmpty()) sub += " · " + t.playlist();
			Text.drawEllipsized(c.g, TextRole.SMALL, sub, tx, y + 24, playing ? room : w - (tx - x) - 8, Tokens.TEXT_LABEL);

			float d = CustomMusic.duration();
			float at = playing ? CustomMusic.elapsed() : 0;
			if (d > 0) at = Math.min(at, d);
			String time = !playing ? "" : d > 0 ? NowPlayingModule.clock(at) + " / " + NowPlayingModule.clock(d) : NowPlayingModule.clock(at);
			float tw = time.isEmpty() ? 0 : Text.width(TextRole.SMALL, time) + 8;
			float bx = x + 8;
			float bw = w - 16 - tw;
			float by = y + h - 11;
			Paint.rect(c.g, bx, by, bw, 3, 1.5f, Tokens.SLIDER_TRACK);
			if (d > 0 && at > 0) Paint.rect(c.g, bx, by, Math.max(3, bw * at / d), 3, 1.5f, tint);
			if (!time.isEmpty()) Text.drawRight(c.g, TextRole.SMALL, time, x + w - 8, by + 1.5f, Tokens.TEXT_LABEL);
		}
	}

	/** Where the files go, how many were found, and Open folder / Rescan. */
	final class FolderCard extends Node {
		private final Button open = add(small(Button.secondary("Open folder", () -> com.mojang.blaze3d.Blaze3D.openPath(MusicLibrary.folder())).icon(Icons.EXTERNAL)));
		private final Button scan = add(small(Button.secondary("Rescan", MusicScreen.this::rescan).icon(Icons.RESET)));

		FolderCard() {
			h = 34;
			scan.tooltip("Look in the folder again after adding or removing files");
		}

		@Override
		protected void layout() {
			float by = y + (h - Tokens.H_SMALL) / 2f;
			scan.bounds(x + w - 8 - scan.prefWidth(), by, scan.prefWidth(), Tokens.H_SMALL);
			open.bounds(scan.x - 4 - open.prefWidth(), by, open.prefWidth(), Tokens.H_SMALL);
		}

		@Override
		protected void draw(Ctx c) {
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Tokens.CHIP);
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
			float room = open.x - x - 16;
			int n = MusicLibrary.tracks().size();
			int lists = MusicLibrary.playlists().size();
			String count = n == 0 ? "No tracks yet" : n + (n == 1 ? " track" : " tracks") + (lists == 0 ? "" : ", " + lists + (lists == 1 ? " playlist" : " playlists"));
			Text.drawEllipsized(c.g, TextRole.STRONG, count, x + 8, y + 11, room, Tokens.TEXT);
			int skipped = MusicLibrary.skipped();
			String sub = skipped > 0
				? skipped + (skipped == 1 ? " file" : " files") + " left out: " + MusicLibrary.skippedTypes() + " can't be played. Use .ogg, .mp3 or .wav"
				: "stellar/music in your game folder";
			Text.drawEllipsized(c.g, TextRole.SMALL, sub, x + 8, y + 23, room, skipped > 0 ? Tokens.WARNING : Tokens.TEXT_LABEL);
		}
	}

	/** One track; click to play it now. */
	static final class TrackRow extends Node {
		private final Track track;

		TrackRow(Track track) {
			this.track = track;
			this.h = 15;
		}

		@Override
		public boolean interactive() {
			return Modules.CUSTOM_MUSIC.enabled;
		}

		@Override
		public boolean mouseDown(float lx, float ly, int button) {
			return button == 0;
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			if (inside) activate();
		}

		@Override
		public void activate() {
			Sfx.click();
			CustomMusic.play(track);
		}

		@Override
		protected void draw(Ctx c) {
			boolean now = track.equals(CustomMusic.nowPlaying());
			boolean broken = CustomMusic.isBroken(track);
			float hv = hoverAmount();
			if (now) Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL, Theme.withAlpha(Tokens.accent(), 0x26));
			else if (hv > 0.01f) Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL, Theme.withAlpha(0xFFFFFFFF, Math.round(0x12 * hv)));
			if (now) Icons.drawCentered(c.g, "music-notes", Icons.Weight.BOLD, x + 9, y + h / 2f, 8, Tokens.accent());
			String right = broken ? "can't be played" : track.playlist();
			float rw = right.isEmpty() ? 0 : Text.width(TextRole.SMALL, right) + 10;
			Text.drawEllipsized(c.g, TextRole.LABEL, track.title(), x + 18, y + h / 2f, w - 18 - rw - 6,
				broken ? Tokens.TEXT_FAINT : now ? Tokens.TEXT : Tokens.TEXT_BODY);
			if (!right.isEmpty()) Text.drawRight(c.g, TextRole.SMALL, right, x + w - 6, y + h / 2f, broken ? Tokens.WARNING : Tokens.TEXT_FAINT);
		}
	}
}
