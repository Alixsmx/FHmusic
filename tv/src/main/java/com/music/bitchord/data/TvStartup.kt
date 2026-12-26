package com.music.bitchord.data

import android.content.Context
import androidx.startup.Initializer
import com.music.bitchord.ImageTuning
import com.music.bitchord.data.settings.TvPerf
import com.music.bitchord.data.settings.TvPrefs
import com.music.bitchord.data.settings.TvSettings
import com.music.bitchord.ui.player.CanvasPlaybackLimits
import com.music.bitchord.ui.tv.DeviceType

/**
 * Runs once at process start, before any activity or the playback service, so
 * the TV-only hooks into the shared code are in place whichever of them gets
 * there first. Registered in the TV manifest.
 */
class TvStartup : Initializer<Unit> {
    override fun create(context: Context) {
        TvSettings.init(context)
        TvPrefs.init(context)
        TvPerf.init(context)
        ImageTuning.memoryPercent = TvPerf.coverMemory / 100.0
        ImageTuning.crossfadeMs = if (TvPerf.tier == TvPerf.Tier.LITE) 0 else 140
        ImageTuning.diskBytes = 200L * 1024 * 1024
        TvUsbMusic.install()
        // A looping canvas clip at 24 fps is plenty behind the player and spares the TV GPU.
        if (DeviceType.isTv(context)) CanvasPlaybackLimits.maxFrameRate = TvPerf.canvasFrames
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()
}
