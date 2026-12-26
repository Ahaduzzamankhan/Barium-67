package com.barium67.benchmark;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BenchmarkReportWriterTest {
	@Test
	void writesAllMetricsAsCsv(@TempDir Path dir) throws IOException {
		FrameStats frames = new FrameStats(200, 16_666_666.0, 10_000_000L, 50_000_000L, 33_000_000L, 25_000_000.0);
		FrameStats world = new FrameStats(200, 5_000_000.0, 4_000_000L, 9_000_000L, 8_000_000L, 7_000_000.0);
		BenchmarkReport report = new BenchmarkReport(
				"0.1.0", "OpenGL", "Intel HD Graphics 530", 120L,
				frames, world, 42L, 1.25, 10L, 4096L, 8192L,
				512L * 1024 * 1024, 2L * 1024 * 1024 * 1024, 3L, 12L);

		Path file = dir.resolve("nested").resolve("report.csv");
		BenchmarkReportWriter.writeCsv(file, report);

		String content = Files.readString(file, StandardCharsets.UTF_8);
		assertTrue(content.startsWith("metric,value\n"));
		assertTrue(content.contains("modVersion,0.1.0\n"));
		assertTrue(content.contains("backend,OpenGL\n"));
		assertTrue(content.contains("frameCount,200\n"));
		assertTrue(content.contains("meshBuilds,42\n"));
		assertTrue(content.contains("averageMeshMillis,1.2500\n"));
		assertTrue(content.contains("gcCount,3\n"));
		assertEquals(22, content.lines().count());
	}

	@Test
	void escapesCommasInDeviceNames(@TempDir Path dir) throws IOException {
		BenchmarkReport report = new BenchmarkReport(
				"0.1.0", "OpenGL", "Device, Inc. \"GPU\"", 1L,
				FrameStats.EMPTY, FrameStats.EMPTY, 0L, 0.0, 0L, 0L, 0L, 0L, 0L, 0L, 0L);
		Path file = dir.resolve("report.csv");
		BenchmarkReportWriter.writeCsv(file, report);
		String content = Files.readString(file, StandardCharsets.UTF_8);
		assertTrue(content.contains("device,\"Device, Inc. \"\"GPU\"\"\"\n"));
	}
}
