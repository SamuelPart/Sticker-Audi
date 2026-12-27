package com.samuelpart.stickeraudi.provider

import android.content.*
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.samuelpart.stickeraudi.data.repository.LocalPacks
import com.samuelpart.stickeraudi.domain.model.Kind
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.io.FileNotFoundException

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ProviderDependencies {
    fun packs(): LocalPacks
}

class StickerContentProvider : ContentProvider() {
    private val authority by lazy { requireNotNull(context).packageName + ".stickercontentprovider" }
    private val packs by lazy {
        EntryPointAccessors.fromApplication(requireNotNull(context), ProviderDependencies::class.java).packs()
    }
    private val matcher by lazy {
        UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(authority, "metadata", ALL)
            addURI(authority, "metadata/*", ONE)
            addURI(authority, "stickers/*", ITEMS)
            addURI(authority, "stickers_asset/*/*", ASSET)
        }
    }

    override fun onCreate() = true

    override fun getType(uri: Uri): String = when (matcher.match(uri)) {
        ALL -> "vnd.android.cursor.dir/vnd.$authority.metadata"
        ONE -> "vnd.android.cursor.item/vnd.$authority.metadata"
        ITEMS -> "vnd.android.cursor.dir/vnd.$authority.stickers"
        ASSET -> when (uri.lastPathSegment?.substringAfterLast('.')) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> throw IllegalArgumentException("Formato desconocido")
        }
        else -> throw IllegalArgumentException("URI desconocida")
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): MatrixCursor {
        val route = matcher.match(uri)
        require(route == ALL || route == ONE || route == ITEMS)
        val columns = if (route == ITEMS) stickerColumns else metadataColumns
        val names = projection?.map { it }?.toTypedArray() ?: columns.copyOf()
        val indices = names.map { columns.indexOf(it).also { index -> require(index >= 0) } }
        val cursor = MatrixCursor(names)
        fun add(vararg values: Any?) = cursor.addRow(indices.map { values[it] })
        val rows = packs.read(if (route == ALL) null else uri.pathSegments[1])
        for (pack in rows) {
            if (route == ITEMS) {
                pack.stickers.forEach { add(it.file, it.emojis.joinToString(","), it.description, "") }
            } else {
                add(pack.id, pack.name, pack.publisher, pack.tray, "", "", "", "", "", "",
                    pack.version.toString(), 0, if (pack.kind == Kind.ANIMATED) 1 else 0)
            }
        }
        return cursor
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r" || matcher.match(uri) != ASSET) throw FileNotFoundException()
        return packs.open(uri.pathSegments[1], uri.pathSegments[2])
    }

    private fun denied(): Nothing = throw UnsupportedOperationException("Solo lectura")
    override fun insert(uri: Uri, values: ContentValues?): Uri = denied()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = denied()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = denied()

    private companion object {
        const val ALL = 1
        const val ONE = 2
        const val ITEMS = 3
        const val ASSET = 4
        val metadataColumns = arrayOf(
            "sticker_pack_identifier", "sticker_pack_name", "sticker_pack_publisher", "sticker_pack_icon",
            "android_play_store_link", "ios_app_download_link", "sticker_pack_publisher_email",
            "sticker_pack_publisher_website", "sticker_pack_privacy_policy_website",
            "sticker_pack_license_agreement_website", "image_data_version",
            "whatsapp_will_not_cache_stickers", "animated_sticker_pack"
        )
        val stickerColumns = arrayOf("sticker_file_name", "sticker_emoji", "sticker_accessibility_text",
            "sticker_sound_file_name")
    }
}
