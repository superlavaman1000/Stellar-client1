package com.stellarclient.pvp;

import com.stellarclient.StellarClient;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

/**
 * Damage indicators: numbers that float up from entities when they lose or gain health.
 * Read from the health the server sends, so they work wherever health is visible.
 */
public class DamageIndicatorsModule extends Module {
	private record Popup(Vec3 at, float amount, long born, float drift) {
	}

	private static final long LIFE_MS = 900;

	public final NumberSetting range = add(new NumberSetting("range", "Range", 24, 8, 64, 4, " blocks"));
	public final BooleanSetting heals = add(new BooleanSetting("heals", "Show healing too", true));
	public final BooleanSetting playersOnly = add(new BooleanSetting("players_only", "Players only", false));
	public final BooleanSetting hearts = add(new BooleanSetting("hearts", "Show in hearts (÷2)", true));

	private final Map<Integer, Float> health = new HashMap<>();
	private final List<Popup> popups = new ArrayList<>();

	public DamageIndicatorsModule() {
		super("damage_indicators", "Damage Indicators", "Numbers float up from players and mobs when they take damage or heal.", Category.PVP, false);
	}

	public static void register() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "damage_indicators"),
			(g, delta) -> Modules.DAMAGE_INDICATORS.render(g, delta));
	}

	@Override
	public void tick(Minecraft mc) {
		if (!enabled || mc.level == null || mc.player == null) {
			health.clear();
			popups.clear();
			return;
		}
		double r = range.get();
		Map<Integer, Float> seen = new HashMap<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof LivingEntity living) || e == mc.player || e.distanceToSqr(mc.player) > r * r) continue;
			if (playersOnly.get() && !(e instanceof net.minecraft.world.entity.player.Player)) continue;
			float now = living.getHealth();
			Float before = health.get(e.getId());
			seen.put(e.getId(), now);
			if (before == null || living.isDeadOrDying() && now <= 0 && before <= 0) continue;
			float change = now - before;
			if (change < -0.01f || (heals.get() && change > 0.5f)) {
				float drift = (mc.level.getRandom().nextFloat() - 0.5f) * 0.6f;
				popups.add(new Popup(living.position().add(0, living.getBbHeight() + 0.25, 0), change, System.currentTimeMillis(), drift));
			}
		}
		health.clear();
		health.putAll(seen);
		while (popups.size() > 40) popups.removeFirst();
	}

	/** How many indicators are floating right now. */
	public int showing() {
		return popups.size();
	}

	private void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!enabled || popups.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		Camera camera = mc.gameRenderer.mainCamera();
		Vec3 eye = camera.position();
		Vector3fc forward = camera.forwardVector(), up = camera.upVector(), left = camera.leftVector();
		//? if >=1.21.9
		double tanHalf = Math.tan(Math.toRadians(camera.getFov()) / 2);
		//? else
		//double tanHalf = Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
		int w = g.guiWidth(), h = g.guiHeight();
		double aspect = (double) w / h;
		long now = System.currentTimeMillis();
		Iterator<Popup> it = popups.iterator();
		while (it.hasNext()) {
			Popup p = it.next();
			float age = (now - p.born()) / (float) LIFE_MS;
			if (age >= 1) {
				it.remove();
				continue;
			}
			Vec3 at = p.at().add(0, age * 0.6, 0);
			double rx = at.x - eye.x, ry = at.y - eye.y, rz = at.z - eye.z;
			double z = rx * forward.x() + ry * forward.y() + rz * forward.z();
			if (z < 0.2) continue;
			double x = -(rx * left.x() + ry * left.y() + rz * left.z());
			double y = rx * up.x() + ry * up.y() + rz * up.z();
			double sx = (x / (z * tanHalf * aspect) + 1) / 2 * w + p.drift() * 12;
			double sy = (1 - y / (z * tanHalf)) / 2 * h;
			float shown = hearts.get() ? p.amount() / 2 : p.amount();
			String text = (p.amount() > 0 ? "+" : "") + format(shown) + (hearts.get() ? "❤" : "");
			int alpha = (int) (255 * Math.min(1, (1 - age) * 2.5));
			int rgb = p.amount() > 0 ? 0x4ADE80 : Math.abs(p.amount()) >= 6 ? 0xF87171 : 0xFACC15;
			float scale = (float) Math.max(0.6, Math.min(1.4, 6 / z)) * (age < 0.15f ? 0.8f + age * 1.4f : 1f);
			g.pose().pushMatrix();
			g.pose().translate((float) sx, (float) sy);
			g.pose().scale(scale, scale);
			g.centeredText(mc.font, text, 0, -4, (alpha << 24) | rgb);
			g.pose().popMatrix();
		}
	}

	private static String format(float v) {
		float a = Math.abs(v);
		String s = a >= 10 || Math.abs(a - Math.round(a)) < 0.05f ? String.valueOf(Math.round(a)) : String.format(Locale.ROOT, "%.1f", a);
		return v < 0 ? "-" + s : s;
	}
}
