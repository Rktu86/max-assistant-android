package com.max.assistant.character

/**
 * Adapter bridge for the proprietary Live2D Cubism SDK for Android.
 *
 * When the developer places `Live2DCubismCore.aar` (downloaded from live2d.com
 * under Live2D's license agreement) into `app/libs/`, `isCubismCoreAvailable()`
 * automatically returns true so native `.moc3` rendering activates without
 * changing any UI or ViewModel code.
 */
object CubismSdkBridge {

    private const val CUBISM_CORE_CLASS = "com.live2d.sdk.cubism.core.CubismCore"

    fun isCubismCoreAvailable(): Boolean {
        return try {
            Class.forName(CUBISM_CORE_CLASS)
            true
        } catch (_: ClassNotFoundException) {
            false
        }
    }

    fun engineStatusSummary(): String {
        return if (isCubismCoreAvailable()) {
            "Live2D Cubism Core native SDK detected — ready for full .moc3 mesh rendering."
        } else {
            "OpenGL ES / Compose Layered Animation Engine active. Drop Live2DCubismCore.aar into app/libs/ to enable native .moc3 SDK rendering."
        }
    }
}
