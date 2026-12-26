package com.barium67.gpu;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/**
 * Saves and restores the small set of raw OpenGL states changed by the custom draw
 * path. RenderPearl caches GL state, so custom draws must put it back exactly.
 */
public final class GlStateBackup implements AutoCloseable {
	private final int program;
	private final int vertexArray;
	private final int arrayBuffer;
	private final int depthFunc;
	private final int cullFace;
	private final int frontFace;
	private final int blendSrcRgb;
	private final int blendDstRgb;
	private final int blendSrcAlpha;
	private final int blendDstAlpha;
	private final float polygonOffsetFactor;
	private final float polygonOffsetUnits;
	private final boolean depthTest;
	private final boolean cullEnabled;
	private final boolean blendEnabled;
	private final boolean polygonOffsetEnabled;
	private final boolean depthMask;
	private boolean restored;

	private GlStateBackup() {
		program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
		vertexArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
		arrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
		depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
		cullFace = GL11.glGetInteger(GL11.GL_CULL_FACE_MODE);
		frontFace = GL11.glGetInteger(GL11.GL_FRONT_FACE);
		blendSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
		blendDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
		blendSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
		blendDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
		polygonOffsetFactor = GL11.glGetFloat(GL11.GL_POLYGON_OFFSET_FACTOR);
		polygonOffsetUnits = GL11.glGetFloat(GL11.GL_POLYGON_OFFSET_UNITS);
		depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
		cullEnabled = GL11.glIsEnabled(GL11.GL_CULL_FACE);
		blendEnabled = GL11.glIsEnabled(GL11.GL_BLEND);
		polygonOffsetEnabled = GL11.glIsEnabled(GL11.GL_POLYGON_OFFSET_FILL);
		depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
	}

	public static GlStateBackup capture() {
		return new GlStateBackup();
	}

	@Override
	public void close() {
		if (restored) {
			return;
		}
		restored = true;
		GL20.glUseProgram(program);
		GL30.glBindVertexArray(vertexArray);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, arrayBuffer);
		GL11.glDepthFunc(depthFunc);
		GL11.glCullFace(cullFace);
		GL11.glFrontFace(frontFace);
		GL14.glBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
		GL11.glPolygonOffset(polygonOffsetFactor, polygonOffsetUnits);
		setEnabled(GL11.GL_DEPTH_TEST, depthTest);
		setEnabled(GL11.GL_CULL_FACE, cullEnabled);
		setEnabled(GL11.GL_BLEND, blendEnabled);
		setEnabled(GL11.GL_POLYGON_OFFSET_FILL, polygonOffsetEnabled);
		GL11.glDepthMask(depthMask);
	}

	private static void setEnabled(int capability, boolean enabled) {
		if (enabled) {
			GL11.glEnable(capability);
		} else {
			GL11.glDisable(capability);
		}
	}
}
