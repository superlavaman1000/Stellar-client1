package com.stellarclient.compat.mc121.state;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import net.minecraft.world.entity.EntityType;

// The 26.3 EntityRenderState: on 1.21 renderers read the entity itself, so Stellar fills one of these from it.
public class EntityRenderState {
	public EntityType<?> entityType;
	public double x, y, z;
	public float ageInTicks;
	public float boundingBoxWidth, boundingBoxHeight, eyeHeight;
	public double distanceToCameraSq;
	public boolean isInvisible;
	public net.minecraft.network.chat.Component nameTag;
	// The entity this was filled from (null for menu previews).
	public net.minecraft.world.entity.Entity entity;
	public float partialTick;

	public void fill(net.minecraft.world.entity.Entity e, float partialTick) {
		entity = e;
		this.partialTick = partialTick;
		entityType = e.getType();
		x = net.minecraft.util.Mth.lerp(partialTick, e.xo, e.getX());
		y = net.minecraft.util.Mth.lerp(partialTick, e.yo, e.getY());
		z = net.minecraft.util.Mth.lerp(partialTick, e.zo, e.getZ());
		ageInTicks = e.tickCount + partialTick;
		boundingBoxWidth = e.getBbWidth();
		boundingBoxHeight = e.getBbHeight();
		eyeHeight = e.getEyeHeight();
		var mc = net.minecraft.client.Minecraft.getInstance();
		distanceToCameraSq = mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z);
		isInvisible = e.isInvisible();
	}
}
*///?}
