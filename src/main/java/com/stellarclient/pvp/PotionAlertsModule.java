package com.stellarclient.pvp;

import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.social.Notifications;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;

/** Warns you a few seconds before a potion effect runs out, so you can drink again in time. */
public class PotionAlertsModule extends Module {
	public final NumberSetting seconds = add(new NumberSetting("seconds", "Warn this long before", 5, 2, 30, 1, "s"));
	public final BooleanSetting beneficialOnly = add(new BooleanSetting("beneficial_only", "Only good effects", true));
	public final BooleanSetting sound = add(new BooleanSetting("sound", "Play a sound", true));

	/** Effects already warned about, so each one alerts once until you drink it again. */
	private final Set<String> warned = new HashSet<>();

	public PotionAlertsModule() {
		super("potion_alerts", "Potion Alerts", "A toast and a sound a few seconds before a potion effect wears off.", Category.PVP, true);
	}

	@Override
	public void tick(Minecraft mc) {
		if (!enabled || mc.player == null) {
			warned.clear();
			return;
		}
		int threshold = (int) Math.round(seconds.get() * 20);
		Set<String> active = new HashSet<>();
		for (MobEffectInstance effect : mc.player.getActiveEffects()) {
			MobEffect type = effect.getEffect().value();
			if (effect.isInfiniteDuration() || (beneficialOnly.get() && !type.isBeneficial())) continue;
			String key = effect.getEffect().getRegisteredName() + "#" + effect.getAmplifier();
			active.add(key);
			if (effect.getDuration() > threshold) {
				warned.remove(key);
			} else if (effect.getDuration() > 0 && warned.add(key)) {
				alert(mc, effect, type);
			}
		}
		warned.retainAll(active);
	}

	private void alert(Minecraft mc, MobEffectInstance effect, MobEffect type) {
		String name = type.getDisplayName().getString() + (effect.getAmplifier() > 0 ? " " + roman(effect.getAmplifier() + 1) : "");
		int secondsLeft = Math.max(1, (effect.getDuration() + 19) / 20);
		Notifications.toast(name + " is ending", secondsLeft + (secondsLeft == 1 ? " second" : " seconds") + " left", type.isBeneficial() ? Theme.CYAN : 0xFFF87171);
		if (sound.get()) playSound();
	}

	/** The alert's bell (also the Sounds page's preview). */
	public static void playSound() {
		com.stellarclient.sound.StellarAudio.play(com.stellarclient.sound.StellarAudio.Kind.ALERTS, SoundEvents.NOTE_BLOCK_BELL.value(), 0.8f, 0.25f);
	}

	static String roman(int n) {
		return switch (n) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			case 5 -> "V";
			default -> String.valueOf(n);
		};
	}
}
