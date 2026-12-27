# Reglas y Skills del Proyecto: Sticker-Audi (`com.samuelpart.stickeraudi`)

## Stack y arquitectura
Kotlin 2.0+, Compose Material 3, Coroutines y Flow. Clean Architecture + MVVM (`domain`, `data`, `presentation`, `core`), Hilt y Room. ML Kit Subject Segmentation, Coil 3 y WebP nativo.

## WhatsApp
`com.samuelpart.stickeraudi.provider.StickerContentProvider` expone `metadata`, `metadata/*`, `stickers/*` y `stickers_asset/*/*`. Incluir `animated_sticker_pack` (1 animado, 0 estático). Incrementar `image_data_version` en cada modificación.

- Estático: WebP transparente 512x512, < 102400 bytes.
- Animado: Animated WebP 512x512, máximo 10 s, mínimo 8 FPS, < 512000 bytes.
- Bandeja: PNG/WebP 96x96, < 51200 bytes.
- De 3 a 30 stickers por paquete, sin mezclar tipos.

## Procesamiento
Escalar con ImageDecoder o inSampleSize a máximo 1024x1024 antes del procesamiento en Dispatchers.IO. Reducir calidad iterativamente y verificar límites antes de guardar en context.filesDir. Usar Result y manejar errores de memoria y E/S. Sin TODO ni código incompleto. Verificar compilación.
