package com.stellarclient.pvp;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/** Shows how many totems each player has popped, after their name: "Steve -2". */
public class NametagPopsModule extends Module {
	public final ModeSetting reset = add(new ModeSetting("reset", "Reset the count", "When they die",
		"When they die", "When you die", "When either dies", "Never"));
	public final ModeSetting format = add(new ModeSetting("format", "Shown as", "-2", "-2", "[2]", "2 pops", "x2"));
	public final BooleanSetting colors = add(new BooleanSetting("colors", "Redder with more pops", true));
	public final BooleanSetting bold = add(new BooleanSetting("bold", "Bold", true));
	public final BooleanSetting resetKey = add(new BooleanSetting("reset_key", "Reset key (bind \"Reset totem pop counts\" in Controls or Stellar Keybinds)", true));
	public final BooleanSetting resetNotice = add(new BooleanSetting("reset_notice", "Show a note when the key resets the counts", true));
	public final BooleanSetting self = add(new BooleanSetting("self", "Show on your own nametag too", true));

	public NametagPopsModule() {
		super("nametag_pops", "Totem Pops on Nametags",
			"Shows how many totems every player around you has popped, after their name, like -2. You choose when the count starts over.",
			Category.PVP, false);
	}

	/** Clears every count by hand. Unbound until you pick a key. */
	public static final net.minecraft.client.KeyMapping RESET = com.stellarclient.input.Keybinds.controls("key.stellar.reset_totem_pops",
		com.mojang.blaze3d.platform.InputConstants.UNKNOWN.getValue());

	@Override
	public void tick(net.minecraft.client.Minecraft mc) {
		boolean pressed = false;
		while (RESET.consumeClick()) pressed = true;
		if (!pressed || !enabled || !resetKey.get() || mc.player == null) return;
		CombatTracker.clearTotemPops();
		if (resetNotice.get()) com.stellarclient.social.Notifications.toast(name(), "Totem pop counts reset.", 0xFF5BE37A);
	}

	/** Whether someone else dying clears their own count. */
	public boolean resetsOnTheirDeath() {
		return reset.is("When they die") || reset.is("When either dies");
	}

	/** Whether you dying clears everyone's count. */
	public boolean resetsOnYourDeath() {
		return reset.is("When you die") || reset.is("When either dies");
	}

	/** The text added after a name for this many pops. */
	public String label(int pops) {
		return switch (format.get()) {
			case "[2]" -> "[" + pops + "]";
			case "2 pops" -> pops + (pops == 1 ? " pop" : " pops");
			case "x2" -> "x" + pops;
			default -> "-" + pops;
		};
	}

	public Component decorate(Entity entity, Component name) {
		if (!enabled || name == null) return name;
		if (!self.get() && entity == net.minecraft.client.Minecraft.getInstance().player) return name;
		int pops = CombatTracker.totemPops(entity);
		if (pops <= 0) return name;
		ChatFormatting color = !colors.get() ? ChatFormatting.GOLD : pops >= 5 ? ChatFormatting.DARK_RED : pops >= 3 ? ChatFormatting.RED : ChatFormatting.GOLD;
		var text = Component.literal(" " + label(pops)).withStyle(color);
		if (bold.get()) text = text.withStyle(ChatFormatting.BOLD);
		return name.copy().append(text);
	}
}
