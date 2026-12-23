package com.stellarclient.pvp;

import com.stellarclient.StellarClient;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Indicators around the crosshair: a hit marker when your hit lands (gold for crits, red for the kill), the
 * attack indicator in colour as your attack recharges, a crosshair indicator when your target is in reach, the health and distance of what you're aiming at, and red arcs
 * pointing to where hits on you came from.
 */
public class CrosshairIndicatorsModule extends Module {
	public final BooleanSetting hitMarker = add(new BooleanSetting("hit_marker", "Hit marker", true));
	public final BooleanSetting killMarker = add(new BooleanSetting("kill_marker", "Kill marker", true));
	public final ModeSetting charge = add(new ModeSetting("charge", "Attack charge", "Colored icon", "Colored icon", "Circle", "Off"));
	public final BooleanSetting reachSquare = add(new BooleanSetting("reach_square", "Crosshair indicator when your target is in reach", true));
	public final ModeSetting reachStyle = add(new ModeSetting("reach_style", "Indicator shape", "Classic",
		"Classic", "Brackets", "Tight corners", "Diamond", "X", "Dots", "Bold diamond", "Square"));
	public final ModeSetting squareTargets = add(new ModeSetting("square_targets", "Indicator for", "Players", "Players", "Players and mobs"));
	public final NumberSetting reachDistance = add(new NumberSetting("reach_distance", "Square within", 3, 1, 6, 0.5, " blocks"));
	public final ColorSetting squareColor = add(new ColorSetting("square_color", "Indicator color", 0xFFFFFFFF));
	public final BooleanSetting targetInfo = add(new BooleanSetting("target_info", "Target health and distance", true));
	public final BooleanSetting damageDirection = add(new BooleanSetting("damage_direction", "Show where hits come from", true));
	public final ColorSetting hitColor = add(new ColorSetting("hit_color", "Hit marker color", 0xFFFFFFFF));
	public final NumberSetting scale = add(new NumberSetting("scale", "Size", 100, 50, 200, 10, "%"));

	private static final int CRIT = 0xFFFFC83D, KILL = 0xFFFF3B4E, HURT = 0xFFFF4A4A, IN_REACH = 0xFF5BE37A;

	private long hitAt = -1, killAt = -1;
	private boolean hitCrit;
	private long fullAt = -1;
	/** Hits taken: world direction (radians, atan2 of z and x) and when. */
	private final List<double[]> hurts = new ArrayList<>();

	public CrosshairIndicatorsModule() {
		super("crosshair_indicators", "Crosshair Indicators",
			"Hit and kill markers, a colored attack indicator, a crosshair indicator (brackets, corners, diamond, X, dots or a square) when a player is in reach, your target's health and distance, and arrows to where hits come from.",
			Category.PVP, false);
	}

	public void register() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "crosshair_indicators"),
			this::render);
	}

	/** Your hit landed (from the combat tracker). */
	public void onHit(boolean crit) {
		hitAt = System.currentTimeMillis();
		hitCrit = crit;
	}

	/** Your target died to your hits. */
	public void onKill() {
		killAt = System.currentTimeMillis();
	}

	/** You were hurt: remembers where the hit came from, if it came from somewhere. */
	public void onHurt(Minecraft mc) {
		if (mc.player == null) return;
		DamageSource source = mc.player.getLastDamageSource();
		Vec3 from = source == null ? null : source.getSourcePosition();
		if (from == null) return;
		double dx = from.x - mc.player.getX(), dz = from.z - mc.player.getZ();
		if (dx * dx + dz * dz < 0.01) return;
		hurts.add(new double[] {Math.atan2(dz, dx), System.currentTimeMillis()});
		if (hurts.size() > 6) hurts.remove(0);
	}

	/** Test hook: a hit from the given world direction. */
	public void hurtFromForTest(double worldAngle) {
		hurts.add(new double[] {worldAngle, System.currentTimeMillis()});
	}

	private void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (!enabled || mc.player == null || mc.gameMode == null || mc.gameMode.getPlayerMode() == GameType.SPECTATOR) return;
		if (!mc.options.getCameraType().isFirstPerson()) return;
		long now = System.currentTimeMillis();
		float gs = (float) mc.getWindow().getGuiScale();
		// u: real pixels per GUI pixel, times the size setting
		float u = gs * scale.get().floatValue() / 100f;
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;

		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(1 / gs, 1 / gs);

		if (charge.is("Circle")) chargeRing(g, mc, u, now, delta.getGameTimeDeltaPartialTick(false));
		boolean classic = squareActive(mc) && reachStyle.is("Classic");
		if (squareActive(mc) && !classic) {
			if (reachStyle.is("Square")) square(g, u);
			else indicator(g, u, reachStyle.get(), squareColor.get());
		}
		if (damageDirection.get()) hurtArcs(g, mc, u, now);
		if (hitMarker.get() && hitAt > 0) {
			float age = (now - hitAt) / 1000f, life = hitCrit ? 0.42f : 0.32f;
			if (age < life) {
				float pop = age < 0.07f ? 1.25f - age / 0.07f * 0.25f : 1f;
				float alpha = age > life - 0.14f ? (life - age) / 0.14f : 1f;
				int c = hitCrit ? CRIT : hitColor.get();
				cross(g, 3.2f * u * pop, (hitCrit ? 6.8f : 6.0f) * u * pop, Math.max(1, Math.round(u * (hitCrit ? 0.9f : 0.7f))), withAlpha(c, alpha));
			}
		}
		if (killMarker.get() && killAt > 0) {
			float age = (now - killAt) / 1000f;
			if (age < 0.8f) {
				float pop = age < 0.1f ? 1.4f - age / 0.1f * 0.4f : 1f;
				float alpha = age > 0.5f ? (0.8f - age) / 0.3f : 1f;
				cross(g, 3.6f * u * pop, 8.5f * u * pop, Math.max(2, Math.round(u * 1.1f)), withAlpha(KILL, alpha));
				// a ring flashing outward
				float r = (7 + age * 18) * u;
				ring(g, r, Math.max(1, Math.round(u * 0.6f)), 0, Math.PI * 2, withAlpha(KILL, alpha * 0.6f));
			}
		}
		g.pose().popMatrix();

		if (classic) classic(g);
		if (charge.is("Colored icon")) chargeIcon(g, mc, cx, cy);
		// it shows health, so servers that forbid damage and health numbers forbid this too
		if (targetInfo.get() && com.stellarclient.data.ServerRules.allows("damage_indicators")) target(g, mc, cx, cy, u / gs);
	}

	private static final Identifier ICON_FULL = Identifier.withDefaultNamespace("hud/crosshair_attack_indicator_full");
	private static final Identifier ICON_BACKGROUND = Identifier.withDefaultNamespace("hud/crosshair_attack_indicator_background");
	private static final Identifier ICON_PROGRESS = Identifier.withDefaultNamespace("hud/crosshair_attack_indicator_progress");

	/** Whether Stellar draws the attack charge, so the vanilla indicator and the custom crosshair's bar step aside. */
	public boolean drawsCharge() {
		return enabled && !charge.is("Off");
	}

	/** Red while fresh, orange when almost there, green when the hit is ready. */
	public static int chargeColor(float strength) {
		return strength >= 1 ? IN_REACH : strength >= 0.55f ? 0xFFFF9A2E : HURT;
	}

	/**
	 * The vanilla attack indicator under the crosshair, same icon and place, but in colour: the bar fills red,
	 * then orange; the full icon is green while a living target is under the crosshair.
	 */
	private void chargeIcon(GuiGraphicsExtractor g, Minecraft mc, int cx, int cy) {
		float strength = mc.player.getAttackStrengthScale(0);
		int x = cx - 8, y = g.guiHeight() / 2 - 7 + 16;
		if (strength >= 1) {
			boolean target = mc.crosshairPickEntity instanceof LivingEntity living && living.isAlive() && mc.player.getCurrentItemAttackStrengthDelay() > 5;
			if (target) g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, ICON_FULL, x, y, 16, 16, chargeColor(1));
			return;
		}
		int progress = (int) (strength * 17);
		g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, ICON_BACKGROUND, x, y, 16, 4, 0xB0FFFFFF);
		//? if !=1.21.4 {
		g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, ICON_PROGRESS, 16, 4, 0, 0, x, y, progress, 4, chargeColor(strength));
		//?} else {
		/*g.enableScissor(x, y, x + progress, y + 4);
		g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, ICON_PROGRESS, x, y, 16, 4, chargeColor(strength));
		g.disableScissor();
		*///?}
	}

	private static final Identifier REACH_BRACKETS = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "hud/crosshair_reach");

	/**
	 * The Crosshair Indicator mod's look (by SwimmingDog1 and MGC8, CC0): four small corner brackets around the
	 * crosshair, the same 15x15 sprite drawn with the crosshair's own inverting blend so it shows on any background.
	 */
	private static void classic(GuiGraphicsExtractor g) {
		int x = (g.guiWidth() - 15) / 2, y = (g.guiHeight() - 15) / 2;
		//? if >=1.21.6 {
		g.blitSprite(net.minecraft.client.renderer.RenderPipelines.CROSSHAIR, REACH_BRACKETS, x, y, 15, 15);
		//?} else if >=1.21.2 {
		/*g.blitSprite(net.minecraft.client.renderer.RenderType::crosshair, REACH_BRACKETS, x, y, 15, 15);
		*///?} else
		/*g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, REACH_BRACKETS, x, y, 15, 15);*/
	}

	/** Whether the crosshair is a square right now: your target is close enough to hit. */
	public boolean squareActive(Minecraft mc) {
		if (!enabled || !reachSquare.get() || mc.player == null || !mc.options.getCameraType().isFirstPerson()) return false;
		if (!(mc.crosshairPickEntity instanceof LivingEntity living) || !living.isAlive()) return false;
		if (squareTargets.is("Players") && !(living instanceof net.minecraft.world.entity.player.Player)) return false;
		double reach = Math.sqrt(living.getBoundingBox().distanceToSqr(mc.player.getEyePosition()));
		return reach <= reachDistance.get();
	}

	/** Whether the in-reach indicator replaces the crosshair (the Square shape); the other shapes sit around it. */
	public boolean hidesCrosshair(Minecraft mc) {
		return reachStyle.is("Square") && squareActive(mc);
	}

	/**
	 * One corner of each indicator shape, as rectangles {x0, y0, x1, y1} in crosshair units for the bottom-right
	 * quarter; the other three corners mirror it. A vanilla crosshair arm is about 3.5 units long.
	 */
	static float[][] shape(String style) {
		return switch (style) {
			case "Tight corners" -> new float[][] {{1.5f, 1.5f, 4.5f, 2.5f}, {1.5f, 2.5f, 2.5f, 4.5f}};
			case "Diamond" -> squares(1.4f, 5.3f, 2.7f, 4f, 4f, 2.7f, 5.3f);
			case "X" -> squares(1.3f, 2.6f, 2.6f, 3.9f, 3.9f, 5.2f, 5.2f);
			case "Dots" -> new float[][] {{2.8f, 2.8f, 4.6f, 4.6f}};
			case "Bold diamond" -> squares(1.5f, 5.6f, 2.4f, 4.8f, 3.2f, 4f, 4f, 3.2f, 4.8f, 2.4f, 5.6f);
			default -> new float[][] {{2f, 5f, 6f, 6f}, {5f, 2f, 6f, 5f}}; // Brackets
		};
	}

	/** Squares of one size centred on the given (x, y) pairs. */
	private static float[][] squares(float size, float... centres) {
		float[][] out = new float[centres.length / 2][];
		float h = size / 2;
		for (int i = 0; i < out.length; i++) out[i] = new float[] {centres[i * 2] - h, centres[i * 2 + 1] - h, centres[i * 2] + h, centres[i * 2 + 1] + h};
		return out;
	}

	/** Draws an indicator shape around (0, 0) in real pixels: a dark edge first, then the colour. */
	static void indicator(GuiGraphicsExtractor g, float u, String style, int color) {
		float unit = Math.max(1f, u * 1.1f);
		float[][] rects = shape(style);
		for (int pass = 0; pass < 2; pass++) {
			int grow = pass == 0 ? 1 : 0, c = pass == 0 ? withAlpha(0xFF000000, 0.75f * ((color >>> 24) / 255f)) : color;
			for (int sx = -1; sx <= 1; sx += 2)
				for (int sy = -1; sy <= 1; sy += 2)
					for (float[] r : rects) {
						int x0 = Math.round(r[0] * unit), y0 = Math.round(r[1] * unit), x1 = Math.round(r[2] * unit), y1 = Math.round(r[3] * unit);
						// the crosshair centre is a pixel, not a line: mirror around it
						int ax = sx > 0 ? x0 : -x1, bx = sx > 0 ? x1 : -x0, ay = sy > 0 ? y0 : -y1, by = sy > 0 ? y1 : -y0;
						g.fill(ax - grow, ay - grow, bx + grow, by + grow, c);
					}
		}
	}

	/** A hollow square where the crosshair was, with a dark edge so it shows on any background. */
	private void square(GuiGraphicsExtractor g, float u) {
		int half = Math.max(3, Math.round(4.5f * u)), t = Math.max(1, Math.round(u));
		frame(g, half + 1, t + 2, 0xC0000000);
		frame(g, half, t, squareColor.get());
	}

	private static void frame(GuiGraphicsExtractor g, int half, int t, int c) {
		g.fill(-half, -half, half, -half + t, c);
		g.fill(-half, half - t, half, half, c);
		g.fill(-half, -half + t, -half + t, half - t, c);
		g.fill(half - t, -half + t, half, half - t, c);
	}

	/** The attack charge as a ring that fills clockwise from the top, fading out once full. */
	private void chargeRing(GuiGraphicsExtractor g, Minecraft mc, float u, long now, float partial) {
		float strength = mc.player.getAttackStrengthScale(partial);
		float alpha;
		if (strength < 1) {
			fullAt = -1;
			alpha = 1;
		} else {
			if (fullAt < 0) fullAt = now;
			float since = (now - fullAt) / 1000f;
			if (since > 0.3f) return;
			alpha = 1 - since / 0.3f;
		}
		float r = 9.5f * u;
		int t = Math.max(1, Math.round(u * 0.75f));
		ring(g, r, t, 0, Math.PI * 2, withAlpha(0xFF000000, 0.35f * alpha));
		int c = strength >= 1 ? IN_REACH : 0xFFFFFFFF;
		ring(g, r, t, 0, Math.PI * 2 * strength, withAlpha(c, 0.9f * alpha));
	}

	/** Red arcs around the crosshair pointing towards recent hits on you. */
	private void hurtArcs(GuiGraphicsExtractor g, Minecraft mc, float u, long now) {
		double yaw = Math.toRadians(mc.player.getViewYRot(1f));
		double fx = -Math.sin(yaw), fz = Math.cos(yaw), rx = -Math.cos(yaw), rz = -Math.sin(yaw);
		for (Iterator<double[]> it = hurts.iterator(); it.hasNext(); ) {
			double[] h = it.next();
			float age = (now - (long) h[1]) / 1000f;
			if (age > 1.6f) {
				it.remove();
				continue;
			}
			double dx = Math.cos(h[0]), dz = Math.sin(h[0]);
			// clockwise from the top of the screen: 0 in front, a quarter turn to your right
			double angle = Math.atan2(dx * rx + dz * rz, dx * fx + dz * fz);
			float alpha = age < 0.08f ? age / 0.08f : age > 1.0f ? (1.6f - age) / 0.6f : 1;
			// outside the ring and the health bar
			float r = 25 * u;
			double half = Math.toRadians(22);
			ring(g, r, Math.max(2, Math.round(u * 1.4f)), angle - half, angle + half, withAlpha(HURT, 0.85f * alpha));
		}
	}

	/** Health bar and distance under the crosshair for the living thing you're aiming at. */
	private void target(GuiGraphicsExtractor g, Minecraft mc, int cx, int cy, float k) {
		if (!(mc.crosshairPickEntity instanceof LivingEntity living) || !living.isAlive()) return;
		float max = Math.max(1, living.getMaxHealth());
		float health = Math.max(0, living.getHealth()), absorb = living.getAbsorptionAmount();
		int w = Math.round(22 * k), h = Math.max(2, Math.round(2 * k));
		int x = cx - w / 2, y = cy + Math.round(13 * k);
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xA0000000);
		float f = Math.min(1, health / max);
		int col = f > 0.6f ? 0xFF5BE37A : f > 0.3f ? 0xFFFFC83D : 0xFFFF4A4A;
		g.fill(x, y, x + Math.round(w * f), y + h, col);
		if (absorb > 0) {
			int aw = Math.round(w * Math.min(1, absorb / max));
			g.fill(x, y, x + aw, y + Math.max(1, h / 2), 0xFFFFD45A);
		}
		double reach = Math.sqrt(living.getBoundingBox().distanceToSqr(mc.player.getEyePosition()));
		boolean inReach = reach <= mc.player.entityInteractionRange();
		String text = String.format(java.util.Locale.ROOT, "%.1f", reach);
		var font = mc.font;
		g.pose().pushMatrix();
		float ts = Math.max(0.5f, k * 0.75f);
		g.pose().translate(cx, y + h + 2);
		g.pose().scale(ts, ts);
		g.text(font, text, -font.width(text) / 2, 0, inReach ? IN_REACH : Theme.TEXT_DIM, true);
		g.pose().popMatrix();
	}

	/** An X with a gap in the middle: arms from {@code inner} to {@code outer} pixels, t thick. */
	private static void cross(GuiGraphicsExtractor g, float inner, float outer, int t, int c) {
		for (int sx = -1; sx <= 1; sx += 2)
			for (int sy = -1; sy <= 1; sy += 2) {
				for (float d = inner; d <= outer; d += 0.5f) {
					int px = Math.round(sx * d * 0.7071f), py = Math.round(sy * d * 0.7071f);
					g.fill(px - t / 2, py - t / 2, px - t / 2 + t, py - t / 2 + t, c);
				}
			}
	}

	/** Part of a ring of radius r and thickness t, from angle a0 to a1 (radians, clockwise from the top). */
	public static void ring(GuiGraphicsExtractor g, float r, int t, double a0, double a1, int c) {
		if ((c >>> 24) == 0) return;
		double outer = r + t / 2.0, inner = r - t / 2.0;
		int lim = (int) Math.ceil(outer);
		double span = a1 - a0;
		for (int y = -lim; y <= lim; y++) {
			int runStart = Integer.MIN_VALUE;
			for (int x = -lim; x <= lim + 1; x++) {
				boolean in = false;
				if (x <= lim) {
					double d = Math.sqrt((x + 0.5) * (x + 0.5) + (y + 0.5) * (y + 0.5));
					if (d <= outer && d >= inner) {
						if (span >= Math.PI * 2 - 1e-6) {
							in = true;
						} else {
							double a = Math.atan2(x + 0.5, -(y + 0.5)) - a0;
							a = ((a % (Math.PI * 2)) + Math.PI * 2) % (Math.PI * 2);
							in = a <= span;
						}
					}
				}
				if (in && runStart == Integer.MIN_VALUE) runStart = x;
				if (!in && runStart != Integer.MIN_VALUE) {
					g.fill(runStart, y, x, y + 1, c);
					runStart = Integer.MIN_VALUE;
				}
			}
		}
	}

	static int withAlpha(int c, float a) {
		int alpha = Math.max(0, Math.min(255, Math.round(((c >>> 24) & 255) * a)));
		return alpha << 24 | (c & 0xFFFFFF);
	}

	@Override
	public void tick(Minecraft mc) {
		if (mc.player == null) hurts.clear();
	}
}
