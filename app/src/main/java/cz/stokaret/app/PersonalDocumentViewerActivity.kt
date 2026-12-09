package cz.stokaret.app

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlinx.coroutines.flow.collect

/**
 * Dedicated secure Activity: unlike a Compose Dialog it owns the entire window
 * in landscape and cannot inherit an offset from the underlying portrait screen.
 */
class PersonalDocumentViewerActivity : androidx.fragment.app.FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        // Landscape viewer uses the full height instead of reserving an empty status-bar strip.
        if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        }
        val id = intent.getStringExtra("document_id") ?: run { finish(); return }
        val initialSide = intent.getStringExtra("document_side") ?: "front"
        val vault = PersonalVault(this)
        val doc = vault.load().firstOrNull { it.id == id } ?: run { finish(); return }
        setContent {
            var side by rememberSaveable { mutableStateOf(initialSide) }
            var scale by remember { mutableFloatStateOf(1f) }
            var pan by remember { mutableStateOf(Offset.Zero) }
            val image = remember(id, side) { vault.photo(id, side) }
            var swipeDistance by remember { mutableFloatStateOf(0f) }
            val slide = remember { Animatable(0f) }
            val screenWidth = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
            var transitioning by remember { mutableStateOf(false) }
            val transform = rememberTransformableState { zoomChange, panChange, _ ->
                val nextScale = (scale * zoomChange).coerceIn(1f, 6f)
                if (!transitioning && scale <= 1.01f && nextScale <= 1.01f && zoomChange == 1f) {
                    swipeDistance = (swipeDistance + panChange.x).coerceIn(-screenWidth, screenWidth)
                } else if (nextScale > 1.01f) {
                    swipeDistance = 0f
                }
                scale = nextScale
                pan = if (scale > 1f) pan + panChange else Offset.Zero
            }
            val pages = (listOfNotNull(if (doc.front) "front" else null, if (doc.back) "back" else null) +
                (1..doc.extraPhotos).map { "extra_$it" })
            fun changeSide(next: String) {
                if (next in pages) {
                    side = next
                    scale = 1f
                    pan = Offset.Zero
                    swipeDistance = 0f
                }
            }
            // Swipe is handled by the same gesture recognizer as pinch-to-zoom,
            // so a nested image gesture cannot consume it before side switching.
            LaunchedEffect(transform) {
                var wasTransforming = false
                snapshotFlow { transform.isTransformInProgress }.collect { active ->
                    if (wasTransforming && !active) {
                        val distance = swipeDistance
                        swipeDistance = 0f
                        val index = pages.indexOf(side)
                        val next = pages.getOrNull(index + if (distance < 0f) 1 else -1)
                        if (abs(distance) > 75f && scale <= 1.01f &&
                            next != null && next != side) {
                            transitioning = true
                            slide.snapTo(distance.coerceIn(-screenWidth, screenWidth))
                            slide.animateTo(if (distance < 0f) -screenWidth else screenWidth, tween(180))
                            changeSide(next)
                            slide.snapTo(if (distance < 0f) screenWidth else -screenWidth)
                            slide.animateTo(0f, tween(200))
                            transitioning = false
                        } else {
                            slide.snapTo(distance.coerceIn(-screenWidth, screenWidth))
                            slide.animateTo(0f, tween(170))
                        }
                    }
                    wasTransforming = active
                }
            }
            val context = LocalContext.current
            fun share() {
                val bitmap = image ?: return
                runCatching {
                    val folder = File(context.cacheDir, "personal_share").apply { mkdirs() }
                    val output = File(folder, "document_${UUID.randomUUID()}.jpg")
                    output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", output)
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                        type = "image/jpeg"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }, "Sdílet"))
                }
            }
            BackHandler { finish() }
            Column(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.safeDrawing)) {
                Row(
                    Modifier.fillMaxWidth().background(Color(0xFF161616))
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val buttonColors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1565C0), contentColor = Color.White,
                        disabledContainerColor = Color(0xFF414141), disabledContentColor = Color.LightGray
                    )
                    Button(
                        onClick = { changeSide("front") }, enabled = doc.front,
                        modifier = Modifier.weight(1f), colors = buttonColors,
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
                    ) { Text("◀ Přední", maxLines = 1) }
                    Button(
                        onClick = { changeSide("back") }, enabled = doc.back,
                        modifier = Modifier.weight(1f), colors = buttonColors,
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
                    ) { Text("Zadní ▶", maxLines = 1) }
                    if (doc.extraPhotos > 0) {
                        Text("${pages.indexOf(side) + 1}/${pages.size}", color = Color.White)
                    }
                    IconButton(onClick = { share() }, enabled = image != null,
                        modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Filled.Share, contentDescription = "Sdílet",
                            tint = if (image != null) Color.White else Color.Gray)
                    }
                    TextButton(onClick = { finish() }, contentPadding = PaddingValues(horizontal = 3.dp)) {
                        Text("Zavřít", color = Color.White, maxLines = 1)
                    }
                }
                Box(
                    Modifier.fillMaxWidth().weight(1f).clipToBounds(),
                    contentAlignment = Alignment.Center
                ) {
                    if (image != null) Image(
                        image.asImageBitmap(), contentDescription = null,
                        modifier = Modifier.fillMaxSize().clipToBounds()
                            .transformable(transform)
                            .graphicsLayer(
                                scaleX = scale, scaleY = scale,
                                translationX = pan.x + if (transitioning) slide.value else swipeDistance,
                                translationY = pan.y
                            ),
                        contentScale = ContentScale.Fit
                    )
                }
            }
        }
    }
}
