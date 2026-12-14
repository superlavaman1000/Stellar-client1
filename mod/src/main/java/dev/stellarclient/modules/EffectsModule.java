package dev.stellarclient.modules;

import dev.stellarclient.core.Anchor;
import dev.stellarclient.core.WidgetLayout;
import dev.stellarclient.module.Category;
import dev.stellarclient.module.HudModule;
import dev.stellarclient.module.Setting;
import dev.stellarclient.module.Size;
import dev.stellarclient.ui.Theme;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Active potion effects with amplifier, time left and an expiry warning. Replaces vanilla's corner icons. */
public final class EffectsModule extends HudModule {
	private static final int ROW = 20;
	private final List<MobEffectInstance> rows = new ArrayList<>();
	private final List<MobEffectInstance> sample = List.of(
		new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 95, 1),
		new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 8, 0),
		new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MobEffectInstance.INFINITE_DURATION, 0));

	public EffectsModule() {
		super("effects", "Potion Effects", "Active effects with level and time left.", Category.PVP, "E");
		add(Setting.choice("sort", "Sort by", "time", "time", "Time left", "name", "Name"));
		add(Setting.integer("warn", "Expiry warning", 10, 0, 30, 1, "s"));
		add(Setting.bool("icons", "Icons", true));
	}

	@Override
	public boolean enabledByDefault() {
		return true;
	}

	@Override
	public WidgetLayout defaultLayout() {
		return new WidgetLayout(Anchor.TOP_RIGHT, 8, 8);
	}

	@Override
	public Size measure(Minecraft mc, Font font, boolean allowSample) {
		rows.clear();
		setShowingSample(false);
		if (mc.player != null) {
			for (MobEffectInstance e : mc.player.getActiveEffects()) {
				if (e.showIcon()) {
					rows.add(e);
				}
			}
		}
		if (rows.isEmpty()) {
			if (!allowSample) {
				return null;
			}
			rows.addAll(sample);
			setShowingSample(true);
		}
		if (get("sort").equals("name")) {
			rows.sort(Comparator.comparing(e -> name(e)));
		} else {
			rows.sort(Comparator.comparingInt(e -> e.isInfiniteDuration() ? Integer.MAX_VALUE : e.getDuration()));
		}
		int textW = 0;
		for (MobEffectInstance e : rows) {
			textW = Math.max(textW, Math.max(font.width(name(e)), font.width(time(e))));
		}
		int iconW = bool("icons") ? 20 : 0;
		return new Size(iconW + textW + 6, rows.size() * ROW + 2);
	}

	@Override
	public void render(GuiGraphics g, Minecraft mc, Font font, Size size) {
		background(g, size.w(), size.h());
		boolean icons = bool("icons");
		int y = 1;
		for (MobEffectInstance e : rows) {
			int x = 3;
			if (icons) {
				g.blit(2, y + 1, 0, 18, 18, mc.getMobEffectTextures().get(e.getEffect()));
				x = 22;
			}
			text(g, font, name(e), x, y + 1, Theme.TEXT);
			text(g, font, time(e), x, y + 10, timeColor(e));
			y += ROW;
		}
	}

	private static String name(MobEffectInstance e) {
		String n = e.getEffect().value().getDisplayName().getString();
		int amp = e.getAmplifier();
		return amp > 0 ? n + " " + roman(amp + 1) : n;
	}

	private static String time(MobEffectInstance e) {
		if (e.isInfiniteDuration()) {
			return "∞";
		}
		int secs = e.getDuration() / 20;
		return secs / 60 + ":" + String.format("%02d", secs % 60);
	}

	private int timeColor(MobEffectInstance e) {
		if (e.isInfiniteDuration()) {
			return Theme.TEXT_2;
		}
		int secs = e.getDuration() / 20;
		if (secs <= 3) {
			return Theme.ERROR;
		}
		return secs <= integer("warn") ? Theme.WARNING : Theme.TEXT_2;
	}

	static String roman(int n) {
		String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
		return n >= 0 && n < r.length ? r[n] : Integer.toString(n);
	}
}
