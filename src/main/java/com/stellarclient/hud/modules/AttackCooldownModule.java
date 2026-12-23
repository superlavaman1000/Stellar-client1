package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.HudText;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.setting.BooleanSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A bar that fills as your attack recharges, so you can time full-strength hits. */
public class AttackCooldownModule extends HudModule {
	private final BooleanSetting alwaysShow = add(new BooleanSetting("always_show", "Show when charged", false));

	public AttackCooldownModule(int x, int y) {
		super("attack_cooldown", "Attack Cooldown", "A bar that fills as your next hit charges up.", Category.PVP, false, x, y, false, false);
	}

	private float strength(Minecraft mc) {
		return mc.player == null ? 1 : mc.player.getAttackStrengthScale(0);
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return mc.player != null && (alwaysShow.get() || strength(mc) < 1);
	}

	@Override
	public int width(Minecraft mc) {
		return 86;
	}

	@Override
	public int height(Minecraft mc) {
		return 14;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		float s = strength(mc);
		accentPanel(g, left, top, width(mc), height(mc));
		String pct = Math.round(s * 100) + "%";
		HudText.draw(g, mc.font, pct, left + 5, top + 3, s >= 1 ? accent() : text(), true);
		int bx = left + 30;
		int bw = width(mc) - 35;
		g.fill(bx, top + 6, bx + bw, top + 8, 0x40FFFFFF);
		g.fill(bx, top + 6, bx + Math.round(bw * s), top + 8, s >= 1 ? Theme.GOOD : accent());
	}
}
