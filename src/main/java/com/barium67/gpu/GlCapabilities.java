package com.barium67.gpu;

import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GLCapabilities;

/**
 * Runtime OpenGL capability snapshot. Optional features are detected, never assumed.
 * Must be called on the render thread with Minecraft's OpenGL context current.
 */
public record GlCapabilities(
		String version,
		String renderer,
		String vendor,
		int maxTextureSize,
		int maxVertexAttributes,
		boolean bufferStorage,
		boolean directStateAccess,
		boolean vertexAttribBinding,
		boolean drawIndirect,
		boolean multiDrawIndirect,
		boolean baseInstance
) {
	public static GlCapabilities detect() {
		if (!RenderSystem.isOnRenderThread()) {
			throw new IllegalStateException("OpenGL capability detection must run on the render thread");
		}
		GLCapabilities caps = GL.getCapabilities();
		return new GlCapabilities(
				String.valueOf(GL11.glGetString(GL11.GL_VERSION)),
				String.valueOf(GL11.glGetString(GL11.GL_RENDERER)),
				String.valueOf(GL11.glGetString(GL11.GL_VENDOR)),
				GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE),
				GL11.glGetInteger(org.lwjgl.opengl.GL20.GL_MAX_VERTEX_ATTRIBS),
				caps.GL_ARB_buffer_storage,
				caps.GL_ARB_direct_state_access,
				caps.GL_ARB_vertex_attrib_binding,
				caps.GL_ARB_draw_indirect,
				caps.GL_ARB_multi_draw_indirect,
				caps.GL_ARB_base_instance
		);
	}

	public String describe() {
		return "OpenGL " + version + ", renderer=" + renderer + ", vendor=" + vendor
				+ ", bufferStorage=" + bufferStorage
				+ ", directStateAccess=" + directStateAccess
				+ ", vertexAttribBinding=" + vertexAttribBinding
				+ ", drawIndirect=" + drawIndirect
				+ ", multiDrawIndirect=" + multiDrawIndirect
				+ ", baseInstance=" + baseInstance;
	}
}
