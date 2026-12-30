package com.stellarclient.qol;

import com.stellarclient.hud.TextModule;
import com.stellarclient.module.Category;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.sound.StellarAudio;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;

/** Inventory Full: says when no slot is free any more (or only a few are), so you don't leave drops behind. */
public class InventoryFullModule extends TextModule {
	private static final int SLOTS = 36;

	public final NumberSetting early = add(new NumberSetting("early", "Also warn when this few slots are free", 0, 0, 9, 1, ""));
	public final BooleanSetting sound = add(new BooleanSetting("sound", "Sound when it fills up", false));

	private int free = SLOTS;

	public InventoryFullModule() {
		super("inventory_full", "Inventory Full", "Warns when your inventory has no free slots left.", Category.INVENTORY, 4, 40, true);
	}

	/** Empty slots in the inventory and hotbar. */
	public static int free(Minecraft mc) {
		int n = 0;
		for (int i = 0; i < SLOTS; i++) if (mc.player.getInventory().getItem(i).isEmpty()) n++;
		return n;
	}

	@Override
	public void tick(Minecraft mc) {
		if (!enabled || mc.player == null) {
			free = SLOTS;
			return;
		}
		int now = free(mc);
		if (now == 0 && free > 0 && sound.get()) StellarAudio.play(StellarAudio.Kind.ALERTS, SoundEvents.NOTE_BLOCK_BASS.value(), 0.8f, 0.6f);
		free = now;
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return mc.player != null && free <= early.get() && !mc.player.getAbilities().instabuild && !mc.player.isSpectator();
	}

	@Override
	protected String value(Minecraft mc) {
		return free == 0 ? "Inventory full" : free + (free == 1 ? " slot" : " slots");
	}

	@Override
	protected String label(Minecraft mc) {
		return free == 0 ? "" : "left";
	}
}
