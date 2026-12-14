package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.Theme;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;

/** Active potion effects with level and time left; turns red in the last 10 seconds. */
public class PotionEffectsModule extends HudModule {
	private static final String[] NUMERALS = {"", " II", " III", " IV", " V", " VI", " VII", " VIII", " IX", " X"};
	private static final int PAD_X = 5;
	private static final int PAD_Y = 3;

	public PotionEffectsModule() {
		super("potion_effects", "Potion Effects", "Active effects with level and time left.", 4, 140, false, false);
	}

	private List<MobEffectInstance> effects(Minecraft mc) {
		List<MobEffectInstance> list = new ArrayList<>();
		if (mc.player == null) return list;
		for (MobEffectInstance effect : mc.player.getActiveEffects()) {
			if (effect.isVisible()) list.add(effect);
		}
		return list;
	}

	private static String name(MobEffectInstance effect) {
		int amp = effect.getAmplifier();
		String level = amp >= 0 && amp < NUMERALS.length ? NUMERALS[amp] : " " + (amp + 1);
		return effect.getEffect().value().getDisplayName().getString() + level;
	}

	private static String time(Minecraft mc, MobEffectInstance effect) {
		float tickRate = mc.level != null ? mc.level.tickRateManager().tickrate() : 20f;
		return MobEffectUtil.formatDuration(effect, 1f, tickRate).getString();
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return !effects(mc).isEmpty();
	}

	@Override
	public int width(Minecraft mc) {
		int w = 0;
		for (MobEffectInstance effect : effects(mc)) {
			w = Math.max(w, mc.font.width(name(effect) + "  " + time(mc, effect)));
		}
		return w + PAD_X * 2;
	}

	@Override
	public int height(Minecraft mc) {
		return effects(mc).size() * (mc.font.lineHeight + 2) + PAD_Y * 2 - 2;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		int w = width(mc);
		accentPanel(g, left, top, w, height(mc));
		int y = top + PAD_Y;
		for (MobEffectInstance effect : effects(mc)) {
			String name = name(effect);
			String time = time(mc, effect);
			int effectColor = 0xFF000000 | effect.getEffect().value().getColor();
			boolean ending = !effect.isInfiniteDuration() && effect.getDuration() < 200;
			g.text(mc.font, name, left + PAD_X, y, effectColor, true);
			g.text(mc.font, time, left + w - PAD_X - mc.font.width(time), y, ending ? Theme.BAD : Theme.withAlpha(text(), 0xCC), true);
			y += mc.font.lineHeight + 2;
		}
	}
}
