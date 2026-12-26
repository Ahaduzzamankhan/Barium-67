package com.barium67.core;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Engine configuration. Values are bounded on construction so that a bad config file
 * cannot create an unbounded sampling buffer or a zero-length reporting interval.
 */
public record BariumConfig(
		boolean enabled,
		boolean frameInstrumentation,
		int logIntervalSeconds,
		int frameWindow,
		boolean experimentalTerrainRenderer,
		int extractionRadius,
		int extractionBudgetSections,
		boolean writeBenchmarkReport
) {
	public static final String FILE_NAME = "barium67.properties";

	public static final boolean DEFAULT_ENABLED = true;
	public static final boolean DEFAULT_FRAME_INSTRUMENTATION = true;
	public static final int DEFAULT_LOG_INTERVAL_SECONDS = 10;
	public static final int DEFAULT_FRAME_WINDOW = 4096;
	public static final boolean DEFAULT_EXPERIMENTAL_TERRAIN_RENDERER = false;
	public static final int DEFAULT_EXTRACTION_RADIUS = 2;
	public static final int DEFAULT_EXTRACTION_BUDGET_SECTIONS = 2;
	public static final boolean DEFAULT_WRITE_BENCHMARK_REPORT = true;

	public static final int MIN_LOG_INTERVAL_SECONDS = 1;
	public static final int MAX_LOG_INTERVAL_SECONDS = 3600;
	public static final int MIN_FRAME_WINDOW = 64;
	public static final int MAX_FRAME_WINDOW = 65536;
	public static final int MIN_EXTRACTION_RADIUS = 1;
	public static final int MAX_EXTRACTION_RADIUS = 8;
	public static final int MIN_EXTRACTION_BUDGET = 1;
	public static final int MAX_EXTRACTION_BUDGET = 64;

	public BariumConfig {
		logIntervalSeconds = Math.clamp(logIntervalSeconds, MIN_LOG_INTERVAL_SECONDS, MAX_LOG_INTERVAL_SECONDS);
		frameWindow = Math.clamp(frameWindow, MIN_FRAME_WINDOW, MAX_FRAME_WINDOW);
		extractionRadius = Math.clamp(extractionRadius, MIN_EXTRACTION_RADIUS, MAX_EXTRACTION_RADIUS);
		extractionBudgetSections = Math.clamp(extractionBudgetSections, MIN_EXTRACTION_BUDGET, MAX_EXTRACTION_BUDGET);
	}

	/**
	 * Convenience constructor with defaults for the optional feature fields.
	 */
	public BariumConfig(boolean enabled, boolean frameInstrumentation, int logIntervalSeconds, int frameWindow) {
		this(enabled, frameInstrumentation, logIntervalSeconds, frameWindow,
				DEFAULT_EXPERIMENTAL_TERRAIN_RENDERER, DEFAULT_EXTRACTION_RADIUS,
				DEFAULT_EXTRACTION_BUDGET_SECTIONS, DEFAULT_WRITE_BENCHMARK_REPORT);
	}

	public static BariumConfig defaults() {
		return new BariumConfig(DEFAULT_ENABLED, DEFAULT_FRAME_INSTRUMENTATION, DEFAULT_LOG_INTERVAL_SECONDS,
				DEFAULT_FRAME_WINDOW, DEFAULT_EXPERIMENTAL_TERRAIN_RENDERER, DEFAULT_EXTRACTION_RADIUS,
				DEFAULT_EXTRACTION_BUDGET_SECTIONS, DEFAULT_WRITE_BENCHMARK_REPORT);
	}

	/**
	 * Loads the config, creating it with defaults when absent.
	 */
	public static BariumConfig loadOrCreate(Path path) throws IOException {
		if (!Files.exists(path)) {
			BariumConfig defaults = defaults();
			save(path, defaults);
			return defaults;
		}

		Properties properties = new Properties();

		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			properties.load(reader);
		}

		BariumConfig loaded = fromProperties(properties);
		// Rewrite so new keys with defaults appear in older config files.
		save(path, loaded);
		return loaded;
	}

	public static BariumConfig fromProperties(Properties properties) {
		BariumConfig defaults = defaults();
		boolean enabled = readBoolean(properties, "enabled", defaults.enabled);
		boolean instrumentation = readBoolean(properties, "frameInstrumentation", defaults.frameInstrumentation);
		int interval = readInt(properties, "logIntervalSeconds", defaults.logIntervalSeconds);
		int window = readInt(properties, "frameWindow", defaults.frameWindow);
		boolean experimental = readBoolean(properties, "experimentalTerrainRenderer", defaults.experimentalTerrainRenderer);
		int radius = readInt(properties, "extractionRadius", defaults.extractionRadius);
		int budget = readInt(properties, "extractionBudgetSections", defaults.extractionBudgetSections);
		boolean writeReport = readBoolean(properties, "writeBenchmarkReport", defaults.writeBenchmarkReport);
		return new BariumConfig(enabled, instrumentation, interval, window, experimental, radius, budget, writeReport);
	}

	public static void save(Path path, BariumConfig config) throws IOException {
		Path parent = path.toAbsolutePath().getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}

		Properties properties = new Properties();
		properties.setProperty("enabled", Boolean.toString(config.enabled()));
		properties.setProperty("frameInstrumentation", Boolean.toString(config.frameInstrumentation()));
		properties.setProperty("logIntervalSeconds", Integer.toString(config.logIntervalSeconds()));
		properties.setProperty("frameWindow", Integer.toString(config.frameWindow()));
		properties.setProperty("experimentalTerrainRenderer", Boolean.toString(config.experimentalTerrainRenderer()));
		properties.setProperty("extractionRadius", Integer.toString(config.extractionRadius()));
		properties.setProperty("extractionBudgetSections", Integer.toString(config.extractionBudgetSections()));
		properties.setProperty("writeBenchmarkReport", Boolean.toString(config.writeBenchmarkReport()));

		try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
			properties.store(writer, "Barium 67 configuration");
		}
	}

	private static boolean readBoolean(Properties properties, String key, boolean fallback) {
		String value = properties.getProperty(key);
		if (value == null) {
			return fallback;
		}

		String trimmed = value.trim();
		if ("true".equalsIgnoreCase(trimmed)) {
			return true;
		}
		if ("false".equalsIgnoreCase(trimmed)) {
			return false;
		}
		return fallback;
	}

	private static int readInt(Properties properties, String key, int fallback) {
		String value = properties.getProperty(key);
		if (value == null) {
			return fallback;
		}

		try {
			return Integer.parseInt(value.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}
}
