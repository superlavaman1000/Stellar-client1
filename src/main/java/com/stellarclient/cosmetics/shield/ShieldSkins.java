package com.stellarclient.cosmetics.shield;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.StellarClient;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.PreviewAvatar;
import com.stellarclient.cosmetics.RemoteCosmetics;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.module.Modules;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/**
 * Shield skins in the game: decides whose shield is being drawn (yours in first person and in item slots, a
 * player's in third person, the wardrobe preview's) and draws the plain vanilla shield model with that skin's
 * face painted on, like a banner pattern (see ShieldFaces). Shields carrying a real banner always stay vanilla.
 * The skin keeps Shield Colors' tint (and Shield Colors can draw plain shields in grey here). Skins that glow draw their glow in a second,
 * full-bright pass. Every skin moves: while it is on screen (and "Animated shield skins" is on) its face and
 * glow are repainted up to 15 times a second, and only the painted part of each texture is sent again.
 */
public final class ShieldSkins {
	private static final Map<Cosmetic, Skin> SKINS = new EnumMap<>(Cosmetic.class);
	//? if !=1.21.4 {
	//? if >=26.1 {
	private static final Identifier VANILLA = Identifier.withDefaultNamespace("textures/entity/shield/shield_base_nopattern.png");
	//?} else
	/*private static final Identifier VANILLA = Identifier.withDefaultNamespace("textures/entity/shield_base_nopattern.png");*/
	//?} else {
	/*private static final Identifier VANILLA = Identifier.withDefaultNamespace("textures/entity/shield/shield_base_nopattern.png");
	*///?}
	private static int[] vanilla;
	/** How often a moving face is repainted (about 15 a second). */
	private static final long FRAME_MS = 66;
	/** The time animations start from, so their first frame is the still picture. */
	private static final long START = System.currentTimeMillis();

	/** A shield in your own hand is being drawn in first person. */
	private static boolean inHand;
	/** The entity holding the shield being drawn in third person, or NOBODY. */
	private static int heldBy = Integer.MIN_VALUE;
	private static final int NOBODY = Integer.MIN_VALUE;
	/** Where the item being drawn right now is shown (set around every item's draw). */
	private static ItemDisplayContext display = ItemDisplayContext.NONE;

	private ShieldSkins() {
	}

	private static final class Skin {
		final ShieldFaces.Face face;
		/** The whole texture as it looks with animation off. */
		final int[] pixels;
		Identifier texture, glowTexture;
		DynamicTexture base, glow;
		final int[] glowPixels;
		/** For animating: the face's still colours and shading, and the painted area of each texture. */
		int[] still, art, glowArt;
		float[] shade;
		NativeImage artImage, glowImage;
		long painted;
		/** The time of the frame shown, in seconds (0: the still picture). */
		float shown;
		/** How many frames have been sent (for tests). */
		int frames;

		Skin(ShieldFaces.Face face, int[] pixels) {
			this.face = face;
			this.pixels = pixels;
			this.glowPixels = face.glows() ? new int[ShieldTexture.SIZE * ShieldTexture.SIZE] : null;
		}
	}

	// ------------------------------------------------------------------ building

	/** The vanilla shield texture (ARGB, 64 x 64), from the resource packs in use; plain wood if it can't be read. */
	private static synchronized int[] vanilla() {
		if (vanilla != null) return vanilla;
		int[] px = new int[64 * 64];
		java.util.Arrays.fill(px, 0xFF7A5A36);
		try (InputStream in = Minecraft.getInstance().getResourceManager().getResource(VANILLA).orElseThrow().open();
			NativeImage img = NativeImage.read(in)) {
			int w = img.getWidth(), h = img.getHeight();
			for (int y = 0; y < 64; y++) {
				for (int x = 0; x < 64; x++) px[y * 64 + x] = img.getPixel(x * w / 64, y * h / 64);
			}
		} catch (Exception e) {
			StellarClient.LOGGER.warn("Could not read the vanilla shield texture for shield skins", e);
		}
		return vanilla = px;
	}

	private static Skin skin(Cosmetic c) {
		if (c == null || c.slot != Cosmetic.Slot.SHIELD) return null;
		synchronized (SKINS) {
			Skin s = SKINS.get(c);
			if (s != null || SKINS.containsKey(c)) return s;
			ShieldFaces.Face face = ShieldFaces.create(c.name());
			if (face != null) s = new Skin(face, ShieldTexture.build(vanilla(), face));
			SKINS.put(c, s);
			return s;
		}
	}

	/** True when the skin moves, so pictures of it in item slots have to be redrawn every frame. */
	public static boolean animated(Cosmetic c) {
		Skin s = skin(c);
		return s != null && s.face.animated() && Modules.COSMETICS.animatedShieldSkins.get();
	}

	/**
	 * For tests: a fingerprint of the skin's face as last sent to its texture and of its glow, and how many
	 * frames have been sent ("hash/hash/frames"), or null before it has been drawn.
	 */
	public static String shown(Cosmetic c) {
		Skin s = skin(c);
		if (s == null || s.texture == null) return null;
		int[] art = s.art != null ? s.art : s.pixels;
		return java.util.Arrays.hashCode(art) + "/" + (s.glowArt != null ? java.util.Arrays.hashCode(s.glowArt) : 0) + "/" + s.frames + "@" + s.shown;
	}

	/** A picture of the skin for cards (ARGB, size x size), or null if it has none. */
	public static int[] icon(Cosmetic c, int size) {
		Skin s = skin(c);
		return s == null ? null : ShieldTexture.icon(s.pixels, s.face, size);
	}

	// ------------------------------------------------------------------ whose shield

	public static void beginHand(ItemStack stack) {
		inHand = stack.is(Items.SHIELD);
	}

	public static void endHand() {
		inHand = false;
	}

	public static void beginHeld(int entityId, ItemStack stack) {
		heldBy = stack.is(Items.SHIELD) ? entityId : NOBODY;
	}

	public static void endHeld() {
		heldBy = NOBODY;
	}

	/** Where the item being drawn right now is shown. */
	public static ItemDisplayContext displayContext() {
		return display;
	}

	/** The display context of the item being drawn; returns the one before, to put back afterwards. */
	public static ItemDisplayContext display(ItemDisplayContext now) {
		ItemDisplayContext before = display;
		display = now;
		return before;
	}

	/** The skin on your own shields (first person, item slots), or null. */
	public static Cosmetic own() {
		if (!Modules.COSMETICS.enabled || !Modules.COSMETICS.shieldSkins.get()) return null;
		return Wardrobe.equipped(Cosmetic.Slot.SHIELD);
	}

	/** The skin for the shield being drawn right now, or null for the vanilla look. */
	private static Cosmetic current() {
		if (heldBy == PreviewAvatar.ID) return PreviewAvatar.wearing(Cosmetic.Slot.SHIELD);
		if (!Modules.COSMETICS.enabled || !Modules.COSMETICS.shieldSkins.get()) return null;
		if (inHand) return Wardrobe.equipped(Cosmetic.Slot.SHIELD);
		Minecraft mc = Minecraft.getInstance();
		if (heldBy != NOBODY) {
			if (mc.level == null || mc.player == null) return null;
			if (heldBy == mc.player.getId()) return Wardrobe.equipped(Cosmetic.Slot.SHIELD);
			if (!Modules.COSMETICS.showOthers.get() || Modules.FOCUS.hidesOthersCosmetics()) return null;
			Entity entity = mc.level.getEntity(heldBy);
			return entity == null ? null : RemoteCosmetics.equipped(entity, Cosmetic.Slot.SHIELD);
		}
		// Item slots show your own skin; shields lying about or in frames stay as they are.
		return display == ItemDisplayContext.GUI ? Wardrobe.equipped(Cosmetic.Slot.SHIELD) : null;
	}

	// ------------------------------------------------------------------ drawing

	/**
	 * Draws the vanilla shield model with the skin for the shield being drawn. Returns false (and draws
	 * nothing) when no skin applies, so vanilla carries on; a shield with a banner on it is always vanilla.
	 */
	// Called by ShieldSpecialRendererMixin, which 1.21.2 doesn't have (shield skins are off there).
	//? if !=1.21.2 {
	//? if !=1.21.4 {
	//? if <1.21.2 || =1.21.6 {
	/*public static boolean submit(net.minecraft.client.model.Model model, DataComponentMap components, PoseStack poseStack, SubmitNodeCollector collector, int light,
	*///?} else
	public static boolean submit(Model<Unit> model, DataComponentMap components, PoseStack poseStack, SubmitNodeCollector collector, int light,
		int overlay, boolean foil, int outline) {
		if (components != null && (components.get(DataComponents.BASE_COLOR) != null
			|| !components.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers().isEmpty())) {
			return false;
		}
		Cosmetic c = current();
		Skin s = c == null ? null : skin(c);
		Identifier texture, glowTexture = null;
		if (s != null) {
			textures(c, s);
			texture = s.texture;
			glowTexture = s.glowTexture;
		} else if (Modules.SHIELD_COLORS.greyNow()) {
			texture = grey(); // Shield Colors: a plain shield in grey, so its colour comes out clean
		} else {
			return false;
		}
		int tint = Modules.SHIELD_COLORS.tint();
		// Before 26.1 vanilla turns the shield model the right way round inside the very method this replaces
		// (scale 1, -1, -1); without it the skinned shield is drawn back to front and upside down.
		//? if <26.1 {
		/*poseStack.pushPose();
		poseStack.scale(1.0F, -1.0F, -1.0F);
		*///?}
		//? if >=26.3 || <1.21.2 {
		collector.submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entitySolid(texture), light, overlay, tint, null, outline);
		if (glowTexture != null) {
			collector.order(1).submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entityTranslucentEmissive(glowTexture),
				LightCoordsUtil.FULL_BRIGHT, overlay, tint, null, 0);
		}
		if (foil) collector.order(2).submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.patternedShieldGlint(), light, overlay, -1, null, 0);
		//?} else {
		/*// 26.2 and older: submitModel also takes the block-breaking overlay; shields use the plain entity glint.
		collector.submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entitySolid(texture), light, overlay, tint, null, outline, null);
		if (glowTexture != null) {
			collector.order(1).submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entityTranslucentEmissive(glowTexture),
				LightCoordsUtil.FULL_BRIGHT, overlay, tint, null, 0, null);
		}
		if (foil) collector.order(2).submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entityGlint(), light, overlay, -1, null, 0, null);
		*///?}
		//? if <26.1
		/*poseStack.popPose();*/
		return true;
	}
	//?}
	//?}

	/** Uploads the skin's textures the first time it is drawn; after that a moving skin gets its next frame here. */
	private static void textures(Cosmetic c, Skin s) {
		long now = System.currentTimeMillis();
		String name = c.name().toLowerCase();
		if (s.texture == null) {
			s.texture = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "shield_skins/" + name);
			s.base = new DynamicTexture(() -> "stellar shield " + name, image(s.pixels));
			Minecraft.getInstance().getTextureManager().register(s.texture, s.base);
			if (s.glowPixels != null) {
				ShieldTexture.glow(s.face, 0, s.glowPixels);
				s.glow = new DynamicTexture(() -> "stellar shield glow " + name, image(s.glowPixels));
				s.glowTexture = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "shield_skins/" + name + "_glow");
				Minecraft.getInstance().getTextureManager().register(s.glowTexture, s.glow);
			}
			s.painted = now;
			return;
		}
		if (!s.face.animated()) return;
		float t;
		if (Modules.COSMETICS.animatedShieldSkins.get()) {
			if (now - s.painted < FRAME_MS) return;
			// never exactly 0, which is kept for the still picture
			t = Math.max(0.001f, ((now - START) % 3_600_000L) / 1000f);
		} else {
			// Turned off: back to the still picture, once.
			if (s.shown == 0) return;
			t = 0;
		}
		s.painted = now;
		s.shown = t;
		paint(s, t);
	}

	/** Paints the skin's face (and glow) at time t and sends just the painted area of each texture. */
	private static void paint(Skin s, float t) {
		int w = ShieldTexture.ART_W, h = ShieldTexture.ART_H;
		if (s.still == null) {
			s.still = ShieldTexture.still(s.face);
			s.shade = ShieldTexture.shade();
			s.art = new int[w * h];
			s.artImage = new NativeImage(w, h, true);
			if (s.glow != null) {
				s.glowArt = new int[w * h];
				s.glowImage = new NativeImage(w, h, true);
			}
		}
		//? if !=1.21.4 {
		var encoder = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder();
		//?}
		ShieldTexture.art(s.face, s.still, s.shade, t, s.art);
		send(s.art, s.artImage);
		//? if !=1.21.4 {
		//? if >=26.4 {
		/*s.artImage.writeToGpuTexture(encoder, s.base.getTexture(), 0, 0, ShieldTexture.ART_X, ShieldTexture.ART_Y);
		*///?} elif !=26.1 {
		encoder.writeToTexture(s.base.getTexture(), s.artImage, 0, 0, ShieldTexture.ART_X, ShieldTexture.ART_Y);
		//?} else
		/*encoder.writeToTexture(s.base.getTexture(), s.artImage, 0, 0, ShieldTexture.ART_X, ShieldTexture.ART_Y, w, h, 0, 0);*/
		//?} else {
		/*com.stellarclient.compat.Textures.write(s.base, s.artImage, ShieldTexture.ART_X, ShieldTexture.ART_Y);
		*///?}
		if (s.glow != null) {
			ShieldTexture.glowArt(s.face, t, s.glowArt);
			send(s.glowArt, s.glowImage);
			//? if !=1.21.4 {
			//? if >=26.4 {
			/*s.glowImage.writeToGpuTexture(encoder, s.glow.getTexture(), 0, 0, ShieldTexture.ART_X, ShieldTexture.ART_Y);
			*///?} elif !=26.1 {
			encoder.writeToTexture(s.glow.getTexture(), s.glowImage, 0, 0, ShieldTexture.ART_X, ShieldTexture.ART_Y);
			//?} else
			/*encoder.writeToTexture(s.glow.getTexture(), s.glowImage, 0, 0, ShieldTexture.ART_X, ShieldTexture.ART_Y, w, h, 0, 0);*/
			//?} else {
			/*com.stellarclient.compat.Textures.write(s.glow, s.glowImage, ShieldTexture.ART_X, ShieldTexture.ART_Y);
			*///?}
		}
		s.frames++;
	}

	private static void send(int[] px, NativeImage image) {
		int w = image.getWidth();
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < w; x++) image.setPixel(x, y, px[y * w + x]);
		}
	}

	private static Identifier greyTexture;

	/** The vanilla shield in light grey (for Shield Colors), uploaded the first time it is needed. */
	private static Identifier grey() {
		if (greyTexture != null) return greyTexture;
		int[] v = vanilla();
		int[] px = new int[v.length];
		for (int i = 0; i < v.length; i++) {
			int c = v[i];
			float lum = 0.3f * ((c >> 16) & 0xFF) + 0.59f * ((c >> 8) & 0xFF) + 0.11f * (c & 0xFF);
			// Lifted, so a colour multiplied onto it stays bright.
			int l = Math.min(255, Math.round(lum * 1.35f + 30));
			px[i] = (c & 0xFF000000) | l << 16 | l << 8 | l;
		}
		Identifier id = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "shield_skins/grey");
		NativeImage image = new NativeImage(64, 64, true);
		for (int y = 0; y < 64; y++) {
			for (int x = 0; x < 64; x++) image.setPixel(x, y, px[y * 64 + x]);
		}
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "stellar shield grey", image));
		return greyTexture = id;
	}

	private static NativeImage image(int[] px) {
		NativeImage image = new NativeImage(ShieldTexture.SIZE, ShieldTexture.SIZE, true);
		for (int y = 0; y < ShieldTexture.SIZE; y++) {
			for (int x = 0; x < ShieldTexture.SIZE; x++) image.setPixel(x, y, px[y * ShieldTexture.SIZE + x]);
		}
		return image;
	}
}
