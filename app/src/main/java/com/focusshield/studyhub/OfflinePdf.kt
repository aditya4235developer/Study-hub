package com.focusshield.studyhub

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

internal object OfflinePdfStore {
    private val client = OkHttpClient()

    fun fileFor(context: Context, url: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(File(context.filesDir, "offline_pdfs").also { it.mkdirs() }, "$digest.pdf")
    }

    fun download(context: Context, url: String, onProgress: (Float) -> Unit): File {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "PDF download failed (HTTP ${response.code})." }
            val body = response.body ?: error("The PDF response was empty.")
            val destination = fileFor(context, url)
            val temporary = File(destination.parentFile, "${destination.name}.part")
            try {
                body.byteStream().use { input ->
                    temporary.outputStream().buffered().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var read: Int
                        var received = 0L
                        val total = body.contentLength()
                        while (input.read(buffer).also { read = it } >= 0) {
                            if (read == 0) continue
                            output.write(buffer, 0, read)
                            received += read
                            onProgress(if (total > 0) (received.toFloat() / total).coerceIn(0f, 1f) else 0f)
                        }
                    }
                }
                check(temporary.length() > 0L) { "The downloaded PDF is empty." }
                check(temporary.renameTo(destination)) { "Could not save the PDF offline." }
                return destination
            } catch (failure: Exception) {
                temporary.delete()
                throw failure
            }
        }
    }
}

@Composable
internal fun PdfViewerScreen(path: String) {
    val file = remember(path) { File(path) }
    var pageCount by remember(path) { mutableIntStateOf(0) }
    var error by remember(path) { mutableStateOf("") }
    LaunchedEffect(path) {
        val result = runCatching {
            withContext(Dispatchers.IO) {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                    PdfRenderer(descriptor).use { it.pageCount }
                }
            }
        }
        result.onSuccess { pageCount = it }
            .onFailure { error = it.message ?: "Could not open this PDF." }
    }
    when {
        error.isNotBlank() -> Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(20.dp))
        pageCount == 0 -> CircularProgressIndicator(modifier = Modifier.padding(24.dp))
        else -> Column(Modifier.fillMaxSize()) {
            Text("Page 1 / $pageCount  ·  Pinch to zoom", modifier = Modifier.padding(12.dp))
            LazyColumn(Modifier.fillMaxSize()) {
                items((0 until pageCount).toList()) { page ->
                    PdfPage(file, page, pageCount)
                }
            }
        }
    }
}

@Composable
private fun PdfPage(file: File, pageIndex: Int, pageCount: Int) {
    var bitmap by remember(file, pageIndex) { mutableStateOf<Bitmap?>(null) }
    var scale by remember(file, pageIndex) { mutableFloatStateOf(1f) }
    var error by remember(file, pageIndex) { mutableStateOf(false) }
    LaunchedEffect(file, pageIndex) {
        val result = runCatching {
            withContext(Dispatchers.IO) {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        renderer.openPage(pageIndex).use { page ->
                            Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888).also {
                                page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            }
                        }
                    }
                }
            }
        }
        result.onSuccess { bitmap = it }.onFailure { error = true }
    }
    DisposableEffect(bitmap) {
        onDispose { bitmap?.recycle() }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
        Text("Page ${pageIndex + 1} / $pageCount", modifier = Modifier.padding(bottom = 4.dp))
        bitmap?.let { rendered ->
            Image(
                bitmap = rendered.asImageBitmap(),
                contentDescription = "PDF page ${pageIndex + 1}",
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer(scaleX = scale, scaleY = scale)
                    .pointerInput(pageIndex) {
                        detectTransformGestures { _, _, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 4f)
                        }
                    }
            )
        } ?: if (error) {
            Text("Could not render page.", color = MaterialTheme.colorScheme.error)
        } else {
            CircularProgressIndicator(modifier = Modifier.padding(16.dp))
        }
    }
}
