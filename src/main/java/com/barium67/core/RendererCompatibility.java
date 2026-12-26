package com.barium67.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Detects other renderer mods that may be installed alongside Barium 67.
 *
 * <p>Barium 67 never declares a loader conflict with these mods. When another renderer
 * is present, Barium 67 runs in companion mode: the other renderer keeps terrain
 * rendering, and Barium 67 turns off its overlay, mesh workers, and GPU buffers so it
 * adds no rendering cost. Light frame statistics and benchmark reports stay active.</p>
 */
public final class RendererCompatibility {
	public static final List<String> KNOWN_RENDERER_MODS = List.of(
			"sodium",
			"embeddium",
			"rubidium",
			"iris",
			"oculus",
			"optifine",
			"optifabric"
	);

	private RendererCompatibility() {
	}

	public static List<String> detect(Predicate<String> isModLoaded) {
		List<String> found = new ArrayList<>();
		if (isModLoaded == null) {
			return found;
		}
		for (String modId : KNOWN_RENDERER_MODS) {
			boolean loaded;
			try {
				loaded = isModLoaded.test(modId);
			} catch (RuntimeException e) {
				loaded = false;
			}
			if (loaded) {
				found.add(modId);
			}
		}
		return List.copyOf(found);
	}

	public static boolean hasOtherRenderer(Predicate<String> isModLoaded) {
		return !detect(isModLoaded).isEmpty();
	}

	public static String describeCoexistence(List<String> otherRenderers) {
		if (otherRenderers == null || otherRenderers.isEmpty()) {
			return "no other renderer mod detected";
		}
		return "companion mode with " + String.join(", ", otherRenderers)
				+ "; the other renderer keeps terrain rendering and Barium 67 keeps its overlay and mesh workers off to protect frame rate";
	}
}
