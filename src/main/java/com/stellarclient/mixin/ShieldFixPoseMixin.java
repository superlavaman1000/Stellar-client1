package com.stellarclient.mixin;

// Not on 1.21 to 1.21.2 (the classes it changes are newer): see docs/port/1.21.md and docs/port/1.21.2.md.
//? if >1.21.2 {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.pvp.ShieldFixesModule;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Shield Fixes: a player blocking with a shield gets the raised-shield arm pose. */
@Mixin(AvatarRenderer.class)
public abstract class ShieldFixPoseMixin {
	@ModifyReturnValue(method = "getArmPose(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/client/model/HumanoidModel$ArmPose;", at = @At("RETURN"))
	private static HumanoidModel.ArmPose stellar$shieldPose(HumanoidModel.ArmPose pose, Avatar avatar, ItemStack itemInHand, InteractionHand hand) {
		return ShieldFixesModule.armPose(avatar, itemInHand, hand, pose);
	}
}
//?}
