package com.stellarclient.cosmetics;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import net.minecraft.client.Minecraft;

/** Shows the capes you wear in the Wardrobe, and other Stellar players' capes. */
public class CosmeticsModule extends Module {
	public final BooleanSetting showOthers = add(new BooleanSetting("show_others", "Show other players' capes", true));

	public CosmeticsModule() {
		super("cosmetics", "Cosmetics", "Show your Stellar cape. Open the Wardrobe to choose one.", Category.COSMETICS, true);
	}

	@Override
	public void tick(Minecraft mc) {
		RemoteCosmetics.tick(mc);
	}
}
