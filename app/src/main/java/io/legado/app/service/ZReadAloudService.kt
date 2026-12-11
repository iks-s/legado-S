package io.legado.app.service

import android.app.PendingIntent
import android.content.Intent
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.common.Player
import androidx.lifecycle.lifecycleScope
import io.legado.app.help.readaloud.plugin.ZReadAloudEngine
import io.legado.app.help.readaloud.plugin.ZReadAloudPluginRegistry
import io.legado.app.utils.servicePendingIntent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.security.MessageDigest
import org.json.JSONObject

/**
 * Z·阅读独立朗读服务。
 *
 * 章节切分、通知、媒体会话和 AudioFocus 沿用 Android 朗读宿主；音频合成、Z cache、插件
 * 查找和输出文件全部由本服务管理，不进入 HttpReadAloudService 的 HTTP TTS 状态机。
 */
class ZReadAloudService : BaseReadAloudService() {
    override val useSpeechPlaybackQueue: Boolean = true
    override val currentSpeechRate: Float get() = 1f

    private val engine = ZReadAloudEngine()
    private val player by lazy { ExoPlayer.Builder(this).build() }
    private var synthesisJob: Job? = null
    private var playbackGeneration = 0L
    private val zAudioCacheDir by lazy { File(filesDir, "read_aloud/z_audio").apply { mkdirs() } }

    override fun onCreate() {
        super.onCreate()
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && !pause) {
                    upTtsProgress((readerReadAloudChapter?.pageStart(pageIndex) ?: 0) + contentList.getOrNull(nowSpeak).orEmpty().length)
                    advanceSpeechUnit()
                }
            }
        })
    }

    override fun play() {
        if (!requestFocus()) return
        playbackGeneration++
        synthesisJob?.cancel()
        player.stop()
        if (contentList.isEmpty()) {
            preparePlayback()
            return
        }
        super.play()
        val generation = playbackGeneration
        val index = nowSpeak.coerceIn(contentList.indices)
        val text = contentList[index]
        writeScriptContext(text)
        val route = io.legado.app.model.ReadAloud.coordinatorDefaultSpeakerId
        val voice = ZReadAloudPluginRegistry.voice(
            io.legado.app.model.ReadAloud.coordinatorDefaultEngineId,
            route,
        ) ?: ZReadAloudPluginRegistry.voices().firstOrNull {
            it.pluginId == io.legado.app.model.ReadAloud.coordinatorDefaultEngineId && it.enabled
        }
        if (voice == null) {
            requestStop()
            stopSelf()
            return
        }
        synthesisJob = lifecycleScope.launch(Dispatchers.IO) {
            val key = cacheKey(voice.pluginId, voice.voice, text)
            val format = runCatching {
                org.json.JSONObject(voice.dataJson).optString("audioFormat", "mp3").lowercase()
            }.getOrDefault("mp3").ifBlank { "mp3" }
            val file = File(zAudioCacheDir, "$key.${voice.dataJson.hashCode().toUInt().toString(16)}.$format")
            val synthesized = runCatching {
                if (!file.exists() || file.length() <= 0L) {
                    file.delete()
                    engine.synthesize(voice, text, file)
                } else true
            }.onFailure { error ->
                android.util.Log.e("ZReadAloudService", "Z 插件合成失败", error)
                file.delete()
            }.getOrDefault(false)
            if (!synthesized) return@launch
            launch(Dispatchers.Main) {
                if (generation != playbackGeneration || pause || !BaseReadAloudService.isAlive || !file.exists() || file.length() <= 0L) return@launch
                player.setMediaItem(MediaItem.fromUri(file.toUri()))
                player.prepare()
                player.play()
            }
        }
    }

    override fun playStop() {
        playbackGeneration++
        synthesisJob?.cancel()
        player.stop()
        player.clearMediaItems()
    }

    override fun pauseReadAloud(abandonFocus: Boolean) {
        super.pauseReadAloud(abandonFocus)
        player.pause()
    }

    override fun resumeReadAloud() {
        super.resumeReadAloud()
        if (player.mediaItemCount > 0) player.play() else play()
    }

    override fun onDestroy() {
        playStop()
        player.release()
        super.onDestroy()
    }

    override fun upSpeechRate(reset: Boolean) {
        player.setPlaybackSpeed(if (reset) 1f else 1f)
    }

    override fun aloudServicePendingIntent(actionStr: String): PendingIntent? =
        servicePendingIntent<ZReadAloudService>(actionStr)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int =
        super.onStartCommand(intent, flags, startId)

    private fun writeScriptContext(text: String) {
        val book = bookSession.book ?: return
        val context = JSONObject()
            .put("bookName", book.name)
            .put("chapterTitle", readerReadAloudChapter?.title.orEmpty())
            .put("chapterIndex", readerReadAloudChapter?.chapterIndex ?: bookSession.chapterIndex)
            .put("paragraphIndex", nowSpeak)
            .put("texts", contentList.joinToString("\n"))
            .put("text", text)
        val file = File(filesDir, "read_aloud/z_script_files/Download/chajian/mingwuyan/data.json")
        file.parentFile?.mkdirs()
        file.writeText(context.toString())
    }

    private fun cacheKey(pluginId: String, voice: String, text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$pluginId\u0000$voice\u0000$text".toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
