package com.stellarclient.compat.mc121.state;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*// The 26.3 ArmedEntityRenderState, filled from the entity on 1.21.
public class ArmedEntityRenderState extends LivingEntityRenderState {
	public net.minecraft.world.item.ItemStack leftHandItemStack = net.minecraft.world.item.ItemStack.EMPTY;
	public net.minecraft.world.item.ItemStack rightHandItemStack = net.minecraft.world.item.ItemStack.EMPTY;
	// 1.21 has no item render state: the held item is drawn from the stack.
	public final Object leftHandItemState = new Object();
	public net.minecraft.client.model.HumanoidModel.ArmPose leftArmPose = net.minecraft.client.model.HumanoidModel.ArmPose.EMPTY;
	public net.minecraft.client.model.HumanoidModel.ArmPose rightArmPose = net.minecraft.client.model.HumanoidModel.ArmPose.EMPTY;
}
*///?}
