package com.stellarclient.compat.mc121.hud;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import net.minecraft.resources.ResourceLocation;

// The 26.3 Fabric API names of Minecraft's HUD layers that Stellar hooks; HudMixin (1.21) runs them.
public final class VanillaHudElements {
	private VanillaHudElements() {
	}

	public static final ResourceLocation CROSSHAIR = id("crosshair");
	public static final ResourceLocation MOB_EFFECTS = id("mob_effects");
	public static final ResourceLocation BOSS_BAR = id("boss_bar");
	public static final ResourceLocation SCOREBOARD = id("scoreboard");
	public static final ResourceLocation TITLE_AND_SUBTITLE = id("title_and_subtitle");
	public static final ResourceLocation CHAT = id("chat");
	public static final ResourceLocation PLAYER_LIST = id("player_list");
	public static final ResourceLocation HOTBAR = id("hotbar");

	private static ResourceLocation id(String path) {
		return ResourceLocation.withDefaultNamespace(path);
	}
}
*///?}
