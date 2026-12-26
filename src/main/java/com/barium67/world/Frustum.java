package com.barium67.world;

/**
 * Six clip planes extracted from a column-major view-projection matrix (OpenGL clip
 * space: x, y, z in [-1, 1]). Pure math, no Minecraft or JOML dependency.
 */
public final class Frustum {
	private static final int PLANE_COUNT = 6;
	private static final float EPSILON = 1.0e-5f;

	private final float[] planes = new float[PLANE_COUNT * 4];

	private Frustum() {
	}

	/**
	 * @param m column-major 4x4 view-projection matrix (16 floats)
	 */
	public static Frustum fromViewProjection(float[] m) {
		if (m == null || m.length < 16) {
			throw new IllegalArgumentException("Matrix must have 16 elements");
		}

		Frustum frustum = new Frustum();
		float[] rows = new float[16];
		// rows[4 * r + c] = m[c * 4 + r]
		for (int r = 0; r < 4; r++) {
			for (int c = 0; c < 4; c++) {
				rows[r * 4 + c] = m[c * 4 + r];
			}
		}

		frustum.setPlane(0, add(rows, 3, 0));
		frustum.setPlane(1, sub(rows, 3, 0));
		frustum.setPlane(2, add(rows, 3, 1));
		frustum.setPlane(3, sub(rows, 3, 1));
		frustum.setPlane(4, add(rows, 3, 2));
		frustum.setPlane(5, sub(rows, 3, 2));
		return frustum;
	}

	private void setPlane(int index, float[] plane) {
		float a = plane[0];
		float b = plane[1];
		float c = plane[2];
		float d = plane[3];
		float length = (float) Math.sqrt(a * a + b * b + c * c);
		if (length < EPSILON) {
			a = 0;
			b = 0;
			c = 0;
			d = 0;
		} else {
			float inv = 1.0f / length;
			a *= inv;
			b *= inv;
			c *= inv;
			d *= inv;
		}
		int base = index * 4;
		planes[base] = a;
		planes[base + 1] = b;
		planes[base + 2] = c;
		planes[base + 3] = d;
	}

	public boolean isBoxVisible(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
		for (int i = 0; i < PLANE_COUNT; i++) {
			int base = i * 4;
			float a = planes[base];
			float b = planes[base + 1];
			float c = planes[base + 2];
			float d = planes[base + 3];
			float px = a >= 0.0f ? maxX : minX;
			float py = b >= 0.0f ? maxY : minY;
			float pz = c >= 0.0f ? maxZ : minZ;
			if (a * px + b * py + c * pz + d < 0.0f) {
				return false;
			}
		}
		return true;
	}

	private static float[] add(float[] rows, int a, int b) {
		return new float[] {
				rows[a * 4] + rows[b * 4],
				rows[a * 4 + 1] + rows[b * 4 + 1],
				rows[a * 4 + 2] + rows[b * 4 + 2],
				rows[a * 4 + 3] + rows[b * 4 + 3]
		};
	}

	private static float[] sub(float[] rows, int a, int b) {
		return new float[] {
				rows[a * 4] - rows[b * 4],
				rows[a * 4 + 1] - rows[b * 4 + 1],
				rows[a * 4 + 2] - rows[b * 4 + 2],
				rows[a * 4 + 3] - rows[b * 4 + 3]
		};
	}
}
