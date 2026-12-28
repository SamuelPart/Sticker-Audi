package com.samuelpart.stickeraudi.presentation

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.samuelpart.stickeraudi.domain.model.*
import java.io.File
import kotlinx.coroutines.*

@Composable
fun Studio(model: StudioModel) {
    val packs by model.packs.collectAsStateWithLifecycle()
    val selected by model.selected.collectAsStateWithLifecycle()
    val busy by model.status.collectAsStateWithLifecycle()
    val error by model.error.collectAsStateWithLifecycle()
    var kind by rememberSaveable { mutableStateOf(Kind.STATIC) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var files by rememberSaveable { mutableStateOf(arrayListOf<Uri>()) }
    var name by rememberSaveable { mutableStateOf("") }
    var circle by rememberSaveable { mutableStateOf(false) }
    var seconds by rememberSaveable { mutableIntStateOf(2) }
    val picker = rememberLauncherForActivityResult(PickMultipleVisualMedia(30)) {
        files = ArrayList((files + it).distinct().take(30))
    }
    fun back() { editing = false; model.selected.value = null }
    BackHandler(editing || selected != null) { back() }
    LaunchedEffect(selected) { if (selected != null) editing = false }
    val colors = MaterialTheme.colorScheme
    val visible = packs.filter { it.kind == kind }
    val pack = selected
    val folder = File(LocalContext.current.filesDir, "stickers")
    Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (editing || pack != null) TextButton(onClick = { back() }) { Text("‹ Volver") }
            else Text("STICKER  /  AUDI", fontWeight = FontWeight.Black, letterSpacing = 2.sp, color = colors.primary)
            Spacer(Modifier.weight(1f))
            Text(if (editing) "${files.size} / 30" else if (pack != null) "${pack.stickers.size} / 30" else "${visible.size} paquetes")
        }
        when {
            pack != null -> Details(pack, folder, model)
            editing -> {
                Text("Nuevo paquete", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(name, { name = it.take(128) }, label = { Text("Nombre del paquete") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp))
                LinearProgressIndicator(progress = { files.size / 30f }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Recorte circular", Modifier.weight(1f)); Switch(circle, { circle = it })
                }
                if (kind == Kind.ANIMATED) {
                    Text("Primeros $seconds s de cada GIF o video")
                    Slider(seconds.toFloat(), { seconds = kotlin.math.round(it).toInt() }, valueRange = 1f..10f, steps = 8)
                }
                OutlinedButton(onClick = {
                    picker.launch(PickVisualMediaRequest(if (kind == Kind.STATIC) PickVisualMedia.ImageOnly else PickVisualMedia.ImageAndVideo))
                }, enabled = files.size < 30, modifier = Modifier.fillMaxWidth()) {
                    Text(if (kind == Kind.STATIC) "+ Añadir fotos" else "+ Añadir GIF o videos")
                }
                Text(if (files.isEmpty()) "Elige de 3 a 30 archivos" else "Toca una miniatura para quitarla", style = MaterialTheme.typography.bodySmall)
                LazyVerticalGrid(GridCells.Adaptive(88.dp), Modifier.weight(1f)) {
                    items(files, key = { it.toString() }) { uri ->
                        AsyncImage(uri, "Quitar archivo", Modifier.padding(4.dp).aspectRatio(1f).clip(if (circle) CircleShape else RoundedCornerShape(16.dp))
                            .background(colors.surfaceContainer).clickable { files = ArrayList(files - uri) },
                            contentScale = if (circle) androidx.compose.ui.layout.ContentScale.Crop else androidx.compose.ui.layout.ContentScale.Fit)
                    }
                }
                Button({ model.save(name, kind, files, circle, seconds) }, Modifier.fillMaxWidth().padding(bottom = 12.dp).height(54.dp),
                    enabled = name.isNotBlank() && files.size >= 3 && busy.isEmpty()) { Text("Guardar y revisar") }
            }
            else -> {
                Text("Mis stickers", fontSize = 36.sp, fontWeight = FontWeight.Black)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Kind.entries.forEach { option ->
                        FilterChip(kind == option, { kind = option }, label = { Text(if (option == Kind.STATIC) "Estáticos" else "▶ Animados") })
                    }
                }
                Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = colors.primaryContainer)) {
                    Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(if (kind == Kind.STATIC) "De foto a sticker" else "Dale movimiento", fontWeight = FontWeight.Bold, fontSize = 22.sp)
                            Button({ files = arrayListOf(); name = ""; editing = true }) { Text("+ Crear paquete") }
                        }
                        val tilt = remember { Animatable(0f) }
                        LaunchedEffect(kind) { tilt.snapTo(-24f); tilt.animateTo(12f, spring(dampingRatio = 0.42f)) }
                        Text(if (kind == Kind.STATIC) "😎" else "🚀", fontSize = 62.sp, modifier = Modifier.graphicsLayer { rotationZ = tilt.value })
                    }
                }
                AnimatedVisibility(visible.isEmpty()) {
                    Text("Aquí aparecerán tus paquetes. Se guardan solo en este dispositivo.", color = colors.onSurfaceVariant)
                }
                LazyVerticalGrid(GridCells.Adaptive(280.dp), Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(visible, key = { it.id }) { item ->
                        Card(onClick = { model.selected.value = item }, modifier = Modifier.animateItem(), shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.padding(16.dp)) {
                                Text(item.name, fontWeight = FontWeight.Bold, maxLines = 2)
                                Row { item.stickers.take(3).forEach { AsyncImage(File(folder, it.file), null, Modifier.size(68.dp)) } }
                                Text("${item.stickers.size} / 30   ·   Revisar y enviar  →", color = colors.primary)
                            }
                        }
                    }
                }
            }
        }
    }
    if (busy.isNotEmpty()) AlertDialog(onDismissRequest = {}, title = { Text(busy) }, text = { LinearProgressIndicator() },
        confirmButton = { if (busy.startsWith("Convirtiendo")) TextButton({ model.cancel() }) { Text("Cancelar") } })
    if (error.isNotEmpty()) AlertDialog(onDismissRequest = { model.error.value = "" }, text = { Text(error) },
        confirmButton = { TextButton({ model.error.value = "" }) { Text("Entendido") } })
}

@Composable
private fun ColumnScope.Details(pack: Pack, folder: File, model: StudioModel) {
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        result.data?.getStringExtra("validation_error")?.let { model.error.value = it }
    }
    fun send(target: String) {
        val intent = Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK").setPackage(target)
            .putExtra("sticker_pack_id", pack.id).putExtra("sticker_pack_name", pack.name)
            .putExtra("sticker_pack_authority", context.packageName + ".stickercontentprovider")
        try { launcher.launch(intent) } catch (e: android.content.ActivityNotFoundException) {
            model.error.value = "Esta versión de WhatsApp no está instalada o no admite la importación."
        }
    }
    Text(pack.name, fontWeight = FontWeight.Bold, fontSize = 26.sp, maxLines = 2)
    val sizes by produceState<Map<String, Long>>(emptyMap(), pack) {
        value = withContext(Dispatchers.IO) { (pack.stickers.map { it.file } + pack.tray).associateWith { File(folder, it).length() } }
    }
    Text("Bandeja: ${sizes[pack.tray] ?: "…"} bytes   ·   Versión ${pack.version}")
    LazyVerticalGrid(GridCells.Adaptive(104.dp), Modifier.weight(1f)) {
        items(pack.stickers) { sticker ->
            Column(Modifier.padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                AsyncImage(File(folder, sticker.file), sticker.description, Modifier.fillMaxWidth().aspectRatio(1f))
                Text(sizes[sticker.file]?.let { "%.2f KB".format(it / 1024.0) } ?: "…", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    val ready = sizes.isNotEmpty() && sizes.values.all { it > 0 }
    Button({ send("com.whatsapp") }, Modifier.fillMaxWidth(), enabled = ready) { Text("Añadir a WhatsApp") }
    OutlinedButton({ send("com.whatsapp.w4b") }, Modifier.fillMaxWidth(), enabled = ready) { Text("WhatsApp Business") }
    TextButton({ confirm = true }, Modifier.align(Alignment.CenterHorizontally)) { Text("Eliminar paquete", color = MaterialTheme.colorScheme.error) }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("¿Eliminar este paquete?") },
        text = { Text("Se borrarán los archivos locales. Esta acción no se puede deshacer.") },
        confirmButton = { TextButton({ confirm = false; model.delete(pack) }) { Text("Eliminar") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancelar") } })
}
