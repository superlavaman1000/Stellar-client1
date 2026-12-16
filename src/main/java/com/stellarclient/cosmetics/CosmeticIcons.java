package com.stellarclient.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import com.stellarclient.cosmetics.voxel.IconRaster;
import com.stellarclient.cosmetics.voxel.Model;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Pictures of cosmetics for shop and wardrobe cards: capes show their art, hats, back items and pets a
 * rendered three-quarter view of their model, auras a little scene of their particles. The same pictures are
 * exported for the launcher's shop.
 */
public final class CosmeticIcons {
	public static final int SIZE = 96;
	private static final Map<Cosmetic, Identifier> ICONS = new EnumMap<>(Cosmetic.class);
	private static final Map<String, NativeImage> SPRITES = new HashMap<>();

	private CosmeticIcons() {
	}

	/** A square icon texture (SIZE x SIZE) for a hat, back item, pet or aura; null for capes or while building. */
	public static Identifier icon(Cosmetic c) {
		if (c.slot == Cosmetic.Slot.CAPE) return null;
		Identifier existing = ICONS.get(c);
		if (existing != null) return existing;
		NativeImage img = build(c);
		if (img == null) return null;
		Identifier id = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "cosmetic_icons/" + c.name().toLowerCase());
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "stellar icon " + c.name(), img));
		ICONS.put(c, id);
		return id;
	}

	/** Builds the icon picture, or null if the model isn't ready yet. */
	static NativeImage build(Cosmetic c) {
		return build(c, SIZE);
	}

	/** The launcher's store shows pictures larger than the in-game cards, so they're exported at this size. */
	public static final int EXPORT_SIZE = 256;

	static NativeImage build(Cosmetic c, int size) {
		int[] px;
		if (c.slot == Cosmetic.Slot.AURA) {
			px = AuraIcons.draw(c, size);
		} else {
			Model m = CosmeticModels.get(c);
			if (m == null) return null;
			px = IconRaster.render(m, size);
		}
		NativeImage img = new NativeImage(size, size, true);
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) img.setPixel(x, y, px[y * size + x]);
		}
		return img;
	}

	/** A vanilla particle sprite (ARGB pixels), loaded once; null if it can't be read. */
	static NativeImage sprite(String name) {
		if (SPRITES.containsKey(name)) return SPRITES.get(name);
		NativeImage img = null;
		try (InputStream in = Minecraft.getInstance().getResourceManager()
			.getResource(Identifier.withDefaultNamespace("textures/particle/" + name + ".png")).orElseThrow().open()) {
			img = NativeImage.read(in);
		} catch (Exception e) {
			StellarClient.LOGGER.debug("No particle sprite {}: {}", name, e.toString());
		}
		SPRITES.put(name, img);
		return img;
	}

	/**
	 * Writes every cosmetic's picture to dir as id.png (lower case), for the launcher's shop: capes as their
	 * art, everything else as its icon. Waits for the models to be built.
	 */
	public static int export(Path dir) throws Exception {
		CosmeticModels.await();
		Files.createDirectories(dir);
		Minecraft mc = Minecraft.getInstance();
		int n = 0;
		for (Cosmetic c : Cosmetic.values()) {
			Path out = dir.resolve(c.name().toLowerCase() + ".png");
			if (c.slot == Cosmetic.Slot.CAPE) {
				try (InputStream in = mc.getResourceManager().getResource(c.artTexture()).orElseThrow().open()) {
					Files.write(out, in.readAllBytes());
				}
			} else {
				try (NativeImage img = build(c, EXPORT_SIZE)) {
					if (img == null) continue;
					img.writeToFile(out);
				}
			}
			n++;
		}
		return n;
	}
}
