package com.example.device

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File

data class VoiceMessagePayload(
    val durationSec: Int,
    val filePath: String
)

/**
 * Schema-compatible codec for storing and parsing offline voice messages
 * inside ChatMessageEntity.content without requiring a destructive Room migration.
 */
object VoiceMessageCodec {
    private const val PREFIX = "UCHQUR_VOICE_V1::"

    fun encode(durationSec: Int, filePath: String): String {
        val safeDuration = durationSec.coerceIn(1, 3600)
        return "$PREFIX$safeDuration::$filePath"
    }

    fun parse(content: String): VoiceMessagePayload? {
        if (!content.startsWith(PREFIX)) return null
        val rest = content.removePrefix(PREFIX)
        val sepIndex = rest.indexOf("::")
        if (sepIndex <= 0) return null
        val duration = rest.substring(0, sepIndex).toIntOrNull()?.coerceIn(1, 3600) ?: 1
        val path = rest.substring(sepIndex + 2).trim()
        if (path.isEmpty()) return null
        return VoiceMessagePayload(durationSec = duration, filePath = path)
    }

    fun isVoiceMessage(content: String): Boolean = content.startsWith(PREFIX)

    fun formatDuration(seconds: Int): String {
        val clamped = seconds.coerceAtLeast(0)
        val mins = clamped / 60
        val secs = clamped % 60
        return "%d:%02d".format(mins, secs)
    }
}

/**
 * 100% offline Android voice recorder writing compact AAC/M4A clips
 * locally into app filesDir/voice for instant LAN chat broadcast.
 */
class VoiceMessageRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startTimeMs: Long = 0L

    fun startRecording(): Result<File> = runCatching {
        stopAndDiscard()
        val voiceDir = File(context.filesDir, "voice").apply { mkdirs() }
        val outFile = File(voiceDir, "voice_${System.currentTimeMillis()}.m4a")

        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(16_000)
            setAudioEncodingBitRate(32_000)
            setOutputFile(outFile.absolutePath)
            prepare()
            start()
        }
        recorder = mr
        currentFile = outFile
        startTimeMs = System.currentTimeMillis()
        outFile
    }

    fun getNormalizedAmplitude(): Float {
        val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        return (amp / 18_000f).coerceIn(0.08f, 1f)
    }

    fun elapsedSeconds(): Int {
        if (startTimeMs <= 0L) return 0
        return (((System.currentTimeMillis() - startTimeMs) / 1000L).toInt()).coerceAtLeast(0)
    }

    fun stopAndSave(): Result<Pair<File, Int>> = runCatching {
        val file = currentFile ?: error("ئۈن ئېلىش ھۆججىتى تېپىلمىدى")
        val duration = elapsedSeconds().coerceAtLeast(1)
        val mr = recorder
        recorder = null
        currentFile = null
        startTimeMs = 0L

        runCatching {
            mr?.stop()
        }
        runCatching {
            mr?.release()
        }
        check(file.exists() && file.length() > 100L) {
            "ئاۋاز بەك قىسقا بولۇپ قالدى، يەنە سىناپ بېقىڭ."
        }
        file to duration
    }

    fun stopAndDiscard() {
        val mr = recorder
        val file = currentFile
        recorder = null
        currentFile = null
        startTimeMs = 0L
        runCatching { mr?.stop() }
        runCatching { mr?.release() }
        runCatching { if (file != null && file.exists()) file.delete() }
    }
}

/**
 * Lightweight local MediaPlayer manager ensuring only one voice message plays at a time.
 */
class VoiceMessagePlayer {
    private var mediaPlayer: MediaPlayer? = null
    private var activePath: String? = null

    fun togglePlay(
        filePath: String,
        onStateChanged: (playingPath: String?) -> Unit,
        onError: (String) -> Unit
    ) {
        if (activePath == filePath && mediaPlayer?.isPlaying == true) {
            stop()
            onStateChanged(null)
            return
        }
        stop()
        val file = File(filePath)
        if (!file.exists()) {
            onError("ئاۋازلىق ھۆججەت تېپىلمىدى")
            onStateChanged(null)
            return
        }
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stop()
                    onStateChanged(null)
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    onStateChanged(null)
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            activePath = filePath
            onStateChanged(filePath)
        }.onFailure {
            stop()
            onStateChanged(null)
            onError("ئاۋازنى قويغىلى بولمىدى")
        }
    }

    fun stop() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        activePath = null
    }
}
