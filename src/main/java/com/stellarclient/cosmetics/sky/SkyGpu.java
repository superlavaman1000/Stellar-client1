package com.stellarclient.cosmetics.sky;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Puts a sky on screen the way each Minecraft version draws its own End sky: the same pipeline (position, uv and
 * colour, see-through, no depth writes) with Stellar's texture and mesh sections. 1.21 to 1.21.4 draw straight from
 * the vertices each frame; 1.21.5 and newer keep a vertex buffer per section and draw it with its own placement and
 * tint. 26.3 and newer draw inside vanilla's sky render pass; older versions open one of their own.
 */
final class SkyGpu {
	private SkyGpu() {
	}

	/** Whether sections are uploaded once (1.21.5 and newer) rather than sent every frame. */
	static boolean buffered() {
		//? if >=1.21.5 {
		return true;
		//?} else
		/*return false;*/
	}

	/** Uploads a baked section, on versions that keep vertex buffers. */
	static void upload(SkyMesh.Section s) {
		if (!buffered() || s.gpu != null || s.quads == 0) return;
		//? if >=1.21.5 {
		com.mojang.blaze3d.vertex.ByteBufferBuilder bytes = new com.mojang.blaze3d.vertex.ByteBufferBuilder(s.quads * 4 * 24);
		try {
			com.mojang.blaze3d.vertex.BufferBuilder b = builder(bytes);
			for (int i = 0; i < s.quads * 4; i++) {
				b.addVertex(s.data[i * 5], s.data[i * 5 + 1], s.data[i * 5 + 2]).setUv(s.data[i * 5 + 3], s.data[i * 5 + 4]).setColor(s.colors[i]);
			}
			try (com.mojang.blaze3d.vertex.MeshData mesh = b.buildOrThrow()) {
				s.gpu = create(mesh.vertexBuffer());
			}
		} finally {
			bytes.close();
		}
		reserve(s.quads * 6);
		//?}
	}

	/**
	 * Grows Minecraft's shared quad indices to what a section needs. That has to happen now: while drawing, inside a
	 * render pass, older versions refuse to make the bigger buffer and the game crashes.
	 */
	//? if >=26.3 {
	private static void reserve(int count) {
		RenderSystem.getSequentialBuffer(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS).getBuffer(count);
	}
	//?} else if >=26.2 {
	/*private static void reserve(int count) {
		RenderSystem.getSequentialBuffer(com.mojang.blaze3d.PrimitiveTopology.QUADS).getBuffer(count);
	}
	*///?} else if >=1.21.5 {
	/*private static void reserve(int count) {
		RenderSystem.getSequentialBuffer(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS).getBuffer(count);
	}
	*///?}

	//? if >=26.3 {
	private static com.mojang.blaze3d.vertex.BufferBuilder builder(com.mojang.blaze3d.vertex.ByteBufferBuilder bytes) {
		return new com.mojang.blaze3d.vertex.BufferBuilder(bytes, com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_TEX_COLOR);
	}
	//?} else if >=26.2 {
	/*private static com.mojang.blaze3d.vertex.BufferBuilder builder(com.mojang.blaze3d.vertex.ByteBufferBuilder bytes) {
		return new com.mojang.blaze3d.vertex.BufferBuilder(bytes, com.mojang.blaze3d.PrimitiveTopology.QUADS, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_TEX_COLOR);
	}
	*///?} else if >=1.21.5 {
	/*private static com.mojang.blaze3d.vertex.BufferBuilder builder(com.mojang.blaze3d.vertex.ByteBufferBuilder bytes) {
		return new com.mojang.blaze3d.vertex.BufferBuilder(bytes, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_TEX_COLOR);
	}
	*///?}

	//? if >=1.21.6 {
	private static Object create(java.nio.ByteBuffer data) {
		return RenderSystem.getDevice().createBuffer(() -> "Stellar sky", 40, data);
	}
	//?} else if >=1.21.5 {
	/*private static Object create(java.nio.ByteBuffer data) {
		return RenderSystem.getDevice().createBuffer(() -> "Stellar sky", com.mojang.blaze3d.buffers.BufferType.VERTICES, com.mojang.blaze3d.buffers.BufferUsage.STATIC_WRITE, data);
	}
	*///?}

	static void release(SkyMesh.Section s) {
		//? if >=26.3 {
		if (s.gpu instanceof com.mojang.renderpearl.api.buffers.GpuBuffer b) b.close();
		//?} else if >=1.21.5 {
		/*if (s.gpu instanceof com.mojang.blaze3d.buffers.GpuBuffer b) b.close();
		*///?}
		s.gpu = null;
	}

	/** Sets smooth filtering on the sky's texture, on versions where the texture holds it (newer ones pick a sampler when drawing). */
	static void smooth(DynamicTexture texture) {
		//? if >=1.21.9 && <1.21.11 {
		/*texture.getTexture().setTextureFilter(com.mojang.renderpearl.api.textures.FilterMode.LINEAR, false);
		*///?} else if <1.21.9 {
		/*texture.setFilter(true, false);
		*///?}
	}

	static int tint(int c, SkyFrame.Draw d) {
		int a = Math.round((c >>> 24) * d.a), r = Math.round((c >> 16 & 255) * d.r), g = Math.round((c >> 8 & 255) * d.g), b = Math.round((c & 255) * d.b);
		return Math.min(255, a) << 24 | Math.min(255, r) << 16 | Math.min(255, g) << 8 | Math.min(255, b);
	}

	interface VertexSink {
		void vertex(float x, float y, float z, float u, float v, int argb);
	}

	/** The sky's vertices for 1.21 to 1.21.4, placed and tinted on the CPU (frustum: the camera's turn, 1.21 only). */
	static void vertices(SkyBuilt sky, List<SkyFrame.Draw> draws, Matrix4f frustum, VertexSink out) {
		Matrix4f m = new Matrix4f();
		Vector3f p = new Vector3f();
		for (SkyFrame.Draw d : draws) {
			SkyMesh.Section s = sky.mesh.sections.get(d.section);
			if (frustum != null) m.set(frustum).mul(d.placement);
			else m.set(d.placement);
			for (int i = 0; i < s.quads * 4; i++) {
				m.transformPosition(s.data[i * 5], s.data[i * 5 + 1], s.data[i * 5 + 2], p);
				out.vertex(p.x, p.y, p.z, s.data[i * 5 + 3], s.data[i * 5 + 4], tint(s.colors[i], d));
			}
		}
	}

	/**
	 * Draws the frame's sections in order. pass is vanilla's sky render pass on 26.3 and newer (null before);
	 * frustum is the camera's turn on 1.21 (where the sky's vertices are turned before drawing), else null.
	 */
	static void draw(SkyBuilt sky, List<SkyFrame.Draw> draws, Object pass, Matrix4f frustum) {
		if (draws.isEmpty()) return;
		//? if <1.21.2 {
		/*RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.depthMask(false);
		RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, sky.id);
		smooth(sky.texture);
		RenderSystem.setShaderColor(1, 1, 1, 1);
		com.mojang.blaze3d.vertex.BufferBuilder buf = com.mojang.blaze3d.vertex.Tesselator.getInstance()
			.begin(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_TEX_COLOR);
		vertices(sky, draws, frustum, (x, y, z, u, v, c) -> buf.addVertex(x, y, z).setUv(u, v).setColor(c));
		com.mojang.blaze3d.vertex.MeshData mesh = buf.build();
		if (mesh != null) com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(mesh);
		RenderSystem.defaultBlendFunc();
		*///?} else if <1.21.5 {
		/*RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.depthMask(false);
		RenderSystem.setShader(net.minecraft.client.renderer.CoreShaders.POSITION_TEX_COLOR);
		RenderSystem.setShaderTexture(0, sky.id);
		smooth(sky.texture);
		RenderSystem.setShaderColor(1, 1, 1, 1);
		com.mojang.blaze3d.vertex.BufferBuilder buf = com.mojang.blaze3d.vertex.Tesselator.getInstance()
			.begin(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_TEX_COLOR);
		vertices(sky, draws, null, (x, y, z, u, v, c) -> buf.addVertex(x, y, z).setUv(u, v).setColor(c));
		com.mojang.blaze3d.vertex.MeshData mesh = buf.build();
		if (mesh != null) com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(mesh);
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
		*///?} else if <1.21.6 {
		/*// 1.21.5: uniforms come from RenderSystem's state as each draw starts.
		smooth(sky.texture);
		var indices = RenderSystem.getSequentialBuffer(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS);
		Minecraft mc = Minecraft.getInstance();
		var target = mc.gameRenderer.mainRenderTarget();
		org.joml.Matrix4fStack stack = RenderSystem.getModelViewStack();
		try (com.mojang.blaze3d.systems.RenderPass rp = RenderSystem.getDevice().createCommandEncoder()
			.createRenderPass(target.getColorTexture(), java.util.OptionalInt.empty(), target.getDepthTexture(), java.util.OptionalDouble.empty())) {
			rp.setPipeline(net.minecraft.client.renderer.RenderPipelines.END_SKY);
			rp.bindSampler("Sampler0", sky.texture.getTexture());
			for (SkyFrame.Draw d : draws) {
				SkyMesh.Section s = sky.mesh.sections.get(d.section);
				if (s.gpu == null) continue;
				stack.pushMatrix();
				stack.mul(d.placement);
				RenderSystem.setShaderColor(d.r, d.g, d.b, d.a);
				rp.setVertexBuffer(0, (com.mojang.blaze3d.buffers.GpuBuffer) s.gpu);
				rp.setIndexBuffer(indices.getBuffer(s.quads * 6), indices.type());
				rp.drawIndexed(0, s.quads * 6);
				stack.popMatrix();
			}
		}
		RenderSystem.setShaderColor(1, 1, 1, 1);
		*///?} else if <1.21.11 {
		/*// 1.21.6 to 1.21.10: each draw's placement and tint go in a dynamic uniform, written before the pass opens.
		smooth(sky.texture);
		Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix());
		var indices = RenderSystem.getSequentialBuffer(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS);
		com.mojang.blaze3d.buffers.GpuBufferSlice[] uniforms = new com.mojang.blaze3d.buffers.GpuBufferSlice[draws.size()];
		for (int i = 0; i < draws.size(); i++) {
			SkyFrame.Draw d = draws.get(i);
			uniforms[i] = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(view).mul(d.placement), new Vector4f(d.r, d.g, d.b, d.a), new Vector3f(), new Matrix4f(), 0.0F);
		}
		Minecraft mc = Minecraft.getInstance();
		var target = mc.gameRenderer.mainRenderTarget();
		try (com.mojang.blaze3d.systems.RenderPass rp = RenderSystem.getDevice().createCommandEncoder()
			.createRenderPass(() -> "Stellar sky", target.getColorTextureView(), java.util.OptionalInt.empty(), target.getDepthTextureView(), java.util.OptionalDouble.empty())) {
			rp.setPipeline(net.minecraft.client.renderer.RenderPipelines.END_SKY);
			RenderSystem.bindDefaultUniforms(rp);
			rp.bindSampler("Sampler0", sky.texture.getTextureView());
			for (int i = 0; i < draws.size(); i++) {
				SkyMesh.Section s = sky.mesh.sections.get(draws.get(i).section);
				if (s.gpu == null) continue;
				rp.setUniform("DynamicTransforms", uniforms[i]);
				rp.setVertexBuffer(0, (com.mojang.blaze3d.buffers.GpuBuffer) s.gpu);
				rp.setIndexBuffer(indices.getBuffer(s.quads * 6), indices.type());
				rp.drawIndexed(0, 0, s.quads * 6, 1);
			}
		}
		*///?} else if <26.2 {
		/*// 1.21.11 and 26.1: the same, with the sampler picked when drawing.
		Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix());
		var indices = RenderSystem.getSequentialBuffer(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS);
		com.mojang.blaze3d.buffers.GpuBufferSlice[] uniforms = new com.mojang.blaze3d.buffers.GpuBufferSlice[draws.size()];
		for (int i = 0; i < draws.size(); i++) {
			SkyFrame.Draw d = draws.get(i);
			uniforms[i] = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(view).mul(d.placement), new Vector4f(d.r, d.g, d.b, d.a), new Vector3f(), new Matrix4f());
		}
		Minecraft mc = Minecraft.getInstance();
		var target = mc.gameRenderer.mainRenderTarget();
		var sampler = RenderSystem.getSamplerCache().getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.LINEAR);
		try (com.mojang.blaze3d.systems.RenderPass rp = RenderSystem.getDevice().createCommandEncoder()
			.createRenderPass(() -> "Stellar sky", target.getColorTextureView(), java.util.OptionalInt.empty(), target.getDepthTextureView(), java.util.OptionalDouble.empty())) {
			rp.setPipeline(net.minecraft.client.renderer.RenderPipelines.END_SKY);
			RenderSystem.bindDefaultUniforms(rp);
			rp.bindTexture("Sampler0", sky.texture.getTextureView(), sampler);
			for (int i = 0; i < draws.size(); i++) {
				SkyMesh.Section s = sky.mesh.sections.get(draws.get(i).section);
				if (s.gpu == null) continue;
				rp.setUniform("DynamicTransforms", uniforms[i]);
				rp.setVertexBuffer(0, (com.mojang.blaze3d.buffers.GpuBuffer) s.gpu);
				rp.setIndexBuffer(indices.getBuffer(s.quads * 6), indices.type());
				rp.drawIndexed(0, 0, s.quads * 6, 1);
			}
		}
		*///?} else if <26.3 {
		/*// 26.2: buffers are drawn through slices, and the pass takes an optional label.
		Matrix4f view = RenderSystem.getModelViewMatrixCopy();
		var indices = RenderSystem.getSequentialBuffer(com.mojang.blaze3d.PrimitiveTopology.QUADS);
		com.mojang.blaze3d.buffers.GpuBufferSlice[] uniforms = new com.mojang.blaze3d.buffers.GpuBufferSlice[draws.size()];
		for (int i = 0; i < draws.size(); i++) {
			SkyFrame.Draw d = draws.get(i);
			uniforms[i] = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(view).mul(d.placement), new Vector4f(d.r, d.g, d.b, d.a));
		}
		Minecraft mc = Minecraft.getInstance();
		var target = mc.gameRenderer.mainRenderTarget();
		var sampler = RenderSystem.getSamplerCache().getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.LINEAR);
		try (com.mojang.blaze3d.systems.RenderPass rp = RenderSystem.getDevice().createCommandEncoder()
			.createRenderPass(() -> "Stellar sky", target.getColorTextureView(), java.util.Optional.empty(), target.getDepthTextureView(), java.util.OptionalDouble.empty())) {
			rp.setPipeline(net.minecraft.client.renderer.RenderPipelines.END_SKY);
			RenderSystem.bindDefaultUniforms(rp);
			rp.bindTexture("Sampler0", sky.texture.getTextureView(), sampler);
			for (int i = 0; i < draws.size(); i++) {
				SkyMesh.Section s = sky.mesh.sections.get(draws.get(i).section);
				if (s.gpu == null) continue;
				rp.setUniform("DynamicTransforms", uniforms[i]);
				rp.setVertexBuffer(0, ((com.mojang.blaze3d.buffers.GpuBuffer) s.gpu).slice());
				rp.setIndexBuffer(indices.getBuffer(s.quads * 6), indices.type());
				rp.drawIndexed(s.quads * 6, 1, 0, 0, 0);
			}
		}
		*///?} else {
		// 26.3 and newer: inside vanilla's sky pass.
		com.mojang.renderpearl.api.commands.RenderPass rp = (com.mojang.renderpearl.api.commands.RenderPass) pass;
		var indices = RenderSystem.getSequentialBuffer(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS);
		setPipeline(rp);
		RenderSystem.bindDefaultUniforms(rp);
		rp.setUniform("Sampler0", sky.texture.getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.LINEAR));
		Matrix4f view = RenderSystem.getModelViewMatrixCopy();
		for (SkyFrame.Draw d : draws) {
			SkyMesh.Section s = sky.mesh.sections.get(d.section);
			if (s.gpu == null) continue;
			rp.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(view).mul(d.placement), new Vector4f(d.r, d.g, d.b, d.a)));
			rp.setVertexBuffer(0, ((com.mojang.renderpearl.api.buffers.GpuBuffer) s.gpu).slice());
			rp.setIndexBuffer(indices.getBuffer(s.quads * 6), indices.type());
			rp.drawIndexed(s.quads * 6, 1, 0, 0, 0);
		}
		//?}
	}

	//? if >=26.4 {
	/*private static void setPipeline(com.mojang.renderpearl.api.commands.RenderPass rp) {
		rp.setPipeline(RenderSystem.getCompiledPipeline(net.minecraft.client.renderer.pipeline.RenderPipelines.sky(
			new net.minecraft.client.renderer.pipeline.RenderPipelines.SkyParameters(net.minecraft.client.renderer.SkyRenderer.SkyElement.END_SKY)), rp.activeSubpass()));
	}
	*///?} else if >=26.3 {
	private static void setPipeline(com.mojang.renderpearl.api.commands.RenderPass rp) {
		rp.setPipeline(RenderSystem.getCompiledPipeline(net.minecraft.client.renderer.RenderPipelines.END_SKY));
	}
	//?}
}
