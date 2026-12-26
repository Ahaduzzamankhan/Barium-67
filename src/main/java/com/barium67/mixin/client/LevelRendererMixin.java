package com.barium67.mixin.client;

import com.barium67.core.BariumEngine;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Captures the extracted camera state and measures world-render duration around
 * {@code LevelRenderer.render}. Vanilla rendering is not changed; this only reads
 * state and records timestamps.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	private static final String RENDER_DESCRIPTOR =
			"render(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;"
					+ "Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Z)V";

	@Shadow
	@Final
	private LevelRenderState levelRenderState;

	@Inject(method = RENDER_DESCRIPTOR, at = @At("HEAD"))
	private void barium67$onWorldRenderStart(GraphicsResourceAllocator resourceAllocator, boolean renderBlockOutline,
			CameraRenderState cameraState, GpuBufferSlice terrainFog, boolean shouldRenderClouds, CallbackInfo ci) {
		BariumEngine engine = BariumEngine.instance();
		if (engine != null) {
			CameraRenderState state = cameraState != null ? cameraState : levelRenderState.cameraRenderState;
			engine.onWorldRenderStart(state);
		}
	}

	@Inject(method = RENDER_DESCRIPTOR, at = @At("RETURN"))
	private void barium67$onWorldRenderEnd(GraphicsResourceAllocator resourceAllocator, boolean renderBlockOutline,
			CameraRenderState cameraState, GpuBufferSlice terrainFog, boolean shouldRenderClouds, CallbackInfo ci) {
		BariumEngine engine = BariumEngine.instance();
		if (engine != null) {
			engine.onWorldRenderEnd();
		}
	}
}
