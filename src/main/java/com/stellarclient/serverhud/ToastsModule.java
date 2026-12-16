package com.stellarclient.serverhud;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.TutorialToast;

/** Hides the pop-ups in the top-right corner, one kind at a time. */
public class ToastsModule extends Module {
	public final BooleanSetting advancements = add(new BooleanSetting("hide_advancements", "Hide advancement toasts", true));
	public final BooleanSetting recipes = add(new BooleanSetting("hide_recipes", "Hide recipe toasts", true));
	public final BooleanSetting tutorial = add(new BooleanSetting("hide_tutorial", "Hide tutorial toasts", true));

	public ToastsModule() {
		super("toasts", "Toasts", "Hide advancement, recipe unlock and tutorial pop-ups.", Category.HUD, false);
	}

	/** Whether this toast should never appear. */
	public boolean hides(Toast toast) {
		if (!enabled) return false;
		if (toast instanceof AdvancementToast) return advancements.get();
		if (toast instanceof RecipeToast) return recipes.get();
		if (toast instanceof TutorialToast) return tutorial.get();
		return false;
	}
}
