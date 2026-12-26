package com.barium67;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common entrypoint. Barium 67 is a client-only rendering engine; this entrypoint only
 * establishes the shared logger and mod metadata.
 */
public final class Barium67 implements ModInitializer {
	public static final String MOD_ID = "barium67";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("Barium 67 common entrypoint initialized");
	}
}
