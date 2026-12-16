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
	public static final int ID = Integer.MIN_VALUE + 4242;
	/** Cosmetics being tried on in the shop, shown instead of what you wear. */
	private static final java.util.Map<Cosmetic.Slot, Cosmetic> TRY_ON = new java.util.EnumMap<>(Cosmetic.Slot.class);
	private static Supplier<PlayerSkin> skin;
	/** Whether we've already asked Mojang again for a profile that came without its skin. */
	private static boolean refetched;

	private PreviewAvatar() {
	}

	/** Shows c on the preview instead of what you wear in its slot (null clears every try-on). */
	public static void tryOn(Cosmetic c) {
		if (c == null) TRY_ON.clear();
		else TRY_ON.put(c.slot, c);
	}

	public static void clearTryOn(Cosmetic.Slot slot) {
		TRY_ON.remove(slot);
	}

	/** What the preview wears in a slot: a try-on, else your wardrobe. */
	public static Cosmetic wearing(Cosmetic.Slot slot) {
		Cosmetic c = TRY_ON.get(slot);
		return c != null ? c : Wardrobe.equipped(slot);
	}

	/** Your skin, downloaded once and cached by Minecraft. Falls back to the default skin while it loads. */
	public static PlayerSkin skin() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) return mc.player.getSkin();
		if (skin == null) {
			com.mojang.authlib.GameProfile profile = mc.getGameProfile();
			skin = mc.getSkinManager().createLookup(profile, false);
			// Minecraft fetches your profile once at startup; if that came back without your skin (a slow or
			// failed request), ask again so the title screen and wardrobe don't stay on the default skin.
			if (!refetched && !profile.properties().containsKey("textures")) {
				refetched = true;
				java.util.UUID id = mc.getUser().getProfileId();
				java.util.concurrent.CompletableFuture
					.supplyAsync(() -> mc.services().sessionService().fetchProfile(id, false), net.minecraft.util.Util.nonCriticalIoPool())
					.thenAccept(result -> {
						if (result != null && result.profile().properties().containsKey("textures")) {
							mc.execute(() -> skin = mc.getSkinManager().createLookup(result.profile(), false));
						}
					})
					.exceptionally(e -> null);
			}
		}
		return skin.get();
	}

	/**
	 * Draws the avatar inside the box. {@code spin} turns it (0 faces you), {@code size} is the scale
	 * in GUI pixels per block, like the vanilla inventory player.
	 */
	public static void draw(GuiGraphicsExtractor g, float spin, float ageTicks, int x0, int y0, int x1, int y1, int size) {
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
		PlayerSkin base = skin();
		state.skin = base;
		state.showCape = base.cape() != null;
		if (Modules.COSMETICS.enabled) {
			Cosmetic cape = wearing(Cosmetic.Slot.CAPE);
			Identifier id = cape == null ? null : CosmeticTextures.cape(cape);
			if (id != null) {
				state.skin = new PlayerSkin(base.body(), new ClientAsset.ResourceTexture(id, id), new ClientAsset.ResourceTexture(id, id), base.model(), base.secure());
				state.showCape = true;
			}
		}
		Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
		Quaternionf tilt = new Quaternionf().rotateX(-8 * (float) (Math.PI / 180.0));
		rotation.mul(tilt);
		Vector3f translation = new Vector3f(0.0F, state.boundingBoxHeight / 2.0F + 0.0625F, 0.0F);
		g.entity(state, size, translation, rotation, tilt, x0, y0, x1, y1);
	}
}
