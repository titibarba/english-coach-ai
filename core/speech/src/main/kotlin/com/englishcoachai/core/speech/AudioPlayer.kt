package com.englishcoachai.core.speech

import android.media.MediaPlayer
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Réécoute de sa propre voix. */
@Singleton
class AudioPlayer @Inject constructor() {
    private var player: MediaPlayer? = null

    fun play(file: File, onDone: () -> Unit = {}) {
        stop()
        if (!file.exists()) { onDone(); return }
        player = runCatching {
            MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener { onDone(); stop() }
                prepare(); start()
            }
        }.getOrElse { onDone(); null }
    }

    fun stop() {
        player?.runCatching { if (isPlaying) stop(); release() }
        player = null
    }
}
