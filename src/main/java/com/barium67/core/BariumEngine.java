package com.barium67.core;

import com.barium67.Barium67;
import com.barium67.benchmark.BenchmarkReport;
import com.barium67.benchmark.BenchmarkReportWriter;
import com.barium67.benchmark.FrameStats;
import com.barium67.benchmark.FrameTimeTracker;
import com.barium67.benchmark.TerrainStatsProvider;
import com.barium67.gpu.GlCapabilities;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;

import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Barium 67 engine core.
 *
 * <p>Owns lifecycle state, backend capability detection, frame-time instrumentation,
 * and benchmark report generation. Custom rendering is gated by
 * {@link #customRenderingAllowed()} so vanilla stays the fallback on Vulkan or when the
 * engine is disabled. All frame methods are called from the client render thread by
 * mixins.</p>
 */
public final class BariumEngine {
	public enum State {
		CREATED,
		RUNNING,
		SHUTDOWN
	}

	private static volatile BariumEngine instance;

	private final BariumConfig config;
	private final FrameTimeTracker frameTracker;
	private final FrameTimeTracker worldRenderTracker;
	private final long reportIntervalNanos;
	private final long startNanos;

	private volatile State state = State.CREATED;
	private volatile BariumCapabilities capabilities = BariumCapabilities.unavailable();
	private volatile TerrainStatsProvider terrainStatsProvider;

	private long frameStartNanos;
	private long worldRenderStartNanos;
	private long lastReportNanos;
	private long totalFrames;
	private long totalWorldFrames;
	private long intervalWorldFrames;
	private int lastVisibleSections = -1;

	private boolean cameraValid;
	private double cameraX;
	private double cameraY;
	private double cameraZ;
	private float cameraPitch;
	private float cameraYaw;

	private BariumEngine(BariumConfig config) {
		this.config = config;
		this.frameTracker = new FrameTimeTracker(config.frameWindow());
		this.worldRenderTracker = new FrameTimeTracker(config.frameWindow());
		this.reportIntervalNanos = TimeUnit.SECONDS.toNanos(config.logIntervalSeconds());
		this.startNanos = System.nanoTime();
	}

	public static BariumEngine create(BariumConfig config) {
		BariumEngine engine = new BariumEngine(config);
		instance = engine;
		return engine;
	}

	public static BariumEngine instance() {
		return instance;
	}

	public State state() {
		return state;
	}

	public BariumConfig config() {
		return config;
	}

	public BariumCapabilities capabilities() {
		return capabilities;
	}

	public void setTerrainStatsProvider(TerrainStatsProvider provider) {
		this.terrainStatsProvider = provider;
	}

	/**
	 * True only when the engine is enabled, Minecraft selected the OpenGL backend, and
	 * the engine is running. Custom rendering code must gate on this flag so that
	 * vanilla remains the fallback on Vulkan.
	 */
	public boolean customRenderingAllowed() {
		return state == State.RUNNING && config.enabled() && capabilities.openGl();
	}

	/**
	 * Called from {@code ClientLifecycleEvents.CLIENT_STARTED}, after the window and
	 * graphics device exist. Runs on the render thread.
	 */
	public void onClientStarted() {
		if (state != State.CREATED) {
			return;
		}

		capabilities = BariumCapabilities.probe();
		lastReportNanos = System.nanoTime();
		state = State.RUNNING;

		Barium67.LOGGER.info("Barium 67 engine started: {}", capabilities.describe());

		if (capabilities.openGl() && RenderSystem.isOnRenderThread()) {
			try {
				Barium67.LOGGER.info("OpenGL capabilities: {}", GlCapabilities.detect().describe());
			} catch (RuntimeException | LinkageError e) {
				Barium67.LOGGER.warn("Could not query optional OpenGL capabilities; safe defaults will be used", e);
			}
		}

		if (!config.enabled()) {
			Barium67.LOGGER.info("Barium 67 is disabled in config; vanilla rendering remains active");
		} else if (!capabilities.openGl()) {
			Barium67.LOGGER.warn(
					"Barium 67 requires the OpenGL backend, but Minecraft is using '{}'. "
							+ "Custom rendering is disabled and vanilla rendering remains active. "
							+ "Set Video Settings > Graphics API to OpenGL to use Barium 67.",
					capabilities.backendName());
		} else {
			Barium67.LOGGER.info("OpenGL backend confirmed; Barium 67 OpenGL path is available");
		}
	}

	public void onFrameStart() {
		if (state != State.RUNNING || !config.enabled() || !config.frameInstrumentation()) {
			return;
		}
		frameStartNanos = System.nanoTime();
	}

	public void onFrameEnd() {
		if (state != State.RUNNING || !config.enabled() || !config.frameInstrumentation()) {
			return;
		}

		long now = System.nanoTime();
		if (frameStartNanos != 0L) {
			frameTracker.addFrame(now - frameStartNanos);
			totalFrames++;
			frameStartNanos = 0L;
		}

		maybeReport(now);
	}

	/**
	 * Called at the head of {@code LevelRenderer.render(...)} with the camera state that
	 * vanilla extracted for this frame.
	 */
	public void onWorldRenderStart(CameraRenderState cameraState) {
		if (state != State.RUNNING || !config.enabled() || !config.frameInstrumentation()) {
			return;
		}

		worldRenderStartNanos = System.nanoTime();

		if (cameraState != null && cameraState.initialized && cameraState.pos != null) {
			cameraValid = true;
			cameraX = cameraState.pos.x;
			cameraY = cameraState.pos.y;
			cameraZ = cameraState.pos.z;
			cameraPitch = cameraState.xRot;
			cameraYaw = cameraState.yRot;
		} else {
			cameraValid = false;
		}
	}

	/**
	 * Called at the return of {@code LevelRenderer.render(...)}.
	 */
	public void onWorldRenderEnd() {
		if (state != State.RUNNING || !config.enabled() || !config.frameInstrumentation()) {
			return;
		}

		long now = System.nanoTime();
		if (worldRenderStartNanos != 0L) {
			worldRenderTracker.addFrame(now - worldRenderStartNanos);
			worldRenderStartNanos = 0L;
			totalWorldFrames++;
			intervalWorldFrames++;
		}

		Minecraft client = Minecraft.getInstance();
		if (client != null) {
			lastVisibleSections = client.levelRenderer.visibleSections().size();
		}
	}

	public void shutdown() {
		if (state == State.SHUTDOWN) {
			return;
		}

		if (state == State.RUNNING) {
			report("final");
		}

		writeBenchmarkReport();
		state = State.SHUTDOWN;
		Barium67.LOGGER.info("Barium 67 engine stopped (frames={}, worldFrames={})", totalFrames, totalWorldFrames);
		instance = null;
	}

	private void maybeReport(long now) {
		if (now - lastReportNanos >= reportIntervalNanos) {
			report("interval");
			lastReportNanos = now;
		}
	}

	private void report(String label) {
		FrameStats frames = frameTracker.snapshot();
		if (frames.isEmpty()) {
			return;
		}

		FrameStats world = worldRenderTracker.snapshot();
		String camera = cameraValid
				? String.format(Locale.ROOT, "%.2f,%.2f,%.2f", cameraX, cameraY, cameraZ)
				: "n/a";
		String rotation = cameraValid
				? String.format(Locale.ROOT, "%.1f,%.1f", cameraPitch, cameraYaw)
				: "n/a";
		TerrainStatsProvider stats = terrainStatsProvider;
		String terrain = stats == null
				? ""
				: String.format(Locale.ROOT, " mesh_avg_ms=%.3f upload_avg_ms=%.3f uploads=%d live_gpu_kb=%.1f",
						stats.averageMeshMillis(), stats.averageUploadMillis(), stats.uploads(), stats.liveGpuBytes() / 1024.0);

		Barium67.LOGGER.info(String.format(Locale.ROOT,
				"FRAME_STATS[%s] backend=%s frames=%d avg_fps=%.2f low_1pct_fps=%.2f avg_ms=%.3f p99_ms=%.3f max_ms=%.3f "
						+ "world_render_avg_ms=%.3f world_frames=%d visible_sections=%d camera=[%s] rot=[%s]%s",
				label,
				capabilities.backendName(),
				frames.frameCount(),
				frames.averageFps(),
				frames.onePercentLowFps(),
				frames.averageMillis(),
				frames.p99Millis(),
				frames.maxMillis(),
				world.isEmpty() ? 0.0 : world.averageMillis(),
				intervalWorldFrames,
				lastVisibleSections,
				camera,
				rotation,
				terrain));

		intervalWorldFrames = 0;
	}

	private void writeBenchmarkReport() {
		if (!config.writeBenchmarkReport()) {
			return;
		}
		FrameStats frames = frameTracker.snapshot();
		if (frames.isEmpty()) {
			return;
		}
		try {
			TerrainStatsProvider stats = terrainStatsProvider;
			Runtime runtime = Runtime.getRuntime();
			long heapUsed = runtime.totalMemory() - runtime.freeMemory();
			long gcCount = 0;
			long gcTime = 0;
			List<GarbageCollectorMXBean> gcBeans = ManagementFactory.getGarbageCollectorMXBeans();
			for (GarbageCollectorMXBean bean : gcBeans) {
				gcCount += Math.max(0, bean.getCollectionCount());
				gcTime += Math.max(0, bean.getCollectionTime());
			}
			long uptimeSeconds = Math.max(0, (System.nanoTime() - startNanos) / 1_000_000_000L);
			BenchmarkReport report = new BenchmarkReport(
					FabricLoader.getInstance().getModContainer(Barium67.MOD_ID)
							.map(container -> container.getMetadata().getVersion().getFriendlyString())
							.orElse("unknown"),
					capabilities.backendName(),
					capabilities.deviceName(),
					uptimeSeconds,
					frames,
					worldRenderTracker.snapshot(),
					stats == null ? 0 : stats.meshBuilds(),
					stats == null ? 0.0 : stats.averageMeshMillis(),
					stats == null ? 0 : stats.uploads(),
					stats == null ? 0 : stats.uploadedBytes(),
					stats == null ? 0 : stats.liveGpuBytes(),
					heapUsed,
					runtime.maxMemory(),
					gcCount,
					gcTime);

			Path directory = FabricLoader.getInstance().getGameDir().resolve("benchmark-results");
			String fileName = "barium67-" + Instant.now().toString().replace(':', '-') + ".csv";
			Path file = directory.resolve(fileName);
			BenchmarkReportWriter.writeCsv(file, report);
			Barium67.LOGGER.info("Barium 67 benchmark report written to {}", file);
		} catch (IOException | RuntimeException e) {
			Barium67.LOGGER.warn("Could not write Barium 67 benchmark report", e);
		}
	}
}
