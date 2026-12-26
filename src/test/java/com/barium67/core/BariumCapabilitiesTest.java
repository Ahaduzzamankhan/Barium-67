package com.barium67.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BariumCapabilitiesTest {
	@Test
	void recognizesOpenGlBackendName() {
		assertTrue(BariumCapabilities.isOpenGlBackend("OpenGL"));
		assertTrue(BariumCapabilities.isOpenGlBackend("opengl"));
		assertTrue(BariumCapabilities.isOpenGlBackend("  OpenGL  "));
	}

	@Test
	void rejectsOtherBackends() {
		assertFalse(BariumCapabilities.isOpenGlBackend("Vulkan"));
		assertFalse(BariumCapabilities.isOpenGlBackend(""));
		assertFalse(BariumCapabilities.isOpenGlBackend(null));
		assertFalse(BariumCapabilities.isOpenGlBackend("OpenGL ES"));
	}

	@Test
	void unavailableCapabilitiesAreNotOpenGl() {
		BariumCapabilities capabilities = BariumCapabilities.unavailable();
		assertFalse(capabilities.openGl());
		assertEquals(BariumCapabilities.UNAVAILABLE, capabilities.backendName());
	}
}
