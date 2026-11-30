package org.disasterrelieveassistant.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.disasterrelieveassistant.core.event.BlobRef
import org.disasterrelieveassistant.core.event.PhotoRef
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.sync.blob.BlobStore
import java.io.ByteArrayOutputStream
import java.io.File
import org.disasterrelieveassistant.core.i18n.tr

/**
 * Foto's verkleinen en comprimeren (design D8): langste zijde max. 1600 px, JPEG ~75, metadata weg.
 * Daarnaast een voorvertoning van ~256 px die als kaarticoon en miniatuur dient.
 */
object PhotoProcessor {
    const val MAX_EDGE = 1600
    const val PREVIEW_EDGE = 256
    const val MAX_BYTES = 500 * 1024

    fun process(context: Context, uri: Uri, blobs: BlobStore): PhotoRef {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_EDGE) sample *= 2
        val decoded = context.contentResolver.openInputStream(uri)!!.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error(tr("Kan foto niet lezen"))
        val rotation = runCatching {
            context.contentResolver.openInputStream(uri)!!.use { s ->
                when (ExifInterface(s).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }
        }.getOrDefault(0f)
        val full = scale(decoded, MAX_EDGE, rotation)
        val preview = scale(full, PREVIEW_EDGE, 0f)
        val fullRef = blobs.put(jpegMax(full, MAX_BYTES))
        val previewRef = blobs.put(jpeg(preview, 70))
        return PhotoRef(fullRef, previewRef, System.currentTimeMillis())
    }

    fun processBytes(bytes: ByteArray, blobs: BlobStore): PhotoRef {
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        val full = scale(bmp, MAX_EDGE, 0f)
        return PhotoRef(blobs.put(jpegMax(full, MAX_BYTES)), blobs.put(jpeg(scale(full, PREVIEW_EDGE, 0f), 70)), System.currentTimeMillis())
    }

    private fun scale(src: Bitmap, maxEdge: Int, rotation: Float): Bitmap {
        val f = minOf(1f, maxEdge.toFloat() / maxOf(src.width, src.height))
        val m = Matrix().apply { postScale(f, f); if (rotation != 0f) postRotate(rotation) }
        return if (f == 1f && rotation == 0f) src else Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    /** JPEG ~75; bij zeer drukke foto's lager tot de foto onder [maxBytes] blijft. */
    private fun jpegMax(b: Bitmap, maxBytes: Int): ByteArray {
        var q = 75
        var out = jpeg(b, q)
        while (out.size > maxBytes && q > 30) { q -= 10; out = jpeg(b, q) }
        return out
    }

    private fun jpeg(b: Bitmap, q: Int): ByteArray = ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, q, it) }.toByteArray()
}

private val bitmapCache = LruCache<String, ImageBitmap>(48)

suspend fun loadBlobBitmap(repo: Repository, ref: BlobRef, maxEdge: Int = 2048): ImageBitmap? = withContext(Dispatchers.IO) {
    bitmapCache.get(ref.hash + maxEdge)?.let { return@withContext it }
    val f = repo.blobs.file(ref) ?: return@withContext null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
    BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
        ?.also { bitmapCache.put(ref.hash + maxEdge, it) }
}

/** Toont een blob-afbeelding, of een melding zolang die nog niet gesynchroniseerd is. */
@Composable
fun BlobImage(repo: Repository, ref: BlobRef, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    val version by repo.blobVersion.collectAsState()
    val bmp by produceState<ImageBitmap?>(null, ref.hash, version) { value = loadBlobBitmap(repo, ref) }
    val b = bmp
    if (b != null) {
        Image(b, null, modifier, contentScale = contentScale)
    } else {
        Box(modifier.background(Color(0x22000000)), contentAlignment = Alignment.Center) {
            Text(tr("Foto wordt nog\ngesynchroniseerd"), textAlign = TextAlign.Center, color = Color.Gray)
        }
    }
}

/**
 * Kiezen tussen camera en galerij; [onPhoto] krijgt de verwerkte foto. Het verwerken loopt in de scope van de
 * repository, zodat het niet afbreekt als het scherm tijdens het kiezen uit de compositie verdwijnt.
 */
@Composable
fun rememberPhotoPicker(repo: Repository, onPhoto: (PhotoRef) -> Unit, onError: (String) -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    var ask by remember { mutableStateOf(false) }
    var pendingUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val photoCallback by rememberUpdatedState(onPhoto)
    val errorCallback by rememberUpdatedState(onError)
    fun process(uri: Uri) {
        repo.scope.launch {
            val result = runCatching { PhotoProcessor.process(context.applicationContext, uri, repo.blobs) }
            withContext(Dispatchers.Main) {
                result.onSuccess { photoCallback(it) }.onFailure { errorCallback(it.message ?: tr("Foto mislukt")) }
            }
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) pendingUri?.let(::process) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> uri?.let(::process) }
    fun launchCamera() {
        val file = File(context.cacheDir, "camera-${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        pendingUri = uri
        runCatching { camera.launch(uri) }.onFailure { errorCallback(tr("Camera openen mislukt: %s", it.message)) }
    }
    // Het manifest vraagt CAMERA (voor QR-scannen); dan eist Android die toestemming ook voor de camera-app.
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) launchCamera() else errorCallback(tr("Zonder cameratoestemming kan geen foto gemaakt worden. Kies er een uit de galerij."))
    }
    if (ask) {
        AlertDialog(
            onDismissRequest = { ask = false },
            title = { Text(tr("Foto toevoegen")) },
            text = { Text(tr("Maak een nieuwe foto of kies er een uit de galerij.")) },
            confirmButton = {
                TextButton(onClick = {
                    ask = false
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) launchCamera()
                    else cameraPermission.launch(Manifest.permission.CAMERA)
                }) { Text(tr("Camera")) }
            },
            dismissButton = { TextButton(onClick = { ask = false; runCatching { gallery.launch("image/*") } }) { Text(tr("Galerij")) } },
        )
    }
    return { ask = true }
}

/** Gekozen foto die een herstart van de activity overleeft (bijv. als Android de app opruimt tijdens de camera). */
@Composable
fun rememberSaveablePhoto() = rememberSaveable(
    saver = androidx.compose.runtime.saveable.Saver<androidx.compose.runtime.MutableState<PhotoRef?>, String>(
        save = { st -> st.value?.let { kotlinx.serialization.json.Json.encodeToString(PhotoRef.serializer(), it) } ?: "" },
        restore = { str -> mutableStateOf(str.takeIf { it.isNotEmpty() }?.let { kotlinx.serialization.json.Json.decodeFromString(PhotoRef.serializer(), it) }) },
    ),
) { mutableStateOf<PhotoRef?>(null) }

/** Foto op volledig scherm met knijpen om te zoomen (spec map-markers "Foto op de kaart pinnen"). */
@Composable
fun PhotoViewScreen(repo: Repository, nav: Nav, photo: PhotoRef, title: String) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transform = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 8f)
        offset = if (scale == 1f) Offset.Zero else offset + pan
    }
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        SubScreenBar(title, nav::back)
        Box(Modifier.fillMaxSize().transformable(transform), contentAlignment = Alignment.Center) {
            BlobImage(
                repo, photo.full,
                Modifier.fillMaxSize().padding(4.dp).graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
                contentScale = ContentScale.Fit,
            )
        }
    }
}
