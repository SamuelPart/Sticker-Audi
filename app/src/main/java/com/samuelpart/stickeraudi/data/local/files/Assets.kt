package com.samuelpart.stickeraudi.data.local.files

import android.content.Context
import android.graphics.BitmapFactory
import android.os.ParcelFileDescriptor
import com.samuelpart.stickeraudi.domain.model.Kind
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileNotFoundException
import java.util.UUID
import javax.inject.Inject

class Assets @Inject constructor(@ApplicationContext private val context: Context) {
    private val root get() = File(context.filesDir, "stickers")
    private val pattern = Regex("[a-f0-9-]{36}\\.(png|webp)")

    fun write(bytes: ByteArray, kind: Kind?): String {
        val limit = when (kind) {
            null -> 51200
            Kind.STATIC -> 102400
            Kind.ANIMATED -> 512000
        }
        require(bytes.size in 12 until limit)
        val data = bytes.copyOf()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        val size = if (kind == null) 96 else 512
        require(bounds.outWidth == size && bounds.outHeight == size)
        val png = bounds.outMimeType == "image/png"
        require((png && kind == null) || bounds.outMimeType == "image/webp")
        if (!png) {
            val animated = data.size >= 30 && String(data, 12, 4, Charsets.US_ASCII) == "VP8X" &&
                (data[20].toInt() and 2) != 0
            require(animated == (kind == Kind.ANIMATED))
        }
        val name = UUID.randomUUID().toString() + if (png) ".png" else ".webp"
        val folder = root
        check(folder.isDirectory || folder.mkdirs())
        val file = File(folder, name)
        check(file.createNewFile())
        file.outputStream().use { it.write(data); it.fd.sync() }
        return name
    }

    fun open(name: String): ParcelFileDescriptor {
        val file = File(root, name)
        if (!pattern.matches(name) || file.canonicalFile != file.absoluteFile || !file.isFile) {
            throw FileNotFoundException()
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    fun clean(active: Set<String>) {
        root.listFiles()?.forEach { if (pattern.matches(it.name) && it.name !in active) it.delete() }
        val cutoff = System.currentTimeMillis() - 86400000L
        File(context.cacheDir, "exports").listFiles()?.forEach {
            if (it.isFile && it.lastModified() < cutoff) it.delete()
        }
    }
}
