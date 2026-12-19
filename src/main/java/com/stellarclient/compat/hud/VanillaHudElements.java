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
*///?} else if =1.21.4 {
/*import net.fabricmc.fabric.api.client.rendering.v1.IdentifiedLayer;
import net.minecraft.resources.Identifier;

// Fabric's VanillaHudElements (1.21.6 and newer) for older Minecraft: the ids of the vanilla HUD layers.
public final class VanillaHudElements {
	public static final Identifier MISC_OVERLAYS = IdentifiedLayer.MISC_OVERLAYS;
	public static final Identifier CROSSHAIR = IdentifiedLayer.CROSSHAIR;
	public static final Identifier HOTBAR_AND_BARS = IdentifiedLayer.HOTBAR_AND_BARS;
	public static final Identifier EXPERIENCE_LEVEL = IdentifiedLayer.EXPERIENCE_LEVEL;
	public static final Identifier MOB_EFFECTS = IdentifiedLayer.STATUS_EFFECTS;
	public static final Identifier BOSS_BAR = IdentifiedLayer.BOSS_BAR;
	public static final Identifier SLEEP = IdentifiedLayer.SLEEP;
	public static final Identifier DEMO_TIMER = IdentifiedLayer.DEMO_TIMER;
	public static final Identifier SCOREBOARD = IdentifiedLayer.SCOREBOARD;
	public static final Identifier OVERLAY_MESSAGE = IdentifiedLayer.OVERLAY_MESSAGE;
	public static final Identifier TITLE_AND_SUBTITLE = IdentifiedLayer.TITLE_AND_SUBTITLE;
	public static final Identifier CHAT = IdentifiedLayer.CHAT;
	public static final Identifier PLAYER_LIST = IdentifiedLayer.PLAYER_LIST;
	public static final Identifier SUBTITLES = IdentifiedLayer.SUBTITLES;

	private VanillaHudElements() {
	}
}
*///?}
