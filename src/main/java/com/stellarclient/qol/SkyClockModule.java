package com.stellarclient.qol;

import com.stellarclient.hud.TextModule;
import com.stellarclient.module.Category;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import java.util.Locale;
import net.minecraft.client.Minecraft;

/** World Clock: the time in the world, how long until night falls or morning comes, and the moon's phase. */
public class SkyClockModule extends TextModule {
	/** When beds start working and when the sun is up again, in ticks of the day. */
	private static final int DUSK = 12542, DAWN = 23460, DAY = 24000;
	private static final String[] MOONS = {"Full moon", "Waning gibbous", "Last quarter", "Waning crescent", "New moon", "Waxing crescent", "First quarter", "Waxing gibbous"};

	public final ModeSetting format = add(new ModeSetting("format", "Format", "24-hour", "24-hour", "12-hour"));
	public final BooleanSetting countdown = add(new BooleanSetting("countdown", "Time until night or morning", true));
	public final BooleanSetting moon = add(new BooleanSetting("moon", "Moon phase", false));

	private long lastTime = -1;
	/** Ticks since the world's clock last moved: a server that stopped the time gets no countdown. */
	private int stopped;

	public SkyClockModule() {
		super("sky_clock", "World Clock", "The time in the world, how long until night or morning, and the moon's phase.", Category.WORLD, 4, 200, true);
	}

	@Override
	public void tick(Minecraft mc) {
		if (!enabled || mc.level == null || mc.isPaused()) return;
		long now = mc.level.getOverworldClockTime();
		stopped = now == lastTime ? stopped + 1 : 0;
		lastTime = now;
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		// the Nether and the End have no days
		return mc.player != null && mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD;
	}

	/** The clock's time at a tick of the day (0 is six in the morning). */
	public static String clock(long time, boolean day24) {
		int t = (int) Math.floorMod(time + 6000, (long) DAY);
		int h = t / 1000, m = t % 1000 * 60 / 1000;
		if (day24) return String.format(Locale.ROOT, "%02d:%02d", h, m);
		return (h % 12 == 0 ? 12 : h % 12) + String.format(Locale.ROOT, ":%02d ", m) + (h < 12 ? "AM" : "PM");
	}

	/** "night in 3:20" or "morning in 1:05". */
	public static String until(long time) {
		int t = (int) Math.floorMod(time, (long) DAY);
		boolean night = t >= DUSK && t < DAWN;
		int s = (night ? DAWN - t : Math.floorMod(DUSK - t, DAY)) / 20;
		return (night ? "morning in " : "night in ") + s / 60 + ":" + String.format(Locale.ROOT, "%02d", s % 60);
	}

	public static String moon(long time) {
		return MOONS[(int) Math.floorMod(Math.floorDiv(time, (long) DAY), 8L)];
	}

	@Override
	protected String value(Minecraft mc) {
		return clock(mc.level.getOverworldClockTime(), format.is("24-hour"));
	}

	@Override
	protected String label(Minecraft mc) {
		long time = mc.level.getOverworldClockTime();
		String text = countdown.get() && stopped < 40 ? until(time) : "";
		if (moon.get()) text += (text.isEmpty() ? "" : " · ") + moon(time);
		return text;
	}
}
