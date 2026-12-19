package com.stellarclient.cosmetics.trim;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.PreviewAvatar;
import com.stellarclient.cosmetics.RemoteCosmetics;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.module.Modules;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

/**
 * Cosmetic armor trims: a Stellar pattern in the colour you picked, drawn over the armor a player wears.
 * Only Stellar players see them; the armor itself is untouched, and a piece with a real trim keeps it.
 * A trim's texture is made per armor material the first time it is needed, cut to that armor's shape.
 */
public final class ArmorTrims {
	private static final Map<String, Identifier> TEXTURES = new HashMap<>();
	private static int serial;
	/** The colour each pattern is shown in on cards, and worn in until you pick one. */
	private static final TrimColor[] SIGNATURE = {TrimColor.SILVER, TrimColor.EMBER, TrimColor.RUBY, TrimColor.EMERALD, TrimColor.AQUA, TrimColor.SAPPHIRE,
		TrimColor.AMETHYST, TrimColor.GOLD};

	private ArmorTrims() {
	}

	/** A trim and its colour. */
	public record Worn(Cosmetic trim, TrimColor color) {
	}

	public static TrimColor signature(Cosmetic trim) {
		int i = TrimPatterns.index(trim.name());
		return i < 0 ? TrimColor.GOLD : SIGNATURE[i];
	}

	/** The colour you wear a trim in: the one you picked, else the trim's own. */
	public static TrimColor ownColor(Cosmetic trim) {
		TrimColor picked = Wardrobe.trimColor();
		return picked != null ? picked : signature(trim);
	}

	/** The cosmetic trim on the avatar with this entity id, or null. */
	public static Worn wornBy(int id) {
		if (id == PreviewAvatar.ID) {
			Cosmetic c = PreviewAvatar.wearing(Cosmetic.Slot.TRIM);
			return c == null ? null : new Worn(c, ownColor(c));
		}
		if (!Modules.COSMETICS.enabled || !Modules.COSMETICS.armorTrims.get()) return null;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return null;
		if (id == mc.player.getId()) {
			Cosmetic c = Wardrobe.equipped(Cosmetic.Slot.TRIM);
			return c == null ? null : new Worn(c, ownColor(c));
		}
		if (!Modules.COSMETICS.showOthers.get() || Modules.FOCUS.hidesOthersCosmetics()) return null;
		Entity entity = mc.level.getEntity(id);
		if (entity == null) return null;
		Cosmetic c = RemoteCosmetics.equipped(entity, Cosmetic.Slot.TRIM);
		if (c == null) return null;
		TrimColor color = RemoteCosmetics.trimColor(entity);
		return new Worn(c, color != null ? color : signature(c));
	}

	/**
	 * The trim's texture for armor drawn from these layer textures (must run on the render thread), or null
	 * if the armor's textures couldn't be read.
	 */
	public static Identifier texture(Worn worn, List<Identifier> armorTextures) {
		String key = worn.trim().name() + "|" + worn.color().name() + "|" + armorTextures;
		if (TEXTURES.containsKey(key)) return TEXTURES.get(key);
		Identifier id = null;
		int[] px = pixels(worn, armorTextures);
		if (px != null) {
			// some patterns are finer than the armor's texels (the model's texture coordinates don't mind)
			int s = TrimPatterns.scale(TrimPatterns.index(worn.trim().name())), w = TrimPatterns.W * s, h = TrimPatterns.H * s;
			NativeImage image = new NativeImage(w, h, true);
			for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) image.setPixel(x, y, px[y * w + x]);
			id = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "armor_trims/" + worn.trim().name().toLowerCase() + "_" + worn.color().name().toLowerCase() + "_" + serial++);
			String label = "stellar trim " + key;
			Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> label, image));
		}
		TEXTURES.put(key, id);
		return id;
	}

	/** Forget every texture (after a resource reload the armor shapes may have changed). */
	public static void clear() {
		Minecraft mc = Minecraft.getInstance();
		for (Identifier id : TEXTURES.values()) if (id != null) mc.getTextureManager().release(id);
		TEXTURES.clear();
	}

	private static int[] pixels(Worn worn, List<Identifier> armorTextures) {
		boolean[] mask = mask(armorTextures, null);
		if (mask == null) return null;
		byte[] shades = TrimPatterns.paint(TrimPatterns.index(worn.trim().name()), mask);
		int[] px = new int[shades.length];
		for (int i = 0; i < px.length; i++) if (shades[i] > 0) px[i] = worn.color().shade(shades[i] - 1);
		return px;
	}

	/** Where the armor is on the 64 x 32 layout, from its textures (any size); also its colours when asked. */
	private static boolean[] mask(List<Identifier> armorTextures, int[] colors) {
		boolean[] mask = new boolean[TrimPatterns.W * TrimPatterns.H];
		boolean any = false;
		Minecraft mc = Minecraft.getInstance();
		for (Identifier tex : armorTextures) {
			try (InputStream in = mc.getResourceManager().getResource(tex).orElseThrow().open(); NativeImage img = NativeImage.read(in)) {
				for (int y = 0; y < TrimPatterns.H; y++) {
					for (int x = 0; x < TrimPatterns.W; x++) {
						int p = img.getPixel(Math.min(img.getWidth() - 1, (2 * x + 1) * img.getWidth() / (2 * TrimPatterns.W)),
							Math.min(img.getHeight() - 1, (2 * y + 1) * img.getHeight() / (2 * TrimPatterns.H)));
						if ((p >>> 24) < 100) continue;
						mask[y * TrimPatterns.W + x] = true;
						if (colors != null) colors[y * TrimPatterns.W + x] = p | 0xFF000000;
						any = true;
					}
				}
			} catch (Exception e) {
				StellarClient.LOGGER.debug("No armor texture {} for a trim: {}", tex, e.toString());
			}
		}
		return any ? mask : null;
	}

	// ------------------------------------------------------------------ pictures

	private static final Identifier ICON_ARMOR = Identifier.withDefaultNamespace("textures/entity/equipment/humanoid/netherite.png");
	private static final Identifier ICON_LEGS = Identifier.withDefaultNamespace("textures/entity/equipment/humanoid_leggings/netherite.png");

	/**
	 * A picture of the trim for cards (ARGB, size x size): a suit of netherite seen from the front, wearing
	 * the pattern in the given colour. Null if the armor textures can't be read.
	 */
	public static int[] icon(Cosmetic trim, TrimColor color, int size) {
		int[] armor = new int[TrimPatterns.W * TrimPatterns.H], legs = new int[TrimPatterns.W * TrimPatterns.H];
		boolean[] armorMask = mask(List.of(ICON_ARMOR), armor), legsMask = mask(List.of(ICON_LEGS), legs);
		if (armorMask == null || legsMask == null) return null;
		int pattern = TrimPatterns.index(trim.name()), s = TrimPatterns.scale(pattern);
		byte[] onArmor = TrimPatterns.paint(pattern, armorMask), onLegs = TrimPatterns.paint(pattern, legsMask);
		// A paper doll 16 wide and 32 tall: head, body between the arms, legs. Each entry: texture x, y, w, h, doll x, y, mirrored.
		int[][] legParts = {{4, 20, 4, 12, 4, 20, 0}, {4, 20, 4, 12, 8, 20, 1}, {20, 20, 8, 12, 4, 8, 0}};
		int[][] armorParts = {{4, 20, 4, 12, 4, 20, 0}, {4, 20, 4, 12, 8, 20, 1}, {20, 20, 8, 12, 4, 8, 0}, {44, 20, 4, 12, 0, 8, 0}, {44, 20, 4, 12, 12, 8, 1},
			{8, 8, 8, 8, 4, 0, 0}, {40, 8, 8, 8, 4, 0, 0}};
		// The doll is drawn at the pattern's own fineness (s pixels to the texel), then fitted to the card.
		int dw = 16 * s, dh = 32 * s;
		int[] doll = new int[dw * dh];
		byte[] lit = new byte[dw * dh];
		stamp(doll, lit, legs, onLegs, color, legParts, s);
		stamp(doll, lit, armor, onArmor, color, armorParts, s);
		int scale = Math.max(1, (size - size / 8) / 32);
		int ox = (size - 16 * scale) / 2, oy = (size - 32 * scale) / 2;
		int[] out = new int[size * size];
		for (int y = 0; y < 32 * scale; y++) {
			for (int x = 0; x < 16 * scale; x++) {
				// the doll pixels under this card pixel: the brightest trim among them, else the armor
				int ax = x * s / scale, bx = Math.max(ax + 1, (x + 1) * s / scale), ay = y * s / scale, by = Math.max(ay + 1, (y + 1) * s / scale);
				int p = doll[ay * dw + ax], best = 0;
				for (int yy = ay; yy < by; yy++) {
					for (int xx = ax; xx < bx; xx++) {
						if (lit[yy * dw + xx] > best) {
							best = lit[yy * dw + xx];
							p = doll[yy * dw + xx];
						}
					}
				}
				if (p != 0) out[(oy + y) * size + ox + x] = p;
			}
		}
		// a dark rim so the suit reads on any card
		int[] rimmed = out.clone();
		for (int y = 1; y < size - 1; y++) {
			for (int x = 1; x < size - 1; x++) {
				if (out[y * size + x] != 0) continue;
				if (out[y * size + x - 1] != 0 || out[y * size + x + 1] != 0 || out[(y - 1) * size + x] != 0 || out[(y + 1) * size + x] != 0) rimmed[y * size + x] = 0xB00A0A14;
			}
		}
		return rimmed;
	}

	/** Copies plates onto the doll (16 x 32 texels, s pixels each); lit keeps the trim's shade where there is trim. */
	private static void stamp(int[] doll, byte[] lit, int[] armor, byte[] trim, TrimColor color, int[][] parts, int s) {
		int tw = TrimPatterns.W * s, dw = 16 * s;
		for (int[] p : parts) {
			for (int y = 0; y < p[3] * s; y++) {
				for (int x = 0; x < p[2] * s; x++) {
					int tx = p[0] * s + (p[6] == 1 ? p[2] * s - 1 - x : x), ty = p[1] * s + y;
					int a = armor[(ty / s) * TrimPatterns.W + tx / s];
					if (a == 0) continue;
					byte t = trim[ty * tw + tx];
					int d = (p[5] * s + y) * dw + p[4] * s + x;
					doll[d] = t > 0 ? color.shade(t - 1) : a;
					lit[d] = t;
				}
			}
		}
	}
}
