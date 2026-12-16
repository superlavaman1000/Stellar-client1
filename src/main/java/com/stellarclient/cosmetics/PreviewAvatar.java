package com.stellarclient.cosmetics;

import com.stellarclient.module.Modules;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws your own player, with your skin and the cape you have equipped, without needing a world.
 * Used by the wardrobe and the title screen.
 */
public final class PreviewAvatar {
	/** Entity id no real entity uses. */
	private static final int ID = Integer.MIN_VALUE + 4242;
	private static Supplier<PlayerSkin> skin;

	private PreviewAvatar() {
	}

	/** Your skin, downloaded once and cached by Minecraft. Falls back to the default skin while it loads. */
	public static PlayerSkin skin() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) return mc.player.getSkin();
		if (skin == null) skin = mc.getSkinManager().createLookup(mc.getGameProfile(), false);
		return skin.get();
	}

	/**
	 * Draws the avatar inside the box. {@code spin} turns it (0 faces you), {@code size} is the scale
	 * in GUI pixels per block, like the vanilla inventory player.
	 */
	public static void draw(GuiGraphicsExtractor g, float spin, float ageTicks, int x0, int y0, int x1, int y1, int size) {
		draw(g, spin, ageTicks, x0, y0, x1, y1, size, null, 0);
	}

	/**
	 * Same, wearing {@code tryOn} instead of the equipped cape when it isn't null (the wardrobe's hover
	 * preview). {@code spinSpeed} is how fast the avatar is turning in degrees per millisecond: the cape
	 * swings out and trails to the side while it spins.
	 */
	public static void draw(GuiGraphicsExtractor g, float spin, float ageTicks, int x0, int y0, int x1, int y1, int size, Cosmetic tryOn, float spinSpeed) {
		AvatarRenderState state = state(spin, ageTicks, tryOn, spinSpeed);
		Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
		Quaternionf tilt = new Quaternionf().rotateX(-8 * (float) (Math.PI / 180.0));
		rotation.mul(tilt);
		Vector3f translation = new Vector3f(0.0F, state.boundingBoxHeight / 2.0F + 0.0625F, 0.0F);
		g.entity(state, size, translation, rotation, tilt, x0, y0, x1, y1);
	}

	/**
	 * Builds the render state for your avatar without drawing it: skin, equipped (or tried-on) cape, idle
	 * cape sway, body turned by {@code spin} degrees. Head angles are 0; callers may set yRot/xRot
	 * (see com.stellarclient.ui.AvatarView for mouse-follow).
	 */
	public static AvatarRenderState state(float spin, float ageTicks, Cosmetic tryOn, float spinSpeed) {
		AvatarRenderState state = new AvatarRenderState();
		state.entityType = EntityTypes.PLAYER;
		state.id = ID;
		state.ageInTicks = ageTicks;
		state.boundingBoxWidth = 0.6F;
		state.boundingBoxHeight = 1.8F;
		state.eyeHeight = 1.62F;
		state.bodyRot = 180.0F + spin;
		state.yRot = 0;
		state.xRot = 0;
		state.scale = 1.0F;
		// A gentle idle sway for the cape.
		state.capeLean = 6.0F + (float) Math.sin(ageTicks * 0.06F) * 3.0F;
		state.capeFlap = (float) Math.sin(ageTicks * 0.09F) * 4.0F;
		state.capeLean2 = 0;
		swing(state, spinSpeed);
		PlayerSkin base = skin();
		state.skin = base;
		state.showCape = base.cape() != null;
		Cosmetic cape = tryOn != null ? tryOn : Modules.COSMETICS.enabled ? Wardrobe.equipped(Cosmetic.Slot.CAPE) : null;
		wear(state, cape);
		return state;
	}

	/** Puts a Stellar cape on a render state (no change when it's null or its art hasn't loaded). */
	public static void wear(AvatarRenderState state, Cosmetic cape) {
		Identifier id = cape == null ? null : CosmeticTextures.cape(cape);
		if (id == null) return;
		PlayerSkin base = state.skin;
		state.skin = new PlayerSkin(base.body(), new ClientAsset.ResourceTexture(id, id), base.elytra(), base.model(), base.secure());
		state.showCape = true;
	}

	/** Lifts the cape and trails it sideways while the preview spins (spinSpeed in degrees per ms). */
	public static void swing(AvatarRenderState state, float spinSpeed) {
		float speed = Math.abs(spinSpeed);
		if (speed < 0.01f) return;
		state.capeLean += Math.min(34F, speed * 46F);
		state.capeLean2 = Math.max(-20F, Math.min(20F, -spinSpeed * 30F));
	}
}
