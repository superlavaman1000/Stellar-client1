package com.stellarclient.pvp;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/** Shows how many totems each player has popped, after their name: "Steve -2". */
public class NametagPopsModule extends Module {
	public NametagPopsModule() {
		super("nametag_pops", "Totem Pops on Nametags", "Shows how many totems every player around you has popped, after their name, like -2. The count starts over when they die.", Category.PVP, false);
	}

	public Component decorate(Entity entity, Component name) {
		if (!enabled || name == null) return name;
		int pops = CombatTracker.totemPops(entity);
		if (pops <= 0) return name;
		ChatFormatting color = pops >= 5 ? ChatFormatting.DARK_RED : pops >= 3 ? ChatFormatting.RED : ChatFormatting.GOLD;
		return name.copy().append(Component.literal(" -" + pops).withStyle(color, ChatFormatting.BOLD));
	}
}
