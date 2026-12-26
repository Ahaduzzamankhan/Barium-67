package com.barium67.world;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrustumTest {
	private static final float[] IDENTITY = {
			1, 0, 0, 0,
			0, 1, 0, 0,
			0, 0, 1, 0,
			0, 0, 0, 1
	};

	@Test
	void identityFrustumAcceptsBoxInsideNdcCube() {
		Frustum frustum = Frustum.fromViewProjection(IDENTITY);
		assertTrue(frustum.isBoxVisible(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f));
		assertTrue(frustum.isBoxVisible(-1f, -1f, -1f, 1f, 1f, 1f));
	}

	@Test
	void identityFrustumRejectsBoxesOutsideEachPlane() {
		Frustum frustum = Frustum.fromViewProjection(IDENTITY);
		assertFalse(frustum.isBoxVisible(1.1f, -0.5f, -0.5f, 2f, 0.5f, 0.5f));
		assertFalse(frustum.isBoxVisible(-2f, -0.5f, -0.5f, -1.1f, 0.5f, 0.5f));
		assertFalse(frustum.isBoxVisible(-0.5f, 1.1f, -0.5f, 0.5f, 2f, 0.5f));
		assertFalse(frustum.isBoxVisible(-0.5f, -2f, -0.5f, 0.5f, -1.1f, 0.5f));
		assertFalse(frustum.isBoxVisible(-0.5f, -0.5f, 1.1f, 0.5f, 0.5f, 2f));
		assertFalse(frustum.isBoxVisible(-0.5f, -0.5f, -2f, 0.5f, 0.5f, -1.1f));
	}

	@Test
	void perspectiveFrustumSeesBoxInFrontOnly() {
		Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(70.0), 16.0f / 9.0f, 0.05f, 512.0f);
		float[] matrix = new float[16];
		projection.get(matrix);
		Frustum frustum = Frustum.fromViewProjection(matrix);

		assertTrue(frustum.isBoxVisible(-1f, -1f, -10f, 1f, 1f, -8f));
		assertTrue(frustum.isBoxVisible(-40f, -40f, -100f, -38f, -38f, -98f));
		assertFalse(frustum.isBoxVisible(-1f, -1f, 8f, 1f, 1f, 10f));
		assertFalse(frustum.isBoxVisible(100f, -1f, -10f, 102f, 1f, -8f));
		assertFalse(frustum.isBoxVisible(-1f, -1f, -600f, 1f, 1f, -598f));
	}

	@Test
	void combinedViewProjectionCullsBehindCamera() {
		Matrix4f view = new Matrix4f().lookAt(0, 0, 0, 0, 0, -1, 0, 1, 0);
		Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(70.0), 1.0f, 0.1f, 200.0f);
		Matrix4f viewProjection = new Matrix4f(projection).mul(view);
		float[] matrix = new float[16];
		viewProjection.get(matrix);
		Frustum frustum = Frustum.fromViewProjection(matrix);

		assertTrue(frustum.isBoxVisible(-1, -1, -20, 1, 1, -18));
		assertFalse(frustum.isBoxVisible(-1, -1, 10, 1, 1, 12));
	}

	@Test
	void rejectsInvalidMatrix() {
		org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
				() -> Frustum.fromViewProjection(new float[8]));
	}
}
