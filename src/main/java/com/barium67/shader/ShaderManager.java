package com.barium67.shader;

import com.barium67.Barium67;
import com.barium67.core.BariumCapabilities;
import com.mojang.blaze3d.systems.RenderSystem;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Loads, compiles, links and caches Barium 67 shader programs. Shaders are never
 * compiled per frame. A resource reload only sets a flag; programs are rebuilt lazily on
 * the render thread with the GL context current.
 */
public final class ShaderManager implements AutoCloseable {
	public enum Variant {
		TERRAIN("terrain.vert", "terrain.frag"),
		CUTOUT("terrain.vert", "cutout.frag"),
		TRANSLUCENT("terrain.vert", "translucent.frag"),
		ENTITY("entity.vert", "entity.frag");

		final String vertex;
		final String fragment;

		Variant(String vertex, String fragment) {
			this.vertex = vertex;
			this.fragment = fragment;
		}
	}

	public static final String ROOT = "assets/barium67/shaders/";

	private final Map<Variant, ShaderProgram> programs = new EnumMap<>(Variant.class);
	private final Set<Variant> failed = EnumSet.noneOf(Variant.class);
	private final AtomicBoolean reloadRequested = new AtomicBoolean();
	private final AtomicLong compilations = new AtomicLong();
	private final AtomicLong failures = new AtomicLong();

	public void requestReload() {
		reloadRequested.set(true);
	}

	/**
	 * Applies a pending reload by discarding cached programs. Must run on the render
	 * thread. Call before {@link #get(Variant)} in the frame.
	 */
	public void reloadIfRequested() {
		if (reloadRequested.compareAndSet(true, false)) {
			closePrograms();
			failed.clear();
			Barium67.LOGGER.info("Barium 67 shader cache cleared for resource reload");
		}
	}

	/**
	 * Returns the cached program, compiling it on first use. Returns null when
	 * compilation fails or the OpenGL backend is not active.
	 */
	public ShaderProgram get(Variant variant) {
		ShaderProgram existing = programs.get(variant);
		if (existing != null) {
			return existing;
		}
		if (failed.contains(variant)) {
			return null;
		}
		if (!RenderSystem.isOnRenderThread()) {
			Barium67.LOGGER.warn("Refusing to compile shader {} off the render thread", variant);
			return null;
		}
		if (!BariumCapabilities.isOpenGlBackend(BariumCapabilities.probe().backendName())) {
			return null;
		}

		try {
			String vertexSource = loadResolved(variant.vertex);
			String fragmentSource = loadResolved(variant.fragment);
			ShaderProgram program = ShaderProgram.compile("barium67:" + variant.name().toLowerCase(),
					vertexSource, fragmentSource);
			programs.put(variant, program);
			compilations.incrementAndGet();
			Barium67.LOGGER.info("Compiled Barium 67 shader {}", variant);
			return program;
		} catch (IOException | ShaderCompileException | RuntimeException e) {
			failed.add(variant);
			failures.incrementAndGet();
			Barium67.LOGGER.error("Failed to load shader {}; custom terrain rendering falls back to vanilla", variant, e);
			return null;
		}
	}

	private static String loadResolved(String path) throws IOException {
		return ShaderIncludeResolver.resolve(path, ShaderManager::loadResource);
	}

	private static String loadResource(String path) {
		String resource = ROOT + path;
		ClassLoader loader = ShaderManager.class.getClassLoader();
		try (InputStream stream = loader.getResourceAsStream(resource)) {
			if (stream == null) {
				return null;
			}
			return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			return null;
		}
	}

	public long compilationCount() {
		return compilations.get();
	}

	public long failureCount() {
		return failures.get();
	}

	public boolean isLoaded(Variant variant) {
		return programs.containsKey(variant);
	}

	@Override
	public void close() {
		closePrograms();
		failed.clear();
	}

	private void closePrograms() {
		for (ShaderProgram program : programs.values()) {
			program.close();
		}
		programs.clear();
	}
}
