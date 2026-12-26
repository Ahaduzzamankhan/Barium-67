package com.barium67.core;

import com.barium67.Barium67;
import com.barium67.benchmark.TerrainStatsProvider;
import com.barium67.gpu.GlTerrainRenderer;
import com.barium67.gpu.GpuUploadQueue;
import com.barium67.gpu.TerrainRenderParams;
import com.barium67.mesh.MeshBuildResult;
import com.barium67.mesh.MeshScheduler;
import com.barium67.shader.ShaderManager;
import com.barium67.world.MinecraftSectionExtractor;
import com.barium67.world.SectionKey;
import com.barium67.world.SectionSnapshot;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelTerrainRenderContext;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Connects Minecraft's render-thread state to the Barium 67 engine modules.
 *
 * <p>v0.1.0 experimental mode: extracts nearby full-cube sections, meshes them on
 * worker threads, uploads to OpenGL buffers, and draws them as an opt-in custom terrain
 * overlay after the vanilla render pass. Vanilla rendering stays enabled, so this is a
 * real end-to-end preview of the custom pipeline and a safe fallback, not a replacement
 * of vanilla terrain yet. The mode is off by default.</p>
 *
 * <p>Extraction, queue polling, uploads and OpenGL calls happen only on the render
 * thread. Worker threads only see immutable snapshots.</p>
 */
public final class TerrainIntegration implements TerrainStatsProvider, IdentifiableResourceReloadListener, ResourceManagerReloadListener {
	private static final Identifier RELOAD_ID = Identifier.fromNamespaceAndPath(Barium67.MOD_ID, "terrain");
	private static final long REFRESH_TICKS = 600L;
	private static final long UPLOAD_BUDGET_NANOS = 2_000_000L;
	private static final int MAX_UPLOADS_PER_FRAME = 8;
	private static final int MAX_RESULTS_PER_TICK = 16;

	private static volatile TerrainIntegration activeInstance;

	private final BariumEngine engine;
	private final Matrix4f viewProjection = new Matrix4f();
	private final float[] viewProjectionArray = new float[16];
	private final Map<SectionKey, Long> lastExtractedTick = new HashMap<>();

	private MeshScheduler scheduler;
	private GpuUploadQueue uploadQueue;
	private ShaderManager shaders;
	private GlTerrainRenderer renderer;
	private MinecraftSectionExtractor extractor;
	private ClientLevel lastLevel;
	private SectionKey candidateCenter;
	private List<SectionKey> candidates = List.of();
	private Set<SectionKey> candidateSet = Set.of();
	private long tickCounter;
	private boolean active;
	private boolean renderError;

	public TerrainIntegration(BariumEngine engine) {
		this.engine = engine;
	}

	public void onClientStarted(Minecraft client) {
		engine.setTerrainStatsProvider(this);
		List<String> otherRenderers = RendererCompatibility.detect(FabricLoader.getInstance()::isModLoaded);
		if (!otherRenderers.isEmpty()) {
			Barium67.LOGGER.info("Barium 67 renderer compatibility: {}",
					RendererCompatibility.describeCoexistence(otherRenderers));
			Barium67.LOGGER.info(
					"Barium 67 companion mode: terrain overlay, mesh workers, and GPU buffers stay off; "
							+ "{} handles terrain rendering. Frame stats and benchmark reports stay active.",
					String.join(", ", otherRenderers));
			if (engine.config().experimentalTerrainRenderer()) {
				Barium67.LOGGER.warn(
						"experimentalTerrainRenderer=true is ignored because {} is installed. "
								+ "Barium 67 renders no terrain in companion mode. Remove other renderer mods "
								+ "to test the Barium overlay.",
						String.join(", ", otherRenderers));
			}
			return;
		}
		BariumConfig config = engine.config();
		if (!config.experimentalTerrainRenderer()) {
			Barium67.LOGGER.info("Experimental custom terrain renderer is disabled (vanilla rendering stays active)");
			return;
		}
		if (!engine.customRenderingAllowed()) {
			Barium67.LOGGER.warn("Experimental custom terrain renderer needs the OpenGL backend and an enabled engine; "
					+ "it is disabled and vanilla rendering stays active");
			return;
		}

		int workers = Math.max(1, Math.min(2, Runtime.getRuntime().availableProcessors() / 2));
		this.shaders = new ShaderManager();
		this.extractor = new MinecraftSectionExtractor();
		this.scheduler = new MeshScheduler(workers, 512, 1024);
		this.uploadQueue = new GpuUploadQueue(256);
		this.renderer = new GlTerrainRenderer(shaders);
		this.active = true;
		activeInstance = this;
		Barium67.LOGGER.info(
				"Experimental custom terrain overlay active: {} mesh workers, radius={} chunks, budget={} sections/tick. "
						+ "Vanilla terrain stays visible; Barium meshes are drawn as an overlay.",
				workers, config.extractionRadius(), config.extractionBudgetSections());
	}

	public void onClientTick(Minecraft client) {
		if (!active || client == null) {
			return;
		}
		tickCounter++;
		ClientLevel level = client.level;
		if (level == null || client.player == null) {
			if (lastLevel != null) {
				lastLevel = null;
				clearWorldData();
			}
			return;
		}
		if (level != lastLevel) {
			lastLevel = level;
			clearWorldData();
		}

		Camera camera = client.gameRenderer.mainCamera();
		if (camera == null || !camera.isInitialized()) {
			return;
		}
		Vec3 pos = camera.position();
		SectionKey cameraSection = SectionKey.fromBlock((int) Math.floor(pos.x), (int) Math.floor(pos.y), (int) Math.floor(pos.z));

		if (!cameraSection.equals(candidateCenter)) {
			candidateCenter = cameraSection;
			rebuildCandidates(cameraSection, pos);
		}

		if ((tickCounter % 20L) == 0L) {
			pruneOutsideCandidates();
		}

		extractBudget(level, pos);
		pollMeshResults();
	}

	private void rebuildCandidates(SectionKey center, Vec3 cameraPos) {
		int radius = engine.config().extractionRadius();
		List<SectionKey> keys = new ArrayList<>();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				for (int dy = -1; dy <= 1; dy++) {
					keys.add(new SectionKey(center.x() + dx, center.y() + dy, center.z() + dz));
				}
			}
		}
		keys.sort(Comparator.comparingDouble(key -> key.distanceSquared(cameraPos.x, cameraPos.y, cameraPos.z)));
		candidates = keys;
		candidateSet = new HashSet<>(keys);
	}

	/**
	 * Called from the LevelChunk mixin on the render thread when a client block changes.
	 */
	public static void onBlockChanged(LevelChunk chunk, BlockPos pos) {
		TerrainIntegration integration = activeInstance;
		if (integration != null) {
			integration.markDirty(chunk, pos);
		}
	}

	private void markDirty(LevelChunk chunk, BlockPos pos) {
		if (!active || lastLevel == null || chunk == null || pos == null || chunk.getLevel() != lastLevel) {
			return;
		}
		int sectionIndex = chunk.getSectionIndex(pos.getY());
		if (sectionIndex < 0 || sectionIndex >= chunk.getSections().length) {
			return;
		}
		int sectionY = chunk.getSectionYFromSectionIndex(sectionIndex);
		ChunkPos chunkPos = chunk.getPos();
		int chunkX = chunkPos.x();
		int chunkZ = chunkPos.z();
		markDirtyIfCandidate(new SectionKey(chunkX, sectionY, chunkZ));

		int localX = pos.getX() & 15;
		int localY = pos.getY() & 15;
		int localZ = pos.getZ() & 15;
		if (localX == 0) {
			markDirtyIfCandidate(new SectionKey(chunkX - 1, sectionY, chunkZ));
		}
		if (localX == 15) {
			markDirtyIfCandidate(new SectionKey(chunkX + 1, sectionY, chunkZ));
		}
		if (localZ == 0) {
			markDirtyIfCandidate(new SectionKey(chunkX, sectionY, chunkZ - 1));
		}
		if (localZ == 15) {
			markDirtyIfCandidate(new SectionKey(chunkX, sectionY, chunkZ + 1));
		}
		if (localY == 0) {
			markDirtyIfCandidate(new SectionKey(chunkX, sectionY - 1, chunkZ));
		}
		if (localY == 15) {
			markDirtyIfCandidate(new SectionKey(chunkX, sectionY + 1, chunkZ));
		}
	}

	private void markDirtyIfCandidate(SectionKey key) {
		if (candidateSet.contains(key)) {
			lastExtractedTick.remove(key);
		}
	}

	private void pruneOutsideCandidates() {
		if (lastExtractedTick.isEmpty()) {
			return;
		}
		Iterator<Map.Entry<SectionKey, Long>> iterator = lastExtractedTick.entrySet().iterator();
		while (iterator.hasNext()) {
			SectionKey key = iterator.next().getKey();
			if (!candidates.contains(key)) {
				iterator.remove();
				if (scheduler != null) {
					scheduler.forget(key);
				}
				if (uploadQueue != null) {
					uploadQueue.forget(key);
				}
				if (renderer != null && RenderSystem.isOnRenderThread()) {
					renderer.remove(key);
				}
			}
		}
	}

	private void extractBudget(ClientLevel level, Vec3 cameraPos) {
		int budget = engine.config().extractionBudgetSections();
		int extracted = 0;

		for (SectionKey key : candidates) {
			if (extracted >= budget) {
				break;
			}
			Long last = lastExtractedTick.get(key);
			if (last != null && (tickCounter - last) < REFRESH_TICKS) {
				continue;
			}
			SectionSnapshot snapshot = extractor.extract(level, key);
			if (snapshot == null) {
				continue;
			}
			long generation = scheduler.submit(snapshot, cameraPos.x, cameraPos.y, cameraPos.z);
			if (generation > 0) {
				lastExtractedTick.put(key, tickCounter);
				extracted++;
			}
		}
	}

	private void pollMeshResults() {
		for (int i = 0; i < MAX_RESULTS_PER_TICK; i++) {
			MeshBuildResult result = scheduler.pollResult();
			if (result == null) {
				break;
			}
			uploadQueue.offer(result);
		}
	}

	/**
	 * Fabric drawing event: runs on the render thread after the vanilla main pass is
	 * closed. The custom overlay draws with raw OpenGL only when the backend is OpenGL
	 * and the engine is enabled.
	 */
	public void afterRenderPass(LevelTerrainRenderContext context) {
		if (!active || renderError || !engine.customRenderingAllowed()) {
			return;
		}
		CameraRenderState camera = context.levelState().cameraRenderState;
		if (camera == null || !camera.initialized || camera.pos == null
				|| camera.projectionMatrix == null || camera.viewRotationMatrix == null) {
			return;
		}

		try {
			pollMeshResults();
			uploadQueue.drain(renderer, UPLOAD_BUDGET_NANOS, MAX_UPLOADS_PER_FRAME);

			viewProjection.set(camera.projectionMatrix).mul(camera.viewRotationMatrix);
			viewProjection.get(viewProjectionArray);
			float fogStart = Math.max(16.0f, camera.depthFar * 0.60f);
			float fogEnd = Math.max(fogStart + 32.0f, camera.depthFar);
			TerrainRenderParams params = new TerrainRenderParams(
					viewProjectionArray,
					camera.pos.x, camera.pos.y, camera.pos.z,
					0.72f, 0.82f, 0.96f,
					fogStart, fogEnd);
			renderer.draw(params);
		} catch (RuntimeException | LinkageError e) {
			renderError = true;
			active = false;
			activeInstance = null;
			Barium67.LOGGER.error("Experimental Barium terrain overlay failed; it is now disabled and vanilla rendering stays active", e);
		}
	}

	private void clearWorldData() {
		lastExtractedTick.clear();
		candidates = List.of();
		candidateSet = Set.of();
		candidateCenter = null;
		if (scheduler != null) {
			scheduler.close();
		}
		if (uploadQueue != null) {
			uploadQueue.clear();
		}
		if (renderer != null) {
			if (RenderSystem.isOnRenderThread()) {
				renderer.close();
			} else {
				Barium67.LOGGER.warn("Skipped GPU cleanup off the render thread");
			}
		}
		if (active && shaders != null) {
			int workers = Math.max(1, Math.min(2, Runtime.getRuntime().availableProcessors() / 2));
			scheduler = new MeshScheduler(workers, 512, 1024);
			uploadQueue = new GpuUploadQueue(256);
			renderer = new GlTerrainRenderer(shaders);
		} else {
			scheduler = null;
			uploadQueue = null;
			renderer = null;
		}
	}

	public void shutdown() {
		active = false;
		if (activeInstance == this) {
			activeInstance = null;
		}
		if (scheduler != null) {
			scheduler.close();
			scheduler = null;
		}
		if (uploadQueue != null) {
			uploadQueue.clear();
			uploadQueue = null;
		}
		if (renderer != null) {
			if (RenderSystem.isOnRenderThread()) {
				renderer.close();
			}
			renderer = null;
		}
		if (shaders != null) {
			if (RenderSystem.isOnRenderThread()) {
				shaders.close();
			}
			shaders = null;
		}
		if (extractor != null) {
			extractor.clearCache();
			extractor = null;
		}
		lastExtractedTick.clear();
		candidates = List.of();
		candidateSet = Set.of();
		candidateCenter = null;
		lastLevel = null;
	}

	@Override
	public Identifier getFabricId() {
		return RELOAD_ID;
	}

	@Override
	public void onResourceManagerReload(ResourceManager resourceManager) {
		// Resource reload callbacks may run off the render thread; only set a flag.
		ShaderManager current = shaders;
		if (current != null) {
			current.requestReload();
		}
	}

	@Override
	public long meshBuilds() {
		MeshScheduler current = scheduler;
		return current == null ? 0 : current.completedBuildCount();
	}

	@Override
	public double averageMeshMillis() {
		MeshScheduler current = scheduler;
		return current == null ? 0.0 : current.averageBuildMillis();
	}

	@Override
	public double averageUploadMillis() {
		GpuUploadQueue current = uploadQueue;
		return current == null ? 0.0 : current.averageUploadMillis();
	}

	@Override
	public long uploads() {
		GpuUploadQueue current = uploadQueue;
		return current == null ? 0 : current.uploadedCount();
	}

	@Override
	public long uploadedBytes() {
		GpuUploadQueue current = uploadQueue;
		return current == null ? 0 : current.uploadedBytes();
	}

	@Override
	public long liveGpuBytes() {
		GlTerrainRenderer current = renderer;
		return current == null ? 0 : current.liveGpuBytes();
	}
}
