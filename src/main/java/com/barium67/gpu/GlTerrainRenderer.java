package com.barium67.gpu;

import com.barium67.Barium67;
import com.barium67.mesh.ChunkMesh;
import com.barium67.mesh.MeshBuildResult;
import com.barium67.mesh.MeshLayer;
import com.barium67.mesh.MeshValidator;
import com.barium67.shader.ShaderManager;
import com.barium67.shader.ShaderProgram;
import com.barium67.world.SectionKey;
import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import java.util.HashMap;
import java.util.Map;

/**
 * Owns OpenGL buffers for custom section meshes and submits them with Barium 67
 * shaders. Render-thread only; all methods require Minecraft's OpenGL context.
 *
 * <p>The previous valid mesh for a section stays bound until a validated replacement
 * has been uploaded. Generation IDs prevent older worker results from replacing newer
 * GPU meshes.</p>
 */
public final class GlTerrainRenderer implements MeshUploadSink, AutoCloseable {
	private static final float LAYER_OPACITY = 0.65f;

	private final ShaderManager shaders;
	private final Map<SectionKey, SectionGpu> sections = new HashMap<>();
	private final Map<SectionKey, Long> generations = new HashMap<>();
	private long uploadedMeshes;
	private long drawCalls;
	private boolean closed;

	public GlTerrainRenderer(ShaderManager shaders) {
		this.shaders = shaders;
	}

	private static void requireRenderThread() {
		if (!RenderSystem.isOnRenderThread()) {
			throw new IllegalStateException("Barium 67 OpenGL calls must run on the render thread");
		}
	}

	@Override
	public void upload(SectionKey key, MeshBuildResult result) {
		requireRenderThread();
		if (closed || result == null || result.isEmpty()) {
			return;
		}
		Long previousGeneration = generations.get(key);
		if (previousGeneration != null && result.generation() < previousGeneration) {
			return;
		}

		SectionGpu replacement = new SectionGpu();
		try (GlStateBackup ignored = GlStateBackup.capture()) {
			for (MeshLayer layer : MeshLayer.values()) {
				ChunkMesh mesh = result.mesh(layer);
				if (mesh == null) {
					continue;
				}
				MeshValidator.Result validation = MeshValidator.validate(mesh);
				if (!validation.valid()) {
					throw new IllegalArgumentException("Invalid " + layer + " mesh for " + key + ": " + validation.message());
				}
				replacement.buffers[layer.ordinal()] = new GlChunkBuffer(mesh);
			}
		} catch (RuntimeException e) {
			try (GlStateBackup ignored = GlStateBackup.capture()) {
				replacement.close();
			}
			Barium67.LOGGER.warn("GPU upload rejected for {}; keeping previous mesh or vanilla fallback", key, e);
			return;
		}

		try (GlStateBackup ignored = GlStateBackup.capture()) {
			SectionGpu previous = sections.put(key, replacement);
			generations.put(key, result.generation());
			if (previous != null) {
				previous.close();
			}
		}
		uploadedMeshes++;
	}

	@Override
	public void remove(SectionKey key) {
		requireRenderThread();
		try (GlStateBackup ignored = GlStateBackup.capture()) {
			generations.remove(key);
			SectionGpu previous = sections.remove(key);
			if (previous != null) {
				previous.close();
			}
		}
	}

	/**
	 * Draws all uploaded custom terrain. Returns the number of draw calls issued.
	 */
	public int draw(TerrainRenderParams params) {
		requireRenderThread();
		if (closed || sections.isEmpty()) {
			shaders.reloadIfRequested();
			return 0;
		}
		int calls = 0;

		try (GlStateBackup ignored = GlStateBackup.capture()) {
			shaders.reloadIfRequested();
			GL11.glEnable(GL11.GL_DEPTH_TEST);
			GL11.glDepthFunc(GL11.GL_LEQUAL);
			GL11.glDepthMask(true);
			GL11.glEnable(GL11.GL_CULL_FACE);
			GL11.glCullFace(GL11.GL_BACK);
			GL11.glFrontFace(GL11.GL_CCW);
			// Win the depth test against vanilla geometry in the same spot so the preview
			// does not z-fight. The offset is restored by GlStateBackup.
			GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
			GL11.glPolygonOffset(-1.0f, -1.0f);

			for (MeshLayer layer : MeshLayer.values()) {
				ShaderManager.Variant variant = switch (layer) {
					case SOLID -> ShaderManager.Variant.TERRAIN;
					case CUTOUT -> ShaderManager.Variant.CUTOUT;
					case TRANSLUCENT -> ShaderManager.Variant.TRANSLUCENT;
				};
				ShaderProgram program = shaders.get(variant);
				if (program == null) {
					continue;
				}

				if (layer.hasBlending()) {
					GL11.glEnable(GL11.GL_BLEND);
					GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
					GL11.glDepthMask(false);
				} else {
					GL11.glDisable(GL11.GL_BLEND);
					GL11.glDepthMask(true);
				}

				program.use();
				program.setViewProjection(params.viewProjection());
				program.setVec3("uFogColor", params.fogRed(), params.fogGreen(), params.fogBlue());
				program.setFloat("uFogStart", params.fogStart());
				program.setFloat("uFogEnd", params.fogEnd());
				if (layer.hasBlending()) {
					program.setFloat("uLayerOpacity", LAYER_OPACITY);
				}

				for (Map.Entry<SectionKey, SectionGpu> entry : sections.entrySet()) {
					GlChunkBuffer buffer = entry.getValue().buffers[layer.ordinal()];
					if (buffer == null) {
						continue;
					}
					SectionKey key = entry.getKey();
					program.setVec3("uSectionOffset",
							(float) (key.originX() - params.cameraX()),
							(float) (key.originY() - params.cameraY()),
							(float) (key.originZ() - params.cameraZ()));
					buffer.draw();
					calls++;
				}
			}
		}

		// GlStateBackup.close() already restored depth mask, blend, and all other state.
		drawCalls += calls;
		return calls;
	}

	public int loadedSectionCount() {
		return sections.size();
	}

	public long uploadedMeshCount() {
		return uploadedMeshes;
	}

	public long drawCalls() {
		return drawCalls;
	}

	public long liveGpuBytes() {
		long bytes = 0;
		for (SectionGpu section : sections.values()) {
			for (GlChunkBuffer buffer : section.buffers) {
				if (buffer != null) {
					bytes += buffer.byteSize();
				}
			}
		}
		return bytes;
	}

	@Override
	public void close() {
		if (closed) {
			return;
		}
		closed = true;
		try (GlStateBackup ignored = GlStateBackup.capture()) {
			for (SectionGpu section : sections.values()) {
				section.close();
			}
		}
		sections.clear();
		generations.clear();
	}

	private static final class SectionGpu {
		final GlChunkBuffer[] buffers = new GlChunkBuffer[MeshLayer.values().length];

		void close() {
			for (int i = 0; i < buffers.length; i++) {
				if (buffers[i] != null) {
					buffers[i].close();
					buffers[i] = null;
				}
			}
		}
	}
}
