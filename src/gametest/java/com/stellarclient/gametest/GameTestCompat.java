package com.stellarclient.gametest;

//? if >=1.21.2 {
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.player.Player;

/**
 * Minecraft internals the game tests reach into that differ between versions (debug screen, camera, particles,
 * shoulder parrots, cheats). Each method has the current version's code and, in version comments, the older one.
 */
final class GameTestCompat {
	private GameTestCompat() {
	}

	/** The camera's field of view this frame, zoom and FOV effects included. */
	static float fov(Minecraft mc) {
		//? if !=1.21.6 {
		return mc.gameRenderer.mainCamera().getFov();
		//?} else {
		/*try {
			java.lang.reflect.Method m = net.minecraft.client.renderer.GameRenderer.class.getDeclaredMethod("getFov",
				net.minecraft.client.Camera.class, float.class, boolean.class);
			m.setAccessible(true);
			return (float) m.invoke(mc.gameRenderer, mc.gameRenderer.mainCamera(), 1.0f, true);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
		*///?}
	}

	/** Shows or hides the F3 debug screen. */
	static void debugScreen(Minecraft mc, boolean on) {
		//? if !=1.21.6 {
		mc.debugEntries.setOverlayVisible(on);
		//?} else {
		/*if (mc.getDebugOverlay().showDebugScreen() != on) mc.getDebugOverlay().toggleOverlay();
		*///?}
	}

	/** Turns vanilla's entity hitboxes (F3+B) on or off. */
	static void hitboxes(Minecraft mc, boolean on) {
		//? if >=1.21.9 {
		mc.debugEntries.setStatus(net.minecraft.client.gui.components.debug.DebugScreenEntries.ENTITY_HITBOXES, on
			? net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.ALWAYS_ON
			: net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.NEVER);
		//?} else {
		/*mc.getEntityRenderDispatcher().setRenderHitBoxes(on);
		*///?}
	}

	/** Ctrl in a key event: SDL's left Ctrl from 26.3 on, GLFW's Ctrl before. */
	//? if >=26.3 {
	static final int CTRL = 64;
	//?} else
	/*static final int CTRL = 2;*/

	/** Mannequins (stand-ins for a second player) exist from 1.21.9 on; checks that need one are skipped before. */
	//? if >=1.21.9 {
	static final boolean MANNEQUINS = true;
	//?} else
	/*static final boolean MANNEQUINS = false;*/

	/** Whether the window's (SDL) text input is on; on 26.x typed letters only arrive while it is. Always on before. */
	static boolean textInputOn(Minecraft mc) {
		//? if >=26.1 {
		try {
			java.lang.reflect.Field f = com.mojang.blaze3d.platform.TextInputManager.class.getDeclaredField("textInputEnabled");
			f.setAccessible(true);
			return f.getBoolean(mc.textInputManager());
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
		//?} else {
		/*return true;
		*///?}
	}

	/** Removes every particle. */
	static void clearParticles(Minecraft mc) {
		//? if !=1.21.6 {
		mc.particleEngine.clearParticles();
		//?} else {
		/*try {
			java.lang.reflect.Method m = net.minecraft.client.particle.ParticleEngine.class.getDeclaredMethod("clearParticles");
			m.setAccessible(true);
			m.invoke(mc.particleEngine);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
		*///?}
	}

	/** The render state an entity will be drawn with this frame. */
	static EntityRenderState renderState(Minecraft mc, Entity e) {
		//? if >=1.21.9 || =1.21.4 {
		return mc.getEntityRenderDispatcher().extractEntity(e, 1.0f);
		//?} else {
		/*return mc.getEntityRenderDispatcher().getRenderer(e).createRenderState(e, 1.0f);
		*///?}
	}

	/** Whether an entity is a mannequin (a player-shaped dummy; there are none before 1.21.9). */
	static boolean isMannequin(Entity e) {
		//? if !=1.21.6 {
		return e.getType() == net.minecraft.world.entity.EntityTypes.MANNEQUIN;
		//?} else {
		/*return false;
		*///?}
	}

	/** Puts a parrot of this variant on a player's shoulder, or takes it off (empty). */
	static void shoulderParrot(Player p, boolean left, Optional<Parrot.Variant> variant) {
		//? if >=1.21.9 {
		if (left) p.setShoulderParrotLeft(variant);
		else p.setShoulderParrotRight(variant);
		//?} else {
		/*net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
		variant.ifPresent(v -> {
			tag.putString("id", "minecraft:parrot");
			tag.putInt("Variant", v.getId());
		});
		try {
			java.lang.reflect.Method m = Player.class.getDeclaredMethod(left ? "setShoulderEntityLeft" : "setShoulderEntityRight",
				net.minecraft.nbt.CompoundTag.class);
			m.setAccessible(true);
			m.invoke(p, tag);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
		*///?}
	}

	/** Turns cheats on or off in the singleplayer world, as Open to LAN does. */
	static void allowCommands(MinecraftServer server, boolean on) {
		//? if >=26.2 {
		server.getWorldData().setAllowCommands(on);
		//?} else
		/*server.getPlayerList().setAllowCommandsForAllPlayers(on);*/
	}
}
//?}
