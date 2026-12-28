package com.storyverse.ai.data.video

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.storyverse.ai.data.db.Scene
import com.storyverse.ai.data.voice.WavUtils
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt

class VideoException(message: String) : Exception(message)

data class VideoResult(
    val videoPath: String,
    val srtPath: String,
    val durationMs: Long,
    val frames: Int,
    val placeholderScenes: Int,
    val silentScenes: Int
)

data class TimelineScene(
    val scene: Scene,
    val durationMs: Long,
    val frames: Int,
    val audioFile: File?,
    val imageFile: File?,
    val isPlaceholder: Boolean
)

/**
 * Composes a local MP4 from the project's storyboard, fully offline and free:
 * each scene's image (or a solid-colour title card when it has no image) is shown
 * for the length of its audio (4 seconds when it has no audio), and the scenes'
audio is encoded as one AAC track. A matching SRT file is written from the
dialogues. Uses MediaCodec + MediaMuxer directly (no Media3 dependency).
 */
object VideoComposer {
    const val VIDEO_WIDTH = 1280
    const val VIDEO_HEIGHT = 720
    const val FPS = 24
    private const val AUDIO_RATE = 44100
    private const val DEFAULT_SCENE_MS = 4000L
    private const val MIN_SCENE_MS = 1200L
    private const val VIDEO_BITRATE = 2_500_000
    private const val AUDIO_BITRATE = 96_000
    private const val AUDIO_CHUNK_SAMPLES = 2048
    private const val FRAME_DURATION_NS = 1_000_000_000L / FPS

    private val BACKDROP_COLOR = 0xFF101014.toInt()
    private val PALETTE = intArrayOf(
        Color.rgb(38, 32, 70),
        Color.rgb(22, 48, 66),
        Color.rgb(58, 34, 52),
        Color.rgb(30, 54, 44),
        Color.rgb(64, 48, 24)
    )

    private const val VERTEX_SHADER = "attribute vec4 aPosition;\nattribute vec2 aTexCoord;\nvarying vec2 vTexCoord;\nvoid main() {\n    gl_Position = aPosition;\n    vTexCoord = aTexCoord;\n}"
    private const val FRAGMENT_SHADER = "precision mediump float;\nuniform sampler2D uTexture;\nvarying vec2 vTexCoord;\nvoid main() {\n    gl_FragColor = texture2D(uTexture, vTexCoord);\n}"

    fun sceneDurationMs(scene: Scene): Long {
        val audio = scene.audioPath.takeIf { it.isNotBlank() }
            ?.let { File(it) }
            ?.takeIf { it.exists() && it.length() > 44 }
        val info = audio?.let { WavUtils.info(it) }
        val d = info?.durationMs ?: 0L
        return if (d > 0) d.coerceAtLeast(MIN_SCENE_MS) else DEFAULT_SCENE_MS
    }

    fun sceneFrames(durationMs: Long): Int =
        (durationMs.toDouble() * FPS / 1000.0).roundToInt().coerceAtLeast(1)

    fun sanitizeFileName(name: String): String {
        val sb = StringBuilder()
        for (ch in name.trim()) {
            val safe = when (ch) {
                '\\', '/', ':', '*', '?', '"', '<', '>', '|', '\n', '\r', '\t' -> '_'
                else -> ch
            }
            sb.append(safe)
        }
        var cleaned = sb.toString().trim().trim('.', ' ')
        if (cleaned.isEmpty()) cleaned = "video"
        return cleaned.take(80)
    }

    fun buildTimeline(scenes: List<Scene>): List<TimelineScene> {
        return scenes.sortedBy { it.orderIndex }.map { scene ->
            val audioFile = scene.audioPath.takeIf { it.isNotBlank() }
                ?.let { File(it) }
                ?.takeIf { it.exists() && it.length() > 44 }
            val imageFile = scene.imagePath.takeIf { it.isNotBlank() }
                ?.let { File(it) }
                ?.takeIf { it.exists() && it.length() > 0 }
            var duration = DEFAULT_SCENE_MS
            var usableAudio: File? = null
            if (audioFile != null) {
                val info = WavUtils.info(audioFile)
                val d = info?.durationMs ?: 0L
                if (d > 0) {
                    duration = d.coerceAtLeast(MIN_SCENE_MS)
                    usableAudio = audioFile
                }
            }
            val frames = sceneFrames(duration)
            TimelineScene(
                scene = scene,
                durationMs = duration,
                frames = frames,
                audioFile = usableAudio,
                imageFile = imageFile,
                isPlaceholder = imageFile == null
            )
        }
    }

    fun compose(
        projectTitle: String,
        scenes: List<Scene>,
        videosDir: File,
        onProgress: (Float) -> Unit
    ): VideoResult {
        if (scenes.isEmpty()) throw VideoException("no_scenes")
        val timeline = buildTimeline(scenes)
        if (timeline.isEmpty()) throw VideoException("no_scenes")
        val totalFrames = timeline.sumOf { it.frames.toLong() }.toInt()
        val totalDurationMs = timeline.sumOf { it.durationMs }
        videosDir.mkdirs()
        val baseName = sanitizeFileName(projectTitle)
        val outFile = File(videosDir, "$baseName.mp4")
        val tmpFile = File(videosDir, "$baseName.part.mp4")
        val srtFile = File(videosDir, "$baseName.srt")
        if (tmpFile.exists()) tmpFile.delete()

        srtFile.writeText(buildSrt(timeline), Charsets.UTF_8)

        val muxer = MediaMuxer(tmpFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val controller = MuxerController(muxer)
        val videoError = AtomicReference<Throwable?>(null)
        val audioError = AtomicReference<Throwable?>(null)
        val renderedFrames = AtomicInteger(0)

        val videoThread = Thread {
            try {
                encodeVideoTrack(timeline, totalFrames, controller, renderedFrames) { done ->
                    val ratio = if (totalFrames <= 0) 0f else done.toFloat() / totalFrames.toFloat()
                    onProgress(ratio.coerceIn(0f, 1f) * 0.98f)
                }
            } catch (t: Throwable) {
                videoError.set(t)
                controller.fail()
            }
        }
        val audioThread = Thread {
            try {
                encodeAudioTrack(timeline, controller)
            } catch (t: Throwable) {
                audioError.set(t)
                controller.fail()
            }
        }
        videoThread.start()
        audioThread.start()
        try {
            videoThread.join()
            audioThread.join()
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            controller.fail()
            throw VideoException("interrupted")
        }
        var muxStopped = false
        try {
            if (controller.isStarted()) {
                muxer.stop()
                muxStopped = true
            }
        } catch (t: Throwable) {
            if (videoError.get() == null && audioError.get() == null) videoError.set(t)
        }
        try {
            muxer.release()
        } catch (_: Throwable) {
        }
        val error = videoError.get() ?: audioError.get()
        if (error != null) {
            if (tmpFile.exists()) tmpFile.delete()
            if (error is VideoException) throw error
            throw VideoException(error.message ?: error.javaClass.simpleName)
        }
        if (!muxStopped) {
            if (tmpFile.exists()) tmpFile.delete()
            throw VideoException("muxer did not finish")
        }
        if (outFile.exists()) outFile.delete()
        if (!tmpFile.renameTo(outFile)) {
            tmpFile.copyTo(outFile, overwrite = true)
            tmpFile.delete()
        }
        onProgress(1f)
        return VideoResult(
            videoPath = outFile.absolutePath,
            srtPath = srtFile.absolutePath,
            durationMs = totalDurationMs,
            frames = totalFrames,
            placeholderScenes = timeline.count { it.isPlaceholder },
            silentScenes = timeline.count { it.audioFile == null }
        )
    }

    fun buildSrt(timeline: List<TimelineScene>): String {
        val sb = StringBuilder()
        var index = 1
        var cursorMs = 0L
        for (item in timeline) {
            val dialogue = item.scene.dialogue.trim()
            if (dialogue.isNotEmpty()) {
                sb.append(index).append('\n')
                sb.append(formatSrtTime(cursorMs)).append(" --> ").append(formatSrtTime(cursorMs + item.durationMs)).append('\n')
                sb.append(dialogue.replace("\r\n", "\n")).append("\n\n")
                index++
            }
            cursorMs += item.durationMs
        }
        return sb.toString()
    }

    private fun formatSrtTime(ms: Long): String {
        val total = if (ms < 0) 0 else ms
        val h = total / 3_600_000
        val m = (total % 3_600_000) / 60_000
        val s = (total % 60_000) / 1000
        val milli = total % 1000
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", h, m, s, milli)
    }

    private fun encodeVideoTrack(
        timeline: List<TimelineScene>,
        totalFrames: Int,
        mux: MuxerController,
        renderedFrames: AtomicInteger,
        onProgress: (Int) -> Unit
    ) {
        val format = MediaFormat.createVideoFormat("video/avc", VIDEO_WIDTH, VIDEO_HEIGHT)
        format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
        format.setInteger(MediaFormat.KEY_BIT_RATE, VIDEO_BITRATE)
        format.setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
        format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        val encoder = MediaCodec.createEncoderByType("video/avc")
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = encoder.createInputSurface()
        encoder.start()

        var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        var program = 0
        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) throw VideoException("egl_no_display")
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) throw VideoException("egl_init_failed")
            val configAttribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] <= 0) {
                throw VideoException("egl_config_failed")
            }
            val config = configs[0] ?: throw VideoException("egl_config_failed")
            val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
            if (context == null || context == EGL14.EGL_NO_CONTEXT) throw VideoException("egl_context_failed")
            val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
            surface = EGL14.eglCreateWindowSurface(display, config, inputSurface, surfaceAttribs, 0)
            if (surface == null || surface == EGL14.EGL_NO_SURFACE) throw VideoException("egl_surface_failed")
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) throw VideoException("egl_make_current_failed")

            program = createProgram()
            val posHandle = GLES20.glGetAttribLocation(program, "aPosition")
            val texHandle = GLES20.glGetAttribLocation(program, "aTexCoord")
            val samplerHandle = GLES20.glGetUniformLocation(program, "uTexture")
            val posBuffer = toFloatBuffer(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
            val texBuffer = toFloatBuffer(floatArrayOf(0f, 1f, 1f, 1f, 0f, 0f, 1f, 0f))

            var globalFrame = 0
            var lastPercent = -1
            for ((index, item) in timeline.withIndex()) {
                if (mux.isFailed()) throw VideoException("cancelled")
                val bitmap = renderSceneBitmap(item.scene, index)
                val texIds = IntArray(1)
                GLES20.glGenTextures(1, texIds, 0)
                val textureId = texIds[0]
                uploadTexture(textureId, bitmap)
                bitmap.recycle()
                try {
                    for (f in 0 until item.frames) {
                        GLES20.glViewport(0, 0, VIDEO_WIDTH, VIDEO_HEIGHT)
                        GLES20.glClearColor(0f, 0f, 0f, 1f)
                        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                        GLES20.glUseProgram(program)
                        GLES20.glEnableVertexAttribArray(posHandle)
                        GLES20.glVertexAttribPointer(posHandle, 2, GLES20.GL_FLOAT, false, 0, posBuffer)
                        GLES20.glEnableVertexAttribArray(texHandle)
                        GLES20.glVertexAttribPointer(texHandle, 2, GLES20.GL_FLOAT, false, 0, texBuffer)
                        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
                        GLES20.glUniform1i(samplerHandle, 0)
                        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                        GLES20.glDisableVertexAttribArray(posHandle)
                        GLES20.glDisableVertexAttribArray(texHandle)

                        EGLExt.eglPresentationTimeANDROID(display, surface, globalFrame * FRAME_DURATION_NS)
                        EGL14.eglSwapBuffers(display, surface)
                        drainEncoder(encoder, mux, "video", false)
                        globalFrame++
                        renderedFrames.set(globalFrame)
                        val percent = if (totalFrames <= 0) 100 else globalFrame * 100 / totalFrames
                        if (percent != lastPercent) {
                            lastPercent = percent
                            onProgress(globalFrame)
                        }
                    }
                } finally {
                    val ids = intArrayOf(textureId)
                    GLES20.glDeleteTextures(1, ids, 0)
                }
            }
            encoder.signalEndOfInputStream()
            drainEncoder(encoder, mux, "video", true)
        } finally {
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                EGL14.eglReleaseThread()
                EGL14.eglTerminate(display)
            }
            if (program != 0) GLES20.glDeleteProgram(program)
            try {
                encoder.stop()
            } catch (_: Throwable) {
            }
            try {
                encoder.release()
            } catch (_: Throwable) {
            }
            try {
                inputSurface.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun encodeAudioTrack(timeline: List<TimelineScene>, mux: MuxerController) {
        val format = MediaFormat.createAudioFormat("audio/mp4a-latm", AUDIO_RATE, 1)
        format.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
        format.setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
        format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        val encoder = MediaCodec.createEncoderByType("audio/mp4a-latm")
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        encoder.start()
        try {
            var totalSamples = 0L
            for (item in timeline) {
                if (mux.isFailed()) throw VideoException("cancelled")
                val targetSamples = (item.frames.toLong() * AUDIO_RATE / FPS).toInt()
                val decoded = item.audioFile?.let { WavUtils.decodeToPcm16Mono(it, AUDIO_RATE) }
                var srcPos = 0
                var remaining = targetSamples
                while (remaining > 0) {
                    val n = minOf(AUDIO_CHUNK_SAMPLES, remaining)
                    val data = ByteArray(n * 2)
                    for (i in 0 until n) {
                        val idx = srcPos + i
                        val s: Int = if (decoded != null && idx < decoded.size) decoded[idx].toInt() else 0
                        data[i * 2] = (s and 0xFF).toByte()
                        data[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
                    }
                    srcPos += n
                    remaining -= n
                    val ptsUs = totalSamples * 1_000_000L / AUDIO_RATE
                    queuePcm(encoder, data, ptsUs)
                    totalSamples += n
                    drainEncoder(encoder, mux, "audio", false)
                }
            }
            queueEndOfStream(encoder, totalSamples * 1_000_000L / AUDIO_RATE)
            drainEncoder(encoder, mux, "audio", true)
        } finally {
            try {
                encoder.stop()
            } catch (_: Throwable) {
            }
            try {
                encoder.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun queuePcm(encoder: MediaCodec, data: ByteArray, ptsUs: Long) {
        var offset = 0
        var guard = 0
        while (offset < data.size) {
            val inIndex = encoder.dequeueInputBuffer(10_000)
            if (inIndex < 0) {
                guard++
                if (guard > 300) throw VideoException("audio encoder input timeout")
                continue
            }
            guard = 0
            val input = encoder.getInputBuffer(inIndex)
            if (input == null) {
                encoder.queueInputBuffer(inIndex, 0, 0, ptsUs, 0)
                continue
            }
            input.clear()
            val put = minOf(input.remaining(), data.size - offset)
            if (put <= 0) {
                encoder.queueInputBuffer(inIndex, 0, 0, ptsUs, 0)
                continue
            }
            input.put(data, offset, put)
            val sampleOffset = offset / 2
            encoder.queueInputBuffer(inIndex, 0, put, ptsUs + sampleOffset * 1_000_000L / AUDIO_RATE, 0)
            offset += put
        }
    }

    private fun queueEndOfStream(encoder: MediaCodec, ptsUs: Long) {
        var guard = 0
        while (true) {
            val inIndex = encoder.dequeueInputBuffer(10_000)
            if (inIndex >= 0) {
                encoder.queueInputBuffer(inIndex, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                return
            }
            guard++
            if (guard > 300) throw VideoException("audio encoder end timeout")
        }
    }

    private fun drainEncoder(encoder: MediaCodec, mux: MuxerController, kind: String, endOfStream: Boolean) {
        val info = MediaCodec.BufferInfo()
        var guard = 0
        while (true) {
            val outIndex = encoder.dequeueOutputBuffer(info, if (endOfStream) 10_000 else 0)
            if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!endOfStream) return
                guard++
                if (guard > 1000) throw VideoException("encoder drain timeout")
                continue
            }
            guard = 0
            if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                mux.onFormat(kind, encoder.outputFormat)
                continue
            }
            if (outIndex < 0) continue
            val buffer = encoder.getOutputBuffer(outIndex)
            if (buffer == null) {
                encoder.releaseOutputBuffer(outIndex, false)
                continue
            }
            if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                info.size = 0
            }
            if (info.size > 0) {
                buffer.position(info.offset)
                buffer.limit(info.offset + info.size)
                mux.write(kind, buffer, info)
            }
            encoder.releaseOutputBuffer(outIndex, false)
            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
        }
    }

    private fun renderSceneBitmap(scene: Scene, index: Int): Bitmap {
        val canvasBitmap = Bitmap.createBitmap(VIDEO_WIDTH, VIDEO_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(canvasBitmap)
        val source: Bitmap? = scene.imagePath.takeIf { it.isNotBlank() }
            ?.let { File(it) }
            ?.let { f -> if (f.exists() && f.length() > 0) runCatching { decodeScaled(f) }.getOrNull() else null }
        if (source != null) {
            canvas.drawColor(BACKDROP_COLOR)
            val src = Rect(0, 0, source.width, source.height)
            val dst = fitCenterRect(source.width, source.height, VIDEO_WIDTH, VIDEO_HEIGHT)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            canvas.drawBitmap(source, src, dst, paint)
            source.recycle()
        } else {
            canvas.drawColor(PALETTE[index % PALETTE.size])
            drawPlaceholderTitle(canvas, scene.title, VIDEO_WIDTH, VIDEO_HEIGHT, index + 1)
        }
        return canvasBitmap
    }

    private fun decodeScaled(file: File): Bitmap? {
        val bounds = BitmapFactory.Options()
        bounds.inJustDecodeBounds = true
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / sample > 2048) sample *= 2
        val opts = BitmapFactory.Options()
        opts.inSampleSize = sample
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888
        val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        if (bmp.config == Bitmap.Config.ARGB_8888) return bmp
        val copy = bmp.copy(Bitmap.Config.ARGB_8888, false)
        if (copy != null) {
            bmp.recycle()
            return copy
        }
        return bmp
    }

    private fun fitCenterRect(srcW: Int, srcH: Int, dstW: Int, dstH: Int): Rect {
        val scale = minOf(dstW.toFloat() / srcW.toFloat(), dstH.toFloat() / srcH.toFloat())
        val w = (srcW * scale).toInt().coerceAtLeast(1)
        val h = (srcH * scale).toInt().coerceAtLeast(1)
        val left = (dstW - w) / 2
        val top = (dstH - h) / 2
        return Rect(left, top, left + w, top + h)
    }

    private fun drawPlaceholderTitle(canvas: Canvas, title: String, width: Int, height: Int, number: Int) {
        val text = title.trim().ifEmpty { "Scene $number" }
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        textPaint.color = Color.WHITE
        textPaint.textSize = width * 0.062f
        textPaint.typeface = Typeface.DEFAULT_BOLD
        val maxWidth = (width * 0.82f).toInt()
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, textPaint, maxWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .setLineSpacing(0f, 1.15f)
            .build()
        canvas.save()
        canvas.translate((width - maxWidth) / 2f, (height - layout.height) / 2f)
        layout.draw(canvas)
        canvas.restore()
        val small = Paint(Paint.ANTI_ALIAS_FLAG)
        small.color = Color.argb(200, 255, 255, 255)
        small.textSize = width * 0.032f
        small.textAlign = Paint.Align.CENTER
        canvas.drawText("Scene $number", width / 2f, height - height * 0.08f, small)
    }

    private fun createProgram(): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        if (status[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(program)
            GLES20.glDeleteProgram(program)
            throw VideoException("gl_link_failed: $log")
        }
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw VideoException("gl_shader_failed: $log")
        }
        return shader
    }

    private fun toFloatBuffer(values: FloatArray): FloatBuffer {
        val bb = ByteBuffer.allocateDirect(values.size * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(values)
        fb.position(0)
        return fb
    }

    private fun uploadTexture(textureId: Int, bitmap: Bitmap) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
    }

    private class MuxerController(private val muxer: MediaMuxer) {
        private val lock = java.lang.Object()
        private var videoFormat: MediaFormat? = null
        private var audioFormat: MediaFormat? = null
        private var videoTrack = -1
        private var audioTrack = -1
        private var started = false
        private var failed = false

        fun isStarted(): Boolean = synchronized(lock) { started }

        fun isFailed(): Boolean = synchronized(lock) { failed }

        fun fail() {
            synchronized(lock) {
                failed = true
                lock.notifyAll()
            }
        }

        fun onFormat(kind: String, format: MediaFormat) {
            synchronized(lock) {
                if (failed) throw VideoException("encoder failed")
                if (kind == "video") videoFormat = format else audioFormat = format
                val vf = videoFormat
                val af = audioFormat
                if (!started && vf != null && af != null) {
                    try {
                        videoTrack = muxer.addTrack(vf)
                        audioTrack = muxer.addTrack(af)
                        muxer.start()
                        started = true
                    } catch (t: Throwable) {
                        failed = true
                        lock.notifyAll()
                        throw VideoException("muxer failed: " + (t.message ?: t.javaClass.simpleName))
                    }
                    lock.notifyAll()
                }
                while (!started && !failed) {
                    try {
                        lock.wait()
                    } catch (e: InterruptedException) {
                        Thread.currentThread().interrupt()
                        failed = true
                        lock.notifyAll()
                        throw VideoException("interrupted")
                    }
                }
                if (failed) throw VideoException("encoding failed")
            }
        }

        fun write(kind: String, buffer: ByteBuffer, info: MediaCodec.BufferInfo) {
            synchronized(lock) {
                if (!started || failed) return
                val track = if (kind == "video") videoTrack else audioTrack
                if (track < 0 || info.size <= 0) return
                try {
                    muxer.writeSampleData(track, buffer, info)
                } catch (t: Throwable) {
                    failed = true
                }
            }
        }
    }
}
