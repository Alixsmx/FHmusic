package com.music.bitchord

/**
 * What the app's one image loader is built with. The TV app sets these for the
 * box it runs on before the loader is made; the phone keeps them, except that a
 * low-memory phone gets a smaller share (see [BitChordApplication.newImageLoader]).
 */
object ImageTuning {
    @Volatile var memoryPercent: Double? = null
    @Volatile var diskBytes: Long = 100L * 1024 * 1024
    @Volatile var crossfadeMs: Int = 200
}
