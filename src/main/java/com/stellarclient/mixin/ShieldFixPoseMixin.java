package com.stellarclient.mixin;

// Not on 1.21 to 1.21.2 (the classes it changes are newer): see docs/port/1.21.md and docs/port/1.21.2.md.
//? if >1.21.2 {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.pvp.ShieldFixesModule;
import net.minecraft.client.model.HumanoidModel;
//? if !=1.21.4 && !=1.21.6 {
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
//?} else {
/*import net.minecraft.client.renderer.entity.player.PlayerRenderer;
*///?}
import net.minecraft.world.InteractionHand;
//? if !=1.21.4 && !=1.21.6 {
import net.minecraft.world.entity.Avatar;
//?} else {
/*import net.minecraft.world.entity.player.Player;
*///?}
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Shield Fixes: a player blocking with a shield gets the raised-shield arm pose. */
//? if !=1.21.4 && !=1.21.6 {
@Mixin(AvatarRenderer.class)
//?} else {
/*@Mixin(PlayerRenderer.class)
*///?}
public abstract class ShieldFixPoseMixin {
	//? if !=1.21.4 && !=1.21.6 {
	@ModifyReturnValue(method = "getArmPose(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/client/model/HumanoidModel$ArmPose;", at = @At("RETURN"))
	private static HumanoidModel.ArmPose stellar$shieldPose(HumanoidModel.ArmPose pose, Avatar avatar, ItemStack itemInHand, InteractionHand hand) {
		return ShieldFixesModule.armPose(avatar, itemInHand, hand, pose);
	//?} else {
	/*@ModifyReturnValue(method = "getArmPose(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/client/model/HumanoidModel$ArmPose;", at = @At("RETURN"))
	private static HumanoidModel.ArmPose stellar$shieldPose(HumanoidModel.ArmPose pose, Player player, ItemStack itemInHand, InteractionHand hand) {
		return ShieldFixesModule.armPose(player, itemInHand, hand, pose);
	*///?}
	}
}
//?}
