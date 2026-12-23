package com.stellarclient.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stellarclient.cosmetics.voxel.Mesh;
import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Writes voxel models to the graphics buffer, every frame again, so in a crowd this is where the time goes.
 * Most of it is saved by {@link com.stellarclient.cosmetics.voxel.Sheet} (textured slices instead of thousands of little faces).
 * The rest is kept cheap here: faces turned away from the camera are left out (about half of them, and nobody can see them), a vertex is
 * written in one call instead of seven, and a direction's normal is worked out once instead of per corner.
 */
final class MeshEmitter {
	/**
	 * How far (blocks) the real eye may be from the pose's origin: view bobbing and the like move it a little
	 * after the pose is made. Faces this close to edge-on are kept.
	 */
	private static final float EYE_SLACK = 0.25f;
	private static final boolean HAS_IRIS = FabricLoader.getInstance().isModLoaded("iris");
	private static final Method SHADOW_PASS;
	private static final Object IRIS;

	static {
		Method method = null;
		Object api = null;
		if (HAS_IRIS) {
			try {
				Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				api = c.getMethod("getInstance").invoke(null);
				method = c.getMethod("isRenderingShadowPass");
			} catch (ReflectiveOperationException | LinkageError e) {
				api = null;
				method = null;
			}
		}
		IRIS = api;
		SHADOW_PASS = method;
	}

	private MeshEmitter() {
	}

	/**
	 * Whether the picture being drawn is seen from the camera. Shader packs also draw the world from the sun for
	 * their shadows, and there the faces turned away from the camera are needed. If Iris is there but can't be
	 * asked, nothing is ever left out.
	 */
	static boolean seenFromCamera() {
		if (SHADOW_PASS == null) return !HAS_IRIS;
		try {
			return !(Boolean) SHADOW_PASS.invoke(IRIS);
		} catch (ReflectiveOperationException e) {
			return false;
		}
	}

	/** Writes one group of a sliced mesh (see Sheet). {@code cull} as below. */
	static void emit(PoseStack.Pose pose, VertexConsumer buf, com.stellarclient.cosmetics.voxel.Sheet.Slices slices, int group, int light, boolean cull) {
		emit(pose, buf, slices.pos[group], null, slices.uv[group], slices.start[group], light, cull);
	}

	/** Writes one group of a mesh. {@code cull}: the pose's origin is the camera, so faces turned away can be left out. */
	static void emit(PoseStack.Pose pose, VertexConsumer buf, Mesh mesh, int group, int light, boolean cull) {
		// See-through faces show the ones behind them, so they are all needed.
		emit(pose, buf, mesh.pos[group], mesh.color[group], null, mesh.start[group], light, cull && group != Mesh.GLASS);
	}

	/** {@code col}: a colour per corner, or null for white; {@code uv}: a place in the texture per corner, or null for its middle. */
	private static void emit(PoseStack.Pose pose, VertexConsumer buf, float[] pos, int[] col, float[] uv, int[] start, int light, boolean cull) {
		Matrix4f m = pose.pose();
		float m00 = m.m00(), m01 = m.m01(), m02 = m.m02(), m10 = m.m10(), m11 = m.m11(), m12 = m.m12();
		float m20 = m.m20(), m21 = m.m21(), m22 = m.m22(), m30 = m.m30(), m31 = m.m31(), m32 = m.m32();
		float[] eye = new float[3];
		float slack = 0;
		if (cull) {
			float unit = (float) Math.sqrt(Math.min(m00 * m00 + m01 * m01 + m02 * m02, Math.min(m10 * m10 + m11 * m11 + m12 * m12, m20 * m20 + m21 * m21 + m22 * m22)));
			Vector3f at = unit < 1e-6f ? null : m.invertAffine(new Matrix4f()).getTranslation(new Vector3f());
			if (at == null || !at.isFinite()) {
				cull = false;
			} else {
				eye[0] = at.x;
				eye[1] = at.y;
				eye[2] = at.z;
				slack = EYE_SLACK / unit;
			}
		}
		Vector3f normal = new Vector3f();
		for (int d = 0; d < 6; d++) {
			int from = start[d], to = start[d + 1];
			if (from == to) continue;
			int axis = d >> 1;
			boolean up = (d & 1) == 0;
			float limit = up ? eye[axis] + slack : eye[axis] - slack;
			int[] n = Mesh.DIRS[d];
			pose.transformNormal(n[0], n[1], n[2], normal);
			float nx = normal.x, ny = normal.y, nz = normal.z;
			for (int f = from; f < to; f++) {
				int i = f * 12, c = f * 4;
				if (cull) {
					// Faces of a direction are in order along it, so once one lies past the eye, it and all after it are turned away.
					float plane = pos[i + axis];
					if (up ? plane >= limit : plane <= limit) break;
				}
				float x = pos[i], y = pos[i + 1], z = pos[i + 2];
				float ax = m00 * x + m10 * y + m20 * z + m30, ay = m01 * x + m11 * y + m21 * z + m31, az = m02 * x + m12 * y + m22 * z + m32;
				x = pos[i + 3];
				y = pos[i + 4];
				z = pos[i + 5];
				float bx = m00 * x + m10 * y + m20 * z + m30, by = m01 * x + m11 * y + m21 * z + m31, bz = m02 * x + m12 * y + m22 * z + m32;
				x = pos[i + 9];
				y = pos[i + 10];
				z = pos[i + 11];
				float dx = m00 * x + m10 * y + m20 * z + m30, dy = m01 * x + m11 * y + m21 * z + m31, dz = m02 * x + m12 * y + m22 * z + m32;
				// the four corners are a rectangle, so the third follows from the others
				float cx = bx + dx - ax, cy = by + dy - ay, cz = bz + dz - az;
				if (uv != null) {
					int t = f * 8;
					buf.addVertex(ax, ay, az, -1, uv[t], uv[t + 1], OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
					buf.addVertex(bx, by, bz, -1, uv[t + 2], uv[t + 3], OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
					buf.addVertex(cx, cy, cz, -1, uv[t + 4], uv[t + 5], OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
					buf.addVertex(dx, dy, dz, -1, uv[t + 6], uv[t + 7], OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
				} else {
					buf.addVertex(ax, ay, az, col[c], 0.5f, 0.5f, OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
					buf.addVertex(bx, by, bz, col[c + 1], 0.5f, 0.5f, OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
					buf.addVertex(cx, cy, cz, col[c + 2], 0.5f, 0.5f, OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
					buf.addVertex(dx, dy, dz, col[c + 3], 0.5f, 0.5f, OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
				}
			}
		}
	}
}
