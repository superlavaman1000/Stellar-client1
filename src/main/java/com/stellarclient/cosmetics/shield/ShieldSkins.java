package com.stellarclient.cosmetics.shield;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stellarclient.StellarClient;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.PreviewAvatar;
import com.stellarclient.cosmetics.RemoteCosmetics;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.module.Modules;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/**
 * Shield skins in the game: decides whose shield is being drawn (yours in first person and in item slots, a
 * player's in third person, the wardrobe preview's), and draws that player's skin instead of the vanilla
 * plate. The skin keeps PvP Optimizer's green and red shield tint. Skins are built once in the background
 * when the game starts; animated ones repaint their glow a few times a second while they are on screen.
 */
public final class ShieldSkins {
	private static final Map<Cosmetic, Skin> SKINS = new EnumMap<>(Cosmetic.class);
	private static CompletableFuture<Void> building;
	/** How often an animated skin's glow is repainted. */
	private static final long FRAME_MS = 66;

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
		final ShieldDesign design;
		final ShieldMesh mesh;
		Identifier texture;
		DynamicTexture dynamic;
		long painted;

		Skin(ShieldDesign design, ShieldMesh mesh) {
			this.design = design;
			this.mesh = mesh;
		}
	}

	// ------------------------------------------------------------------ building

	/** Starts painting every skin on a worker thread. */
	public static synchronized void prepare() {
		if (building != null) return;
		building = CompletableFuture.runAsync(() -> {
			long start = System.nanoTime();
			for (Cosmetic c : Cosmetic.values()) {
				if (c.slot != Cosmetic.Slot.SHIELD) continue;
				try {
					ShieldLook look = Looks.create(c.name());
					if (look == null) continue;
					ShieldDesign design = ShieldDesign.build(look);
					Skin skin = new Skin(design, ShieldMesh.build(design));
					synchronized (SKINS) {
						SKINS.put(c, skin);
					}
				} catch (Exception e) {
					StellarClient.LOGGER.error("Could not build the {} shield skin", c.displayName, e);
				}
			}
			StellarClient.LOGGER.info("Built {} shield skins in {} ms", SKINS.size(), (System.nanoTime() - start) / 1_000_000);
		});
	}

	/** Waits for every skin (tests and icon export). */
	public static void await() {
		prepare();
		building.join();
	}

	private static Skin skin(Cosmetic c) {
		if (c == null || c.slot != Cosmetic.Slot.SHIELD) return null;
		prepare();
		synchronized (SKINS) {
			return SKINS.get(c);
		}
	}

	/** True when the skin moves, so pictures of it in item slots have to be redrawn every frame. */
	public static boolean animated(Cosmetic c) {
		Skin s = skin(c);
		return s != null && s.design.animated;
	}

	/** A picture of the skin for cards (ARGB, size x size), or null while it is still being built. */
	public static int[] icon(Cosmetic c, int size) {
		Skin s = skin(c);
		if (s == null) return null;
		ShieldDesign still = s.design;
		if (still.animated) {
			// a frame of its own, so the picture doesn't depend on when it was taken
			still = ShieldDesign.build(Looks.create(c.name()));
			still.animate(1.3f);
		}
		return ShieldRaster.render(still, s.mesh, size, -30, 9);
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
	 * Draws the skin for the shield being drawn instead of the vanilla one. Returns false (and draws nothing)
	 * when no skin applies, so vanilla carries on.
	 */
	public static boolean submit(DataComponentMap components, PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay) {
		Cosmetic c = current();
		if (c == null) return false;
		if (components != null && !Modules.COSMETICS.shieldSkinsOverBanners.get()
			&& (components.get(DataComponents.BASE_COLOR) != null || !components.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers().isEmpty())) {
			return false;
		}
		Skin s = skin(c);
		if (s == null) return false;
		Identifier tex = texture(c, s);
		if (tex == null) return false;
		int tint = Modules.PVP_OPTIMIZER.shieldTint();
		ShieldMesh mesh = s.mesh;
		collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(tex), (pose, buf) -> emit(pose, buf, mesh, ShieldMesh.SOLID, light, overlay, tint));
		if (mesh.faces(ShieldMesh.GLASS) > 0) {
			collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(tex),
				(pose, buf) -> emit(pose, buf, mesh, ShieldMesh.GLASS, light, overlay, tint));
		}
		if (mesh.faces(ShieldMesh.GLOW) > 0) {
			collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(tex),
				(pose, buf) -> emit(pose, buf, mesh, ShieldMesh.GLOW, LightCoordsUtil.FULL_BRIGHT, overlay, tint));
		}
		return true;
	}

	/** The skin's texture, made the first time it is drawn; animated skins get their next frame here. */
	private static Identifier texture(Cosmetic c, Skin s) {
		long now = System.currentTimeMillis();
		if (s.texture == null) {
			NativeImage image = new NativeImage(ShieldDesign.ATLAS_W, ShieldDesign.ATLAS_H, false);
			write(s.design, image, 0, ShieldDesign.ATLAS_W);
			s.dynamic = new DynamicTexture(() -> "stellar shield " + c.name(), image);
			s.texture = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "shield_skins/" + c.name().toLowerCase());
			Minecraft.getInstance().getTextureManager().register(s.texture, s.dynamic);
			s.painted = now;
		} else if (s.design.animated && now - s.painted >= FRAME_MS) {
			s.painted = now;
			s.design.animate((now % 3_600_000L) / 1000f);
			NativeImage image = s.dynamic.getPixels();
			if (image != null) {
				write(s.design, image, ShieldDesign.GLOW_U, ShieldDesign.GLOW_U + ShieldDesign.TW);
				s.dynamic.upload();
			}
		}
		return s.texture;
	}

	private static void write(ShieldDesign d, NativeImage image, int u0, int u1) {
		for (int y = 0; y < ShieldDesign.ATLAS_H; y++) {
			for (int x = u0; x < u1; x++) image.setPixel(x, y, d.atlas[y * ShieldDesign.ATLAS_W + x]);
		}
	}

	private static void emit(PoseStack.Pose pose, VertexConsumer buf, ShieldMesh mesh, int group, int light, int overlay, int tint) {
		float[] data = mesh.data[group];
		byte[] normals = mesh.normal[group];
		float tr = tint == -1 ? 1 : ((tint >> 16) & 255) / 255f, tg = tint == -1 ? 1 : ((tint >> 8) & 255) / 255f, tb = tint == -1 ? 1 : (tint & 255) / 255f;
		for (int f = 0; f < normals.length; f++) {
			float[] n = ShieldMesh.NORMALS[normals[f]];
			for (int k = 0; k < 4; k++) {
				int i = f * 24 + k * 6;
				int shade = Math.round(255 * Math.min(1, data[i + 5]));
				int color = 0xFF000000 | Math.round(shade * tr) << 16 | Math.round(shade * tg) << 8 | Math.round(shade * tb);
				buf.addVertex(pose, data[i] / 16f, data[i + 1] / 16f, data[i + 2] / 16f).setColor(color).setUv(data[i + 3], data[i + 4])
					.setOverlay(overlay).setLight(light).setNormal(pose, n[0], n[1], n[2]);
			}
		}
	}
}
