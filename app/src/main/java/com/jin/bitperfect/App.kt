package com.jin.bitperfect

import android.app.Application
import ussbapkit.module.ArtworkCacheShared
import ussbapkit.module.registerPlayerBridge

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        // SkipFoundation requires the app context at launch (UserDefaults etc.)
        skip.foundation.ProcessInfo.Companion.launch(this)
        AppLogger.logDir = filesDir.absolutePath
        // Register the transpiled UI bridge before any activity composes
        // RootView, and wire the artwork cache adapter.
        registerPlayerBridge(USSBAPPlayerBridge.get(this))
        ArtworkCacheShared = USSBAPArtworkCache(this)
        StreamingDspRuntime.load(this)
        // QNN HTP loads its DSP skeleton from ADSP_LIBRARY_PATH. Set this before
        // any ONNX Runtime/QNN library is loaded by the playback service.
        try {
            val nativeDir = applicationInfo.nativeLibraryDir
            android.system.Os.setenv("ADSP_LIBRARY_PATH", nativeDir, true)
            android.system.Os.setenv("LD_LIBRARY_PATH", nativeDir, true)
            AppLogger.i("DAU_BACKEND", "early ADSP_LIBRARY_PATH=$nativeDir")
        } catch (t: Throwable) {
            AppLogger.w("DAU_BACKEND", "early QNN path setup failed", t)
        }
    }
}
