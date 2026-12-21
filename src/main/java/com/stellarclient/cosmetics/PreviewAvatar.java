package com.stellarclient.cosmetics;

import com.stellarclient.module.Modules;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
//? if !=1.21.4 {
//? if >=1.21.2
import net.minecraft.core.ClientAsset;
//?}
import net.minecraft.resources.Identifier;
//? if !=1.21.2
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws your own player, with your skin and the cosmetics you have equipped (cape here, hats, back items
 * and pets through {@link CosmeticsLayer}, which asks {@link #wearing}), without needing a world.
 * Used by the wardrobe, the store and the title screen.
 */
public final class PreviewAvatar {
	/** Entity id no real entity uses. */
	public static final int ID = Integer.MIN_VALUE + 4242;
	/** Cosmetics being tried on (store, links), shown instead of what you wear in their slot. */
	private static final java.util.Map<Cosmetic.Slot, Cosmetic> TRY_ON = new java.util.EnumMap<>(Cosmetic.Slot.class);
	/** The item the last drawn preview is trying on (AvatarView's hover/selection), for the 3D layer. */
	private static Cosmetic viewTryOn;
	/** The slot the screen showing the preview is about: the preview holds a shield for shield skins and wears armor for trims. */
	private static Cosmetic.Slot focus;
	// Item stacks can only be made once a world has loaded the item data, so they are made on first use.
	private static net.minecraft.world.item.ItemStack shieldStack;
	private static net.minecraft.world.item.ItemStack[] armorStacks;
	private static net.minecraft.world.item.ItemStack elytraStack;

	/** True when the preview can hold items (false on the title screen before any world was joined). */
	public static boolean canHoldItems() {
		if (shieldStack != null) return true;
		try {
			net.minecraft.world.item.ItemStack shield = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHIELD);
			armorStacks = new net.minecraft.world.item.ItemStack[] {new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_HELMET),
				new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_CHESTPLATE), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_LEGGINGS),
				new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_BOOTS)};
			shieldStack = shield;
			return true;
		} catch (RuntimeException | LinkageError notLoadedYet) {
			return false;
		}
	}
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

	/** Says which slot the screen is showing (null for none), so the preview can show it off. */
	public static void focus(Cosmetic.Slot slot) {
		focus = slot;
	}

	public static void clearTryOn(Cosmetic.Slot slot) {
		TRY_ON.remove(slot);
	}

	/**
	 * A shield skin or trim that has to be shown as its picture, because the preview can't hold a shield or
	 * wear armor yet (no world has been loaded since the game started); null when the model can show it.
	 */
	public static Cosmetic pictureInstead(Cosmetic tryOn) {
		Cosmetic.Slot show = tryOn != null ? tryOn.slot : focus;
		boolean items = com.stellarclient.cosmetics.items.ItemSkins.isItemSlot(show);
		if (show != Cosmetic.Slot.SHIELD && show != Cosmetic.Slot.TRIM && show != Cosmetic.Slot.ELYTRA && !items) return null;
		Cosmetic c = tryOn != null ? tryOn : Wardrobe.equipped(show);
		// no skinned item models to hold before 1.21.4
		//? if <1.21.4
		/*if (items) return c;*/
		return c == null || canHoldItems() ? null : c;
	}

	/**
	 * What the preview wears in a slot: the item the preview is trying on, else a store try-on, else your
	 * wardrobe (when cosmetics are shown).
	 */
	public static Cosmetic wearing(Cosmetic.Slot slot) {
		if (viewTryOn != null && viewTryOn.slot == slot) return viewTryOn;
		Cosmetic c = TRY_ON.get(slot);
		if (c != null) return c;
		return Modules.COSMETICS.enabled ? Wardrobe.equipped(slot) : null;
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
		draw(g, spin, ageTicks, x0, y0, x1, y1, size, null, 0);
	}

	/**
	 * Same, wearing {@code tryOn} instead of what's equipped in its slot when it isn't null (the wardrobe's
	 * hover preview). {@code spinSpeed} is how fast the avatar is turning in degrees per millisecond: the cape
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
	 * cape sway, body turned by {@code spin} degrees. {@code tryOn} (any slot) replaces what's worn in its
	 * slot; 3D items reach the model through {@link #wearing}. Head angles are 0; callers may set yRot/xRot
	 * (see com.stellarclient.ui.AvatarView for mouse-follow).
	 */
	public static AvatarRenderState state(float spin, float ageTicks, Cosmetic tryOn, float spinSpeed) {
		AvatarRenderState state = new AvatarRenderState();
		//? if !=1.21.4 {
		//? if !=1.21.2
		state.entityType = EntityTypes.PLAYER;
		//?}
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
		viewTryOn = tryOn;
		wear(state, wearing(Cosmetic.Slot.CAPE));
		Cosmetic.Slot show = tryOn != null ? tryOn.slot : focus;
		if (show == Cosmetic.Slot.SHIELD && wearing(Cosmetic.Slot.SHIELD) != null && canHoldItems()) {
			// a shield on the off arm, so the skin has something to be drawn on
			//? if !=1.21.4 {
			//? if =1.21.2 {
			/*state.leftHandItem = shieldStack;
			state.leftHandItemModel = Minecraft.getInstance().getItemRenderer().getModel(shieldStack, null, null, 0);
			*///?} elif >=1.21.11 {
			Minecraft.getInstance().getItemModelResolver().updateForTopItem(state.leftHandItemState, shieldStack,
				net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND, null, null, 0);
			//?} elif >1.21.2 {
			/*// 1.21.9 and 1.21.10: the item state is leftHandItem, and there is no leftHandItemStack.
			Minecraft.getInstance().getItemModelResolver().updateForTopItem(state.leftHandItem, shieldStack,
				net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND, null, null, 0);
			*///?}
			//? if <1.21.2 || >=1.21.11
			state.leftHandItemStack = shieldStack;
			//? if !=1.21.2
			state.leftArmPose = net.minecraft.client.model.HumanoidModel.ArmPose.ITEM;
			//?} else {
			/*Minecraft.getInstance().getItemModelResolver().updateForTopItem(state.leftHandItem, shieldStack,
				net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND, true, null, null, 0);
			state.leftArmPose = net.minecraft.client.model.HumanoidModel.ArmPose.ITEM;
			*///?}
		}
		//? if >=1.21.4 {
		net.minecraft.world.item.ItemStack held = show == null ? null : com.stellarclient.cosmetics.items.ItemSkins.previewStack(wearing(show));
		if (held != null) {
			// the weapon or tool in the right hand, already wearing the skin
			//? if >=1.21.11 {
			Minecraft.getInstance().getItemModelResolver().updateForTopItem(state.rightHandItemState, held,
				net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, null, null, 0);
			state.rightHandItemStack = held;
			//?} elif !=1.21.4 {
			/*Minecraft.getInstance().getItemModelResolver().updateForTopItem(state.rightHandItem, held,
				net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, null, null, 0);
			*///?} else {
			/*Minecraft.getInstance().getItemModelResolver().updateForTopItem(state.rightHandItem, held,
				net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, null, null, 0);
			*///?}
			state.rightArmPose = net.minecraft.client.model.HumanoidModel.ArmPose.ITEM;
		}
		//?}
		//? if >=1.21.2 {
		Cosmetic wings = show == Cosmetic.Slot.ELYTRA ? wearing(Cosmetic.Slot.ELYTRA) : null;
		if (wings != null && canHoldItems()) {
			// elytra on the back, spread a little, painted with the skin
			if (elytraStack == null) elytraStack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ELYTRA);
			state.chestEquipment = elytraStack;
			Identifier id = com.stellarclient.cosmetics.items.ElytraSkins.texture(wings);
			if (id != null) state.skin = com.stellarclient.cosmetics.items.ElytraSkins.withWings(state.skin, id);
			state.elytraRotX = 0.35F;
			state.elytraRotY = 0.08F;
			state.elytraRotZ = -0.75F;
		}
		//?}
		if (show == Cosmetic.Slot.TRIM && wearing(Cosmetic.Slot.TRIM) != null && canHoldItems()) {
			state.headEquipment = armorStacks[0];
			state.chestEquipment = armorStacks[1];
			state.legsEquipment = armorStacks[2];
			state.feetEquipment = armorStacks[3];
		}
		// An emote being tried on plays on the preview (emotes aren't worn, so nothing plays otherwise).
		Cosmetic emote = tryOn != null && tryOn.slot == Cosmetic.Slot.EMOTE ? tryOn : TRY_ON.get(Cosmetic.Slot.EMOTE);
		com.stellarclient.emotes.Emotes.preview(emote, ageTicks);
		com.stellarclient.emotes.Emotes.extract(state);
		return state;
	}

	/** Puts a Stellar cape on a render state (no change when it's null or its art hasn't loaded). */
	public static void wear(AvatarRenderState state, Cosmetic cape) {
		Identifier id = cape == null ? null : CosmeticTextures.cape(cape);
		if (id == null) return;
		PlayerSkin base = state.skin;
		// The cape's picture goes on elytra wings too.
		//? if !=1.21.4 {
		state.skin = new PlayerSkin(base.body(), new ClientAsset.ResourceTexture(id, id), new ClientAsset.ResourceTexture(id, id), base.model(), base.secure());
		//?} else {
		/*state.skin = new PlayerSkin(base.texture(), base.textureUrl(), id, id, base.model(), base.secure());
		*///?}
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
