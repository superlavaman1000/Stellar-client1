package com.stellarclient.cosmetics.voxel;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Base64;
import java.util.Map;
import org.joml.Matrix4f;

/**
 * Writes a 3D cosmetic for the launcher's 3D player: each part's voxels and its placement over time, so the
 * launcher can build the same model and play the same motion.
 * <p>
 * JSON: {@code {"parts":[{"anchor":"HEAD","res":0.5,"capeSpread":0,"voxels":base64,"frames":base64,"count":n}]}}. Voxels are
 * 12 bytes each, little-endian: x, y, z as 16-bit integers, 2 bytes padding, then the colour as 32-bit ARGB.
 * Frames are column-major 4 x 4 float matrices (the part's placement, motion included) one tick apart.
 */
public final class ModelExport {
	/** Ticks of motion recorded (12 seconds); parts that don't move get one frame. */
	public static final int FRAMES = 240;

	private ModelExport() {
	}

	public static String json(Model model) {
		StringBuilder sb = new StringBuilder("{\"parts\":[");
		for (int i = 0; i < model.parts.size(); i++) {
			Model.Part part = model.parts.get(i);
			if (i > 0) sb.append(',');
			Voxels v = part.voxels;
			ByteBuffer vox = ByteBuffer.allocate(v.cells.size() * 12).order(ByteOrder.LITTLE_ENDIAN);
			for (Map.Entry<Long, Integer> e : v.cells.entrySet()) {
				long k = e.getKey();
				int x = (int) ((k >>> 42) & 0x1FFFFF) - 4096, y = (int) ((k >>> 21) & 0x1FFFFF) - 4096, z = (int) (k & 0x1FFFFF) - 4096;
				vox.putShort((short) x).putShort((short) y).putShort((short) z).putShort((short) 0).putInt(e.getValue());
			}
			int count = part.motion == null ? 1 : FRAMES;
			ByteBuffer frames = ByteBuffer.allocate(count * 16 * 4).order(ByteOrder.LITTLE_ENDIAN);
			Matrix4f m = new Matrix4f();
			float[] f = new float[16];
			for (int t = 0; t < count; t++) {
				part.transform(t, 0, m).get(f);
				for (float x : f) frames.putFloat(x);
			}
			sb.append("{\"anchor\":\"").append(part.anchor.name()).append("\",\"res\":").append(v.res)
				.append(",\"capeSpread\":").append(part.capeSpread)
				.append(",\"voxels\":\"").append(Base64.getEncoder().encodeToString(vox.array()))
				.append("\",\"frames\":\"").append(Base64.getEncoder().encodeToString(frames.array()))
				.append("\",\"count\":").append(count).append('}');
		}
		return sb.append("]}").toString();
	}
}
