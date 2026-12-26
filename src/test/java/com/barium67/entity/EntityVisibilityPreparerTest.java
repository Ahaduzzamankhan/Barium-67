package com.barium67.entity;

import com.barium67.world.Frustum;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EntityVisibilityPreparerTest {
	private static final float[] IDENTITY = {
			1, 0, 0, 0,
			0, 1, 0, 0,
			0, 0, 1, 0,
			0, 0, 0, 1
	};

	private static Frustum unitFrustum() {
		return Frustum.fromViewProjection(IDENTITY);
	}

	@Test
	void selectsOnlyBoxesInsideFrustum() {
		EntityVisibilityPreparer preparer = new EntityVisibilityPreparer();
		List<EntityVisibilityPreparer.EntityBox> boxes = List.of(
				new EntityVisibilityPreparer.EntityBox(1, -0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f),
				new EntityVisibilityPreparer.EntityBox(2, 50f, 0f, 0f, 50.2f, 0.2f, 0.2f),
				new EntityVisibilityPreparer.EntityBox(3, 0.6f, 0.6f, 0.6f, 0.8f, 0.8f, 0.8f),
				new EntityVisibilityPreparer.EntityBox(4, 0f, 0f, 0f, -0.2f, 0.2f, 0.2f)
		);

		int count = preparer.selectVisible(unitFrustum(), boxes, 0, 0, 0, 100.0);
		assertEquals(2, count);
		assertEquals(1, preparer.visibleId(0));
		assertEquals(3, preparer.visibleId(1));
	}

	@Test
	void respectsMaxDistance() {
		EntityVisibilityPreparer preparer = new EntityVisibilityPreparer();
		List<EntityVisibilityPreparer.EntityBox> boxes = List.of(
				new EntityVisibilityPreparer.EntityBox(1, -0.1f, -0.1f, -0.1f, 0.1f, 0.1f, 0.1f),
				new EntityVisibilityPreparer.EntityBox(2, 0.5f, 0f, 0f, 0.6f, 0.1f, 0.1f)
		);

		assertEquals(1, preparer.selectVisible(unitFrustum(), boxes, 0, 0, 0, 0.04));
		assertEquals(1, preparer.visibleId(0));
	}

	@Test
	void handlesNullInputs() {
		EntityVisibilityPreparer preparer = new EntityVisibilityPreparer();
		assertEquals(0, preparer.selectVisible(null, List.of(), 0, 0, 0, 1));
		assertEquals(0, preparer.selectVisible(unitFrustum(), null, 0, 0, 0, 1));
	}
}
