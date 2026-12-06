package com.feathertech.sparkvision.core.arcore

/**
 * Which camera pipeline drives SpatialActivity passthrough.
 * Phase 1: [CAMERAX]. Phase 2.0 PoC: [ARCORE].
 * Never open both as competing camera owners.
 */
enum class CameraPipelineMode {
    /** Phase 1 CameraX → SurfaceTexture → OES (fallback / verified baseline). */
    CAMERAX,

    /** Phase 2.0 ARCore owns camera; writes into the same OES texture. */
    ARCORE
}
