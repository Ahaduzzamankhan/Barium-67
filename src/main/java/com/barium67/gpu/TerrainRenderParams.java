package com.barium67.gpu;

/**
 * Per-frame values needed to draw custom terrain. The matrix is column-major and must
 * not be modified after it is passed in.
 */
public record TerrainRenderParams(
		float[] viewProjection,
		double cameraX,
		double cameraY,
		double cameraZ,
		float fogRed,
		float fogGreen,
		float fogBlue,
		float fogStart,
		float fogEnd
) {
}
