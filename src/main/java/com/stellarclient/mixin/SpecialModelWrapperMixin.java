package com.stellarclient.mixin;

// Not before 1.21.6 (no GUI item atlas there): see docs/port/1.21.md, docs/port/1.21.2.md and docs/port/1.21.5.md.
//? if >=1.21.6 {
//? if !=1.21.4 {
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.shield.ShieldSkins;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.SpecialModelWrapper;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
//? if >=1.21.9 {
import net.minecraft.world.entity.ItemOwner;
//?} else
/*import net.minecraft.world.entity.LivingEntity;*/
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shield skins in item slots: the game keeps a picture of each item for its slots and only redraws it when
 * the item changes, so the skin you wear is made part of what a shield is there (and a moving skin is
 * redrawn every frame, like an enchanted item).
 */
@Mixin(SpecialModelWrapper.class)
public abstract class SpecialModelWrapperMixin {
	@Shadow
	@Final
	private SpecialModelRenderer<?> specialRenderer;

	@Inject(method = "update", at = @At("TAIL"))
	private void stellar$shieldSkin(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext,
		//? if >=1.21.9 {
		ClientLevel level, ItemOwner owner, int seed, CallbackInfo ci) {
		//?} else
		/*ClientLevel level, LivingEntity owner, int seed, CallbackInfo ci) {*/
		if (displayContext != ItemDisplayContext.GUI || !(specialRenderer instanceof ShieldSpecialRenderer)) return;
		// Shield Colors: the slot picture follows your shield's colour (redrawn every frame while it fades or cycles).
		com.stellarclient.pvp.ShieldColorsModule colors = com.stellarclient.module.Modules.SHIELD_COLORS;
		int tint = colors.slotTint();
		if (tint != -1) {
			output.appendModelIdentityElement(colors.grey.get() ? "grey " + tint : Integer.valueOf(tint));
			if (colors.slotsMoving()) output.setAnimated();
		}
		Cosmetic skin = ShieldSkins.own();
		if (skin == null) return;
		output.appendModelIdentityElement(skin);
		if (ShieldSkins.animated(skin)) output.setAnimated();
	}
}
//?}
//?}
