package com.stellarclient.accessibility;

import com.stellarclient.StellarClient;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.pvp.CrosshairIndicatorsModule;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * Visual Sounds (accessibility): important sounds shown on screen, with the direction they came from, as arcs
 * around the crosshair or markers on the screen edge. It only uses what vanilla subtitles already get: the sounds
 * the client plays, with a subtitle, heard within their own range (Minecraft's {@code SoundEventListener}, the
 * same hook as Options > Accessibility > Show Subtitles). Nothing comes from the server that the game doesn't
 * already play out loud. Off by default.
 */
public class VisualAudioModule extends Module {
	public static final String AROUND = "Around the crosshair", EDGE = "Screen edge";

	/** What a sound is, by its sound event name; each kind has its own colour and switch. */
	public enum Kind {
		FOOTSTEPS(0xFF7DD3FC),
		HITS(0xFFFF5A5A),
		EXPLOSIONS(0xFFFF9A2E),
		PEARLS(0xFFC084FC),
		CHESTS(0xFFFACC15),
		BOWS(0xFF5BE37A),
		OTHER(0xFFE5E7EB);

		public final int color;

		Kind(int color) {
			this.color = color;
		}

		/** The kind of a sound event, from its id (minecraft:block.stone.step, minecraft:entity.generic.explode...). */
		public static Kind of(String path) {
			String p = path.toLowerCase(Locale.ROOT);
			if (p.contains("explode") || p.contains("tnt.primed") || p.contains("creeper.primed") || p.contains("respawn_anchor.deplete")
				|| p.contains("end_crystal") || p.contains("firework_rocket.blast") || p.contains("firework_rocket.large_blast")) return EXPLOSIONS;
			if (p.contains("ender_pearl") || p.contains("teleport") || p.contains("chorus_fruit")) return PEARLS;
			if (p.contains("arrow") || p.contains("crossbow") || p.contains("bow.shoot") || p.contains("trident.throw") || p.contains("trident.hit")
				|| p.contains("snowball.throw") || p.contains("egg.throw") || p.contains("wind_charge")) return BOWS;
			if (p.contains("chest") || p.contains("barrel") || p.contains("shulker_box") || p.contains("ender_chest")) return CHESTS;
			if (p.contains("player.attack") || p.endsWith(".hurt") || p.contains(".hurt_") || p.contains("shield.block") || p.contains("shield.break")
				|| p.contains("totem.use") || p.contains("mace.smash")) return HITS;
			if (p.endsWith(".step") || p.contains("footsteps") || p.endsWith(".land") && p.startsWith("entity")) return FOOTSTEPS;
			return OTHER;
		}
	}

	public final ModeSetting style = add(null, new ModeSetting("style", "Where", AROUND, AROUND, EDGE),
		"Around the crosshair: arcs pointing at the sound. Screen edge: markers at the edge of the screen.");
	public final BooleanSetting labels = add(null, new BooleanSetting("labels", "Show what the sound is", true),
		"The sound's subtitle (Footsteps, Chest opens, Explosion...) next to its marker.");
	public final BooleanSetting distance = add(new BooleanSetting("distance", "Show how far away", false));
	public final NumberSetting size = add(new NumberSetting("size", "Size", 100, 50, 200, 10, "%"));
	public final NumberSetting opacity = add(new NumberSetting("opacity", "Opacity", 90, 20, 100, 5, "%"));
	public final NumberSetting duration = add(new NumberSetting("duration", "Show each sound for", 2, 1, 5, 0.5, " s"));
	public final BooleanSetting footsteps = add("Sounds to show", new BooleanSetting("footsteps", "Footsteps", true));
	public final BooleanSetting hits = add("Sounds to show", new BooleanSetting("hits", "Hits and damage", true));
	public final BooleanSetting explosions = add("Sounds to show", new BooleanSetting("explosions", "Explosions and TNT", true));
	public final BooleanSetting pearls = add("Sounds to show", new BooleanSetting("pearls", "Ender pearls and teleports", true));
	public final BooleanSetting chests = add("Sounds to show", new BooleanSetting("chests", "Chests and containers", true));
	public final BooleanSetting bows = add("Sounds to show", new BooleanSetting("bows", "Bows and projectiles", true));
	public final BooleanSetting other = add("Sounds to show", new BooleanSetting("other", "Every other sound with a subtitle", false),
		"Doors, mobs, water, blocks breaking... anything vanilla subtitles would list.");

	/** One sound on screen. */
	private record Cue(Kind kind, String text, Vec3 at, long time) {
	}

	private final List<Cue> cues = new ArrayList<>();
	private boolean listening;

	public VisualAudioModule() {
		super("visual_audio", "Visual Sounds",
			"Shows important sounds on screen and where they came from: footsteps, hits, explosions, pearls, chests and bows, around the crosshair or at the screen edge. Uses the same sounds as subtitles.",
			Category.ACCESSIBILITY, false);
	}

	public void register() {
		// Last, like subtitles: over the rest of the HUD, so a cue is never hidden under the minimap or hotbar.
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "visual_audio"), this::render);
	}

	@Override
	public void tick(Minecraft mc) {
		if (!listening && mc.getSoundManager() != null) {
			mc.getSoundManager().addListener(new Listener());
			listening = true;
		}
		if (!enabled || mc.player == null) {
			synchronized (cues) {
				cues.clear();
			}
		}
	}

	private boolean shows(Kind kind) {
		return switch (kind) {
			case FOOTSTEPS -> footsteps.get();
			case HITS -> hits.get();
			case EXPLOSIONS -> explosions.get();
			case PEARLS -> pearls.get();
			case CHESTS -> chests.get();
			case BOWS -> bows.get();
			case OTHER -> other.get();
		};
	}

	/** The vanilla subtitle hook: a sound the client is playing now, its subtitle and the range it carries. */
	private void heard(SoundInstance sound, WeighedSoundEvents event, float range) {
		if (!enabled || event == null) return;
		Component subtitle = event.getSubtitle();
		if (subtitle == null) return; // vanilla subtitles skip it too
		// Sounds without a place (interface clicks, music, your own hand) have no direction to show.
		if (sound.isRelative() || sound.getAttenuation() == SoundInstance.Attenuation.NONE || Float.isInfinite(range)) return;
		//? if >=1.21.11 {
		Identifier id = sound.getIdentifier();
		//?} else
		/*Identifier id = sound.getLocation();*/
		add(Kind.of(id.getPath()), subtitle.getString(), new Vec3(sound.getX(), sound.getY(), sound.getZ()), range);
	}

	private void add(Kind kind, String text, Vec3 at, float range) {
		if (!shows(kind)) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Vec3 ear = mc.player.getEyePosition();
		double d = at.distanceTo(ear);
		if (d > range) return; // out of earshot: vanilla subtitles wouldn't list it either
		if (at.distanceTo(mc.player.position()) < 1.5) return; // your own steps and swings
		long now = System.currentTimeMillis();
		synchronized (cues) {
			for (int i = 0; i < cues.size(); i++) {
				Cue c = cues.get(i);
				// The same sound again (footsteps in a row): the marker moves along instead of stacking.
				if (c.kind == kind && c.text.equals(text) && c.at.distanceTo(at) < 4 && now - c.time < 1500) {
					cues.set(i, new Cue(kind, text, at, now));
					return;
				}
			}
			cues.add(new Cue(kind, text, at, now));
			while (cues.size() > 16) cues.remove(0);
		}
	}

	/** Test hook: shows a sound as if it had just played at that spot. */
	public void hearForTest(String soundPath, String subtitle, Vec3 at) {
		add(Kind.of(soundPath), subtitle, at, 48);
	}

	/** Is a sound of this kind on screen (for tests)? */
	public boolean showsForTest(Kind kind) {
		synchronized (cues) {
			return cues.stream().anyMatch(c -> c.kind == kind);
		}
	}

	/** How many sounds are on screen (for tests). */
	public int shownForTest() {
		synchronized (cues) {
			return cues.size();
		}
	}

	private void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (!enabled || mc.player == null) return;
		List<Cue> now;
		long t = System.currentTimeMillis();
		float life = duration.get().floatValue();
		synchronized (cues) {
			cues.removeIf(c -> (t - c.time) / 1000f > life);
			if (cues.isEmpty()) return;
			now = new ArrayList<>(cues);
		}
		Vec3 ear = mc.player.getEyePosition();
		double yaw = Math.toRadians(mc.player.getViewYRot(1f));
		double fx = -Math.sin(yaw), fz = Math.cos(yaw), rx = -Math.cos(yaw), rz = -Math.sin(yaw);
		float k = size.get().floatValue() / 100f;
		float baseAlpha = opacity.get().floatValue() / 100f;
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
		boolean edge = style.is(EDGE);
		float gs = (float) mc.getWindow().getGuiScale();
		placed.clear();
		for (Iterator<Cue> it = now.iterator(); it.hasNext(); ) {
			Cue c = it.next();
			double dx = c.at.x - ear.x, dz = c.at.z - ear.z, dy = c.at.y - ear.y;
			double flat = Math.sqrt(dx * dx + dz * dz);
			// clockwise from the top of the screen: 0 in front of you, a quarter turn to your right
			double angle = flat < 1e-4 ? 0 : Math.atan2((dx * rx + dz * rz) / flat, (dx * fx + dz * fz) / flat);
			float age = (t - c.time) / 1000f;
			float alpha = baseAlpha * (age < 0.1f ? age / 0.1f : age > life - 0.6f ? Math.max(0, (life - age) / 0.6f) : 1f);
			double dist = Math.sqrt(flat * flat + dy * dy);
			float near = (float) Math.max(0.35, 1 - dist / 32.0); // closer sounds draw bigger
			String label = labelFor(c, dy, dist);
			if (edge) drawEdge(g, c, angle, alpha, near, k, label);
			else drawAround(g, c, angle, alpha, near, k, gs, cx, cy, label);
		}
	}

	private String labelFor(Cue c, double dy, double dist) {
		if (!labels.get() && !distance.get()) return null;
		StringBuilder s = new StringBuilder();
		if (labels.get()) s.append(c.text);
		if (distance.get()) {
			if (!s.isEmpty()) s.append("  ");
			s.append(Math.round(dist)).append('m');
		}
		if (dy > 2.5) s.append(" \u2191"); // above you
		else if (dy < -2.5) s.append(" \u2193"); // below you
		return s.toString();
	}

	/** An arc around the crosshair pointing at the sound (like the hit-direction arcs), and its name beyond it. */
	private void drawAround(GuiGraphicsExtractor g, Cue c, double angle, float alpha, float near, float k, float gs, int cx, int cy, String label) {
		float u = gs * k;
		float r = 30 * u;
		double half = Math.toRadians(10 + 16 * near);
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(1 / gs, 1 / gs);
		CrosshairIndicatorsModule.ring(g, r + 1, Math.max(3, Math.round(u * 2.2f)), angle - half - 0.02, angle + half + 0.02, alpha(0xFF000000, 0.45f * alpha));
		CrosshairIndicatorsModule.ring(g, r, Math.max(2, Math.round(u * 1.6f)), angle - half, angle + half, alpha(c.kind.color, alpha));
		g.pose().popMatrix();
		if (label != null) {
			float lr = 30 * k + 12 * k + 4;
			label(g, label, cx + (float) Math.sin(angle) * lr * 1.25f, cy - (float) Math.cos(angle) * lr, c.kind.color, alpha, Math.cos(angle) > 0 ? -1 : 1);
		}
	}

	/**
	 * A marker near the edge of the screen in the sound's direction, its name just inside. The frame keeps clear of
	 * the hotbar at the bottom and a little in from the other edges, centred between them.
	 */
	private void drawEdge(GuiGraphicsExtractor g, Cue c, double angle, float alpha, float near, float k, String label) {
		float w = g.guiWidth(), h = g.guiHeight();
		float left = Math.max(10 * k, w * 0.05f), right = w - left;
		float top = Math.max(12 * k, h * 0.08f), bottom = Math.max(h / 2f + 24, h - 52);
		float ccx = (left + right) / 2, ccy = (top + bottom) / 2;
		double sx = Math.sin(angle), sy = -Math.cos(angle);
		double tx = Math.abs(sx) < 1e-6 ? Double.MAX_VALUE : (right - ccx) / Math.abs(sx);
		double ty = Math.abs(sy) < 1e-6 ? Double.MAX_VALUE : (sy < 0 ? ccy - top : bottom - ccy) / Math.abs(sy);
		double tt = Math.min(tx, ty);
		float px = (float) (ccx + sx * tt), py = (float) (ccy + sy * tt);
		float len = (14 + 14 * near) * k, th = 3 * k;
		boolean sides = tx < ty; // on the left or right edge
		float bw = sides ? th : len, bh = sides ? len : th;
		Paint.rect(g, px - bw / 2 - 1, py - bh / 2 - 1, bw + 2, bh + 2, th, alpha(0xFF000000, 0.45f * alpha));
		Paint.rect(g, px - bw / 2, py - bh / 2, bw, bh, th / 2, alpha(c.kind.color, alpha));
		Paint.circle(g, px, py, 2.2f * k, alpha(0xFFFFFFFF, alpha * 0.9f));
		if (label != null) {
			float in = 10 * k + Text.width(TextRole.CAPTION, label) / 2;
			float lx = sides ? px - (float) Math.signum(sx) * in : px;
			float ly = sides ? py : py - (float) Math.signum(sy) * 12 * k;
			label(g, label, lx, ly, c.kind.color, alpha, sides ? 1 : sy < 0 ? 1 : -1);
		}
	}

	/** The label boxes drawn so far this frame, so the next one moves out of their way. */
	private final List<float[]> placed = new ArrayList<>();

	/** A name pill centred at (x, midY), kept on screen; if it would cover another, it steps by a line in direction dir. */
	private void label(GuiGraphicsExtractor g, String text, float x, float midY, int color, float alpha, int dir) {
		float tw = Text.width(TextRole.CAPTION, text);
		float lh = TextRole.CAPTION.lineHeight();
		float w = g.guiWidth(), h = g.guiHeight();
		x = Math.max(tw / 2 + 5, Math.min(w - tw / 2 - 5, x));
		midY = Math.max(lh / 2 + 4, Math.min(h - lh / 2 - 4, midY));
		for (int tries = 0; tries < 8 && overlaps(x - tw / 2 - 3, midY - lh / 2 - 2, tw + 6, lh + 4); tries++) {
			float next = midY + dir * (lh + 6);
			if (next < lh / 2 + 4 || next > h - lh / 2 - 4) break;
			midY = next;
		}
		placed.add(new float[] {x - tw / 2 - 3, midY - lh / 2 - 2, tw + 6, lh + 4});
		Paint.rect(g, x - tw / 2 - 3, midY - lh / 2 - 2, tw + 6, lh + 4, 2, alpha(0xC0000000, alpha));
		Paint.rect(g, x - tw / 2 - 3, midY - lh / 2 - 2, 1.5f, lh + 4, 0, alpha(color, alpha));
		Text.drawCentered(g, TextRole.CAPTION, text, x, midY, alpha(0xFFFFFFFF, alpha));
	}

	private boolean overlaps(float x, float y, float w, float h) {
		for (float[] r : placed) {
			if (x < r[0] + r[2] + 2 && r[0] < x + w + 2 && y < r[1] + r[3] + 1 && r[1] < y + h + 1) return true;
		}
		return false;
	}

	private static int alpha(int argb, float a) {
		int base = argb >>> 24;
		int v = Math.max(0, Math.min(255, Math.round(base * a)));
		return (v << 24) | (argb & 0xFFFFFF);
	}

	/** Minecraft's listener interface: 26.4 adds a fourth argument (unused here). */
	private final class Listener implements SoundEventListener {
		//? if >=26.4 {
		/*@Override
		public void onPlaySound(SoundInstance sound, WeighedSoundEvents event, float range, boolean repeat) {
			heard(sound, event, range);
		}
		*///?} else {
		@Override
		public void onPlaySound(SoundInstance sound, WeighedSoundEvents event, float range) {
			heard(sound, event, range);
		}
		//?}
	}
}
