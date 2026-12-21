package com.stellarclient.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import com.stellarclient.cosmetics.voxel.IconRaster;
import com.stellarclient.cosmetics.voxel.Model;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Pictures of cosmetics for shop and wardrobe cards: capes show their art, hats, back items, pets and
 * shield skins a rendered three-quarter view of their model, auras a little scene of their particles, armor
 * trims a suit of armor wearing them, skies a view of the sky over far hills. The same pictures are
 * exported for the launcher's shop.
 */
public final class CosmeticIcons {
	public static final int SIZE = 96;
	private static final Map<Cosmetic, Identifier> ICONS = new EnumMap<>(Cosmetic.class);

	private CosmeticIcons() {
	}

	/** A square icon texture (SIZE x SIZE) for a hat, back item, pet or aura; null for capes or while building. */
	public static Identifier icon(Cosmetic c) {
		if (c.slot == Cosmetic.Slot.CAPE) return null;
		// skies are painted off the render thread, then kept
		if (c.slot == Cosmetic.Slot.SKY) return com.stellarclient.cosmetics.sky.SkyIcons.card(c);
		// weapon and tool skins have their picture made with them (tools/itemskins)
		if (com.stellarclient.cosmetics.items.ItemSkins.isItemSlot(c.slot)) return itemSkinPicture(c);
		Identifier existing = ICONS.get(c);
		if (existing != null) return existing;
		NativeImage img = build(c);
		if (img == null) return null;
		Identifier id = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "cosmetic_icons/" + c.name().toLowerCase());
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "stellar icon " + c.name(), img));
		ICONS.put(c, id);
		return id;
	}

	/** A weapon or tool skin's picture, drawn with its model by tools/itemskins/build.js (256 x 256). */
	public static Identifier itemSkinPicture(Cosmetic c) {
		return Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/cosmetics/item_skins/" + c.name().toLowerCase(java.util.Locale.ROOT) + ".png");
	}

	/** Builds the icon picture, or null if the model isn't ready yet. */
	static NativeImage build(Cosmetic c) {
		return build(c, SIZE);
	}

	/** The launcher's store shows pictures larger than the in-game cards, so they're exported at this size. */
	public static final int EXPORT_SIZE = 256;

	static NativeImage build(Cosmetic c, int size) {
		if (c.slot == Cosmetic.Slot.SKY) return com.stellarclient.cosmetics.sky.SkyIcons.export(c, size);
		int[] px;
		if (c.slot == Cosmetic.Slot.AURA) {
			px = AuraIcons.draw(c, size);
		} else if (c.slot == Cosmetic.Slot.SHIELD) {
			px = com.stellarclient.cosmetics.shield.ShieldSkins.icon(c, size);
			if (px == null) return null;
		} else if (c.slot == Cosmetic.Slot.ELYTRA) {
			px = com.stellarclient.cosmetics.items.ElytraSkins.icon(c, size);
			if (px == null) return null;
		} else if (com.stellarclient.cosmetics.items.ItemSkins.isItemSlot(c.slot)) {
			return null; // a picture file (itemSkinPicture)
		} else if (c.slot == Cosmetic.Slot.TRIM) {
			px = com.stellarclient.cosmetics.trim.ArmorTrims.icon(c, com.stellarclient.cosmetics.trim.ArmorTrims.signature(c), size);
		} else if (c.slot == Cosmetic.Slot.EMOTE) {
			px = com.stellarclient.emotes.EmoteIcons.draw(c, size);
			if (px == null) return null;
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

	/**
	 * Writes every cosmetic's picture to dir as id.png (lower case), for the launcher's shop: capes as their
	 * art, everything else as its icon. Waits for the models to be built.
	 */
	public static int export(Path dir) throws Exception {
		CosmeticModels.await();
		Files.createDirectories(dir);
		Minecraft mc = Minecraft.getInstance();
		int n = 0;
		Path models = dir.resolve("models");
		Files.createDirectories(models);
		// the aura sprite sheet, for the launcher's 3D preview
		NativeImage sheet = new NativeImage(AuraSprites.WIDTH, AuraSprites.HEIGHT, true);
		int[] sp = AuraSprites.atlas();
		for (int y = 0; y < AuraSprites.HEIGHT; y++) for (int x = 0; x < AuraSprites.WIDTH; x++) sheet.setPixel(x, y, sp[y * AuraSprites.WIDTH + x]);
		sheet.writeToFile(dir.resolve("aura_sprites.png"));
		sheet.close();
		for (Cosmetic c : Cosmetic.values()) {
			Path out = dir.resolve(c.name().toLowerCase() + ".png");
			Model model = CosmeticModels.get(c);
			if (model != null) Files.writeString(models.resolve(c.name().toLowerCase() + ".json"), com.stellarclient.cosmetics.voxel.ModelExport.json(model));
			if (c.slot == Cosmetic.Slot.CAPE || com.stellarclient.cosmetics.items.ItemSkins.isItemSlot(c.slot)) {
				Identifier picture = c.slot == Cosmetic.Slot.CAPE ? c.artTexture() : itemSkinPicture(c);
				try (InputStream in = mc.getResourceManager().getResource(picture).orElseThrow().open()) {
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
