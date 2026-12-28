package com.stellarclient.compat;

//? if =1.21.4 || =1.21.5 || =1.21.6 {
/*// 1.21.4's to 1.21.8's armor layer does not pass the render state down to EquipmentLayerRenderer.renderLayers: the entity
// being drawn is noted here (mixin.LivingEntityRendererMixin) so the cosmetic trim knows whose armor it is.
public final class ArmorWearer {
	// not -1 or any negative: the preview avatar in the wardrobe and store has a negative id of its own
	public static final int NOBODY = Integer.MIN_VALUE;
	public static int id = NOBODY;

	private ArmorWearer() {
	}
}
*///?}
