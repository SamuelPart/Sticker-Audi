package com.samuelpart.stickeraudi.domain.model

enum class Kind { STATIC, ANIMATED }

data class Sticker(val file: String, val emojis: List<String>, val description: String)
data class Pack(
    val id: String, val name: String, val publisher: String, val kind: Kind,
    val tray: String, val version: Long, val stickers: List<Sticker>
)

data class EncodedSticker(val webp: ByteArray, val emojis: List<String>, val description: String = "")
data class PackInput(
    val name: String, val publisher: String, val kind: Kind,
    val tray: ByteArray, val stickers: List<EncodedSticker>
)
