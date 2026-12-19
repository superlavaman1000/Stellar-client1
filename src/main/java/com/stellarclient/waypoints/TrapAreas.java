package com.stellarclient.waypoints;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stellarclient.StellarClient;
import com.stellarclient.hud.Theme;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Modules;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
//? if <1.21.9 || >=1.21.11
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

/**
 * Trap areas in the world. Every area waypoint tints the tops of the blocks it covers in its colour, with a
 * soft glowing rim around the edge. Areas can also be marked in first person: press the Mark area key, then
 * right-click two corner blocks (from up to 64 blocks away); a live outline follows your crosshair.
 */
public final class TrapAreas {
	public static final KeyMapping MARK = Keybinds.controls("key.stellar.mark_area", InputConstants.KEY_J);
	private static final int REACH = 64;
	/** Block tops for each area, rebuilt every half second. */
	/** Ground heights per area, with the spot and size they were measured for: an area resized in the editor is measured again. */
	private record Tops(int x, int z, int y, int w, int l, float[] heights) {
	}

	private static final Map<Waypoints.Waypoint, Tops> TOPS = new HashMap<>();
	private static long topsTick = -1;

	/** Marking: active, and the first corner once it's chosen. */
	private static boolean marking;
	private static BlockPos first;
	private static String message;
	private static long messageUntil;

	/** Areas drawn last frame (for tests). */
	public static int areasShown;

	private TrapAreas() {
	}

	public static void register() {
		KeyMappingHelper.registerKeyMapping(MARK);
		ClientTickEvents.START_CLIENT_TICK.register(TrapAreas::tick);
		//? if <1.21.9 || >=1.21.11 {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> submit(context.poseStack(), context.submitNodeCollector()));
		//?} else
		/*com.stellarclient.compat.levelhooks.LevelHooks.onSubmit(TrapAreas::submit);*/
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "trap_area_marking"), (g, delta) -> hud(g));
		// While marking, right-clicks pick corners: nothing gets placed, opened or used.
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> marking && level.isClientSide() ? InteractionResult.FAIL : InteractionResult.PASS);
		//? if <1.21.2 {
		/*UseItemCallback.EVENT.register((player, level, hand) -> marking && level.isClientSide()
			? net.minecraft.world.InteractionResultHolder.fail(player.getItemInHand(hand)) : net.minecraft.world.InteractionResultHolder.pass(player.getItemInHand(hand)));
		*///?} else
		UseItemCallback.EVENT.register((player, level, hand) -> marking && level.isClientSide() ? InteractionResult.FAIL : InteractionResult.PASS);
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> marking && level.isClientSide() ? InteractionResult.FAIL : InteractionResult.PASS);
	}

	public static boolean marking() {
		return marking;
	}

	public static BlockPos firstCorner() {
		return first;
	}

	/** Starts marking (or stops, if already marking). */
	public static void toggle() {
		marking = !marking;
		first = null;
		say(marking ? null : "Stopped marking");
	}

	private static void say(String text) {
		message = text;
		messageUntil = System.currentTimeMillis() + 2500;
	}

	private static void tick(Minecraft mc) {
		while (MARK.consumeClick()) {
			if (mc.gui.screen() == null && mc.player != null) toggle();
		}
		if (!marking) return;
		if (mc.player == null || mc.level == null) {
			marking = false;
			first = null;
			return;
		}
		// Right-clicks are ours while marking (taken before Minecraft sees them).
		while (mc.options.keyUse.consumeClick()) {
			if (mc.gui.screen() == null) click(mc);
		}
	}

	/** The block under the crosshair, up to 64 blocks away, or null. */
	public static BlockPos target(Minecraft mc) {
		if (mc.player == null) return null;
		HitResult hit = mc.player.pick(REACH, mc.getDeltaTracker().getGameTimeDeltaPartialTick(false), false);
		return hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK ? b.getBlockPos() : null;
	}

	/** Chooses a corner where you're looking; the second one opens the editor for the new area. */
	public static void click(Minecraft mc) {
		BlockPos pos = target(mc);
		if (pos == null) {
			say("Look at a block (up to " + REACH + " blocks away)");
			return;
		}
		if (first == null || mc.player.isShiftKeyDown()) {
			first = pos;
			say(null);
			return;
		}
		int w = Math.abs(pos.getX() - first.getX()) + 1, l = Math.abs(pos.getZ() - first.getZ()) + 1;
		if (w > WaypointEditorScreen.MAX_AREA || l > WaypointEditorScreen.MAX_AREA) {
			say("Too big: areas go up to " + WaypointEditorScreen.MAX_AREA + " × " + WaypointEditorScreen.MAX_AREA);
			return;
		}
		int x0 = Math.min(pos.getX(), first.getX()), z0 = Math.min(pos.getZ(), first.getZ());
		int y = Math.max(pos.getY(), first.getY()) + 1;
		marking = false;
		first = null;
		mc.gui.setScreen(new WaypointEditorScreen(null, x0, y, z0, Waypoints.dimension(mc)).area(w, l));
	}

	// ---- drawing in the world ----

	private static void submit(PoseStack poseStack, SubmitNodeCollector collector) {
		areasShown = 0;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		float time = (mc.level.getGameTime() % 80 + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false)) / 80f;
		float pulse = (float) (0.5 + 0.5 * Math.sin(time * Math.PI * 2));

		if (Modules.WAYPOINT_MARKERS.enabled && Modules.WAYPOINT_MARKERS.areas.get()) {
			long now = mc.level.getGameTime();
			boolean refresh = now - topsTick >= 10 || now < topsTick;
			if (refresh) {
				topsTick = now;
				TOPS.clear();
			}
			for (Waypoints.Waypoint wp : Waypoints.nearby(mc)) {
				if (!Waypoints.isArea(wp)) continue;
				double dx = Waypoints.centerX(wp) - cam.x, dz = Waypoints.centerZ(wp) - cam.z;
				if (dx * dx + dz * dz > 160 * 160) continue;
				int w = Waypoints.width(wp), l = Waypoints.length(wp);
				Tops cached = TOPS.get(wp);
				if (cached == null || cached.x != wp.x || cached.z != wp.z || cached.y != wp.y || cached.w != w || cached.l != l) {
					cached = new Tops(wp.x, wp.z, wp.y, w, l, tops(mc.level, wp.x, wp.z, w, l, wp.y));
					TOPS.put(wp, cached);
				}
				draw(poseStack, collector, cam, wp.x, wp.z, w, l, cached.heights, wp.color, 0.30f + 0.12f * pulse);
				areasShown++;
			}
		}

		if (marking) {
			BlockPos to = target(mc);
			BlockPos from = first != null ? first : to;
			if (from == null) return;
			if (to == null) to = from;
			int x0 = Math.min(from.getX(), to.getX()), z0 = Math.min(from.getZ(), to.getZ());
			int w = Math.min(WaypointEditorScreen.MAX_AREA, Math.abs(to.getX() - from.getX()) + 1);
			int l = Math.min(WaypointEditorScreen.MAX_AREA, Math.abs(to.getZ() - from.getZ()) + 1);
			int ref = Math.max(from.getY(), to.getY()) + 1;
			draw(poseStack, collector, cam, x0, z0, w, l, tops(mc.level, x0, z0, w, l, ref), 0xFFFFFFFF, 0.22f + 0.15f * pulse);
		}
	}

	/**
	 * The height of the top of the ground in each column of an area (NaN where there's no ground near y),
	 * searching from a few blocks above the area's height to a few below.
	 */
	static float[] tops(ClientLevel level, int x0, int z0, int w, int l, int y) {
		float[] out = new float[w * l];
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int i = 0; i < w; i++) {
			for (int j = 0; j < l; j++) {
				float top = Float.NaN;
				for (int by = y + 3; by >= y - 10; by--) {
					pos.set(x0 + i, by, z0 + j);
					BlockState state = level.getBlockState(pos);
					if (state.isAir()) continue;
					VoxelShape shape = state.getCollisionShape(level, pos);
					if (shape.isEmpty()) {
						if (!state.getFluidState().isEmpty()) {
							top = by + 0.9f; // water: tint its surface
							break;
						}
						continue;
					}
					top = by + (float) Math.min(1.0, shape.max(Direction.Axis.Y));
					break;
				}
				out[i * l + j] = top;
			}
		}
		return out;
	}

	/** The tinted tops plus a glowing rim along the outside edges. */
	private static void draw(PoseStack poseStack, SubmitNodeCollector collector, Vec3 cam, int x0, int z0, int w, int l, float[] tops,
		int color, float fill) {
		if (w <= 0 || l <= 0 || tops.length != w * l) return;
		int rgb = color & 0xFFFFFF;
		poseStack.pushPose();
		poseStack.translate(x0 - cam.x, -cam.y, z0 - cam.z);
		collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, buffer) -> {
			Matrix4f m = pose.pose();
			int fillColor = (int) (fill * 255) << 24 | rgb;
			int rimColor = 0xD0 << 24 | rgb;
			int rimFade = rgb;
			for (int i = 0; i < w; i++) {
				for (int j = 0; j < l; j++) {
					float top = tops[i * l + j];
					if (Float.isNaN(top)) continue;
					float y = top + 0.006f;
					quad(buffer, m, i, y, j, i + 1, y, j, i + 1, y, j + 1, i, y, j + 1, fillColor, fillColor);
					// a thin bright line and a short fading wall on the area's outside edges
					float t = 0.07f, hgt = 0.55f;
					if (j == 0) {
						quad(buffer, m, i, y, j, i + 1, y, j, i + 1, y, j + t, i, y, j + t, rimColor, rimColor);
						wall(buffer, m, i, j, i + 1, j, y, hgt, rimColor, rimFade);
					}
					if (j == l - 1) {
						quad(buffer, m, i, y, j + 1 - t, i + 1, y, j + 1 - t, i + 1, y, j + 1, i, y, j + 1, rimColor, rimColor);
						wall(buffer, m, i, j + 1, i + 1, j + 1, y, hgt, rimColor, rimFade);
					}
					if (i == 0) {
						quad(buffer, m, i, y, j, i + t, y, j, i + t, y, j + 1, i, y, j + 1, rimColor, rimColor);
						wall(buffer, m, i, j, i, j + 1, y, hgt, rimColor, rimFade);
					}
					if (i == w - 1) {
						quad(buffer, m, i + 1 - t, y, j, i + 1, y, j, i + 1, y, j + 1, i + 1 - t, y, j + 1, rimColor, rimColor);
						wall(buffer, m, i + 1, j, i + 1, j + 1, y, hgt, rimColor, rimFade);
					}
				}
			}
		});
		poseStack.popPose();
	}

	private static void quad(VertexConsumer b, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2,
		float x3, float y3, float z3, float x4, float y4, float z4, int c12, int c34) {
		b.addVertex(m, x1, y1, z1).setColor(c12);
		b.addVertex(m, x2, y2, z2).setColor(c12);
		b.addVertex(m, x3, y3, z3).setColor(c34);
		b.addVertex(m, x4, y4, z4).setColor(c34);
	}

	/** A vertical strip from (x1, z1) to (x2, z2), solid at the bottom and fading out at the top. */
	private static void wall(VertexConsumer b, Matrix4f m, float x1, float z1, float x2, float z2, float y, float h, int bottom, int top) {
		int soft = (((bottom >>> 24) / 2) << 24) | (bottom & 0xFFFFFF);
		quad(b, m, x1, y, z1, x2, y, z2, x2, y + h, z2, x1, y + h, z1, soft, top);
	}

	// ---- on-screen hint ----

	private static void hud(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		String text = null;
		int accent = Theme.PRIMARY;
		if (marking) {
			String key = MARK.getTranslatedKeyMessage().getString();
			if (first == null) {
				text = "Mark area: right-click the first corner  ·  " + key + " to stop";
			} else {
				BlockPos to = target(mc);
				String size = to == null ? "" : (Math.abs(to.getX() - first.getX()) + 1) + " × " + (Math.abs(to.getZ() - first.getZ()) + 1) + "  ·  ";
				text = size + "Right-click the opposite corner  ·  Sneak + right-click to restart";
			}
		}
		if (message != null && System.currentTimeMillis() < messageUntil) {
			text = message;
			accent = Theme.BAD;
		}
		if (text == null) return;
		int tw = mc.font.width(text);
		int x = (g.guiWidth() - tw) / 2, y = g.guiHeight() / 2 + 18;
		Theme.rounded(g, x - 8, y - 5, tw + 16, 18, 4, 0xC0101018);
		g.fill(x - 8, y - 5, x - 6, y + 13, accent);
		g.text(mc.font, text, x, y, 0xFFFFFFFF, false);
	}
}
