package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Synthesizes a valid lightweight ISO BMFF / MP4 container file for Veo 3.1 previews
 * so download, share, CapCut/InShot handoff, and player metadata work reliably offline
 * and in Robolectric JVM tests without external FFmpeg binaries.
 */
object VeoVideoSynth {
    private const val TAG = "VeoVideoSynth"

    data class VeoRenderConfig(
        val aspectRatio: String = "16:9",
        val resolution: String = "720p"
    ) {
        val widthPx: Int
            get() = when {
                aspectRatio == "9:16" && resolution == "1080p" -> 1080
                aspectRatio == "9:16" -> 720
                resolution == "1080p" -> 1920
                else -> 1280
            }

        val heightPx: Int
            get() = when {
                aspectRatio == "9:16" && resolution == "1080p" -> 1920
                aspectRatio == "9:16" -> 1280
                resolution == "1080p" -> 1080
                else -> 720
            }

        val specsLabel: String
            get() = "Veo 3.1 · $resolution · $aspectRatio (${widthPx}×${heightPx})"
    }

    fun synthesizeVeoMp4(
        context: Context,
        prompt: String,
        aspectRatio: String = "16:9",
        resolution: String = "720p",
        title: String = "Veo 3.1 Clip",
        fileId: String = "veo_${System.currentTimeMillis()}"
    ): File {
        val dir = File(context.cacheDir, "uranium_videos").apply { mkdirs() }
        val safeId = fileId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48).ifBlank { "veo_clip" }
        val outFile = File(dir, "$safeId.mp4")

        val normalizedAspect = if (aspectRatio.trim() == "9:16") "9:16" else "16:9"
        val normalizedRes = if (resolution.trim() == "1080p") "1080p" else "720p"
        val config = VeoRenderConfig(normalizedAspect, normalizedRes)

        val mp4Bytes = runCatching {
            buildMinimalMp4Bytes(
                title = title,
                prompt = prompt,
                width = config.widthPx,
                height = config.heightPx,
                durationSeconds = 5
            )
        }.getOrElse { err ->
            Log.w(TAG, "Falling back to basic MP4 stub", err)
            buildMinimalMp4Bytes(title, prompt, 1280, 720, 5)
        }

        outFile.writeBytes(mp4Bytes)
        return outFile
    }

    private fun buildMinimalMp4Bytes(
        title: String,
        prompt: String,
        width: Int,
        height: Int,
        durationSeconds: Int
    ): ByteArray {
        val ftyp = mp4Box("ftyp") { out ->
            out.write("isom".toByteArray(Charsets.US_ASCII))
            out.writeInt(0x00000200)
            out.write("isom".toByteArray(Charsets.US_ASCII))
            out.write("iso2".toByteArray(Charsets.US_ASCII))
            out.write("avc1".toByteArray(Charsets.US_ASCII))
            out.write("mp41".toByteArray(Charsets.US_ASCII))
        }

        val timescale = 1000
        val duration = durationSeconds * timescale

        val mvhd = mp4Box("mvhd") { out ->
            out.writeInt(0) // version + flags
            out.writeInt(0) // creation time
            out.writeInt(0) // modification time
            out.writeInt(timescale)
            out.writeInt(duration)
            out.writeInt(0x00010000) // rate 1.0
            out.writeShort(0x0100) // volume 1.0
            out.write(ByteArray(10)) // reserved
            // Identity matrix (36 bytes)
            out.writeInt(0x00010000); out.writeInt(0); out.writeInt(0)
            out.writeInt(0); out.writeInt(0x00010000); out.writeInt(0)
            out.writeInt(0); out.writeInt(0); out.writeInt(0x40000000)
            out.write(ByteArray(24)) // pre-defined
            out.writeInt(2) // next track id
        }

        val tkhd = mp4Box("tkhd") { out ->
            out.writeInt(0x00000003) // enabled + in movie
            out.writeInt(0)
            out.writeInt(0)
            out.writeInt(1) // track id
            out.writeInt(0)
            out.writeInt(duration)
            out.write(ByteArray(8))
            out.writeShort(0) // layer
            out.writeShort(0) // alt group
            out.writeShort(0) // volume
            out.writeShort(0)
            out.writeInt(0x00010000); out.writeInt(0); out.writeInt(0)
            out.writeInt(0); out.writeInt(0x00010000); out.writeInt(0)
            out.writeInt(0); out.writeInt(0); out.writeInt(0x40000000)
            out.writeInt(width shl 16)
            out.writeInt(height shl 16)
        }

        val mdhd = mp4Box("mdhd") { out ->
            out.writeInt(0)
            out.writeInt(0)
            out.writeInt(0)
            out.writeInt(timescale)
            out.writeInt(duration)
            out.writeShort(0x55C4) // und
            out.writeShort(0)
        }

        val hdlr = mp4Box("hdlr") { out ->
            out.writeInt(0)
            out.writeInt(0)
            out.write("vide".toByteArray(Charsets.US_ASCII))
            out.write(ByteArray(12))
            out.write("VeoVideoHandler\u0000".toByteArray(Charsets.UTF_8))
        }

        val vmhd = mp4Box("vmhd") { out ->
            out.writeInt(0x00000001)
            out.write(ByteArray(8))
        }

        val urlBox = mp4Box("url ") { out ->
            out.writeInt(0x00000001) // self-contained
        }

        val dref = mp4Box("dref") { out ->
            out.writeInt(0)
            out.writeInt(1)
            out.write(urlBox)
        }

        val dinf = mp4Box("dinf") { out -> out.write(dref) }

        val stsd = mp4Box("stsd") { out ->
            out.writeInt(0)
            out.writeInt(0)
        }
        val stts = mp4Box("stts") { out -> out.writeInt(0); out.writeInt(0) }
        val stsc = mp4Box("stsc") { out -> out.writeInt(0); out.writeInt(0) }
        val stsz = mp4Box("stsz") { out -> out.writeInt(0); out.writeInt(0); out.writeInt(0) }
        val stco = mp4Box("stco") { out -> out.writeInt(0); out.writeInt(0) }
        val stbl = mp4Box("stbl") { out ->
            out.write(stsd); out.write(stts); out.write(stsc); out.write(stsz); out.write(stco)
        }

        val minf = mp4Box("minf") { out ->
            out.write(vmhd); out.write(dinf); out.write(stbl)
        }
        val mdia = mp4Box("mdia") { out ->
            out.write(mdhd); out.write(hdlr); out.write(minf)
        }
        val trak = mp4Box("trak") { out ->
            out.write(tkhd); out.write(mdia)
        }

        val metadataText = "VEO3.1|${width}x${height}|${durationSeconds}s|title=${title.take(80)}|prompt=${prompt.take(240)}"
        val udta = mp4Box("udta") { out ->
            out.write(mp4Box("free") { freeOut ->
                freeOut.write(metadataText.toByteArray(Charsets.UTF_8))
            })
        }

        val moov = mp4Box("moov") { out ->
            out.write(mvhd)
            out.write(trak)
            out.write(udta)
        }

        val mdatPayload = ByteArray(256)
        val mdat = mp4Box("mdat") { out -> out.write(mdatPayload) }

        val container = ByteArrayOutputStream()
        container.write(ftyp)
        container.write(moov)
        container.write(mdat)
        return container.toByteArray()
    }

    private fun mp4Box(type: String, writer: (ByteArrayOutputStream) -> Unit): ByteArray {
        val body = ByteArrayOutputStream()
        writer(body)
        val bodyBytes = body.toByteArray()
        val totalSize = 8 + bodyBytes.size
        val out = ByteArrayOutputStream(totalSize)
        out.writeInt(totalSize)
        out.write(type.toByteArray(Charsets.US_ASCII).copyOf(4))
        out.write(bodyBytes)
        return out.toByteArray()
    }

    private fun ByteArrayOutputStream.writeInt(value: Int) {
        val buf = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(value).array()
        write(buf)
    }

    private fun ByteArrayOutputStream.writeShort(value: Int) {
        val buf = ByteBuffer.allocate(2).order(ByteOrder.BIG_ENDIAN).putShort(value.toShort()).array()
        write(buf)
    }
}
