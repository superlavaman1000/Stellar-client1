package com.stellarclient.practice;

import com.stellarclient.practice.dojo.OrbitAddons;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
//? if !=1.21.6
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.PlayerSkin;
import static net.minecraft.ChatFormatting.*;

/**
 * How the practice bot (FixzyTheBot in duels, KremyryTheTrainer in the drills) looks on your screen: it wears your own skin (in singleplayer, where
 * it is your local sparring partner) and its name tag shows its health. These were the Fixzy-Orbit and
 * Fixzy-Hearts add-ons; when those jars are still installed they do it instead.
 */
public final class BotLook {
	/** The bot's identity, the same as in Rival. */
	public static final UUID BOT = UUID.fromString("ce83e929-2c0a-3d26-88bf-537e72f289dc");
	public static final String NAME = "FixzyTheBot";
	/** In the drills it is the trainer: KremyryTrainer underneath (16 characters at most), KremyryTheTrainer on its name tag. */
	public static final String TRAINER = "KremyryTrainer", TRAINER_NAME = "KremyryTheTrainer";

	private static boolean bot(String name) {
		return NAME.equals(name) || TRAINER.equals(name);
	}

	private BotLook() {
	}

	private static boolean local() {
		Minecraft mc = Minecraft.getInstance();
		return mc != null && mc.hasSingleplayerServer() && mc.player != null;
	}

	/** Your skin for the bot's player info, or null to leave it alone. */
	public static PlayerSkin skin(PlayerInfo info) {
		if (OrbitAddons.LOOK || !BOT.equals(info.getProfile().id()) || !bot(info.getProfile().name()) || !local()) return null;
		return Minecraft.getInstance().player.getSkin();
	}

	/** The bot's name tag with its health: a heart, current/max HP and any absorption. */
	//? if !=1.21.6
	public static Component health(Avatar avatar, Component nameTag) {
	//? else
	//public static Component health(net.minecraft.world.entity.LivingEntity avatar, Component nameTag) {
		if (nameTag == null || !BOT.equals(avatar.getUUID()) || !local()) return nameTag;
		String name = avatar.getName().getString();
		if (!bot(name)) return nameTag;
		if (TRAINER.equals(name)) nameTag = Component.literal(TRAINER_NAME).withStyle(nameTag.getStyle());
		if (OrbitAddons.HEARTS) return nameTag;
		int hp = (int) Math.ceil(avatar.getHealth()), max = (int) Math.ceil(avatar.getMaxHealth()), extra = (int) Math.ceil(avatar.getAbsorptionAmount());
		var color = hp * 4 <= max ? RED : hp * 2 <= max ? YELLOW : GREEN;
		var tag = Component.empty().append(nameTag)
			.append(Component.literal("  ♥ ").withStyle(RED))
			.append(Component.literal(hp + "/" + max).withStyle(color));
		if (extra > 0) tag.append(Component.literal(" +" + extra).withStyle(GOLD));
		return tag;
	}
}
