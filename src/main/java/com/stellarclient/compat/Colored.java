package com.stellarclient.compat;

//? if <26.2 && !=1.21.4 && !=1.21.5 {
/*import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;

/^*
 * Coloured block variants by dye colour. 26.2 grouped them (Blocks.CONCRETE.pick(color)); before that each colour
 * is its own block, found here by name (build.gradle rewrites the pick calls for those versions).
 ^/
public final class Colored {
	private Colored() {}

	/^* The block named "<color>_<kind>", e.g. block("concrete", DyeColor.BLACK) is black_concrete. ^/
	public static Block block(String kind, DyeColor color) {
		return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(color.getName() + "_" + kind));
	}
}
*///?}
