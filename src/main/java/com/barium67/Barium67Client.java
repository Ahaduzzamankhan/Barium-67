package com.barium67;

import com.barium67.core.BariumConfig;
import com.barium67.core.BariumEngine;
import com.barium67.core.TerrainIntegration;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.packs.PackType;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Client entrypoint. Creates the engine and terrain integration before the client
 * starts, then hands lifecycle and rendering notifications to them. No Minecraft
 * renderer objects are touched here.
 */
public final class Barium67Client implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		Path configPath = FabricLoader.getInstance().getConfigDir().resolve(BariumConfig.FILE_NAME);
		BariumConfig config;

		try {
			config = BariumConfig.loadOrCreate(configPath);
		} catch (IOException e) {
			Barium67.LOGGER.warn("Could not read {}; using default configuration", configPath, e);
			config = BariumConfig.defaults();
		}

		BariumEngine engine = BariumEngine.create(config);
		TerrainIntegration terrain = new TerrainIntegration(engine);
		Barium67.LOGGER.info("Barium 67 client entrypoint initialized (config: {})", configPath);

		ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
			engine.onClientStarted();
			terrain.onClientStarted(client);
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			terrain.shutdown();
			engine.shutdown();
		});
		ClientTickEvents.END_CLIENT_TICK.register(terrain::onClientTick);
		LevelRenderEvents.AFTER_RENDER_PASS.register(terrain::afterRenderPass);
		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(terrain);
	}
}
