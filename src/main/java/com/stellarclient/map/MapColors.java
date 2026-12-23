package com.stellarclient.map;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import com.stellarclient.mixin.SpriteContentsAccessor;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
//? if !=1.21.4 {
//? if >=26.1 || <1.21.2 {
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
//?} else if >=1.21.4 {
/*import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
*///?} else {
/*import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
*///?}
//?}
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
//? if =1.21.4 {
/*import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
*///?}
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * The colour each block has on the map: the average of the texture on its top face (so planks, wool, crops,
 * paths and flowers all look like themselves, and a resource pack changes the map too), tinted by the biome
 * for grass, leaves and the like. Falls back to the block's plain map colour when its texture can't be read.
 * Game thread only.
 */
final class MapColors {
	/** Per block state: 0xTTRRGGBB, where TT is 0 for no tint, else the tint layer + 1. */
	private static final Map<BlockState, Integer> CACHE = new IdentityHashMap<>();
	private static final Map<TextureAtlasSprite, Integer> SPRITES = new IdentityHashMap<>();
	//? if !=1.21.4 {
	//? if >=26.1 || <1.21.2 {
	private static BlockStateModelSet models;
	//?} else if >=1.21.4 {
	/*private static BlockModelShaper models;
	*///?} else
	/*private static Object models; // the missing model: a new one after every resource reload*/
	//?} else {
	/*private static Object models; // the missing model: a new one after every resource reload
	*///?}
	private static boolean broken;

	private MapColors() {
	}

	/** What the colours are read from: another object after every resource reload. */
	static Object source(Minecraft mc) {
		//? if !=1.21.4 {
		//? if >=26.1 || <1.21.2 {
		return mc.getModelManager().getBlockStateModelSet();
		//?} else if >=1.21.4 {
		/*return mc.getModelManager().getBlockModelShaper();
		*///?} else
		/*return mc.getModelManager().getMissingModel();*/
		//?} else {
		/*return mc.getModelManager().getMissingModel();
		*///?}
	}

	/** The colour of a block at a place (opaque ARGB). */
	static int of(Minecraft mc, ClientLevel level, BlockState state, BlockPos pos) {
		//? if !=1.21.4 {
		//? if >=26.1 || <1.21.2 {
		BlockStateModelSet now = mc.getModelManager().getBlockStateModelSet();
		//?} else if >=1.21.4 {
		/*BlockModelShaper now = mc.getModelManager().getBlockModelShaper();
		*///?} else
		/*Object now = mc.getModelManager().getMissingModel();*/
		//?} else {
		/*Object now = mc.getModelManager().getMissingModel();
		*///?}
		if (now != models) {
			// Resources were reloaded: textures may have changed.
			models = now;
			CACHE.clear();
			SPRITES.clear();
		}
		Integer packed = CACHE.get(state);
		if (packed == null) {
			packed = compute(state, level, pos);
			CACHE.put(state, packed);
		}
		int rgb = packed & 0xFFFFFF;
		int layer = (packed >>> 24) - 1;
		if (layer >= 0) {
			//? if >=26.1 || <1.21.2 {
			BlockTintSource source = mc.getBlockColors().getTintSource(state, layer);
			if (source != null) {
				int t = source.colorInWorld(state, level, pos);
				if (t != -1) rgb = multiply(rgb, t);
			}
			//?} else {
			/*int t = mc.getBlockColors().getColor(state, level, pos, layer);
			if (t != -1) rgb = multiply(rgb, t);
			*///?}
		}
		return 0xFF000000 | rgb;
	}

	private static int compute(BlockState state, ClientLevel level, BlockPos pos) {
		if (!broken && models != null) {
			try {
				int c = fromTexture(state);
				if (c != -1) return c;
			} catch (Throwable t) {
				// Something about the models or textures isn't as expected: use plain map colours from now on.
				broken = true;
				StellarClient.LOGGER.warn("Map: block textures can't be read, using plain map colours", t);
			}
		}
		MapColor mapColor = state.getMapColor(level, pos);
		return mapColor == MapColor.NONE ? 0x7F7F7F : mapColor.col & 0xFFFFFF;
	}

	/** Average of the top face's texture (or of all faces for flat cross shapes like flowers); -1 when there is none. */
	private static int fromTexture(BlockState state) {
		List<BakedQuad> top = new ArrayList<>(), any = new ArrayList<>();
		//? if >=1.21.4 || <1.21.2 {
		//? if !=1.21.4 {
		//? if >=26.1 || <1.21.2 {
		List<BlockStateModelPart> parts = new ArrayList<>();
		models.get(state).collectParts(RandomSource.create(42L), parts);
		for (BlockStateModelPart part : parts) {
		//?} else {
		/*List<BlockModelPart> parts = new ArrayList<>();
		models.getBlockModel(state).collectParts(RandomSource.create(42L), parts);
		for (BlockModelPart part : parts) {
		*///?}
			top.addAll(part.getQuads(Direction.UP));
			for (BakedQuad q : part.getQuads(null)) {
				if (q.direction() == Direction.UP) top.add(q);
		//?} else {
		/*BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
		top.addAll(model.getQuads(state, Direction.UP, RandomSource.create(42L)));
		for (BakedQuad q : model.getQuads(state, null, RandomSource.create(42L))) {
			if (q.getDirection() == Direction.UP) top.add(q);
		*///?}
				else any.add(q);
			}
		//? if !=1.21.4 {
		}
		//?}
		//?} else {
		/*BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
		top.addAll(model.getQuads(state, Direction.UP, RandomSource.create(42L)));
		for (BakedQuad q : model.getQuads(state, null, RandomSource.create(42L))) {
			if (q.getDirection() == Direction.UP) top.add(q);
			else any.add(q);
		}
		*///?}
		List<BakedQuad> use = top.isEmpty() ? any : top;
		if (use.isEmpty()) return -1;
		long r = 0, g = 0, b = 0, n = 0;
		int tint = 0;
		for (BakedQuad q : use) {
			//? if !=1.21.4 {
			//? if >=26.1 || <1.21.2 {
			int c = sprite(q.materialInfo().sprite());
			if (c == -1) continue;
			int ti = q.materialInfo().tintIndex();
			//?} else if >=1.21.4 {
			/*int c = sprite(q.sprite());
			if (c == -1) continue;
			int ti = q.tintIndex();
			*///?} else {
			/*int c = sprite(q.getSprite());
			if (c == -1) continue;
			int ti = q.getTintIndex();
			*///?}
			//?} else {
			/*int c = sprite(q.getSprite());
			if (c == -1) continue;
			int ti = q.getTintIndex();
			*///?}
			// A tinted layer over an untinted one (grass block sides): the first quad decides.
			if (n == 0 && ti >= 0 && ti < 200) tint = ti + 1;
			if (n > 0 && (ti >= 0) != (tint > 0)) continue;
			r += (c >> 16) & 255;
			g += (c >> 8) & 255;
			b += c & 255;
			n++;
		}
		if (n == 0) return -1;
		return tint << 24 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
	}

	/** Average colour of a texture's visible pixels (first frame); -1 when it is fully transparent. */
	private static int sprite(TextureAtlasSprite sprite) {
		Integer known = SPRITES.get(sprite);
		if (known != null) return known;
		SpriteContents contents = sprite.contents();
		NativeImage img = ((SpriteContentsAccessor) (Object) contents).stellar$originalImage();
		int w = Math.min(contents.width(), img.getWidth()), h = Math.min(contents.height(), img.getHeight());
		long r = 0, g = 0, b = 0, n = 0;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int p = img.getPixel(x, y);
				int a = p >>> 24;
				if (a < 40) continue;
				r += ((p >> 16) & 255) * a;
				g += ((p >> 8) & 255) * a;
				b += (p & 255) * a;
				n += a;
			}
		}
		int c = n == 0 ? -1 : (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
		SPRITES.put(sprite, c);
		return c;
	}

	static int multiply(int a, int b) {
		return ((a >> 16) & 255) * ((b >> 16) & 255) / 255 << 16 | ((a >> 8) & 255) * ((b >> 8) & 255) / 255 << 8 | (a & 255) * (b & 255) / 255;
	}
}
