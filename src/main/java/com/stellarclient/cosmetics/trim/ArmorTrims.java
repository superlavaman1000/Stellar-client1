package com.stellarclient.cosmetics.trim;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.PreviewAvatar;
import com.stellarclient.cosmetics.RemoteCosmetics;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.module.Modules;
import java.io.InputStream;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

/**
 * Cosmetic armor trims: a Stellar pattern in the colour you picked, drawn over the armor a player wears.
 * Only Stellar players see them; the armor itself is untouched, and a piece with a real trim keeps it.
 * A trim's texture is made per armor material the first time it is needed, cut to that armor's shape.
 */
public final class ArmorTrims {
	/** What a texture is made for. */
	private record Key(Cosmetic trim, TrimColor color, List<Identifier> armor, int frame) {
	}

	private static final class Texture {
		/** Null when the armor's textures couldn't be read. */
		Identifier id;
		long usedAt;
	}

	/** Every texture made, the one used longest ago first. */
	private static final Map<Key, Texture> TEXTURES = new LinkedHashMap<>(64, 0.75f, true);
	/** Past this many, textures nobody has worn for a while go. One in use never does: it may be part of the frame being drawn. */
	private static final int KEEP = 128;
	private static final long KEEP_MS = 5000;
	/** The language is loaded anew on every resource reload: another one means the armor's textures may have changed. */
	private static Language loadedWith;
	/** The trims' frame counts, by Cosmetic ordinal; 0 when not asked yet. */
	private static final int[] FRAMES = new int[Cosmetic.values().length];
	private static int serial;
	/** The colour each pattern is shown in on cards, and worn in until you pick one. */
	private static final TrimColor[] SIGNATURE = {TrimColor.SILVER, TrimColor.EMBER, TrimColor.RUBY, TrimColor.EMERALD, TrimColor.AQUA, TrimColor.SAPPHIRE,
		TrimColor.AMETHYST, TrimColor.GOLD,
		// the Winter Festival trims: candy cane, snowflake, holly, icing, ribbon, fairy lights (the wire)
		TrimColor.RUBY, TrimColor.AQUA, TrimColor.EMERALD, TrimColor.PEARL, TrimColor.GOLD, TrimColor.SILVER};
	/** The fixed colours some festive trims use for a part (by TrimPatterns.family; TINT is the picked colour). */
	private static final TrimColor[] FIXED = {null, TrimColor.PEARL, TrimColor.RUBY, TrimColor.EMERALD, TrimColor.GOLD, TrimColor.SAPPHIRE};
	/** How long each frame of an animated trim shows, in milliseconds. */
	private static final long FRAME_MS = 450;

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
		Language language = Language.getInstance();
		if (language != loadedWith) {
			loadedWith = language;
			clear();
		}
		// an animated trim has a texture per frame, made as each is first shown
		int trim = worn.trim().ordinal();
		if (FRAMES[trim] == 0) FRAMES[trim] = TrimPatterns.frames(TrimPatterns.index(worn.trim().name()));
		int frames = FRAMES[trim];
		long now = System.currentTimeMillis();
		int frame = frames > 1 ? (int) (now / FRAME_MS % frames) : 0;
		Texture known = TEXTURES.get(new Key(worn.trim(), worn.color(), armorTextures, frame));
		if (known != null) {
			known.usedAt = now;
			return known.id;
		}
		Identifier id = null;
		int[] px = pixels(worn, armorTextures, frames > 1 ? frame : -1);
		if (px != null) {
			NativeImage image = new NativeImage(TrimPatterns.W, TrimPatterns.H, true);
			for (int y = 0; y < TrimPatterns.H; y++) for (int x = 0; x < TrimPatterns.W; x++) image.setPixel(x, y, px[y * TrimPatterns.W + x]);
			id = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "armor_trims/" + worn.trim().name().toLowerCase() + "_" + worn.color().name().toLowerCase() + "_" + serial++);
			String label = "stellar trim " + worn.trim().name() + " " + worn.color().name() + " " + armorTextures + " " + frame;
			Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> label, image));
		}
		dropOld(now);
		Texture made = new Texture();
		made.id = id;
		made.usedAt = now;
		TEXTURES.put(new Key(worn.trim(), worn.color(), List.copyOf(armorTextures), frame), made);
		return id;
	}

	private static void dropOld(long now) {
		Iterator<Texture> it = TEXTURES.values().iterator();
		while (TEXTURES.size() >= KEEP && it.hasNext()) {
			Texture oldest = it.next();
			if (now - oldest.usedAt < KEEP_MS) return;
			if (oldest.id != null) Minecraft.getInstance().getTextureManager().release(oldest.id);
			it.remove();
		}
	}

	/** Forget every texture (after a resource reload the armor shapes may have changed). */
	public static void clear() {
		Minecraft mc = Minecraft.getInstance();
		for (Texture t : TEXTURES.values()) if (t.id != null) mc.getTextureManager().release(t.id);
		TEXTURES.clear();
	}

	private static int[] pixels(Worn worn, List<Identifier> armorTextures, int frame) {
		boolean[] mask = mask(armorTextures, null);
		if (mask == null) return null;
		byte[] shades = TrimPatterns.paint(TrimPatterns.index(worn.trim().name()), mask, frame);
		int[] px = new int[shades.length];
		for (int i = 0; i < px.length; i++) if (shades[i] > 0) px[i] = colour(shades[i], worn.color());
		return px;
	}

	/** The colour of a painted trim pixel (see TrimPatterns.family): the picked colour, or a fixed one. */
	public static int colour(int painted, TrimColor picked) {
		int family = TrimPatterns.family(painted);
		TrimColor c = family > 0 && family < FIXED.length ? FIXED[family] : picked;
		return c.shade(TrimPatterns.shadeOf(painted) - 1);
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
		int pattern = TrimPatterns.index(trim.name());
		byte[] onArmor = TrimPatterns.paint(pattern, armorMask), onLegs = TrimPatterns.paint(pattern, legsMask);
		// A paper doll 16 wide and 32 tall: head, body between the arms, legs. Each entry: texture x, y, w, h, doll x, y, mirrored.
		int[][] legParts = {{4, 20, 4, 12, 4, 20, 0}, {4, 20, 4, 12, 8, 20, 1}, {20, 20, 8, 12, 4, 8, 0}};
		int[][] armorParts = {{4, 20, 4, 12, 4, 20, 0}, {4, 20, 4, 12, 8, 20, 1}, {20, 20, 8, 12, 4, 8, 0}, {44, 20, 4, 12, 0, 8, 0}, {44, 20, 4, 12, 12, 8, 1},
			{8, 8, 8, 8, 4, 0, 0}, {40, 8, 8, 8, 4, 0, 0}};
		int[] doll = new int[16 * 32];
		stamp(doll, legs, onLegs, color, legParts);
		stamp(doll, armor, onArmor, color, armorParts);
		int scale = Math.max(1, (size - size / 8) / 32);
		int ox = (size - 16 * scale) / 2, oy = (size - 32 * scale) / 2;
		int[] out = new int[size * size];
		for (int y = 0; y < 32 * scale; y++) {
			for (int x = 0; x < 16 * scale; x++) {
				int p = doll[(y / scale) * 16 + x / scale];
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

	private static void stamp(int[] doll, int[] armor, byte[] trim, TrimColor color, int[][] parts) {
		for (int[] p : parts) {
			for (int y = 0; y < p[3]; y++) {
				for (int x = 0; x < p[2]; x++) {
					int i = (p[1] + y) * TrimPatterns.W + p[0] + (p[6] == 1 ? p[2] - 1 - x : x);
					int c = trim[i] > 0 ? colour(trim[i], color) : armor[i];
					if (c != 0) doll[(p[5] + y) * 16 + p[4] + x] = c;
				}
			}
		}
	}
}
