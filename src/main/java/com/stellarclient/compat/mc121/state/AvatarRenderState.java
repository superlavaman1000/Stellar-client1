package com.stellarclient.compat.mc121.state;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelPart;

// The 26.3 AvatarRenderState (a player as it is about to be drawn). On 1.21 the player renderer works from
// the player itself, so Stellar fills one of these per player per frame (see {@link #of}), with the cape
// swing worked out the way 1.21's CapeLayer does.
public class AvatarRenderState extends ArmedEntityRenderState {
	public int id;
	public PlayerSkin skin;
	public boolean showCape;
	public float capeFlap, capeLean, capeLean2;
	public Object parrotOnLeftShoulder, parrotOnRightShoulder;
	public boolean isSpectator;

	private static AvatarRenderState last;

	// The state for this player this frame: the same object for every call while the same player is drawn.
	public static AvatarRenderState of(AbstractClientPlayer p, float partialTick) {
		AvatarRenderState s = last;
		if (s != null && s.entity == p && s.partialTick == partialTick && s.ageInTicks == p.tickCount + partialTick) return s;
		s = new AvatarRenderState();
		s.fill(p, partialTick);
		last = s;
		return s;
	}

	// The state of the player being drawn now, or null when it is another player.
	public static AvatarRenderState current(AbstractClientPlayer p) {
		return last != null && last.entity == p ? last : null;
	}

	// Starts a fresh state for this player (called as it starts to be drawn).
	public static AvatarRenderState begin(AbstractClientPlayer p, float partialTick) {
		last = null;
		return of(p, partialTick);
	}

	public void fill(AbstractClientPlayer p, float h) {
		super.fill(p, h);
		id = p.getId();
		skin = p.getSkin();
		showCape = p.isModelPartShown(PlayerModelPart.CAPE);
		isSpectator = p.isSpectator();
		parrotOnLeftShoulder = p.getShoulderEntityLeft().isEmpty() ? null : p.getShoulderEntityLeft();
		parrotOnRightShoulder = p.getShoulderEntityRight().isEmpty() ? null : p.getShoulderEntityRight();
		nameTag = p.getDisplayName();
		double d = Mth.lerp(h, p.xCloakO, p.xCloak) - Mth.lerp(h, p.xo, p.getX());
		double e = Mth.lerp(h, p.yCloakO, p.yCloak) - Mth.lerp(h, p.yo, p.getY());
		double m = Mth.lerp(h, p.zCloakO, p.zCloak) - Mth.lerp(h, p.zo, p.getZ());
		float n = Mth.rotLerp(h, p.yBodyRotO, p.yBodyRot);
		double o = Mth.sin(n * (float) (Math.PI / 180.0));
		double q0 = -Mth.cos(n * (float) (Math.PI / 180.0));
		float q = Mth.clamp((float) e * 10.0F, -6.0F, 32.0F);
		float r = Mth.clamp((float) (d * o + m * q0) * 100.0F, 0.0F, 150.0F);
		float s = Mth.clamp((float) (d * q0 - m * o) * 100.0F, -20.0F, 20.0F);
		float t = Mth.lerp(h, p.oBob, p.bob);
		q += Mth.sin(Mth.lerp(h, p.walkDistO, p.walkDist) * 6.0F) * 32.0F * t;
		if (p.isCrouching()) q += 25.0F;
		capeFlap = q;
		capeLean = r;
		capeLean2 = s;
		boolean leftMain = p.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT;
		leftHandItemStack = leftMain ? p.getMainHandItem() : p.getOffhandItem();
		rightHandItemStack = leftMain ? p.getOffhandItem() : p.getMainHandItem();
	}
}
*///?}
