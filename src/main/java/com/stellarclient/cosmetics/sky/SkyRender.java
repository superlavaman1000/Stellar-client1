package com.stellarclient.cosmetics.sky;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.module.Modules;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

/**
 * The custom sky you wear (Wardrobe, Skies), drawn in place of the overworld's sky colour: only on your screen,
 * only in the overworld (the Nether and the End keep theirs), with vanilla's sun, moon, sunrise glow and weather on
 * top. Its texture is painted on a background thread the first time it's needed; vanilla's sky shows until then.
 * Painting, uploading and dropping happen on the client tick, never inside a render pass.
 */
public final class SkyRender {
	/** Where the skies' clock starts after switching the game on, and how long it runs before it comes round again (seconds). */
	private static final double LAP = 7200;
	private static double clock = 20;
	private static long ticked;
	private static Cosmetic wanted;
	private static SkyBuilt built;
	private static Cosmetic painting;
	private static CompletableFuture<Painted> pending;
	private static final SkyFrame FRAME = new SkyFrame();
	/** The sun angle (radians, 0 at noon) and rain brightness vanilla worked out for this frame (1.21.9 and newer). */
	private static float sunAngle = Float.NaN, rainBrightness = 1;
	/** For tests: the sky's clock (seconds), or NaN for the real one. */
	public static float testTime = Float.NaN;
	/** When the sky was last drawn (nanoTime), and the night, rain and thunder it was drawn with. */
	private static long lastDraw;
	private static float lastNight, lastRain, lastThunder;
	/** The fog's colour as last worked out, red below 0 before the first time. */
	private static final float[] FOG = {-1, 0, 0};

	private record Painted(Cosmetic cosmetic, SkyArt art, SkyMesh mesh, int[] pixels, int height) {
	}

	private SkyRender() {
	}

	/** The sky to show now, or null for vanilla's. */
	private static Cosmetic choice() {
		if (!Modules.COSMETICS.enabled || !Modules.COSMETICS.customSkies.get()) return null;
		Cosmetic c = Wardrobe.equipped(Cosmetic.Slot.SKY);
		return c != null && Skies.art(c) != null ? c : null;
	}

	/** Called as vanilla works out the sky's state (1.21.9 and newer). */
	public static void state(float sun, float rain) {
		sunAngle = sun;
		rainBrightness = rain;
	}

	public static void register() {
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> update());
	}

	/** The sky ready to draw this frame, or null for vanilla's (until the one you wear is painted and uploaded). */
	private static SkyBuilt ready() {
		Cosmetic c = choice();
		return c != null && built != null && built.art == Skies.art(c) ? built : null;
	}

	/** Starts (or finishes) painting the sky you wear and swaps it in; on the client tick, outside any render pass. */
	private static SkyBuilt update() {
		Cosmetic c = choice();
		if (c != wanted) {
			wanted = c;
			// a different sky replaces the one kept; turning skies off keeps it, ready for turning them back on
			if (built != null && c != null && built.art != Skies.art(c)) drop();
		}
		if (c == null) return null;
		if (built != null) return built;
		if (pending == null) {
			painting = c;
			SkyArt art = Skies.art(c);
			pending = CompletableFuture.supplyAsync(() -> {
				SkyAtlas atlas = new SkyAtlas(art.layers());
				SkyMesh mesh = new SkyMesh(atlas);
				for (int l = 0; l < art.layers(); l++) mesh.cube(l);
				art.mesh(mesh);
				mesh.horizon();
				mesh.bake();
				art.fog(0); // works out its horizon colour here, off the render thread
				return new Painted(c, art, mesh, atlas.paint(art), atlas.height);
			});
			return null;
		}
		if (!pending.isDone()) return null;
		Painted p;
		try {
			p = pending.join();
		} catch (RuntimeException e) {
			StellarClient.LOGGER.warn("Couldn't paint the sky {}", painting, e);
			p = null;
		}
		pending = null;
		if (p == null || p.cosmetic != wanted) return null;
		built = upload(p);
		return built;
	}

	private static SkyBuilt upload(Painted p) {
		NativeImage img = new NativeImage(SkyAtlas.WIDTH, p.height, false);
		for (int y = 0; y < p.height; y++)
			for (int x = 0; x < SkyAtlas.WIDTH; x++) img.setPixel(x, y, p.pixels[y * SkyAtlas.WIDTH + x]);
		String name = p.cosmetic.name().toLowerCase();
		Identifier id = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "sky/" + name);
		DynamicTexture texture = new DynamicTexture(() -> "stellar sky " + name, img);
		Minecraft.getInstance().getTextureManager().register(id, texture);
		SkyGpu.smooth(texture);
		for (SkyMesh.Section s : p.mesh.sections) SkyGpu.upload(s);
		return new SkyBuilt(p.art, p.mesh, id, texture);
	}

	private static void drop() {
		if (built == null) return;
		for (SkyMesh.Section s : built.mesh.sections) SkyGpu.release(s);
		Minecraft.getInstance().getTextureManager().release(built.id);
		built = null;
		FOG[0] = -1;
	}

	/** For tests: whether the sky you wear is painted and ready to show. */
	public static boolean showing() {
		update();
		return ready() != null;
	}

	/** Whether vanilla's sky disc (its plain sky colour) gives way to the custom sky this frame. */
	public static boolean active() {
		return ready() != null;
	}

	/** Whether vanilla's stars are hidden (the sky brings its own). */
	public static boolean hidesStars() {
		SkyBuilt sky = ready();
		return sky != null && sky.art.ownStars();
	}

	/**
	 * Pulls vanilla's fog colour (r, g, b from 0 to 1, changed in place) towards the horizon of the custom sky being
	 * drawn, so distant terrain meets the sky without a band of vanilla blue. Only while the custom sky shows (so
	 * never in the Nether or the End) and only in open air: the caller leaves water, lava and snow fog alone, and
	 * Blindness and Darkness keep theirs.
	 */
	public static void tintFog(net.minecraft.client.Camera camera, org.joml.Vector4f color) {
		float[] c = {color.x, color.y, color.z};
		if (tintFog(camera, c)) color.set(c[0], c[1], c[2], color.w);
	}

	/** The same for loose r, g, b; returns whether it changed them. */
	public static boolean tintFog(net.minecraft.client.Camera camera, float[] rgb) {
		//? if >=26.4 {
		/*if (camera.getFogType() != net.minecraft.world.level.material.FogType.NONE) return false;
		*///?} else
		if (camera.getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE) return false;
		SkyBuilt sky = ready();
		if (sky == null || System.nanoTime() - lastDraw > 500_000_000L) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && (mc.player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)
			|| mc.player.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS))) return false;
		float night = lastNight;
		int c = sky.art.fog(night);
		float dim = 1 - 0.28f * lastRain - 0.22f * lastThunder;
		// as the sky itself: rain thins it towards vanilla's; dawn and dusk keep more of vanilla's sunrise glow
		float twilight = 1 - Math.abs(night * 2 - 1);
		float pull = SkyArt.fogPull(night) * (1 - 0.42f * lastRain - 0.2f * lastThunder) * (1 - 0.45f * twilight);
		rgb[0] += ((c >> 16 & 255) / 255f * dim - rgb[0]) * pull;
		rgb[1] += ((c >> 8 & 255) / 255f * dim - rgb[1]) * pull;
		rgb[2] += ((c & 255) / 255f * dim - rgb[2]) * pull;
		System.arraycopy(rgb, 0, FOG, 0, 3);
		return true;
	}

	/**
	 * Draws the sky. pass: vanilla's sky render pass (26.3 and newer, else null); frustum: the camera's turn when
	 * the vertices must be turned by hand (1.21), else null. Returns false when there's no custom sky to draw.
	 */
	public static boolean draw(Object pass, Matrix4f frustum) {
		SkyBuilt sky = ready();
		if (sky == null) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return false;
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		float sun, rain;
		//? if >=1.21.9 {
		sun = Float.isNaN(sunAngle) ? 0 : sunAngle;
		rain = 1 - rainBrightness;
		//?} else {
		/*sun = mc.level.getSunAngle(pt);
		rain = mc.level.getRainLevel(pt);
		*///?}
		float thunder = mc.level.getThunderLevel(pt);
		float day = SkyPaint.sat((float) Math.cos(sun) * 2 + 0.5f);
		boolean animate = Modules.COSMETICS.animatedSkies.get();
		// runs by the time since the last frame, so changing the speed never makes the sky jump
		long now = System.nanoTime();
		if (ticked != 0 && animate) clock = (clock + Math.min(1, (now - ticked) / 1e9) * Modules.COSMETICS.skySpeed.get() / 100) % LAP;
		ticked = now;
		float time = !Float.isNaN(testTime) ? testTime : animate ? (float) clock : 0;
		FRAME.reset(time, 1 - day, rain, thunder, animate);
		lastDraw = System.nanoTime();
		lastNight = 1 - day;
		lastRain = rain;
		lastThunder = thunder;
		sky.art.frame(FRAME);
		if (FOG[0] >= 0) FRAME.addHaze(sky.mesh.horizon, FOG[0], FOG[1], FOG[2]);
		SkyGpu.draw(sky, FRAME.draws(), pass, frustum);
		return true;
	}
}
