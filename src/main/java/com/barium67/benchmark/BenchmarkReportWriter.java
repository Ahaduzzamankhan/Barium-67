package com.barium67.benchmark;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Writes a benchmark report as a simple key,value CSV. Values are session
 * measurements, not a comparison against other renderers.
 */
public final class BenchmarkReportWriter {
	private BenchmarkReportWriter() {
	}

	public static void writeCsv(Path path, BenchmarkReport report) throws IOException {
		Path parent = path.toAbsolutePath().getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}

		StringBuilder out = new StringBuilder(512);
		out.append("metric,value\n");
		line(out, "modVersion", report.modVersion());
		line(out, "backend", report.backend());
		line(out, "device", report.device());
		line(out, "uptimeSeconds", Long.toString(report.uptimeSeconds()));
		line(out, "frameCount", Integer.toString(report.frames().frameCount()));
		line(out, "averageFps", format(report.frames().averageFps()));
		line(out, "onePercentLowFps", format(report.frames().onePercentLowFps()));
		line(out, "averageFrameMillis", format(report.frames().averageMillis()));
		line(out, "p99FrameMillis", format(report.frames().p99Millis()));
		line(out, "maxFrameMillis", format(report.frames().maxMillis()));
		line(out, "worldFrameCount", Integer.toString(report.worldRender().frameCount()));
		line(out, "averageWorldRenderMillis", format(report.worldRender().averageMillis()));
		line(out, "meshBuilds", Long.toString(report.meshBuilds()));
		line(out, "averageMeshMillis", format(report.averageMeshMillis()));
		line(out, "uploads", Long.toString(report.uploads()));
		line(out, "uploadedBytes", Long.toString(report.uploadedBytes()));
		line(out, "liveGpuBytes", Long.toString(report.liveGpuBytes()));
		line(out, "heapUsedBytes", Long.toString(report.heapUsedBytes()));
		line(out, "heapMaxBytes", Long.toString(report.heapMaxBytes()));
		line(out, "gcCount", Long.toString(report.gcCount()));
		line(out, "gcTimeMillis", Long.toString(report.gcTimeMillis()));

		Files.writeString(path, out.toString(), StandardCharsets.UTF_8);
	}

	private static void line(StringBuilder out, String key, String value) {
		out.append(key).append(',').append(csv(value)).append('\n');
	}

	private static String format(double value) {
		return String.format(Locale.ROOT, "%.4f", value);
	}

	private static String csv(String value) {
		if (value == null) {
			return "";
		}
		if (value.indexOf(',') >= 0 || value.indexOf('"') >= 0 || value.indexOf('\n') >= 0) {
			return '"' + value.replace("\"", "\"\"") + '"';
		}
		return value;
	}
}
