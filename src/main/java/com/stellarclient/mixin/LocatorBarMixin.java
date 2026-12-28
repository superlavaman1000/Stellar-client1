package com.stellarclient.mixin;

// Not before 1.21.6 (the locator bar is newer): see docs/port/1.21.md, docs/port/1.21.2.md and docs/port/1.21.5.md.
//? if >=1.21.6 {
//? if !=1.21.4 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.stellarclient.module.Modules;
import java.util.UUID;
import net.minecraft.client.Minecraft;
//? if >=1.21.9
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
//? if >=26.2 {
import net.minecraft.client.gui.contextualbar.LocatorBar;
//?} else
/*import net.minecraft.client.gui.contextualbar.LocatorBarRenderer;*/
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.waypoints.TrackedWaypoint;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Locator Heads: a player's face in place of their coloured locator bar dot (see LocatorHeadsModule). */
//? if >=26.2 {
@Mixin(LocatorBar.class)
//?} else
/*@Mixin(LocatorBarRenderer.class)*/
public class LocatorBarMixin {
	/** The dot: the only coloured sprite the bar draws per waypoint (the arrows and background have no colour). */
	//? if >=26.1 {
	@WrapOperation(method = "lambda$extractRenderState$1", at = @At(value = "INVOKE",
	//?} else
	/*@WrapOperation(method = "method_70870", at = @At(value = "INVOKE", // the per-waypoint lambda in render*/
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V"))
	private void stellar$head(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, int color,
		Operation<Void> original, @Local(argsOnly = true) TrackedWaypoint waypoint) {
		PlayerSkin skin = Modules.LOCATOR_HEADS.enabled ? stellar$skin(waypoint) : null;
		if (skin == null) {
			original.call(g, pipeline, sprite, x, y, w, h, color);
			return;
		}
		// The face fills the dot's 9x9 square; the outline sits just around it, in the dot's colour.
		if (Modules.LOCATOR_HEADS.outline.get()) g.fill(x - 1, y - 1, x + w + 1, y + h + 1, color | 0xFF000000);
		else g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000);
		PlayerFaceExtractor.extractRenderState(g, skin, x, y, w);
	}

	/** The skin of the player (or mannequin) a waypoint stands for, or null for anything else (a dot as usual). */
	@Unique
	private static PlayerSkin stellar$skin(TrackedWaypoint waypoint) {
		UUID uuid = waypoint.id().left().orElse(null);
		Minecraft mc = Minecraft.getInstance();
		if (uuid == null || mc.getConnection() == null) return null;
		PlayerInfo info = mc.getConnection().getPlayerInfo(uuid);
		if (info != null) return info.getSkin();
		//? if >=1.21.9 {
		if (mc.level != null && mc.level.getEntity(uuid) instanceof ClientAvatarEntity avatar) return avatar.getSkin();
		//?} else
		/*if (mc.level != null && mc.level.getEntity(uuid) instanceof net.minecraft.client.player.AbstractClientPlayer avatar) return avatar.getSkin();*/
		return null;
	}
}
//?}
//?}
