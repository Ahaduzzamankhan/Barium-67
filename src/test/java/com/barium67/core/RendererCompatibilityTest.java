package com.barium67.core;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RendererCompatibilityTest {
	@Test
	void detectsKnownRendererModsInOrder() {
		Set<String> loaded = Set.of("sodium", "iris", "some-other-mod");
		List<String> found = RendererCompatibility.detect(loaded::contains);
		assertEquals(List.of("sodium", "iris"), found);
		assertTrue(RendererCompatibility.hasOtherRenderer(loaded::contains));
		String mode = RendererCompatibility.describeCoexistence(found);
		assertTrue(mode.contains("companion mode"));
		assertTrue(mode.contains("sodium"));
		assertTrue(mode.contains("overlay and mesh workers off"));
	}

	@Test
	void noOtherRendererWhenNoneLoaded() {
		assertTrue(RendererCompatibility.detect(modId -> false).isEmpty());
		assertFalse(RendererCompatibility.hasOtherRenderer(modId -> false));
		assertEquals("no other renderer mod detected", RendererCompatibility.describeCoexistence(List.of()));
	}

	@Test
	void detectsEmbeddiumRubidiumOculusAndOptiFine() {
		Set<String> loaded = Set.of("embeddium", "rubidium", "oculus", "optifine", "optifabric");
		assertEquals(List.of("embeddium", "rubidium", "oculus", "optifine", "optifabric"),
				RendererCompatibility.detect(loaded::contains));
	}

	@Test
	void handlesNullPredicateAndThrowingPredicate() {
		assertTrue(RendererCompatibility.detect(null).isEmpty());
		assertTrue(RendererCompatibility.detect(modId -> {
			throw new IllegalStateException("boom");
		}).isEmpty());
	}
}
