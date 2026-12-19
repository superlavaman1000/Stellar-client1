package com.stellarclient.compat;

// Only 1.21.6 to 26.2: 26.3 has setUv3, and before 1.21.6 the UI shapes draw without these shaders.
//? if >=1.21.6 <26.3 {
/*import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stellarclient.ui.render.UiPipelines;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import org.lwjgl.system.MemoryUtil;

// Writes the UI shape vertex's UV3 attribute (two floats). 26.3 has VertexConsumer.setUv3; 26.2's BufferBuilder only
// knows the vanilla attributes, so this writes the floats into the vertex it is building, at UV3's offset.
public final class VertexUv3 {
	private static final VarHandle VERTEX_POINTER;
	private static final long OFFSET = UiPipelines.FORMAT.getElement("UV3").offset();

	static {
		try {
			VERTEX_POINTER = MethodHandles.privateLookupIn(BufferBuilder.class, MethodHandles.lookup())
				.findVarHandle(BufferBuilder.class, "vertexPointer", long.class);
		} catch (ReflectiveOperationException e) {
			throw new ExceptionInInitializerError(e);
		}
	}

	private VertexUv3() {}

	public static void put(VertexConsumer v, float u, float w) {
		if (!(v instanceof BufferBuilder builder)) return;
		long pointer = (long) VERTEX_POINTER.get(builder);
		if (pointer == -1L) return;
		MemoryUtil.memPutFloat(pointer + OFFSET, u);
		MemoryUtil.memPutFloat(pointer + OFFSET + 4L, w);
	}
}
*///?}
