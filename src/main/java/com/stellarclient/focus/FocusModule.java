package com.stellarclient.focus;

import com.stellarclient.StellarClient;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.performance.OptionsSnapshot;
import com.stellarclient.performance.PerformancePreset;
import com.stellarclient.setting.BooleanSetting;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;

/**
 * Stellar Focus: a competitive mode that strips distractions for as long as it's on, then puts
 * everything back: minimal HUD, muted friend alerts, fewer cosmetics and particles, and the
 * Competitive performance preset.
 */
public class FocusModule extends Module {
	/** HUD modules that stay visible in Focus: the ones that matter in a fight. */
	private static final Set<String> ESSENTIAL = Set.of("fps", "cps", "attack_cooldown", "combo", "reach", "low_health",
		"armor_status", "potion_effects", "totem_counter", "cooldowns");

	public final BooleanSetting minimalHud = add(new BooleanSetting("minimal_hud", "Minimal HUD (fight info only)", true));
	public final BooleanSetting muteSocial = add(new BooleanSetting("mute_social", "Mute friend notifications", true));
	public final BooleanSetting reduceCosmetics = add(new BooleanSetting("reduce_cosmetics", "Hide other players' cosmetics", true));
	public final BooleanSetting fewerParticles = add(new BooleanSetting("fewer_particles", "Fewer particles", true));
	public final BooleanSetting performance = add(new BooleanSetting("performance", "Use the Competitive preset", true));
	public final BooleanSetting hideChat = add(new BooleanSetting("hide_chat", "Hide player chat", false));
	public final BooleanSetting indicator = add(new BooleanSetting("indicator", "Show the Focus badge", true));

	private ParticleStatus savedParticles;
	private OptionsSnapshot savedOptions;
	private net.minecraft.world.entity.player.ChatVisiblity savedChat;
	private long since;

	public FocusModule() {
		super("focus", "Stellar Focus", "Competitive mode: minimal HUD, muted alerts, fewer effects and the Competitive preset. Turn off to restore.",
			Category.PVP, false);
	}

	public static void register() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "focus"), FocusModule::renderBadge);
	}

	/** Whether Focus hides this HUD module right now. */
	public boolean hides(HudModule module) {
		return enabled && minimalHud.get() && !ESSENTIAL.contains(module.id());
	}

	public boolean hidesOthersCosmetics() {
		return enabled && reduceCosmetics.get();
	}

	@Override
	protected void onEnable() {
		Minecraft mc = Minecraft.getInstance();
		since = System.currentTimeMillis();
		if (mc.options == null) return;
		if (performance.get()) {
			savedOptions = OptionsSnapshot.take(mc);
			PerformancePreset.COMPETITIVE.apply(mc);
		}
		if (fewerParticles.get()) {
			savedParticles = mc.options.particles().get();
			mc.options.particles().set(ParticleStatus.MINIMAL);
		}
		if (hideChat.get()) {
			savedChat = mc.options.chatVisibility().get();
			mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.SYSTEM);
		}
	}

	@Override
	protected void onDisable() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.options == null) return;
		if (savedOptions != null) savedOptions.restore(mc);
		if (savedParticles != null) mc.options.particles().set(savedParticles);
		if (savedChat != null) mc.options.chatVisibility().set(savedChat);
		savedOptions = null;
		savedParticles = null;
		savedChat = null;
		mc.options.save();
	}

	private static void renderBadge(GuiGraphicsExtractor g, DeltaTracker delta) {
		FocusModule focus = com.stellarclient.module.Modules.FOCUS;
		if (!focus.enabled || !focus.indicator.get()) return;
		Minecraft mc = Minecraft.getInstance();
		long age = System.currentTimeMillis() - focus.since;
		String text = "◎ FOCUS";
		int w = mc.font.width(text) + 12;
		int x = (g.guiWidth() - w) / 2;
		int y = g.guiHeight() - 70;
		// Bright for a moment after turning on, then subtle.
		int alpha = age < 1500 ? 0xE6 : 0x70;
		Theme.rounded(g, x, y, w, 13, 2, Theme.withAlpha(0xFF0E0E18, alpha));
		g.text(mc.font, text, x + 6, y + 3, Theme.withAlpha(Theme.CYAN, Math.min(0xFF, alpha + 0x40)), false);
	}
}
