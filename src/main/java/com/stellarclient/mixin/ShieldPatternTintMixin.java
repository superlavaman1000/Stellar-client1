package com.stellarclient.mixin;

// 1.21.9 and newer only (older versions draw patterns straight into buffers): left out of older families'
// stellar.mixins.json by stellar.mixins.exclude.
//? if >=1.21.9 {
import com.stellarclient.pvp.ShieldColorsModule;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Shield Colors on shields with a banner: each pattern layer drawn for a shield is multiplied by the shield's
 * colour, so the whole shield shows its state and not only the wood around the banner. Banners themselves are
 * untouched: the colour is only set while the shield renderer is drawing.
 */
@Mixin(BannerRenderer.class)
public abstract class ShieldPatternTintMixin {
	@ModifyArg(method = "submitPatternLayer", at = @At(value = "INVOKE",
		// The full signature, not just the name: on obfuscated versions (1.21.x) the build only translates a call
		// target that has one, and an untranslated target crashes the game while it loads.
		//? if >=26.2 {
		target = "Lnet/minecraft/client/renderer/OrderedSubmitNodeCollector;submitModel"),
		//?} elif >=1.21.11 {
		/*target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"),
		*///?} else
		/*target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"),*/
		index = 6)
	private static int stellar$shieldColor(int color) {
		return ShieldColorsModule.patternColor(color);
	}
}
//?} else {
/*public abstract class ShieldPatternTintMixin {
}
*///?}
