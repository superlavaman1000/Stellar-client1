//? if >=1.21.5 {
package com.stellarclient.mixin;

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
//?} else if !=1.21.2 {
/*package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.pvp.ShieldFixesModule;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 1.21.4: PlayerRenderer.getArmPose(Player, ItemStack, InteractionHand).
@Mixin(PlayerRenderer.class)
public abstract class ShieldFixPoseMixin {
	@ModifyReturnValue(method = "getArmPose(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/client/model/HumanoidModel$ArmPose;", at = @At("RETURN"))
	private static HumanoidModel.ArmPose stellar$shieldPose(HumanoidModel.ArmPose pose, Player player, ItemStack itemInHand, InteractionHand hand) {
		return ShieldFixesModule.armPose(player, itemInHand, hand, pose);
	}
}
*///?}
