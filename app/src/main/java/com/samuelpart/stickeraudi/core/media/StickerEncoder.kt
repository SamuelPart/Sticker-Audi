@file:Suppress("DEPRECATION")
package com.samuelpart.stickeraudi.core.media

import android.content.Context
import android.graphics.*
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.samuelpart.stickeraudi.domain.model.*
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import kotlinx.coroutines.*

class StickerEncoder @Inject constructor(@ApplicationContext private val context: Context) {
    private val resolver get() = context.contentResolver

    suspend fun encode(name: String, kind: Kind, files: List<Uri>, circle: Boolean, seconds: Int,
                       progress: (Int) -> Unit): PackInput = withContext(Dispatchers.IO) {
        require(files.size in 3..30)
        var tray: ByteArray? = null
        val stickers = files.mapIndexed { index, uri ->
            ensureActive()
            progress(index + 1)
            fun frame(source: Bitmap): Bitmap {
                val result = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(result)
                val scale = 480f / if (circle) minOf(source.width, source.height) else maxOf(source.width, source.height)
                val w = source.width * scale / 2
                val h = source.height * scale / 2
                if (circle) canvas.clipPath(Path().apply { addCircle(256f, 256f, 240f, Path.Direction.CW) })
                canvas.drawBitmap(source, null, RectF(256-w, 256-h, 256+w, 256+h), Paint(Paint.FILTER_BITMAP_FLAG))
                source.recycle()
                if (tray == null) {
                    val icon = Bitmap.createScaledBitmap(result, 96, 96, true)
                    tray = icon.bytes(100, Bitmap.CompressFormat.PNG)
                    icon.recycle()
                }
                return result
            }
            val data = when (kind) {
                Kind.STATIC -> {
                    val image = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                        require(!info.isAnimated) { "Elige fotos sin animación" }
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val ratio = 1024f / maxOf(info.size.width, info.size.height)
                        if (ratio < 1) decoder.setTargetSize((info.size.width*ratio).toInt().coerceAtLeast(1),
                            (info.size.height*ratio).toInt().coerceAtLeast(1))
                    }
                    val bitmap = frame(image)
                    try {
                        (95 downTo 5 step 5).asSequence().map { bitmap.bytes(it) }.firstOrNull { it.size < 102400 }
                            ?: error("La foto supera los 100 KB")
                    } finally { bitmap.recycle() }
                }
                Kind.ANIMATED -> {
                    val maxMs = seconds.coerceIn(1, 10) * 1000
                    if (resolver.getType(uri) == "image/gif") {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
                        require(bounds.outWidth in 1..1024 && bounds.outHeight in 1..1024) { "Usa GIF de hasta 1024 × 1024" }
                        resolver.openInputStream(uri)!!.use { stream ->
                            val movie = requireNotNull(Movie.decodeStream(stream)) { "GIF no compatible" }
                            animated(minOf(maxMs, movie.duration())) { time ->
                                val b = Bitmap.createBitmap(movie.width(), movie.height(), Bitmap.Config.ARGB_8888)
                                movie.setTime(time)
                                movie.draw(Canvas(b), 0f, 0f)
                                frame(b)
                            }
                        }
                    } else {
                        val video = MediaMetadataRetriever()
                        try {
                            video.setDataSource(context, uri)
                            val duration = video.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                            animated(minOf(maxMs.toLong(), duration).toInt()) { time ->
                                frame(requireNotNull(video.getScaledFrameAtTime(time*1000L,
                                    MediaMetadataRetriever.OPTION_CLOSEST, 768, 768)) { "No se pudo leer el video" })
                            }
                        } finally { video.release() }
                    }
                }
            }
            EncodedSticker(data, listOf("😊"))
        }
        PackInput(name.trim(), "Sticker Audi", kind, requireNotNull(tray), stickers)
    }

    private fun Bitmap.bytes(quality: Int, format: Bitmap.CompressFormat = Bitmap.CompressFormat.WEBP) =
        ByteArrayOutputStream().also { check(compress(format, quality, it)) }.toByteArray()

    // RIFF WebP: cada ANMF reemplaza el lienzo completo. No retenemos la secuencia en memoria.
    private suspend fun animated(ms: Int, render: (Int) -> Bitmap): ByteArray {
        require(ms >= 200) { "Se necesitan al menos 0,2 segundos" }
        for ((fps, quality) in listOf(15 to 75, 12 to 50, 8 to 30, 8 to 10)) {
            val count = (ms*fps + 999)/1000
            val out = ByteArrayOutputStream()
            fun tag(value: String) = out.write(value.toByteArray(Charsets.US_ASCII))
            fun le(value: Int, n: Int = 4) { repeat(n) { out.write(value ushr (8*it)) } }
            tag("RIFF"); le(0); tag("WEBP"); tag("VP8X"); le(10); le(18); le(511,3); le(511,3)
            tag("ANIM"); le(6); le(0); le(0,2)
            for (i in 0 until count) {
                currentCoroutineContext().ensureActive()
                val time = i*ms/count
                val bitmap = render(time)
                val bytes = try { bitmap.bytes(quality) } finally { bitmap.recycle() }
                val offset = if (String(bytes,12,4,Charsets.US_ASCII) == "VP8X") 30 else 12
                tag("ANMF"); le(16 + bytes.size - offset); le(0, 3); le(0, 3)
                le(511,3); le(511,3); le((i+1)*ms/count-time,3); le(2,1)
                out.write(bytes, offset, bytes.size-offset)
                if (out.size() >= 512000) break
            }
            if (out.size() < 512000) return out.toByteArray().also { data ->
                repeat(4) { data[4+it] = ((data.size-8) ushr (8*it)).toByte() }
            }
        }
        error("Supera 500 KB. Reduce los segundos del clip.")
    }
}
