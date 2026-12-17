package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.Theme;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;

/**
 * Active potion effects with level and time left; turns red in the last 10 seconds. Shown as a compact list,
 * or as cards in the style of the advancement pop-ups: the effect's icon, its name and how long it has left,
 * with a bar that runs down as it wears off.
 */
public class PotionEffectsModule extends HudModule {
	private static final Identifier CARD = Identifier.withDefaultNamespace("toast/advancement");
	private static final int CARD_W = 160, CARD_H = 32, CARD_GAP = 2;

	public final ModeSetting style = add(new ModeSetting("style", "Style", "List", "List", "Cards"));
	/** Hides vanilla's effect icons in the top-right corner while this module shows the effects. */
	public final BooleanSetting hideVanilla = add(new BooleanSetting("hide_vanilla", "Hide vanilla effect icons", true));
	/** The longest duration seen for each effect, so the card's bar can show how much is left. */
	private final Map<Object, Integer> longest = new HashMap<>();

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

	/** True when vanilla's effect icons should be skipped: this module is on, shown, and set to replace them. */
	public boolean hidesVanillaIcons() {
		return enabled && hideVanilla.get() && !com.stellarclient.hud.StellarHud.hidden;
	}

	private boolean cards() {
		return style.is("Cards");
	}

	@Override
	public int width(Minecraft mc) {
		if (cards()) return CARD_W;
		int w = 0;
		for (MobEffectInstance effect : effects(mc)) {
			w = Math.max(w, mc.font.width(name(effect) + "  " + time(mc, effect)));
		}
		return w + PAD_X * 2;
	}

	@Override
	public int height(Minecraft mc) {
		if (cards()) return Math.max(1, effects(mc).size()) * (CARD_H + CARD_GAP) - CARD_GAP;
		return effects(mc).size() * (mc.font.lineHeight + 2) + PAD_Y * 2 - 2;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		if (cards()) {
			renderCards(g, mc, left, top);
			return;
		}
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

	private void renderCards(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		List<MobEffectInstance> list = effects(mc);
		longest.keySet().removeIf(k -> list.stream().noneMatch(e -> e.getEffect().equals(k)));
		int y = top;
		for (MobEffectInstance effect : list) {
			g.blitSprite(RenderPipelines.GUI_TEXTURED, CARD, left, y, CARD_W, CARD_H);
			g.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite(effect.getEffect()), left + 7, y + 7, 18, 18);
			int effectColor = 0xFF000000 | effect.getEffect().value().getColor();
			boolean ending = !effect.isInfiniteDuration() && effect.getDuration() < 200;
			g.text(mc.font, name(effect), left + 30, y + 7, Theme.mix(effectColor, 0xFFFFFFFF, 0.35f), false);
			String time = effect.isInfiniteDuration() ? "No time limit" : time(mc, effect) + " left";
			g.text(mc.font, time, left + 30, y + 18, ending ? Theme.BAD : 0xFFFFFFFF, false);
			if (!effect.isInfiniteDuration()) {
				int max = Math.max(longest.getOrDefault(effect.getEffect(), 0), effect.getDuration());
				longest.put(effect.getEffect(), max);
				float left01 = max <= 0 ? 0 : effect.getDuration() / (float) max;
				int bw = CARD_W - 8;
				g.fill(left + 4, y + CARD_H - 4, left + 4 + bw, y + CARD_H - 3, 0x50000000);
				g.fill(left + 4, y + CARD_H - 4, left + 4 + Math.round(bw * left01), y + CARD_H - 3, ending ? Theme.BAD : effectColor);
			}
			y += CARD_H + CARD_GAP;
		}
	}
}
