package com.stellarclient.mixin;

// Not on 1.21 to 1.21.3 (the classes it changes are newer): see docs/port/1.21.md and docs/port/1.21.2.md.
//? if =1.21.4 || =1.21.5 || =1.21.6 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.compat.ArmorWearer;
import com.stellarclient.cosmetics.trim.ArmorTrims;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.4 to 1.21.8: renderLayers draws straight into the buffers and gets no render state; the wearer comes from ArmorWearer.
@Mixin(EquipmentLayerRenderer.class)
public abstract class EquipmentLayerRendererMixin {
	@Shadow
	@Final
	private EquipmentAssetManager equipmentAssets;

	@Inject(method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/resources/ResourceLocation;)V",
		at = @At("TAIL"))
	private void stellar$cosmeticTrim(EquipmentClientInfo.LayerType layerType, ResourceKey<EquipmentAsset> assetId, Model model, ItemStack stack,
		PoseStack poseStack, MultiBufferSource buffers, int light, ResourceLocation playerTexture, CallbackInfo ci) {
		if (ArmorWearer.id == ArmorWearer.NOBODY) return;
		if (layerType != EquipmentClientInfo.LayerType.HUMANOID && layerType != EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS) return;
		if (stack.get(DataComponents.TRIM) != null) return;
		ArmorTrims.Worn worn = ArmorTrims.wornBy(ArmorWearer.id);
		if (worn == null) return;
		List<EquipmentClientInfo.Layer> layers = equipmentAssets.get(assetId).getLayers(layerType);
		if (layers.isEmpty()) return;
		List<ResourceLocation> textures = new ArrayList<>(layers.size());
		for (EquipmentClientInfo.Layer layer : layers) textures.add(layer.getTextureLocation(layerType));
		ResourceLocation trim = ArmorTrims.texture(worn, textures);
		if (trim == null) return;
		model.renderToBuffer(poseStack, buffers.getBuffer(RenderType.armorCutoutNoCull(trim)), light, OverlayTexture.NO_OVERLAY);
	}
}
*///?} else if >1.21.2 {
//? if !=1.21.4 {
import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.cosmetics.trim.ArmorTrims;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cosmetic armor trims: draws the wearer's Stellar trim over each armor piece that has no real trim. */
@Mixin(EquipmentLayerRenderer.class)
public abstract class EquipmentLayerRendererMixin {
	@Shadow
	@Final
	private EquipmentAssetManager equipmentAssets;

	@SuppressWarnings({"unchecked", "rawtypes"})
	//? if >=26.4 {
	/*@Inject(method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)I",
	*///?} else
	@Inject(method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V",
		at = @At("TAIL"))
	private void stellar$cosmeticTrim(EquipmentClientInfo.LayerType layerType, ResourceKey<EquipmentAsset> assetId, Model model, Object state, ItemStack stack,
		//? if >=26.4 {
		/*PoseStack poseStack, SubmitNodeCollector collector, int light, Identifier playerTexture, int outline, int order, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Integer> ci) {
		*///?} else
		PoseStack poseStack, SubmitNodeCollector collector, int light, Identifier playerTexture, int outline, int order, CallbackInfo ci) {
		if (!(state instanceof AvatarRenderState avatar)) return;
		if (layerType != EquipmentClientInfo.LayerType.HUMANOID && layerType != EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS) return;
		if (stack.get(DataComponents.TRIM) != null) return;
		ArmorTrims.Worn worn = ArmorTrims.wornBy(avatar.id);
		if (worn == null) return;
		List<EquipmentClientInfo.Layer> layers = equipmentAssets.get(assetId).getLayers(layerType);
		if (layers.isEmpty()) return;
		List<Identifier> textures = new ArrayList<>(layers.size());
		for (EquipmentClientInfo.Layer layer : layers) textures.add(layer.getTextureLocation(layerType));
		Identifier trim = ArmorTrims.texture(worn, textures);
		if (trim == null) return;
		//? if >=26.3 {
		collector.order(order + layers.size() + 1).submitModel(model, state, poseStack, RenderTypes.armorTrim(trim, false), light, OverlayTexture.NO_OVERLAY, -1, null, outline);
		//?} else
		/*collector.order(order + layers.size() + 1).submitModel(model, state, poseStack, RenderTypes.armorCutoutNoCull(trim), light, OverlayTexture.NO_OVERLAY, -1, null, outline, null);*/
	}
}
//?}
//?}
