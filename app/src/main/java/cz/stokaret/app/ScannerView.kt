@file:androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)

package cz.stokaret.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private val supportedFormats = intArrayOf(
    Barcode.FORMAT_EAN_13,
    Barcode.FORMAT_EAN_8,
    Barcode.FORMAT_CODE_128,
    Barcode.FORMAT_CODE_39,
    Barcode.FORMAT_UPC_A,
    Barcode.FORMAT_UPC_E,
    Barcode.FORMAT_ITF,
    Barcode.FORMAT_QR_CODE
)

private fun formatName(format: Int): String = when (format) {
    Barcode.FORMAT_EAN_13 -> "EAN_13"
    Barcode.FORMAT_EAN_8 -> "EAN_8"
    Barcode.FORMAT_CODE_39 -> "CODE_39"
    Barcode.FORMAT_UPC_A -> "UPC_A"
    Barcode.FORMAT_UPC_E -> "UPC_E"
    Barcode.FORMAT_ITF -> "ITF"
    Barcode.FORMAT_QR_CODE -> "QR_CODE"
    else -> "CODE_128"
}

internal data class GalleryCardCode(val value: String, val format: String)

/** Read an image locally, without camera permission or network access. */
internal suspend fun readCardCodesFromImage(context: Context, uri: Uri): List<GalleryCardCode> {
    val image = withContext(Dispatchers.IO) { InputImage.fromFilePath(context, uri) }
    return suspendCancellableCoroutine { continuation ->
        val scanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(supportedFormats.first(), *supportedFormats.drop(1).toIntArray())
                .build()
        )
        try {
            scanner.process(image).addOnCompleteListener { task ->
                try {
                    if (continuation.isActive) {
                        if (task.isSuccessful) {
                            val codes = task.result.orEmpty().mapNotNull { barcode ->
                                barcode.rawValue?.takeIf { it.isNotBlank() }?.let {
                                    GalleryCardCode(it, formatName(barcode.format))
                                }
                            }.distinct()
                            continuation.resume(codes)
                        } else {
                            continuation.resumeWithException(task.exception ?: IllegalStateException("Barcode scan failed"))
                        }
                    }
                } finally {
                    scanner.close()
                }
            }
        } catch (e: Exception) {
            scanner.close()
            if (continuation.isActive) continuation.resumeWithException(e)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    store: StorePreset,
    onBack: () -> Unit,
    onManual: () -> Unit,
    onScanned: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var customStoreName by remember(store.id) { mutableStateOf("") }
    val handled = remember { AtomicBoolean(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val scanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
                Barcode.FORMAT_ITF,
                Barcode.FORMAT_QR_CODE
            ).build()
        )
        runCatching { InputImage.fromFilePath(context, uri) }
            .onSuccess { image ->
                scanner.process(image)
                    .addOnSuccessListener { list ->
                        val code = list.firstOrNull { !it.rawValue.isNullOrBlank() }
                        if (code != null) {
                            if (store.id == "other" && customStoreName.isBlank()) errorText = "Nejdříve zadejte název obchodu."
                            else onScanned(code.rawValue!!, formatName(code.format), customStoreName.trim())
                        }
                        else errorText = "Na obrázku nebyl nalezen podporovaný čárový nebo QR kód."
                    }
                    .addOnFailureListener { errorText = "Obrázek se nepodařilo přečíst." }
            }
            .onFailure { errorText = "Obrázek se nepodařilo otevřít." }
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${tr("Naskenovat")} – ${store.name}") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (store.id == "other") {
                OutlinedTextField(
                    value = customStoreName,
                    onValueChange = { customStoreName = it },
                    label = { Text(tr("Název obchodu")) },
                    placeholder = { Text("např. Můj obchod") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black)) {
                if (hasPermission) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val previewView = PreviewView(ctx).apply {
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                            }
                            val providerFuture = ProcessCameraProvider.getInstance(ctx)
                            providerFuture.addListener({
                                val provider = providerFuture.get()
                                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                                val analysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                val scanner = BarcodeScanning.getClient(
                                    BarcodeScannerOptions.Builder().setBarcodeFormats(
                                        Barcode.FORMAT_EAN_13,
                                        Barcode.FORMAT_EAN_8,
                                        Barcode.FORMAT_CODE_128,
                                        Barcode.FORMAT_CODE_39,
                                        Barcode.FORMAT_UPC_A,
                                        Barcode.FORMAT_UPC_E,
                                        Barcode.FORMAT_ITF,
                                        Barcode.FORMAT_QR_CODE
                                    ).build()
                                )
                                val executor = Executors.newSingleThreadExecutor()
                                analysis.setAnalyzer(executor) { imageProxy ->
                                    val mediaImage = imageProxy.image
                                    if (mediaImage == null || handled.get()) {
                                        imageProxy.close()
                                        return@setAnalyzer
                                    }
                                    val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                    scanner.process(image)
                                        .addOnSuccessListener { barcodes ->
                                            val code = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }
                                            if (code != null && handled.compareAndSet(false, true)) {
                                                if (store.id == "other" && customStoreName.isBlank()) {
                                                    errorText = "Nejdříve zadejte název obchodu."
                                                    handled.set(false)
                                                } else {
                                                    onScanned(code.rawValue!!, formatName(code.format), customStoreName.trim())
                                                }
                                            }
                                        }
                                        .addOnCompleteListener { imageProxy.close() }
                                }
                                runCatching {
                                    provider.unbindAll()
                                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                                }.onFailure { errorText = "Fotoaparát se nepodařilo spustit." }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        }
                    )
                    Box(
                        Modifier.align(Alignment.Center).size(width = 300.dp, height = 240.dp)
                            .background(Color.Transparent)
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = Color.Transparent,
                            border = androidx.compose.foundation.BorderStroke(3.dp, Color.White),
                            shape = MaterialTheme.shapes.large
                        ) {}
                    }
                } else {
                    Text("Pro skenování povol přístup k fotoaparátu.", color = Color.White, modifier = Modifier.align(Alignment.Center))
                }
            }

            errorText?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp)) }

            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = { galleryLauncher.launch("image/*") }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Image, null)
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Galerie"))
                }
                Button(onClick = onManual, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Keyboard, null)
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Zadat ručně"))
                }
            }
        }
    }
}
