package com.stellarclient.compat.hud;

//? if =1.21.5 {
/*import net.fabricmc.fabric.api.client.rendering.v1.IdentifiedLayer;
import net.minecraft.resources.ResourceLocation;

// 1.21.5 stand-in for Fabric's VanillaHudElements: the ids of 1.21.5 Fabric's IdentifiedLayer.
public final class VanillaHudElements {
	public static final ResourceLocation CROSSHAIR = IdentifiedLayer.CROSSHAIR;
	public static final ResourceLocation MOB_EFFECTS = IdentifiedLayer.STATUS_EFFECTS;
	public static final ResourceLocation BOSS_BAR = IdentifiedLayer.BOSS_BAR;
	public static final ResourceLocation SCOREBOARD = IdentifiedLayer.SCOREBOARD;
	public static final ResourceLocation TITLE_AND_SUBTITLE = IdentifiedLayer.TITLE_AND_SUBTITLE;
	public static final ResourceLocation CHAT = IdentifiedLayer.CHAT;
	public static final ResourceLocation PLAYER_LIST = IdentifiedLayer.PLAYER_LIST;
	public static final ResourceLocation SUBTITLES = IdentifiedLayer.SUBTITLES;
	public static final ResourceLocation HOTBAR_AND_BARS = IdentifiedLayer.HOTBAR_AND_BARS;

	private VanillaHudElements() {
	}
}
*///?}
