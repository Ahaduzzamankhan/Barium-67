package com.barium67.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BariumConfigTest {
	@Test
	void defaultsAreValidated() {
		BariumConfig config = BariumConfig.defaults();
		assertTrue(config.enabled());
		assertTrue(config.frameInstrumentation());
		assertEquals(10, config.logIntervalSeconds());
		assertEquals(4096, config.frameWindow());
		assertFalse(config.experimentalTerrainRenderer());
		assertEquals(2, config.extractionRadius());
		assertEquals(2, config.extractionBudgetSections());
		assertTrue(config.writeBenchmarkReport());
	}

	@Test
	void loadCreatesDefaultFileWhenMissing(@TempDir Path dir) throws IOException {
		Path path = dir.resolve("nested").resolve(BariumConfig.FILE_NAME);

		BariumConfig config = BariumConfig.loadOrCreate(path);

		assertEquals(BariumConfig.defaults(), config);
		assertTrue(Files.exists(path));
	}

	@Test
	void roundTripsCustomValues(@TempDir Path dir) throws IOException {
		Path path = dir.resolve(BariumConfig.FILE_NAME);
		BariumConfig original = new BariumConfig(false, false, 30, 1024);

		BariumConfig.save(path, original);
		BariumConfig loaded = BariumConfig.loadOrCreate(path);

		assertEquals(original, loaded);
		assertFalse(loaded.enabled());
		assertFalse(loaded.frameInstrumentation());
	}

	@Test
	void clampsOutOfRangeNumbers() {
		assertEquals(1, new BariumConfig(true, true, -10, 1).logIntervalSeconds());
		assertEquals(3600, new BariumConfig(true, true, 999_999, 999_999).logIntervalSeconds());
		assertEquals(64, new BariumConfig(true, true, 10, 1).frameWindow());
		assertEquals(65536, new BariumConfig(true, true, 10, 1_000_000).frameWindow());
		BariumConfig clamped = new BariumConfig(true, true, 10, 4096, true, 99, 0, true);
		assertEquals(8, clamped.extractionRadius());
		assertEquals(1, clamped.extractionBudgetSections());
		assertEquals(1, new BariumConfig(true, true, 10, 4096, true, 0, 999, true).extractionRadius());
	}

	@Test
	void fallsBackToDefaultsForInvalidProperties() {
		Properties properties = new Properties();
		properties.setProperty("enabled", "maybe");
		properties.setProperty("frameInstrumentation", "not-a-bool");
		properties.setProperty("logIntervalSeconds", "abc");
		properties.setProperty("frameWindow", "");

		BariumConfig config = BariumConfig.fromProperties(properties);

		assertEquals(BariumConfig.defaults(), config);
	}

	@Test
	void parsesBooleanCaseInsensitively() {
		Properties properties = new Properties();
		properties.setProperty("enabled", " FALSE ");
		properties.setProperty("frameInstrumentation", "TrUe");
		properties.setProperty("logIntervalSeconds", " 25 ");
		properties.setProperty("frameWindow", " 512 ");

		BariumConfig config = BariumConfig.fromProperties(properties);

		assertFalse(config.enabled());
		assertTrue(config.frameInstrumentation());
		assertEquals(25, config.logIntervalSeconds());
		assertEquals(512, config.frameWindow());
	}

	@Test
	void parsesExtendedFeatureProperties() {
		Properties properties = new Properties();
		properties.setProperty("experimentalTerrainRenderer", "true");
		properties.setProperty("extractionRadius", "4");
		properties.setProperty("extractionBudgetSections", "8");
		properties.setProperty("writeBenchmarkReport", "false");

		BariumConfig config = BariumConfig.fromProperties(properties);

		assertTrue(config.experimentalTerrainRenderer());
		assertEquals(4, config.extractionRadius());
		assertEquals(8, config.extractionBudgetSections());
		assertFalse(config.writeBenchmarkReport());
	}

	@Test
	void corruptFileLoadsButFallsBackPerKey(@TempDir Path dir) throws IOException {
		Path path = dir.resolve(BariumConfig.FILE_NAME);
		Files.writeString(path, "enabled=false\nlogIntervalSeconds=not-a-number\n", StandardCharsets.UTF_8);

		BariumConfig config = BariumConfig.loadOrCreate(path);

		assertFalse(config.enabled());
		assertTrue(config.frameInstrumentation());
		assertEquals(BariumConfig.DEFAULT_LOG_INTERVAL_SECONDS, config.logIntervalSeconds());
		assertEquals(BariumConfig.DEFAULT_FRAME_WINDOW, config.frameWindow());
	}
}
