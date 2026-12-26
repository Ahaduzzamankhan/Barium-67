package com.barium67.world;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VisibilityTrackerTest {
	@Test
	void keepsOnlySectionsInsideFrustum() {
		// Orthographic projection covering world X/Y in [0, 32] and Z in [-32, 32].
		Matrix4f ortho = new Matrix4f().ortho(0.0f, 32.0f, 0.0f, 32.0f, -32.0f, 32.0f);
		float[] matrix = new float[16];
		ortho.get(matrix);
		Frustum frustum = Frustum.fromViewProjection(matrix);

		List<SectionKey> candidates = List.of(
				new SectionKey(0, 0, 0),   // inside X/Y, Z 0..16 is beyond far plane? ortho z maps [-32,32]
				new SectionKey(1, 1, 0),
				new SectionKey(5, 0, 0),   // X outside
				new SectionKey(0, 5, 0),   // Y outside
				new SectionKey(0, 0, 5)    // Z outside
		);

		VisibilityTracker tracker = new VisibilityTracker();
		int visible = tracker.update(frustum, candidates);

		assertEquals(2, visible);
		assertTrue(tracker.visibleKeys().contains(new SectionKey(0, 0, 0)));
		assertTrue(tracker.visibleKeys().contains(new SectionKey(1, 1, 0)));
		assertFalse(tracker.visibleKeys().contains(new SectionKey(5, 0, 0)));
		assertEquals(visible, tracker.visibleCount());
	}

	@Test
	void updateReplacesPreviousFrameResults() {
		Frustum identity = Frustum.fromViewProjection(new float[] {
				1, 0, 0, 0,
				0, 1, 0, 0,
				0, 0, 1, 0,
				0, 0, 0, 1
		});
		VisibilityTracker tracker = new VisibilityTracker();
		// Section (1,0,0) covers world 16..32, outside the identity NDC cube [-1,1].
		assertEquals(0, tracker.update(identity, List.of(new SectionKey(1, 0, 0))));
		assertEquals(0, tracker.visibleCount());
		tracker.clear();
		assertEquals(0, tracker.visibleKeys().size());
	}

	@Test
	void nullFrustumProducesNoVisibleSections() {
		VisibilityTracker tracker = new VisibilityTracker();
		assertEquals(0, tracker.update(null, List.of(new SectionKey(0, 0, 0))));
	}
}
