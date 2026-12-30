package com.stellarclient.qol;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.social.Notifications;
import net.minecraft.client.Minecraft;

/** Break Reminder: a friendly note after you've played for a while. Never in the middle of a fight. */
public class BreakReminderModule extends Module {
	public final NumberSetting every = add(new NumberSetting("every", "Remind me every", 60, 15, 240, 15, " min"));

	private static final int QUIET = 20 * 10;
	/** Ticks played in a world, all together and since the last reminder; and since you were last hurt or hit someone. */
	private long played, since;
	private int calm;

	public BreakReminderModule() {
		super("break_reminder", "Break Reminder", "Reminds you to stretch and drink something after you've played for a while.", Category.ACCESSIBILITY, false);
	}

	@Override
	public void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || mc.isPaused()) return;
		played++;
		since++;
		calm = mc.player.hurtTime > 0 || mc.options.keyAttack.isDown() ? 0 : calm + 1;
		if (!enabled || since < every.get() * 60 * 20 || calm < QUIET) return;
		since = 0;
		Notifications.toast("Time for a break", "You've played " + length(played / 20) + ". Stretch and drink some water.", 0xFF38BDF8);
	}

	/** "45 minutes", "1 hour", "2 hours 15 minutes". */
	public static String length(long seconds) {
		long m = seconds / 60, h = m / 60;
		m %= 60;
		String hours = h == 0 ? "" : h + (h == 1 ? " hour" : " hours"), minutes = m == 0 && h > 0 ? "" : m + (m == 1 ? " minute" : " minutes");
		return hours + (hours.isEmpty() || minutes.isEmpty() ? "" : " ") + minutes;
	}
}
