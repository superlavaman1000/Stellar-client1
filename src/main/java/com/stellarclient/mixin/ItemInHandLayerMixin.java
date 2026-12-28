package com.stellarclient.mixin;

//? if <=1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21 to 1.21.3: renderArmWithItem gets the stack itself, and the entity (1.21) or its render state (1.21.2).
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
	//? if <1.21.2 {
	/^@Inject(method = "renderArmWithItem", at = @At("HEAD"))
	private void stellar$beginHeld(net.minecraft.world.entity.LivingEntity entity, ItemStack itemStack, ItemDisplayContext context, HumanoidArm arm,
		PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		int id = entity instanceof net.minecraft.world.entity.player.Player ? entity.getId() : -1;
	^///?} else {
	@Inject(method = "renderArmWithItem", at = @At("HEAD"))
	private void stellar$beginHeld(net.minecraft.client.renderer.entity.state.LivingEntityRenderState state, net.minecraft.client.resources.model.BakedModel model,
		ItemStack itemStack, ItemDisplayContext context, HumanoidArm arm, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		int id = state instanceof net.minecraft.client.renderer.entity.state.PlayerRenderState player ? player.id : -1;
	//?}
		com.stellarclient.pvp.ShieldColorsModule.beginHeld(id, itemStack);
		if (id != -1) com.stellarclient.cosmetics.shield.ShieldSkins.beginHeld(id, itemStack);
	}

	@Inject(method = "renderArmWithItem", at = @At("RETURN"))
	private void stellar$endHeld(CallbackInfo ci) {
		com.stellarclient.pvp.ShieldColorsModule.endHeld();
		com.stellarclient.cosmetics.shield.ShieldSkins.endHeld();
	}
}
*///?} else if <1.21.9 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.pvp.PvpOptimizerModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Before 1.21.9: renderArmWithItem, and the render state has no item stacks, so the stack comes from the entity.
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
	@Inject(method = "renderArmWithItem", at = @At("HEAD"))
	private void stellar$beginHeld(ArmedEntityRenderState state, ItemStackRenderState item, HumanoidArm arm, PoseStack poseStack,
		MultiBufferSource buffers, int light, CallbackInfo ci) {
		int id = state instanceof PlayerRenderState player ? player.id : -1;
		ItemStack itemStack = ItemStack.EMPTY;
		Minecraft mc = Minecraft.getInstance();
		if (id != -1 && mc.level != null && mc.level.getEntity(id) instanceof LivingEntity living) itemStack = living.getItemHeldByArm(arm);
		// the wardrobe preview (no entity) holds a shield on its off arm only while showing shield skins
		else if (id == com.stellarclient.cosmetics.PreviewAvatar.ID && arm == HumanoidArm.LEFT && !item.isEmpty()) itemStack = new ItemStack(net.minecraft.world.item.Items.SHIELD);
		com.stellarclient.pvp.ShieldColorsModule.beginHeld(id, itemStack);
		if (id != -1) com.stellarclient.cosmetics.shield.ShieldSkins.beginHeld(id, itemStack);
	}

	@Inject(method = "renderArmWithItem", at = @At("RETURN"))
	private void stellar$endHeld(ArmedEntityRenderState state, ItemStackRenderState item, HumanoidArm arm, PoseStack poseStack,
		MultiBufferSource buffers, int light, CallbackInfo ci) {
		com.stellarclient.pvp.ShieldColorsModule.endHeld();
		com.stellarclient.cosmetics.shield.ShieldSkins.endHeld();
	}
}
*///?} else if >1.21.2 {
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
		com.stellarclient.pvp.ShieldColorsModule.beginHeld(state instanceof AvatarRenderState avatar ? avatar.id : -1, itemStack);
		if (state instanceof AvatarRenderState avatar) com.stellarclient.cosmetics.shield.ShieldSkins.beginHeld(avatar.id, itemStack);
	}

	@Inject(method = "submitArmWithItem", at = @At("RETURN"))
	private void stellar$endHeld(ArmedEntityRenderState state, ItemStackRenderState item, /*? if !=1.21.9 {*/ItemStack itemStack, /*?}*/HumanoidArm arm,
		PoseStack poseStack, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		com.stellarclient.pvp.ShieldColorsModule.endHeld();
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
