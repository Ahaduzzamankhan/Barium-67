package com.barium67.gpu;

import com.barium67.mesh.MeshBuildResult;
import com.barium67.world.SectionKey;

/**
 * Receives validated, current-generation meshes from the upload queue.
 */
public interface MeshUploadSink {
	void upload(SectionKey key, MeshBuildResult result);

	default void remove(SectionKey key) {
	}
}
