package com.stellarclient.sound;

import com.stellarclient.config.StellarConfig;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.ScrollPanel;
import com.stellarclient.ui.core.Stack;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.CollapsibleSection;
import com.stellarclient.ui.widgets.ControlRow;
import com.stellarclient.ui.widgets.Dropdown;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.Slider;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.Toggle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The Sounds page: every sound Stellar makes, by kind, each with its switch, volume and a Preview button.
 * The rows for hit sounds, alerts and chat sounds are those mods' own settings (not copies), so changing
 * them here or on the mod's page is the same thing.
 */
public class SoundsScreen extends UiScreen {
	private final Screen parent;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("SOUNDS", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final Node divider = root.tree.add(new Divider());
	private final ScrollPanel scroll = root.tree.add(new ScrollPanel());
	private final Stack stack = scroll.add(new Stack(8));

	public SoundsScreen(Screen parent) {
		super(Component.literal("Sounds"));
		this.parent = parent;
		scroll.autoFit = true;
		SoundsModule s = Modules.SOUNDS;

		stack.add(new TextBlock("Every sound Stellar makes. Minecraft's own volume sliders (Options, Music & Sounds) still apply on top.",
			TextRole.SMALL, Tokens.TEXT_LABEL).wrap());

		CollapsibleSection master = stack.add(new CollapsibleSection("Stellar volume"));
		master.row("All Stellar sounds", Slider.of(s.master)).tooltip("Turns every sound on this page up or down together");

		CollapsibleSection ui = stack.add(new CollapsibleSection("Interface"));
		ui.row("Interface sounds", Toggle.of(Modules.SETTINGS.uiSounds)).tooltip("Clicks, switches and menu sounds in Stellar's screens");
		ui.row("Volume", Slider.of(Modules.SETTINGS.uiVolume));
		ui.row("Hover and typing sounds", Toggle.of(Modules.SETTINGS.hoverSounds));
		ui.row("Sound pack", Dropdown.of(s.uiPack)).tooltip("Stellar is the original set. Soft, Clicky and Retro are other sets made for Stellar");
		ui.row("Try it", new ControlRow(
			try_("Click", Sfx.Event.CLICK), try_("Switch", Sfx.Event.TOGGLE_ON), try_("Open", Sfx.Event.OPEN),
			try_("Notify", Sfx.Event.NOTIFY), try_("Success", Sfx.Event.SUCCESS), try_("Error", Sfx.Event.ERROR)));

		CollapsibleSection combat = stack.add(new CollapsibleSection("Combat"));
		combat.row("Combat sounds", Toggle.of(s.combat)).tooltip("Hit and kill sounds");
		combat.row("Volume", Slider.of(s.combatVolume));
		combat.row("Hit sound", new ControlRow(Dropdown.of(Modules.HIT_EFFECTS.sound),
			preview(() -> Modules.HIT_EFFECTS.preview(Modules.HIT_EFFECTS.sound.get())))).tooltip(needs(Modules.HIT_EFFECTS));
		combat.row("Critical hit sound", new ControlRow(Dropdown.of(Modules.HIT_EFFECTS.critSound),
			preview(() -> Modules.HIT_EFFECTS.preview(Modules.HIT_EFFECTS.critSound.get())))).tooltip(needs(Modules.HIT_EFFECTS));
		combat.row("Hit sound volume", Slider.of(Modules.HIT_EFFECTS.volume));
		combat.row("Pitch rises with your combo", Toggle.of(Modules.HIT_EFFECTS.comboPitch));
		combat.row("Kill sound", new ControlRow(Toggle.of(Modules.KILL_EFFECTS.sound),
			preview(() -> Modules.KILL_EFFECTS.previewSound(Modules.KILL_EFFECTS.effect.get())))).tooltip(needs(Modules.KILL_EFFECTS));

		CollapsibleSection alerts = stack.add(new CollapsibleSection("Alerts"));
		alerts.row("Alert sounds", Toggle.of(s.alerts)).tooltip("Potion and low health warnings");
		alerts.row("Volume", Slider.of(s.alertsVolume));
		alerts.row("Potion running out", new ControlRow(Toggle.of(Modules.POTION_ALERTS.sound),
			preview(com.stellarclient.pvp.PotionAlertsModule::playSound))).tooltip(needs(Modules.POTION_ALERTS));
		BooleanSetting lowHealth = com.stellarclient.hud.modules.LowHealthModule.SOUND;
		Module lowHealthModule = Modules.byId("low_health");
		if (lowHealth != null) {
			alerts.row("Low health", new ControlRow(Toggle.of(lowHealth),
				preview(com.stellarclient.hud.modules.LowHealthModule::playSound))).tooltip(lowHealthModule == null ? null : needs(lowHealthModule));
		}

		CollapsibleSection music = stack.add(new CollapsibleSection("Music"));
		com.stellarclient.music.CustomMusicModule cm = Modules.CUSTOM_MUSIC;
		music.row("Custom Music", new Toggle(() -> cm.enabled, v -> {
			cm.setEnabled(v);
			StellarConfig.save();
		})).tooltip("Your own OGG, MP3 and WAV files instead of Minecraft's music. More options on the Custom Music page");
		music.row("Volume", Slider.of(cm.volume)).tooltip("On top of Minecraft's Music slider");
		music.row("Music folder", small(Button.secondary("Open folder", com.stellarclient.music.CustomMusic::openFolder)));

		CollapsibleSection chat = stack.add(new CollapsibleSection("Chat and notifications"));
		chat.row("Chat and notification sounds", Toggle.of(s.notifications)).tooltip("Mentions, private messages, friend and party toasts");
		chat.row("Volume", Slider.of(s.notificationsVolume));
		chat.row("Mention", new ControlRow(Toggle.of(Modules.CHAT.mentionSound), Dropdown.of(Modules.CHAT.mentionSoundType),
			preview(() -> com.stellarclient.chat.StellarChat.play(Modules.CHAT.mentionSoundType.get()))));
		chat.row("Private message", new ControlRow(Toggle.of(Modules.CHAT.messageSound), Dropdown.of(Modules.CHAT.messageSoundType),
			preview(() -> com.stellarclient.chat.StellarChat.play(Modules.CHAT.messageSoundType.get()))));
		chat.row("Friend comes online", preview(() -> com.stellarclient.social.Notifications.chime(true)));
		chat.row("Message and party toasts", preview(() -> com.stellarclient.social.Notifications.chime(false)));
	}

	private Button try_(String label, Sfx.Event event) {
		return small(Button.ghost(label, () -> Sfx.preview(event, Modules.SOUNDS.uiPack.get())));
	}

	/** A "Preview" button that plays the sound as it would be heard (silent when that kind is off or at 0). */
	private static Button preview(Runnable play) {
		Button b = small(Button.secondary("Preview", play));
		b.tooltip("Play this sound now");
		return b;
	}

	private static Button small(Button b) {
		b.size(b.prefWidth(), Tokens.H_SMALL);
		return b;
	}

	private static String needs(Module m) {
		return "Plays when the " + m.name() + " mod is on";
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
	public void onClose() {
		StellarConfig.save();
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	static final class Divider extends Node {
		@Override
		protected void draw(Ctx c) {
			Paint.hline(c.g, x, y, w, 1, Tokens.HAIRLINE);
		}
	}
}
