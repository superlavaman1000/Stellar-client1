package com.stellarclient.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stellarclient.cosmetics.voxel.Mesh;
import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Sheet;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws the 3D cosmetics (hats, back items, pets) on players: each voxel model part is fixed to the head,
 * the body or the whole model, lit by the world like the player (glowing parts at full brightness).
 * Model space: y points down and the back is +z, so parts are turned from the author frame (y up, +z
 * forward) with a half-turn about x, and scaled from skin pixels to blocks.
 */
//? if <1.21.2 {
/*public class CosmeticsLayer extends RenderLayer<net.minecraft.client.player.AbstractClientPlayer, PlayerModel<net.minecraft.client.player.AbstractClientPlayer>> {
*///?} else
public class CosmeticsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	public static final Identifier WHITE = Identifier.fromNamespaceAndPath("stellar", "textures/cosmetics/white.png");
	private static final Cosmetic.Slot[] MODEL_SLOTS = {Cosmetic.Slot.HAT, Cosmetic.Slot.BACK, Cosmetic.Slot.PET};
	/** Per player: the springy copies of the pulls on swinging parts, {drag, its speed, sideways drag, its speed, age, phase}. */
	private static final Map<Integer, float[]> SPRINGS = new HashMap<>();
	private final Matrix4f scratch = new Matrix4f();
	/** Where the player now being drawn stands, before its model is turned and posed (see {@link #origin}). */
	private static final PoseStack ORIGIN = new PoseStack();
	private static AvatarRenderState originState;
	private final Model.Pose pose = new Model.Pose();

	//? if <1.21.2 {
	/*public CosmeticsLayer(RenderLayerParent<net.minecraft.client.player.AbstractClientPlayer, PlayerModel<net.minecraft.client.player.AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int light, net.minecraft.client.player.AbstractClientPlayer player,
		float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		submit(poseStack, SubmitNodeCollector.of(buffers), light, AvatarRenderState.of(player, partialTick), netHeadYaw, headPitch);
	}
	*///?} else {
	public CosmeticsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}
	//?}

	/** Called as a player starts to be drawn, with the pose at its feet: following pets are drawn from there. */
	public static void origin(net.minecraft.client.renderer.entity.state.LivingEntityRenderState state, PoseStack poseStack) {
		originState = state instanceof AvatarRenderState a ? a : null;
		//? if !=1.21.6
		ORIGIN.last().set(poseStack.last());
		//? else
		//ORIGIN.setIdentity(); ORIGIN.last().pose().set(poseStack.last().pose()); ORIGIN.last().normal().set(poseStack.last().normal());
	}

	/**
	 * True when the player is being drawn in the world, where the pose at its feet is only a move (the camera's
	 * turn is applied later): menus that show a player tilt and scale it, and there a pet stays put beside it.
	 */
	private static boolean inWorld(AvatarRenderState state) {
		if (originState != state) return false;
		Matrix4f m = ORIGIN.last().pose();
		float e = 1e-4f;
		return Math.abs(m.m00() - 1) < e && Math.abs(m.m11() - 1) < e && Math.abs(m.m22() - 1) < e
			&& Math.abs(m.m01()) < e && Math.abs(m.m02()) < e && Math.abs(m.m10()) < e && Math.abs(m.m12()) < e && Math.abs(m.m20()) < e && Math.abs(m.m21()) < e;
	}

	//? if =1.21.2 {
	/*@Override
	public void render(PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
		submit(poseStack, new SubmitNodeCollector(buffers), lightCoords, state, yRot, xRot);
	}

	*///?}
	//? if <=1.21.2 {
	/*public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
	*///?} else if >=1.21.6 || =1.21.4 {
	@Override
	//? if =1.21.4 || =1.21.6 {
	/*public void render(PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
		submit(poseStack, net.minecraft.client.renderer.SubmitNodeCollector.of(buffers), lightCoords, state, yRot, xRot);
	}
	*///?}
	public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
	//?} else {
	/*@Override
	public void render(PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
		SubmitNodeCollector collector = SubmitNodeCollector.of(buffers);
	*///?}
		boolean preview = state.id == PreviewAvatar.ID;
		boolean cape = cape(poseStack, collector, lightCoords, state, preview);
		// Props and effects of an emote being played (a phone, a ride, sparks): part of the emote, not something worn.
		com.stellarclient.emotes.EmoteStage.submit(poseStack, collector, lightCoords, state, getParentModel());
		// Emotes: the props and light an emote brings along (a sleigh, a present, sparks).
		if (!state.isInvisible) com.stellarclient.emotes.Emotes.submitExtras(poseStack, collector, lightCoords, state, getParentModel());
		// Menu previews show what's being tried on even while cosmetics are hidden (wearing() handles that).
		if (state.isInvisible || !preview && !Modules.COSMETICS.enabled) return;
		Minecraft mc = Minecraft.getInstance();
		Cosmetic[] worn = new Cosmetic[MODEL_SLOTS.length];
		boolean any = false;
		Entity wearer = null;
		if (preview) {
			for (int i = 0; i < MODEL_SLOTS.length; i++) worn[i] = PreviewAvatar.wearing(MODEL_SLOTS[i]);
		} else {
			if (mc.level == null) return;
			Entity entity = mc.level.getEntity(state.id);
			if (entity == null) return;
			if (entity != mc.player && (!Modules.COSMETICS.showOthers.get() || Modules.FOCUS.hidesOthersCosmetics())) return;
			for (int i = 0; i < MODEL_SLOTS.length; i++) worn[i] = RemoteCosmetics.equipped(entity, MODEL_SLOTS[i]);
			wearer = entity;
		}
		for (Cosmetic c : worn) any |= c != null;
		if (!any) return;
		float t = state.ageInTicks;
		float move = Math.min(1, state.walkAnimationSpeed);
		boolean helmet = !state.headEquipment.isEmpty();
		// Far away, the finest models are drawn from their coarser copies: the detail is about a pixel or smaller there.
		double distanceSq = preview ? 0 : seenDistanceSq(state.distanceToCameraSq);
		boolean cull = inWorld(state) && MeshEmitter.seenFromCamera();
		boolean elytra = state.chestEquipment.is(Items.ELYTRA) || state.isFallFlying;
		boolean chestplate = !state.chestEquipment.isEmpty() && !elytra;
		pose(state, cape, pose);
		// the Dharma Wheel Crown turns a spoke per hit taken
		if (wearer instanceof net.minecraft.world.entity.LivingEntity living) com.stellarclient.cosmetics.models.WheelCrown.Hits.apply(state.id, living.hurtTime, t, pose);
		else if (preview) com.stellarclient.cosmetics.models.WheelCrown.Hits.preview(t, pose);

		for (int i = 0; i < worn.length; i++) {
			Cosmetic c = worn[i];
			if (c == null) continue;
			if (c.slot == Cosmetic.Slot.HAT && helmet && Modules.COSMETICS.hideHatsUnderHelmets.get()) continue;
			if (c.slot == Cosmetic.Slot.BACK && elytra) continue;
			if (c.slot == Cosmetic.Slot.PET && state.id != PreviewAvatar.ID && !Modules.COSMETICS.pets.get()) continue;
			Model model = CosmeticModels.get(c);
			if (model == null) continue;
			if (model.follow != null && wearer != null && inWorld(state)) {
				follower(poseStack, collector, lightCoords, state, wearer, c, model, distanceSq, cull);
				continue;
			}
			Vector3f perch = model.shoulder;
			// a real parrot on the shoulder takes the spot: the pet moves to the other one, or hides if both are taken
			if (perch != null && state.parrotOnLeftShoulder != null && state.parrotOnRightShoulder != null) continue;
			float ride = perch == null ? 0 : state.isFallFlying ? 1 : Math.min(1, state.swimAmount);
			for (Model.Part part : model.parts) {
				poseStack.pushPose();
				switch (part.anchor) {
					case HEAD -> getParentModel().head.translateAndRotate(poseStack);
					case BODY -> getParentModel().body.translateAndRotate(poseStack);
					case ROOT -> {
					}
				}
				poseStack.scale(1 / 16f, -1 / 16f, -1 / 16f);
				if (perch != null) perch(poseStack, perch, state.parrotOnLeftShoulder != null, chestplate, ride, getParentModel().body.xRot);
				else if (part.anchor == Model.Anchor.BODY && chestplate) {
					if (part.fit == Model.Fit.BACK) poseStack.translate(0, 0, -0.9f);
				}
				// back items sit on top of a cape, not inside it
				if (part.anchor == Model.Anchor.BODY && cape && c.slot == Cosmetic.Slot.BACK) {
					poseStack.translate(part.capeSpread, 0, -0.75f);
				}
				if (part.anchor == Model.Anchor.HEAD && helmet) poseStack.scale(1.12f, 1.12f, 1.12f);
				poseStack.mulPose(part.transform(pose, ride, scratch));
				submit(collector, poseStack, part.at(distanceSq), lightCoords, cull);
				poseStack.popPose();
			}
		}
	}

	/**
	 * Draws a pet that follows on its own (a hovering companion, or one that walks behind you) at its own
	 * place in the world, facing its own way, instead of fixed to the player's model.
	 */
	private void follower(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, Entity wearer, Cosmetic c, Model model,
		double distanceSq, boolean cull) {
		PetFollowers.Pet pet = PetFollowers.update(wearer, c, model, state);
		poseStack.pushPose();
		//? if !=1.21.6
		poseStack.last().set(ORIGIN.last());
		//? else
		//poseStack.last().pose().set(ORIGIN.last().pose()); poseStack.last().normal().set(ORIGIN.last().normal());
		// a sneaking player is drawn a little lower; the pet isn't
		float sneak = state.isCrouching ? state.scale * 2 / 16f : 0;
		float dx = (float) (pet.x - state.x), dy = (float) (pet.y - state.y) + sneak, dz = (float) (pet.z - state.z);
		if (model.follow == Model.Follow.GROUND && pet.grounded && model.shadow > 0) {
			poseStack.pushPose();
			float lift = (float) (pet.y - pet.shadowY());
			poseStack.translate(dx, dy - lift + 0.015f, dz);
			float r = model.shadow * PetFollowers.PIXEL * state.scale * pet.pop;
			int alpha = (int) (72 * Math.max(0, 1 - Math.abs(lift) / 1.2f));
			if (alpha > 2) collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(WHITE), (pose, buf) -> shadow(pose, buf, r, alpha));
			poseStack.popPose();
		}
		poseStack.translate(dx, dy, dz);
		poseStack.mulPose(scratch.identity().rotateY(pet.heading).rotateX(pet.pitch).rotateZ(pet.roll));
		float grow = 1 - (1 - pet.pop) * (1 - pet.pop) * (1 - pet.pop);
		float k = PetFollowers.PIXEL * state.scale * Math.max(0.02f, grow);
		poseStack.scale(k, k, k);
		poseStack.translate(-model.home.x, -model.home.y, -model.home.z);
		for (Model.Part part : model.parts) {
			poseStack.pushPose();
			poseStack.mulPose(part.transform(state.ageInTicks, pet.speed, 0, scratch));
			submit(collector, poseStack, part.at(distanceSq), light, cull);
			poseStack.popPose();
		}
		poseStack.popPose();
	}

	/** A soft round shadow on the ground under a walking pet: two flat discs, the inner one darker. */
	private static void shadow(PoseStack.Pose pose, VertexConsumer buf, float radius, int alpha) {
		for (int ring = 0; ring < 2; ring++) {
			float r = ring == 0 ? radius : radius * 0.68f;
			float y = ring * 0.003f;
			int color = (ring == 0 ? alpha / 2 : alpha) << 24;
			for (int i = 0; i < 12; i += 2) {
				// a slice of the disc as a quad: the centre and three points round the rim
				float[][] q = new float[4][];
				q[0] = new float[] {0, 0};
				for (int j = 0; j < 3; j++) {
					double a = Math.PI * 2 * (i + 2 - j) / 12;
					q[j + 1] = new float[] {(float) Math.sin(a) * r, (float) Math.cos(a) * r};
				}
				for (float[] v : q) {
					buf.addVertex(pose, v[0], y, v[1]).setColor(color).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY)
						.setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
				}
			}
		}
	}

	/**
	 * What the wearer is doing, for parts that sway (see {@link Model.Pose}): the pulls vanilla swings the cape
	 * with, plus copies of them on a damped spring, so a swinging part (a tin cup, a lantern) lags, overshoots and settles.
	 */
	private static void pose(AvatarRenderState state, boolean cape, Model.Pose pose) {
		float age = state.ageInTicks;
		float move = Mth.clamp(state.walkAnimationSpeed, 0, 1);
		float flying = state.fallFlyingScale();
		pose.t = age;
		pose.move = move;
		pose.prone = Math.max(flying, Mth.clamp(state.swimAmount, 0, 1));
		pose.lean = state.capeLean * (1 - pose.prone);
		pose.side = state.capeLean2;
		pose.lift = state.capeFlap;
		pose.sneak = state.isCrouching;
		pose.cape = cape;
		pose.wheel = pose.wheelFlash = 0;
		if (SPRINGS.size() > 256) SPRINGS.clear();
		float[] s = SPRINGS.get(state.id);
		if (s == null) {
			s = new float[] {pose.lean, 0, pose.side, 0, age, (age * Model.IDLE_PHASE_SPEED) % Model.PHASE_WRAP};
			SPRINGS.put(state.id, s);
		}
		float dt = Mth.clamp(age - s[4], 0, 3);
		s[4] = age;
		s[5] = (s[5] + (Model.IDLE_PHASE_SPEED + 0.34F * move + 0.3F * flying) * dt) % Model.PHASE_WRAP;
		// in steps of at most half a tick so a slow frame can't make it shake
		for (float left = dt; left > 0; left -= 0.5F) {
			float h = Math.min(0.5F, left);
			s[1] += ((pose.lean - s[0]) * 0.09F - s[1] * 0.3F) * h;
			s[0] += s[1] * h;
			s[3] += ((pose.side - s[2]) * 0.1F - s[3] * 0.26F) * h;
			s[2] += s[3] * h;
		}
		if (Float.isNaN(s[0]) || Math.abs(s[0] - pose.lean) > 200) {
			s[0] = pose.lean;
			s[1] = 0;
		}
		if (Float.isNaN(s[2]) || Math.abs(s[2] - pose.side) > 60) {
			s[2] = pose.side;
			s[3] = 0;
		}
		pose.drag = s[0];
		pose.dragSide = s[2];
		pose.phase = s[5];
	}

	/**
	 * Seats a shoulder pet (in the author frame; its parts are already placed at the perch): on the right
	 * shoulder instead when a parrot has the left, a pixel up over shoulder armour, upright while you sneak,
	 * and lying on your back, facing ahead, while you swim or glide (ride 0 to 1).
	 */
	private static void perch(PoseStack poseStack, Vector3f p, boolean otherSide, boolean armor, float ride, float bodyPitch) {
		poseStack.translate(otherSide ? -2 * p.x : 0, armor ? 1 : 0, 0);
		poseStack.translate(p.x, p.y, p.z);
		if (ride > 0) {
			// on the back just below the shoulder line, standing out from it
			poseStack.translate(0, -1.2f * ride, (-2.4f - (armor ? 0.8f : 0) - p.z) * ride);
			poseStack.mulPose(new Matrix4f().rotateX((float) Math.toRadians(-90 * ride)));
		} else if (bodyPitch != 0) {
			poseStack.mulPose(new Matrix4f().rotateX(-bodyPitch));
		}
		poseStack.translate(-p.x, -p.y, -p.z);
	}

	/**
	 * Draws the cape as cloth (see {@link ClothCape}); true if a cape was drawn. With wings or another back
	 * item on, the cape swings out less, so it stays underneath them.
	 */
	private boolean cape(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, boolean preview) {
		if (!ClothCape.handles(state)) return false;
		boolean elytra = state.chestEquipment.is(Items.ELYTRA);
		if (elytra) return false;
		boolean armor = !state.chestEquipment.isEmpty();
		Cosmetic back = null;
		if (preview) {
			back = PreviewAvatar.wearing(Cosmetic.Slot.BACK);
		} else if (Modules.COSMETICS.enabled) {
			Minecraft mc = Minecraft.getInstance();
			Entity entity = mc.level == null ? null : mc.level.getEntity(state.id);
			if (entity != null && (entity == mc.player || Modules.COSMETICS.showOthers.get() && !Modules.FOCUS.hidesOthersCosmetics())) {
				back = RemoteCosmetics.equipped(entity, Cosmetic.Slot.BACK);
			}
		}
		// wings hang close behind the cape: it stays near the back instead of swinging through them
		float room = back != null && CosmeticModels.get(back) != null ? 12.0F : 100.0F;
		//? if !=1.21.6
		ClothCape.submit(poseStack, collector, light, state, getParentModel(), state.skin.cape().texturePath(), armor, room);
		//? else
		//ClothCape.submit(poseStack, collector, light, state, getParentModel(), state.skin.capeTexture(), armor, room);
		return true;
	}

	/**
	 * How far off something looks: its distance, less when it is zoomed in on (Zoom, a spyglass) or the window has
	 * more pixels. The distances models get coarser at are for a field of view of 70 on a 1080p screen.
	 */
	static double seenDistanceSq(double distanceSq) {
		Minecraft mc = Minecraft.getInstance();
		var camera = mc.gameRenderer.mainCamera();
		double k = Math.tan(Math.toRadians(camera.getFov()) / 2) / Math.tan(Math.toRadians(35)) * 1080 / Math.max(1, mc.getWindow().getHeight());
		return distanceSq * k * k;
	}

	/** Draws a baked voxel mesh at the pose: its solid, glowing and see-through faces. */
	public static void submitMesh(SubmitNodeCollector collector, PoseStack poseStack, Mesh mesh, int light) {
		submit(collector, poseStack, mesh, light, false);
	}

	/** {@code fromCamera}: the pose's origin is the camera, so faces turned away from it can be left out (see {@link MeshEmitter}). */
	private static void submit(SubmitNodeCollector collector, PoseStack poseStack, Mesh mesh, int light, boolean fromCamera) {
		boolean cull = fromCamera && mesh.closed;
		if (mesh.slices != null) {
			Identifier picture = CosmeticTextures.sheet(mesh.slices.sheet);
			Sheet.Slices s = mesh.slices;
			if (s.count(Mesh.SOLID) > 0) {
				collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(picture), (pose, buf) -> MeshEmitter.emit(pose, buf, s, Mesh.SOLID, light, cull));
			}
			if (s.count(Mesh.GLOW) > 0) {
				collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(picture),
					(pose, buf) -> MeshEmitter.emit(pose, buf, s, Mesh.GLOW, LightCoordsUtil.FULL_BRIGHT, cull));
			}
		}
		if (mesh.slices == null && mesh.faces(Mesh.SOLID) > 0) {
			collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(WHITE), (pose, buf) -> MeshEmitter.emit(pose, buf, mesh, Mesh.SOLID, light, cull));
		}
		if (mesh.slices == null && mesh.faces(Mesh.GLOW) > 0) {
			collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(WHITE),
				(pose, buf) -> MeshEmitter.emit(pose, buf, mesh, Mesh.GLOW, LightCoordsUtil.FULL_BRIGHT, cull));
		}
		Sheet.Slices tiles = mesh.glass;
		if (tiles != null) {
			collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(CosmeticTextures.sheet(tiles.sheet)),
				(pose, buf) -> MeshEmitter.emit(pose, buf, tiles, Mesh.GLASS, light, false));
		} else if (mesh.faces(Mesh.GLASS) > 0) {
			RenderType glass = RenderTypes.entityTranslucent(WHITE);
			collector.submitCustomGeometry(poseStack, glass, (pose, buf) -> MeshEmitter.emit(pose, buf, mesh, Mesh.GLASS, light, false));
		}
	}
}
