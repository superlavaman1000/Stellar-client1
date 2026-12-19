package com.stellarclient.compat.mc121.state;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

// The 26.3 LivingEntityRenderState, filled from the entity on 1.21.
public class LivingEntityRenderState extends EntityRenderState {
	public float bodyRot, yRot, xRot;
	public float scale = 1;
	public float walkAnimationPos, walkAnimationSpeed;
	public boolean isCrouching, isFallFlying;
	public float swimAmount;
	public float fallFlyingTicks;
	public ItemStack headEquipment = ItemStack.EMPTY, chestEquipment = ItemStack.EMPTY, legsEquipment = ItemStack.EMPTY,
		feetEquipment = ItemStack.EMPTY;

	public float fallFlyingScale() {
		return net.minecraft.util.Mth.clamp(fallFlyingTicks * fallFlyingTicks / 100.0F, 0.0F, 1.0F);
	}

	public void fill(LivingEntity e, float partialTick) {
		super.fill(e, partialTick);
		bodyRot = net.minecraft.util.Mth.rotLerp(partialTick, e.yBodyRotO, e.yBodyRot);
		yRot = net.minecraft.util.Mth.rotLerp(partialTick, e.yHeadRotO, e.yHeadRot) - bodyRot;
		xRot = e.getViewXRot(partialTick);
		scale = e.getScale();
		walkAnimationPos = e.walkAnimation.position(partialTick);
		walkAnimationSpeed = e.walkAnimation.speed(partialTick);
		isCrouching = e.isCrouching();
		isFallFlying = e.isFallFlying();
		swimAmount = e.getSwimAmount(partialTick);
		fallFlyingTicks = isFallFlying ? e.getFallFlyingTicks() + partialTick : 0;
		headEquipment = e.getItemBySlot(EquipmentSlot.HEAD);
		chestEquipment = e.getItemBySlot(EquipmentSlot.CHEST);
		legsEquipment = e.getItemBySlot(EquipmentSlot.LEGS);
		feetEquipment = e.getItemBySlot(EquipmentSlot.FEET);
	}
}
*///?}
