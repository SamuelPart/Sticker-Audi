package com.samuelpart.stickeraudi.data.repository

import android.os.ParcelFileDescriptor
import android.util.Log
import com.samuelpart.stickeraudi.data.local.database.*
import com.samuelpart.stickeraudi.data.local.files.Assets
import com.samuelpart.stickeraudi.domain.model.*
import com.samuelpart.stickeraudi.domain.repository.PackRepository
import java.io.FileNotFoundException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.map

@Singleton
class LocalPacks @Inject constructor(private val db: StickerDatabase, private val assets: Assets) : PackRepository {
    private val dao get() = db.packs()
    override fun observe() = dao.observe().map { rows -> rows.map { it.model() } }

    fun read(id: String?) = dao.read(id).filter { it.items.size in 3..30 }.map { it.model() }

    @Synchronized
    fun open(id: String, name: String): ParcelFileDescriptor {
        val pack = read(id).singleOrNull() ?: throw FileNotFoundException()
        if (name != pack.tray && pack.stickers.none { it.file == name }) throw FileNotFoundException()
        return assets.open(name)
    }

    @Synchronized
    fun clean() {
        try {
            val active = mutableSetOf<String>()
            dao.read(null).forEach { row ->
                active.add(row.pack.tray)
                row.items.forEach { active.add(it.file) }
            }
            assets.clean(active)
        } catch (e: Exception) {
            Log.w("LocalPacks", "No se pudo limpiar el almacenamiento", e)
        } catch (e: OutOfMemoryError) {
            Log.w("LocalPacks", "Limpieza pospuesta por falta de memoria")
        }
    }

    private suspend fun <T> modify(block: () -> T): Result<T> = withContext(Dispatchers.IO) {
        synchronized(this@LocalPacks) {
            try {
                Result.success(block())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            } catch (e: OutOfMemoryError) {
                Result.failure(e)
            } finally {
                clean()
            }
        }
    }

    override suspend fun save(input: PackInput, previous: Pack?): Result<Pack> = modify {
        require(input.name.isNotBlank() && input.name.length <= 128)
        require(input.publisher.isNotBlank() && input.publisher.length <= 128)
        val items = input.stickers.toList()
        require(items.size in 3..30)
        val id = previous?.id ?: UUID.randomUUID().toString()
        check(dao.version(id) == previous?.version) { "Versión desactualizada" }
        val version = Math.addExact(previous?.version ?: 0L, 1L)
        val pack = StickerPackEntity(id, input.name, input.publisher, input.kind,
            assets.write(input.tray, null), version)
        val rows = items.mapIndexed { index, sticker ->
            val emojis = sticker.emojis.toList()
            require(emojis.size in 1..3 && emojis.all { it.isNotBlank() && ',' !in it && it.length <= 32 })
            require(sticker.description.length <= if (input.kind == Kind.STATIC) 125 else 255)
            StickerEntity(id, index, assets.write(sticker.webp, input.kind),
                emojis.joinToString(","), sticker.description)
        }
        val result = PackRow(pack, rows).model()
        // Archivos nuevos inmutables: una reversión conserva intacta la versión anterior.
        db.runInTransaction(Runnable {
            if (previous != null) check(dao.remove(id, previous.version) == 1)
            dao.insertPack(pack)
            dao.insertItems(rows)
        })
        result
    }

    override suspend fun delete(pack: Pack): Result<Unit> = modify {
        check(dao.remove(pack.id, pack.version) == 1) { "Paquete inexistente o modificado" }
    }
}
