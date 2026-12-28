package com.storyverse.ai.data.voice

import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class WavInfo(
    val audioFormat: Int,
    val channels: Int,
    val sampleRate: Int,
    val bitsPerSample: Int,
    val dataOffset: Int,
    val dataSize: Int
) {
    val bytesPerFrame: Int
        get() = channels * ((bitsPerSample + 7) / 8)

    val durationMs: Long
        get() {
            if (sampleRate <= 0 || bytesPerFrame <= 0) return 0
            val frames = dataSize / bytesPerFrame
            return frames * 1000L / sampleRate
        }
}

/**
 * Small, dependency-free WAV reader/writer: reads the fmt and data chunks,
decodes PCM (8/16/24/32-bit, float or int) to mono 16-bit PCM at a target
sample rate, and concatenates WAV files chunk by chunk (used to stitch Groq
TTS responses, which are limited to 200 characters per request).
 */
object WavUtils {

    fun info(file: File): WavInfo? {
        return try {
            if (!file.exists() || file.length() < 44) return null
            val raf = RandomAccessFile(file, "r")
            try {
                val header = ByteArray(12)
                raf.readFully(header)
                if (String(header, 0, 4) != "RIFF" || String(header, 8, 4) != "WAVE") return null
                var audioFormat = 1
                var channels = 0
                var sampleRate = 0
                var bits = 0
                var dataOffset = -1L
                var dataSize = 0
                var pos = 12L
                val len = raf.length()
                val chunkHeader = ByteArray(8)
                while (pos + 8 <= len) {
                    raf.seek(pos)
                    raf.readFully(chunkHeader)
                    val id = String(chunkHeader, 0, 4)
                    val size = ByteBuffer.wrap(chunkHeader, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
                    val bodyPos = pos + 8
                    if (id == "fmt " && size >= 16 && bodyPos + 16 <= len) {
                        val fmt = ByteArray(16)
                        raf.seek(bodyPos)
                        raf.readFully(fmt)
                        val bb = ByteBuffer.wrap(fmt).order(ByteOrder.LITTLE_ENDIAN)
                        audioFormat = bb.short.toInt() and 0xFFFF
                        channels = bb.short.toInt() and 0xFFFF
                        sampleRate = bb.int
                        bb.int
                        bb.short
                        bits = bb.short.toInt() and 0xFFFF
                    } else if (id == "data") {
                        dataOffset = bodyPos
                        val remaining = len - bodyPos
                        dataSize = if (size <= 0 || size > remaining) remaining.toInt() else size.toInt()
                        break
                    }
                    if (size <= 0) {
                        pos = bodyPos + 1
                    } else {
                        pos = bodyPos + size + (size and 1L)
                    }
                }
                if (channels <= 0 || sampleRate <= 0 || bits <= 0 || dataOffset < 0 || dataSize <= 0) {
                    null
                } else {
                    WavInfo(audioFormat, channels, sampleRate, bits, dataOffset.toInt(), dataSize)
                }
            } finally {
                raf.close()
            }
        } catch (e: Exception) {
            null
        }
    }

    fun decodeToPcm16Mono(file: File, targetRate: Int): ShortArray? {
        return try {
            val wi = info(file) ?: return null
            if (wi.audioFormat != 1 && wi.audioFormat != 3) return null
            if (wi.bitsPerSample != 8 && wi.bitsPerSample != 16 && wi.bitsPerSample != 24 && wi.bitsPerSample != 32) return null
            val bytes = ByteArray(wi.dataSize)
            val raf = RandomAccessFile(file, "r")
            try {
                raf.seek(wi.dataOffset.toLong())
                raf.readFully(bytes)
            } finally {
                raf.close()
            }
            val bytesPerSample = wi.bitsPerSample / 8
            val frameBytes = bytesPerSample * wi.channels
            if (frameBytes <= 0) return null
            val frames = bytes.size / frameBytes
            if (frames <= 0) return null
            val mono = ShortArray(frames)
            for (i in 0 until frames) {
                var sum = 0.0
                val base = i * frameBytes
                for (c in 0 until wi.channels) {
                    val off = base + c * bytesPerSample
                    val v: Double = when (wi.bitsPerSample) {
                        8 -> ((bytes[off].toInt() and 0xFF) - 128) / 128.0
                        16 -> {
                            val lo = bytes[off].toInt() and 0xFF
                            val hi = bytes[off + 1].toInt()
                            val s = (hi shl 8) or lo
                            s / 32768.0
                        }
                        24 -> {
                            val b0 = bytes[off].toInt() and 0xFF
                            val b1 = bytes[off + 1].toInt() and 0xFF
                            val b2 = bytes[off + 2].toInt()
                            val s = (b2 shl 16) or (b1 shl 8) or b0
                            s / 8388608.0
                        }
                        else -> {
                            val lo = bytes[off].toInt() and 0xFF
                            val b1 = (bytes[off + 1].toInt() and 0xFF) shl 8
                            val b2 = (bytes[off + 2].toInt() and 0xFF) shl 16
                            val b3 = bytes[off + 3].toInt() shl 24
                            val s = b3 or b2 or b1 or lo
                            if (wi.audioFormat == 3) Float.fromBits(s).toDouble() else s / 2147483648.0
                        }
                    }
                    sum += v
                }
                val avg = sum / wi.channels
                val clamped = avg.coerceIn(-1.0, 1.0)
                mono[i] = (clamped * 32767.0).toInt().toShort()
            }
            if (wi.sampleRate == targetRate) {
                mono
            } else {
                val outLen = (mono.size.toLong() * targetRate / wi.sampleRate).toInt()
                if (outLen <= 0) return null
                val out = ShortArray(outLen)
                val ratio = wi.sampleRate.toDouble() / targetRate.toDouble()
                for (i in 0 until outLen) {
                    val srcPos = i * ratio
                    val i0 = srcPos.toInt()
                    val frac = srcPos - i0
                    val s0 = mono[i0.coerceIn(0, mono.size - 1)].toDouble()
                    val s1 = mono[(i0 + 1).coerceIn(0, mono.size - 1)].toDouble()
                    out[i] = (s0 + (s1 - s0) * frac).toInt().toShort()
                }
                out
            }
        } catch (e: Exception) {
            null
        }
    }

    fun joinWavs(inputs: List<File>, outFile: File): Boolean {
        if (inputs.isEmpty()) return false
        return try {
            var fmt: ByteArray? = null
            val dataParts = ArrayList<ByteArray>(inputs.size)
            for (f in inputs) {
                val parsed = parseChunks(f.readBytes()) ?: return false
                if (fmt == null) fmt = parsed.first
                dataParts.add(parsed.second)
            }
            val fmtBytes = fmt ?: return false
            val totalData = dataParts.sumOf { it.size.toLong() }
            if (totalData <= 0 || totalData > Int.MAX_VALUE) return false
            outFile.parentFile?.mkdirs()
            val fmtPad = fmtBytes.size % 2
            val dataPad = (totalData % 2L).toInt()
            val bodySize = 4L + 8 + fmtBytes.size + fmtPad + 8 + totalData + dataPad
            FileOutputStream(outFile).use { fos ->
                val header = ByteArray(12)
                "RIFF".toByteArray(Charsets.US_ASCII).copyInto(header, 0)
                writeLe32(header, 4, bodySize.toInt())
                "WAVE".toByteArray(Charsets.US_ASCII).copyInto(header, 8)
                fos.write(header)
                fos.write("fmt ".toByteArray(Charsets.US_ASCII))
                val fmtHeader = ByteArray(4)
                writeLe32(fmtHeader, 0, fmtBytes.size)
                fos.write(fmtHeader)
                fos.write(fmtBytes)
                if (fmtPad == 1) fos.write(0)
                fos.write("data".toByteArray(Charsets.US_ASCII))
                val dataHeader = ByteArray(4)
                writeLe32(dataHeader, 0, totalData.toInt())
                fos.write(dataHeader)
                dataParts.forEach { fos.write(it) }
                if (dataPad == 1) fos.write(0)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun parseChunks(bytes: ByteArray): Pair<ByteArray, ByteArray>? {
        if (bytes.size < 12) return null
        if (String(bytes, 0, 4) != "RIFF" || String(bytes, 8, 4) != "WAVE") return null
        var fmt: ByteArray? = null
        var data: ByteArray? = null
        var pos = 12
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4)
            val sizeLong = (bytes[pos + 4].toLong() and 0xFF) or
                ((bytes[pos + 5].toLong() and 0xFF) shl 8) or
                ((bytes[pos + 6].toLong() and 0xFF) shl 16) or
                ((bytes[pos + 7].toLong() and 0xFF) shl 24)
            var size = sizeLong.toInt()
            val bodyPos = pos + 8
            val remaining = bytes.size - bodyPos
            if (size < 0 || size > remaining) size = remaining
            if (id == "fmt " && fmt == null) {
                fmt = bytes.copyOfRange(bodyPos, bodyPos + size)
            } else if (id == "data" && data == null) {
                data = bytes.copyOfRange(bodyPos, bodyPos + size)
                break
            }
            if (size == 0) {
                pos = bodyPos + 1
            } else {
                pos = bodyPos + size + (size and 1)
            }
        }
        val f = fmt ?: return null
        val d = data ?: return null
        return Pair(f, d)
    }

    private fun writeLe32(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value shr 8) and 0xFF).toByte()
        buf[offset + 2] = ((value shr 16) and 0xFF).toByte()
        buf[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }
}
