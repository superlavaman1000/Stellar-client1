package com.stellarclient.mixin;
// Left out of the 1.21.6 family (stellar.mixins.exclude there): its target is 1.21.9+ or works differently.
//? if !=1.21.6 {

// Not on 1.21 to 1.21.2 (the classes it changes are newer): see docs/port/1.21.md and docs/port/1.21.2.md.
//? if >1.21.2 {
import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.pvp.PvpOptimizerModule;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** PvP Optimizer: tells the shield renderer whose shield it's drawing in third person, so it can colour it. */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
	@Inject(method = "submitArmWithItem", at = @At("HEAD"))
	// 1.21.9 and 1.21.10 don't pass the held stack.
	//? if !=1.21.9 {
	private void stellar$beginHeld(ArmedEntityRenderState state, ItemStackRenderState item, ItemStack itemStack, HumanoidArm arm,
		PoseStack poseStack, SubmitNodeCollector collector, int light, CallbackInfo ci) {
	//?} else {
	/*private void stellar$beginHeld(ArmedEntityRenderState state, ItemStackRenderState item, HumanoidArm arm,
		PoseStack poseStack, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		ItemStack itemStack = stellar$held(state, arm);
	*///?}
		PvpOptimizerModule.beginHeld(state instanceof AvatarRenderState avatar ? avatar.id : -1, itemStack);
		if (state instanceof AvatarRenderState avatar) com.stellarclient.cosmetics.shield.ShieldSkins.beginHeld(avatar.id, itemStack);
	}

	@Inject(method = "submitArmWithItem", at = @At("RETURN"))
	private void stellar$endHeld(ArmedEntityRenderState state, ItemStackRenderState item, /*? if !=1.21.9 {*/ItemStack itemStack, /*?}*/HumanoidArm arm,
		PoseStack poseStack, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		PvpOptimizerModule.endHeld();
		com.stellarclient.cosmetics.shield.ShieldSkins.endHeld();
	}
	//? if =1.21.9 {

	/*// 1.21.9 and 1.21.10 don't pass the held stack: look it up on the player being drawn.
	private static ItemStack stellar$held(ArmedEntityRenderState state, HumanoidArm arm) {
		if (!(state instanceof AvatarRenderState avatar)) return ItemStack.EMPTY;
		net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
		net.minecraft.world.entity.Entity entity = level == null ? null : level.getEntity(avatar.id);
		return entity instanceof net.minecraft.world.entity.LivingEntity living ? living.getItemHeldByArm(arm) : ItemStack.EMPTY;
	}
	*///?}
}
//?}
//?}
