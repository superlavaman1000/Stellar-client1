package com.stellarclient.compat;

//? if =1.21.5 {
/*import net.minecraft.client.OptionInstance;

// 26.x options 1.21.5 doesn't have, on 1.21.5's Options (injected by Loom, added at runtime by
// mixin.compat.OptionsCompatMixin). The chunk fade-in time is a fixed 0 (1.21.5 shows chunks at once); toggle
// attack/use don't exist, so they are null and the keybind screen shows no toggle for those keys.
public interface OptionsCompat {
	OptionInstance<Double> CHUNK_FADE = new OptionInstance<>("options.chunkFade", OptionInstance.noTooltip(), (caption, value) -> caption,
		OptionInstance.UnitDouble.INSTANCE, 0.0, value -> {});

	default OptionInstance<Double> chunkSectionFadeInTime() {
		return CHUNK_FADE;
	}

	default OptionInstance<Boolean> toggleAttack() {
		return null;
	}

	default OptionInstance<Boolean> toggleUse() {
		return null;
	}
}
*///?}
