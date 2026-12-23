package com.stellarclient.compat;

//? if =1.21.5 || =1.21.6 {
/*// Before 1.21.9 (1.21.5 to 1.21.8) Minecraft's armor layer does not pass the render state down to EquipmentLayerRenderer.renderLayers: the entity
// being drawn is noted here (mixin.LivingEntityRendererMixin) so the cosmetic trim knows whose armor it is.
public final class ArmorWearer {
	public static int id = -1;

	private ArmorWearer() {
	}
}
*///?}
