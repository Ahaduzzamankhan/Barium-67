package com.barium67.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Detects other renderer mods that may be installed alongside Barium 67.
 *
 * <p>Barium 67 never declares a loader conflict with these mods. Its custom terrain
 * pass runs after the vanilla/main pass, restores OpenGL state, and keeps the other
 * renderer active. When another renderer is present, the custom overlay is treated as
 * an optional extra pass rather than a replacement.</p>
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
		return "coexistence mode with " + String.join(", ", otherRenderers)
				+ "; the other renderer stays active and Barium 67 only adds its optional overlay pass";
	}
}
