package com.stellarclient.cosmetics;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;

/** Shows the cosmetics you wear in the Wardrobe (capes, hats, back items, pets, auras, shield skins, armor trims, skies), and other Stellar players' too. */
public class CosmeticsModule extends Module {
	public final BooleanSetting showOthers = add(new BooleanSetting("show_others", "Show other players' cosmetics", true));
	public final BooleanSetting flowingCapes = add(new BooleanSetting("flowing_capes", "Flowing capes", true));
	public final BooleanSetting animatedCapes = add(new BooleanSetting("animated_capes", "Animated capes", true));
	public final BooleanSetting pets = add(new BooleanSetting("pets", "Show pets", true));
	public final BooleanSetting auras = add(new BooleanSetting("auras", "Show auras", true));
	public final NumberSetting auraAmount = add(new NumberSetting("aura_amount", "Aura particles", 100, 25, 200, 25, "%"));
	public final BooleanSetting firstPersonAuras = add(new BooleanSetting("first_person_auras", "Your aura in first person", false));
	/** In a crowd, how many of the nearest players keep the finer models (Crowd). */
	public final NumberSetting fullDetail = add(new NumberSetting("full_detail", "Players in full detail in a crowd", 20, 5, 100, 5, ""));
	public final BooleanSetting hideHatsUnderHelmets = add(new BooleanSetting("hide_hats_helmet", "Hide hats while wearing a helmet", true));

	public final BooleanSetting shieldSkins = add(new BooleanSetting("shield_skins", "Show shield skins", true));
	public final BooleanSetting animatedShieldSkins = add(new BooleanSetting("animated_shield_skins", "Animated shield skins", true));
	public final BooleanSetting armorTrims = add(new BooleanSetting("armor_trims", "Show cosmetic armor trims", true));
	public final BooleanSetting customSkies = add(new BooleanSetting("custom_skies", "Show your custom sky", true));
	public final BooleanSetting animatedSkies = add(new BooleanSetting("animated_skies", "Animated skies", true));

	public CosmeticsModule() {
		super("cosmetics", "Cosmetics", "Show your Stellar capes, hats, wings, pets, auras, shield skins, armor trims and skies. Open the Wardrobe or the Shop to choose them.",
			Category.COSMETICS, true);
	}

	@Override
	public void tick(Minecraft mc) {
		RemoteCosmetics.tick(mc);
		Auras.tick(mc);
	}
}
