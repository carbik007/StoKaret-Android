package cz.stokaret.app

import android.app.Activity
import android.Manifest
import android.content.pm.PackageManager
import android.content.Context
import android.content.Intent
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.Matrix
import android.media.ExifInterface
import android.os.Bundle
import android.view.WindowManager
import androidx.biometric.BiometricPrompt
import androidx.biometric.BiometricManager
import androidx.fragment.app.FragmentActivity
import androidx.compose.ui.graphics.asImageBitmap
import android.provider.OpenableColumns
import android.app.DatePickerDialog
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.positionChange
import androidx.core.content.FileProvider
import androidx.core.content.ContextCompat
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.io.File
import java.util.*
import kotlinx.coroutines.CancellationException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class MainActivity : FragmentActivity() {
    private var incomingSharedCardJson by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingSharedCardJson = readSharedCardIntent(intent)
        enableEdgeToEdge()
        ExpiryReminderWorker.schedule(this)
        setContent { StokaretApp(incomingSharedCardJson) { incomingSharedCardJson = null } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingSharedCardJson = readSharedCardIntent(intent)
    }

    private fun readSharedCardIntent(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND || intent.type != "application/vnd.stokaret.card") return null
        val uri = if (android.os.Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION") intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        } ?: return null
        return runCatching { contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
    }
}

private val StokaretPurple = Color(0xFF6D28D9)
private val StokaretPurpleDark = Color(0xFF5420A8)
private val AppBackground = Color(0xFFF8F7FB)

val LocalLanguage = staticCompositionLocalOf { AppLanguage.CS }
val LocalOpenPersonal = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
fun tr(cs: String): String = Tr.t(LocalLanguage.current, cs)

@Composable
fun StokaretApp(incomingSharedCardJson: String? = null, onIncomingConsumed: () -> Unit = {}) {
    val context = LocalContext.current
    val repo = remember { CardRepository(context) }
    val appPrefs = remember { AppPreferences(context) }
    var cards by remember { mutableStateOf(repo.load()) }
    var language by remember { mutableStateOf(appPrefs.language()) }
    var cardColumns by remember { mutableIntStateOf(appPrefs.cardColumns()) }
    var appAccent by remember { mutableStateOf(appPrefs.accent()) }
    var themeMode by remember { mutableStateOf(appPrefs.themeMode()) }
    var ownerName by remember { mutableStateOf(appPrefs.ownerName()) }
    var maximizeCardBrightness by remember { mutableStateOf(appPrefs.maximizeCardBrightness()) }
    var screen by remember { mutableStateOf<AppScreen>(AppScreen.Home) }
    var snackbar by remember { mutableStateOf<String?>(null) }
    var personalUnlocked by remember { mutableStateOf(false) }
    val activity = context as FragmentActivity
    val vault = remember { PersonalVault(context) }
    var documents by remember { mutableStateOf(vault.load()) }
    fun persistDocuments(items: List<PersonalVault.Document>) {
        vault.save(items); documents = items
        ExpiryReminderWorker.schedule(context)
    }
    fun openPersonal() {
        personalUnlocked = false
        screen = AppScreen.Personal
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(context), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { personalUnlocked = true }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { screen = AppScreen.Home }
        })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("StoKaret – Osobní")
            .setSubtitle("Ověřte totožnost pro přístup k dokladům")
            .setAllowedAuthenticators(authenticators).build())
    }
    DisposableEffect(screen) {
        if (screen == AppScreen.Personal) activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else { personalUnlocked = false; activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        onDispose { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    fun persist(newCards: List<LoyaltyCard>) {
        cards = newCards
        repo.save(newCards)
    }

    BackHandler(enabled = screen != AppScreen.Home) {
        screen = when (val current = screen) {
            AppScreen.Home -> AppScreen.Home
            AppScreen.Stores, AppScreen.Backup, AppScreen.Settings, AppScreen.Personal -> AppScreen.Home
            is AppScreen.Scanner -> AppScreen.Stores
            is AppScreen.Manual -> AppScreen.Scanner(current.store)
            is AppScreen.Detail -> AppScreen.Home
            is AppScreen.Reorder -> AppScreen.Home
        }
    }

    CompositionLocalProvider(LocalLanguage provides language, LocalOpenPersonal provides { openPersonal() }) {
        val accentColor = remember(appAccent) { Color(AndroidColor.parseColor(appAccent.hex)) }
        val systemDark = isSystemInDarkTheme()
        val useDarkTheme = when (themeMode) {
            AppThemeMode.DARK -> true
            AppThemeMode.LIGHT -> false
            AppThemeMode.SYSTEM -> systemDark
        }
        val scheme = if (useDarkTheme) {
            darkColorScheme(
                primary = accentColor,
                secondary = accentColor,
                tertiary = accentColor,
                background = Color(0xFF111217),
                surface = Color(0xFF1B1C22),
                surfaceVariant = Color(0xFF24262D),
                onPrimary = Color.White
            )
        } else {
            lightColorScheme(
                primary = accentColor,
                secondary = accentColor,
                tertiary = accentColor,
                background = AppBackground,
                surface = Color.White,
                onPrimary = Color.White
            )
        }
        MaterialTheme(colorScheme = scheme) {
            AutomaticUpdatePrompt() 
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                when (val s = screen) {
                    AppScreen.Home -> HomeScreen(
                        cards = cards,
                        cardColumns = cardColumns,
                        onAdd = { screen = AppScreen.Stores },
                        onSettings = { screen = AppScreen.Settings },
                        onBackup = { screen = AppScreen.Backup },
                        onOpen = { screen = AppScreen.Detail(it.id) },
                        onReorder = { screen = AppScreen.Reorder(it.id) },
                        onToggleFavorite = { card -> persist(cards.map { if (it.id == card.id) it.copy(favorite = !it.favorite) else it }) },
                        onDelete = { card -> persist(cards.filterNot { it.id == card.id }) }
                    )

                    AppScreen.Stores -> StorePickerScreen(
                        onCards = { screen = AppScreen.Home },
                        onBackup = { screen = AppScreen.Backup },
                        onSettings = { screen = AppScreen.Settings },
                        onSelected = { screen = AppScreen.Scanner(it) }
                    )

                    is AppScreen.Scanner -> ScannerScreen(
                        store = s.store,
                        onBack = { screen = AppScreen.Stores },
                        onManual = { screen = AppScreen.Manual(s.store) },
                        onScanned = { value, format, scannedStoreName ->
                            val resolvedStoreName = if (s.store.id == "other") scannedStoreName.ifBlank { s.store.name } else s.store.name
                            val card = LoyaltyCard(
                                id = UUID.randomUUID().toString(),
                                storeId = s.store.id,
                                storeName = resolvedStoreName,
                                colorHex = s.store.colorHex,
                                badge = if (s.store.id == "other") resolvedStoreName.take(2).uppercase().ifBlank { "+" } else s.store.badge,
                                cardNumber = value,
                                barcodeFormat = format
                            )
                            persist(cards + card)
                            screen = AppScreen.Detail(card.id)
                        }
                    )

                    is AppScreen.Manual -> ManualEntryScreen(
                        store = s.store,
                        onBack = { screen = AppScreen.Scanner(s.store) },
                        onSave = { number, format, customName, customColor, note, customLogoPath, frontPhotoPath, backPhotoPath ->
                            val card = LoyaltyCard(
                                id = UUID.randomUUID().toString(),
                                storeId = s.store.id,
                                storeName = customName.ifBlank { s.store.name },
                                colorHex = customColor.ifBlank { s.store.colorHex },
                                badge = if (s.store.id == "other") customName.take(2).uppercase().ifBlank { "+" } else s.store.badge,
                                cardNumber = number,
                                barcodeFormat = format,
                                customName = note,
                                customLogoPath = customLogoPath,
                                frontPhotoPath = frontPhotoPath,
                                backPhotoPath = backPhotoPath
                            )
                            persist(cards + card)
                            screen = AppScreen.Detail(card.id)
                        }
                    )

                    is AppScreen.Detail -> {
                        val card = cards.firstOrNull { it.id == s.cardId }
                        if (card == null) screen = AppScreen.Home
                        else CardDetailScreen(
                            card = card,
                            ownerName = ownerName,
                            maximizeBrightness = maximizeCardBrightness,
                            onBack = { screen = AppScreen.Home },
                            onUpdate = { updated -> persist(cards.map { if (it.id == updated.id) updated else it }) },
                            onDelete = {
                                persist(cards.filterNot { it.id == card.id })
                                screen = AppScreen.Home
                            }
                        )
                    }

                    is AppScreen.Reorder -> ReorderScreen(
                        cards = cards,
                        selectedCardId = s.cardId,
                        onBack = { screen = AppScreen.Home },
                        onCardsChanged = { persist(it) }
                    )

                    AppScreen.Personal -> PersonalScreen(
                        unlocked = personalUnlocked, documents = documents, vault = vault,
                        onChange = { persistDocuments(it) },
                        onCards = { screen = AppScreen.Home },
                        onAdd = { screen = AppScreen.Stores },
                        onPersonal = { openPersonal() },
                        onSettings = { screen = AppScreen.Settings }
                    )

                    AppScreen.Backup -> BackupScreen(
                        cards = cards,
                        repo = repo,
                        onCards = { screen = AppScreen.Home },
                        onAdd = { screen = AppScreen.Stores },
                        onSettings = { screen = AppScreen.Settings },
                        onImported = {
                            persist(it)
                            snackbar = "Záloha byla obnovena."
                        }
                    )

                    AppScreen.Settings -> SettingsScreen(
                        language = language,
                        cardColumns = cardColumns,
                        appAccent = appAccent,
                        themeMode = themeMode,
                        ownerName = ownerName,
                        maximizeCardBrightness = maximizeCardBrightness,
                        onMaximizeCardBrightnessChanged = {
                            maximizeCardBrightness = it
                            appPrefs.setMaximizeCardBrightness(it)
                        },
                        onOwnerNameChanged = {
                            ownerName = it
                            appPrefs.setOwnerName(it)
                        },
                        onThemeModeChanged = {
                            themeMode = it
                            appPrefs.setThemeMode(it)
                        },
                        onAccentChanged = {
                            appAccent = it
                            appPrefs.setAccent(it)
                        },
                        onCardColumnsChanged = {
                            cardColumns = it
                            appPrefs.setCardColumns(it)
                        },
                        onLanguageChanged = {
                            language = it
                            appPrefs.setLanguage(it)
                        },
                        onCards = { screen = AppScreen.Home },
                        onAdd = { screen = AppScreen.Stores },
                        onBackup = { screen = AppScreen.Settings },
                        backupCards = cards,
                        backupRepo = repo,
                        onBackupImported = {
                            persist(it)
                            snackbar = "Záloha byla obnovena."
                        }
                    )
                }
            }

            if (incomingSharedCardJson != null) {
                val sharedName = remember(incomingSharedCardJson) {
                    runCatching { org.json.JSONObject(incomingSharedCardJson).getJSONObject("card").optString("storeName", "Karta") }.getOrDefault("Karta")
                }
                AlertDialog(
                    onDismissRequest = onIncomingConsumed,
                    title = { Text(tr("Přidat sdílenou kartu?")) },
                    text = { Text(sharedName) },
                    confirmButton = {
                        TextButton(onClick = {
                            runCatching { repo.importSharedCard(incomingSharedCardJson) }.onSuccess { imported ->
                                persist(cards + imported)
                                screen = AppScreen.Detail(imported.id)
                                snackbar = Tr.t(language, "Sdílená karta byla přidána.")
                            }
                            onIncomingConsumed()
                        }) { Text(tr("Přidat kartu")) }
                    },
                    dismissButton = { TextButton(onClick = onIncomingConsumed) { Text(tr("Zrušit")) } }
                )
            }

            snackbar?.let { message ->
                LaunchedEffect(message) {
                    kotlinx.coroutines.delay(2200)
                    snackbar = null
                }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    Snackbar(Modifier.padding(16.dp)) { Text(message) }
                }
            }
        }
    }
}

@Composable
private fun MainBottomBar(
    selected: Int,
    onCards: () -> Unit,
    onAdd: () -> Unit,
    onBackup: () -> Unit,
    onSettings: () -> Unit
) {
    val openPersonal = LocalOpenPersonal.current
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 10.dp
    ) {
        NavigationBarItem(selected = selected == 0, onClick = onCards, icon = { Icon(Icons.Outlined.CreditCard, null) }, label = { Text(tr("Karty")) })
        NavigationBarItem(selected = selected == 1, onClick = onAdd, icon = { Icon(Icons.Default.AddCard, null) }, label = { Text(tr("Přidat")) })
        NavigationBarItem(selected = selected == 2, onClick = openPersonal, icon = { Icon(Icons.Default.Badge, null) }, label = { Text(tr("Osobní")) })
        NavigationBarItem(selected = selected == 3, onClick = onSettings, icon = { Icon(Icons.Default.Settings, null) }, label = { Text(tr("Nastavení")) })
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun HomeScreen(
    cards: List<LoyaltyCard>,
    cardColumns: Int,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
    onBackup: () -> Unit,
    onOpen: (LoyaltyCard) -> Unit,
    onReorder: (LoyaltyCard) -> Unit,
    onToggleFavorite: (LoyaltyCard) -> Unit,
    onDelete: (LoyaltyCard) -> Unit
) {
    var menuCard by remember { mutableStateOf<LoyaltyCard?>(null) }
    var query by remember { mutableStateOf("") }
    val visibleCards = cards.filter {
        query.isBlank() || it.storeName.contains(query, true) || it.customName.contains(query, true)
    }.sortedByDescending { it.favorite }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("StoKaret", fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
                        Text(
                            text = if (cards.size == 1) "1 uložená karta" else "${cards.size} uložených karet",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    FilledTonalIconButton(onClick = onSettings) { Icon(Icons.Default.Settings, tr("Nastavení")) }
                    Spacer(Modifier.width(4.dp))
                    FilledIconButton(onClick = onAdd) { Icon(Icons.Default.Add, tr("Přidat kartu")) }
                    Spacer(Modifier.width(8.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        bottomBar = { MainBottomBar(0, onCards = {}, onAdd = onAdd, onBackup = onBackup, onSettings = onSettings) }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                placeholder = { Text(tr("Hledat karty")) },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(30.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = Color.Transparent,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    focusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )

            val shoppingCards = cards.filter { it.shoppingItems.isNotEmpty() }
            if (shoppingCards.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ShoppingCart, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Nákupní seznam"), fontWeight = FontWeight.Bold)
                        }
                        shoppingCards.forEach { shoppingCard ->
                            Text(
                                "${shoppingCard.storeName} (${shoppingCard.shoppingItems.size}) – ${shoppingCard.shoppingItems.joinToString(", ")}",
                                modifier = Modifier.fillMaxWidth().clickable { onOpen(shoppingCard) }.padding(vertical = 3.dp),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 2
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            if (cards.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Outlined.CreditCard, null, modifier = Modifier.size(76.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(18.dp))
                    Text("Zatím tu není žádná karta", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("Přidej první věrnostní kartu naskenováním čárového kódu.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(22.dp))
                    Button(onClick = onAdd) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text(tr("Přidat kartu")) }
                }
            } else if (visibleCards.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Žádná karta neodpovídá hledání.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(cardColumns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 20.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(visibleCards, key = { it.id }) { card ->
                        LoyaltyCardTile(
                            card = card,
                            modifier = Modifier.combinedClickable(
                                onClick = { onOpen(card) },
                                onLongClick = { menuCard = card }
                            )
                        )
                    }
                }
            }
        }
    }

    menuCard?.let { card ->
        ModalBottomSheet(onDismissRequest = { menuCard = null }) {
            Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Text(card.storeName, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                if (card.customName.isNotBlank()) {
                    Text(card.customName, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp))
                }
                ListItem(
                    headlineContent = { Text(tr("Změnit pozici")) },
                    leadingContent = { Icon(Icons.Default.SwapVert, null, tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable { menuCard = null; onReorder(card) }
                )
                ListItem(
                    headlineContent = { Text(if (card.favorite) tr("Odebrat z oblíbených") else tr("Přidat do oblíbených")) },
                    leadingContent = { Icon(if (card.favorite) Icons.Default.Star else Icons.Default.StarBorder, null, tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable { onToggleFavorite(card); menuCard = null }
                )
                ListItem(
                    headlineContent = { Text(tr("Smazat kartu"), color = MaterialTheme.colorScheme.error) },
                    leadingContent = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.clickable { onDelete(card); menuCard = null }
                )
            }
        }
    }
}

@Composable
private fun LoyaltyCardTile(card: LoyaltyCard, modifier: Modifier = Modifier) {
    val bg = cardDisplayColor(card)
    Card(
        modifier = modifier.aspectRatio(1.58f),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Box(Modifier.fillMaxSize().background(bg)) {
            val frontBmp = remember(card.frontPhotoPath) {
                if (card.frontPhotoPath.isNotBlank()) runCatching { BitmapFactory.decodeFile(card.frontPhotoPath) }.getOrNull() else null
            }
            if (frontBmp != null) {
                Image(
                    bitmap = frontBmp.asImageBitmap(),
                    contentDescription = card.storeName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
                    BrandLogo(card.storeId, card.storeName, bg, large = true, customLogoPath = card.customLogoPath)
                }
            }
            if (card.favorite) {
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd).padding(7.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = if (frontBmp != null) .28f else 0f)
                ) {
                    Icon(
                        Icons.Default.Star,
                        null,
                        tint = if (frontBmp != null || bg.luminance() <= .65f) Color.White.copy(alpha = .98f) else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(if (frontBmp != null) 3.dp else 0.dp).size(19.dp)
                    )
                }
            }
            if (card.customName.isNotBlank()) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 7.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = .96f)
                ) {
                    Text(
                        card.customName,
                        color = Color(0xFF18151F),
                        fontSize = 12.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StorePickerScreen(onCards: () -> Unit, onBackup: () -> Unit, onSettings: () -> Unit, onSelected: (StorePreset) -> Unit) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Vše") }
    val categories = listOf("Vše") + Stores.presets.map { it.category }.distinct()
    val filtered = Stores.presets.filter {
        (category == "Vše" || it.category == category) && it.name.contains(query, ignoreCase = true)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { PurpleTopBar(tr("Přidat kartu"), onCards) },
        bottomBar = { MainBottomBar(1, onCards = onCards, onAdd = {}, onBackup = onBackup, onSettings = onSettings) }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                placeholder = { Text(tr("Hledat obchod")) },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(30.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = Color.Transparent,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    focusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )
            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { c ->
                    FilterChip(selected = category == c, onClick = { category = c }, label = { Text(if (c == "Vše") tr("Vše") else categoryLabel(c, LocalLanguage.current)) })
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { store -> StoreTile(store) { onSelected(store) } }
            }
        }
    }
}

@Composable
private fun StoreTile(store: StorePreset, onClick: () -> Unit) {
    val bg = parseColor(store.colorHex, StokaretPurple)
    Card(
        Modifier.fillMaxWidth().aspectRatio(1.65f).clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Box(Modifier.fillMaxSize().background(bg).padding(8.dp), contentAlignment = Alignment.Center) {
            BrandLogo(store.id, store.name, bg, large = false)
            if (store.id == "other") {
                Text(
                    tr("Jiná karta"),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp),
                    color = if (bg.luminance() > .55f) Color.Black else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualEntryScreen(
    store: StorePreset,
    onBack: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String) -> Unit
) {
    var number by rememberSaveable { mutableStateOf("") }
    var format by rememberSaveable { mutableStateOf("CODE_128") }
    var customName by rememberSaveable { mutableStateOf("") }
    var customColor by rememberSaveable { mutableStateOf("#607D8B") }
    var note by rememberSaveable { mutableStateOf("") }
    val formats = listOf("CODE_128", "EAN_13", "EAN_8", "CODE_39", "UPC_A", "UPC_E", "ITF", "QR_CODE")
    var formatMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var customLogoPath by rememberSaveable { mutableStateOf("") }
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) customLogoPath = saveCustomLogo(context, uri) ?: customLogoPath
    }
    var galleryCodeUri by remember { mutableStateOf<Uri?>(null) }
    var galleryCodeChoices by remember { mutableStateOf<List<GalleryCardCode>>(emptyList()) }
    var galleryCodeMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var galleryCodeError by rememberSaveable { mutableStateOf(false) }
    fun applyGalleryCode(code: GalleryCardCode) {
        number = code.value
        format = code.format
        galleryCodeChoices = emptyList()
        galleryCodeError = false
        galleryCodeMessage = "Kód načten. Zkontrolujte číslo karty a typ kódu."
    }
    val codeGalleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            galleryCodeMessage = null
            galleryCodeChoices = emptyList()
            galleryCodeUri = uri
        }
    }
    LaunchedEffect(galleryCodeUri) {
        val uri = galleryCodeUri ?: return@LaunchedEffect
        try {
            val codes = readCardCodesFromImage(context, uri)
            when (codes.size) {
                0 -> {
                    galleryCodeError = true
                    galleryCodeMessage = "Na obrázku nebyl nalezen podporovaný čárový nebo QR kód."
                }
                1 -> applyGalleryCode(codes.first())
                else -> galleryCodeChoices = codes
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            galleryCodeError = true
            galleryCodeMessage = "Obrázek se nepodařilo přečíst."
        } finally {
            galleryCodeUri = null
        }
    }
    var frontPhotoPath by rememberSaveable { mutableStateOf("") }
    var backPhotoPath by rememberSaveable { mutableStateOf("") }
    var pendingFrontPath by rememberSaveable { mutableStateOf("") }
    var pendingBackPath by rememberSaveable { mutableStateOf("") }
    var cropPhotoPath by rememberSaveable { mutableStateOf("") }
    var cropPhotoSide by rememberSaveable { mutableStateOf("") }
    val frontPhotoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && pendingFrontPath.isNotBlank()) {
            normalizeCardPhotoOrientation(pendingFrontPath)
            cropPhotoPath = pendingFrontPath
            cropPhotoSide = "front"
        } else if (pendingFrontPath.isNotBlank()) File(pendingFrontPath).delete()
        pendingFrontPath = ""
    }
    val backPhotoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && pendingBackPath.isNotBlank()) {
            normalizeCardPhotoOrientation(pendingBackPath)
            cropPhotoPath = pendingBackPath
            cropPhotoSide = "back"
        } else if (pendingBackPath.isNotBlank()) File(pendingBackPath).delete()
        pendingBackPath = ""
    }
    var pendingPermissionSide by rememberSaveable { mutableStateOf("") }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            when (pendingPermissionSide) {
                "front" -> {
                    val pair = createCardPhotoTarget(context, "front")
                    pendingFrontPath = pair.first
                    frontPhotoLauncher.launch(pair.second)
                }
                "back" -> {
                    val pair = createCardPhotoTarget(context, "back")
                    pendingBackPath = pair.first
                    backPhotoLauncher.launch(pair.second)
                }
            }
        }
        pendingPermissionSide = ""
    }
    fun requestCardPhoto(side: String) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            if (side == "front") {
                val pair = createCardPhotoTarget(context, "front")
                pendingFrontPath = pair.first
                frontPhotoLauncher.launch(pair.second)
            } else {
                val pair = createCardPhotoTarget(context, "back")
                pendingBackPath = pair.first
                backPhotoLauncher.launch(pair.second)
            }
        } else {
            pendingPermissionSide = side
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { PurpleTopBar("Zadat kartu ručně", onBack) }) { padding ->
        Column(Modifier.padding(padding).padding(16.dp).fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.fillMaxWidth().height(105.dp).background(parseColor(if (store.id == "other") customColor else store.colorHex, StokaretPurple), RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
                BrandLogo(store.id, store.name, parseColor(if (store.id == "other") customColor else store.colorHex, StokaretPurple), large = true, customLogoPath = customLogoPath)
            }
            if (store.id == "other") {
                OutlinedTextField(value = customName, onValueChange = { customName = it }, label = { Text(tr("Název obchodu")) }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text))
                OutlinedTextField(customColor, { customColor = it }, label = { Text(tr("Barva (#RRGGBB)")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { logoPicker.launch("image/*") }, modifier = Modifier.weight(1f)) {
                        Text(if (customLogoPath.isBlank()) tr("Nahrát vlastní logo") else tr("Změnit vlastní logo"))
                    }
                    if (customLogoPath.isNotBlank()) {
                        TextButton(onClick = { customLogoPath = "" }) { Text(tr("Odebrat")) }
                    }
                }
                Text("Vyfotit fyzickou kartu", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("Volitelně můžete uložit fotografii přední i zadní strany karty.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CardPhotoCapture(
                        label = tr("Přední strana"),
                        photoPath = frontPhotoPath,
                        modifier = Modifier.weight(1f),
                        onCapture = { requestCardPhoto("front") },
                        onRemove = { if (frontPhotoPath.isNotBlank()) File(frontPhotoPath).delete(); frontPhotoPath = "" }
                    )
                    CardPhotoCapture(
                        label = tr("Zadní strana"),
                        photoPath = backPhotoPath,
                        modifier = Modifier.weight(1f),
                        onCapture = { requestCardPhoto("back") },
                        onRemove = { if (backPhotoPath.isNotBlank()) File(backPhotoPath).delete(); backPhotoPath = "" }
                    )
                }
            } else {
                Text(tr("Fotografie fyzické karty"), fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CardPhotoCapture(tr("Přední strana"), frontPhotoPath, Modifier.weight(1f), { requestCardPhoto("front") }, { if (frontPhotoPath.isNotBlank()) File(frontPhotoPath).delete(); frontPhotoPath = "" })
                    CardPhotoCapture(tr("Zadní strana"), backPhotoPath, Modifier.weight(1f), { requestCardPhoto("back") }, { if (backPhotoPath.isNotBlank()) File(backPhotoPath).delete(); backPhotoPath = "" })
                }
            }
            Button(
                onClick = { codeGalleryPicker.launch("image/*") },
                enabled = galleryCodeUri == null,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (galleryCodeUri != null) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Image, contentDescription = null)
                }
                Spacer(Modifier.width(8.dp))
                Text(tr(if (galleryCodeUri != null) "Načítám kód…" else "Načíst EAN / QR z galerie"))
            }
            galleryCodeMessage?.let { message ->
                Text(tr(message), color = if (galleryCodeError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
            OutlinedTextField(note, { note = it }, label = { Text(tr("Poznámka ke kartě")) }, placeholder = { Text("např. Firemní karta") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(number, { number = it.trim() }, enabled = galleryCodeUri == null, label = { Text(tr("Číslo karty")) }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii))
            ExposedDropdownMenuBox(expanded = formatMenu, onExpandedChange = { if (galleryCodeUri == null) formatMenu = !formatMenu }) {
                OutlinedTextField(value = format, onValueChange = {}, readOnly = true, label = { Text(tr("Typ čárového kódu")) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(formatMenu) }, modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth())
                ExposedDropdownMenu(expanded = formatMenu, onDismissRequest = { formatMenu = false }) {
                    formats.forEach { f -> DropdownMenuItem(text = { Text(f) }, onClick = { format = f; formatMenu = false }) }
                }
            }
            Button(
                onClick = { onSave(number, format, customName, customColor, note, customLogoPath, frontPhotoPath, backPhotoPath) },
                enabled = galleryCodeUri == null && number.isNotBlank() && (store.id != "other" || customName.isNotBlank()),
                modifier = Modifier.fillMaxWidth()
            ) { Text(tr("Uložit kartu")) }
        }
    }

    if (galleryCodeChoices.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { galleryCodeChoices = emptyList() },
            title = { Text(tr("Vyberte kód z obrázku")) },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(galleryCodeChoices) { code ->
                        OutlinedButton(onClick = { applyGalleryCode(code) }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(code.format, fontWeight = FontWeight.Bold)
                                Text(code.value)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { galleryCodeChoices = emptyList() }) { Text(tr("Zrušit")) } }
        )
    }

    if (cropPhotoPath.isNotBlank()) {
        CardPhotoCropDialog(
            photoPath = cropPhotoPath,
            onCancel = {
                File(cropPhotoPath).delete()
                cropPhotoPath = ""
                cropPhotoSide = ""
            },
            onConfirm = { centerX, centerY, zoom ->
                val path = cropPhotoPath
                if (cropCardPhoto(path, centerX, centerY, zoom)) {
                    if (cropPhotoSide == "front") {
                        if (frontPhotoPath.isNotBlank() && frontPhotoPath != path) File(frontPhotoPath).delete()
                        frontPhotoPath = path
                    } else if (cropPhotoSide == "back") {
                        if (backPhotoPath.isNotBlank() && backPhotoPath != path) File(backPhotoPath).delete()
                        backPhotoPath = path
                    }
                } else {
                    File(path).delete()
                }
                cropPhotoPath = ""
                cropPhotoSide = ""
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardDetailScreen(card: LoyaltyCard, ownerName: String, maximizeBrightness: Boolean, onBack: () -> Unit, onUpdate: (LoyaltyCard) -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    var detailPendingPhotoPath by rememberSaveable { mutableStateOf("") }
    var detailPendingPhotoSide by rememberSaveable { mutableStateOf("") }
    var detailCropPhotoPath by rememberSaveable { mutableStateOf("") }
    var detailCropPhotoSide by rememberSaveable { mutableStateOf("") }
    val detailPhotoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = detailPendingPhotoPath
        val side = detailPendingPhotoSide
        if (ok && path.isNotBlank()) {
            normalizeCardPhotoOrientation(path)
            detailCropPhotoPath = path
            detailCropPhotoSide = side
        } else if (path.isNotBlank()) File(path).delete()
        detailPendingPhotoPath = ""
        detailPendingPhotoSide = ""
    }
    var detailPermissionSide by rememberSaveable { mutableStateOf("") }
    fun launchDetailPhoto(side: String) {
        val pair = createCardPhotoTarget(context, side)
        detailPendingPhotoPath = pair.first
        detailPendingPhotoSide = side
        detailPhotoLauncher.launch(pair.second)
    }
    val detailCameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val side = detailPermissionSide
        detailPermissionSide = ""
        if (granted && side.isNotBlank()) launchDetailPhoto(side)
    }
    fun requestDetailPhoto(side: String) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) launchDetailPhoto(side)
        else {
            detailPermissionSide = side
            detailCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var editCardName by remember(card.id) { mutableStateOf(card.storeName) }
    var editNote by remember(card.id) { mutableStateOf(card.customName) }
    var editExpanded by rememberSaveable(card.id) { mutableStateOf(false) }
    var photosExpanded by rememberSaveable(card.id) { mutableStateOf(false) }
    var shoppingExpanded by rememberSaveable(card.id) { mutableStateOf(false) }
    var newShoppingItem by rememberSaveable(card.id) { mutableStateOf("") }
    var deleteExpanded by rememberSaveable(card.id) { mutableStateOf(false) }
    var fullDetailPhotoSide by rememberSaveable(card.id) { mutableStateOf("") }
    var showDelete by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    var bitmapError by remember { mutableStateOf<String?>(null) }
    val bitmap = remember(card.cardNumber, card.barcodeFormat) {
        runCatching { BarcodeUtils.generate(card.cardNumber, card.barcodeFormat) }
            .onFailure { bitmapError = "Tento typ kódu nelze zadaným číslem vygenerovat." }
            .getOrNull()
    }

    DisposableEffect(maximizeBrightness) {
        val activity = context.findActivity()
        val window = activity?.window
        val oldBrightness = window?.attributes?.screenBrightness ?: -1f
        if (maximizeBrightness && window != null) {
            window.attributes = window.attributes.apply { screenBrightness = 1f }
        }
        onDispose {
            if (maximizeBrightness && window != null) {
                window.attributes = window.attributes.apply { screenBrightness = oldBrightness }
            }
        }
    }

    if (showShare) {
        AlertDialog(
            onDismissRequest = { showShare = false },
            title = { Text(tr("Sdílet kartu")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(tr("Příjemce se StoKaret může kartu přímo importovat. Pro ostatní můžete vytvořit obrázek s logem, kódem a jménem vlastníka."))
                    OutlinedButton(onClick = { shareCardForStokaret(context, card, ownerName); showShare = false }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.AutoMirrored.Filled.Send, null); Spacer(Modifier.width(8.dp)); Text(tr("Pro uživatele StoKaret"))
                    }
                    Button(onClick = { shareCardAsImage(context, card, ownerName); showShare = false }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(contentColor = Color.White)) {
                        Icon(Icons.Default.Image, null); Spacer(Modifier.width(8.dp)); Text(tr("Sdílet jako obrázek"))
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showShare = false }) { Text(tr("Zrušit")) } }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(card.storeName, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                actions = {
                    FilledTonalIconButton(onClick = { showShare = true }) { Icon(Icons.Default.Share, tr("Sdílet")) }
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = { onUpdate(card.copy(favorite = !card.favorite)) }) {
                        Icon(
                            if (card.favorite) Icons.Default.Star else Icons.Default.StarBorder,
                            tr("Oblíbené"),
                            tint = if (card.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                val bg = cardDisplayColor(card)
                Card(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth().height(150.dp)) {
                    Box(Modifier.fillMaxSize().background(bg).padding(10.dp), contentAlignment = Alignment.Center) {
                        BrandLogo(card.storeId, card.storeName, bg, large = true, customLogoPath = card.customLogoPath)
                    }
                }
            }
            bitmap?.let { bmp ->
                item {
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = "Čárový kód", modifier = Modifier.fillMaxWidth().height(if (card.barcodeFormat == "QR_CODE") 280.dp else 180.dp).padding(14.dp), contentScale = ContentScale.Fit)
                    }
                }
            }
            bitmapError?.let { error -> item { Text(error, color = MaterialTheme.colorScheme.error) } }
            item {
                Text(card.cardNumber, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text(card.barcodeFormat.replace('_', ' '), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }

            item {
                DetailAccordionHeader(tr("Upravit kartu"), Icons.Default.Edit, editExpanded) {
                    editExpanded = !editExpanded
                }
            }
            if (editExpanded) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = editCardName, onValueChange = { editCardName = it }, label = { Text(tr("Název karty")) }, placeholder = { Text(card.storeName) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(value = editNote, onValueChange = { editNote = it }, label = { Text(tr("Poznámka ke kartě")) }, placeholder = { Text("např. moje karta, firemní karta…") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            if (card.storeId == "other") {
                                Text(tr("Fotografie fyzické karty"), fontWeight = FontWeight.SemiBold)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CardPhotoCapture(tr("Přední strana"), card.frontPhotoPath, Modifier.weight(1f), onCapture = { requestDetailPhoto("front") }, onRemove = {
                                        if (card.frontPhotoPath.isNotBlank()) File(card.frontPhotoPath).delete(); onUpdate(card.copy(frontPhotoPath = ""))
                                    })
                                    CardPhotoCapture(tr("Zadní strana"), card.backPhotoPath, Modifier.weight(1f), onCapture = { requestDetailPhoto("back") }, onRemove = {
                                        if (card.backPhotoPath.isNotBlank()) File(card.backPhotoPath).delete(); onUpdate(card.copy(backPhotoPath = ""))
                                    })
                                }
                            }
                            Button(onClick = {
                                val newName = editCardName.trim().ifBlank { card.storeName }
                                onUpdate(card.copy(storeName = newName, customName = editNote.trim()))
                                editExpanded = false
                            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(contentColor = Color.White)) {
                                Icon(Icons.Default.Save, null); Spacer(Modifier.width(8.dp)); Text(tr("Uložit změny"))
                            }
                        }
                    }
                }
            }

            item {
                DetailAccordionHeader(tr("Fotografie karty"), Icons.Default.PhotoCamera, photosExpanded) {
                    photosExpanded = !photosExpanded
                }
            }
            if (photosExpanded) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(tr("Klepnutím na náhled otevřete fotografii. Ve velkém náhledu ji lze přibližovat dvěma prsty."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Spacer(Modifier.height(10.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                DetailPhotoTile(title = tr("Přední strana"), photoPath = card.detailPhotoPath, modifier = Modifier.weight(1f), onCapture = { requestDetailPhoto("detail_front") }, onOpen = { fullDetailPhotoSide = "front" }, onRemove = {
                                    if (card.detailPhotoPath.isNotBlank()) File(card.detailPhotoPath).delete(); onUpdate(card.copy(detailPhotoPath = ""))
                                })
                                DetailPhotoTile(title = tr("Zadní strana"), photoPath = card.detailBackPhotoPath, modifier = Modifier.weight(1f), onCapture = { requestDetailPhoto("detail_back") }, onOpen = { fullDetailPhotoSide = "back" }, onRemove = {
                                    if (card.detailBackPhotoPath.isNotBlank()) File(card.detailBackPhotoPath).delete(); onUpdate(card.copy(detailBackPhotoPath = ""))
                                })
                            }
                        }
                    }
                }
            }

            item {
                DetailAccordionHeader(tr("Nákupní seznam"), Icons.Default.ShoppingCart, shoppingExpanded) {
                    shoppingExpanded = !shoppingExpanded
                }
            }
            if (shoppingExpanded) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tr("Poznamenejte si, co chcete koupit při příští návštěvě tohoto obchodu."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newShoppingItem, onValueChange = { newShoppingItem = it },
                                    modifier = Modifier.weight(1f), singleLine = true,
                                    label = { Text(tr("Přidat položku")) }
                                )
                                Spacer(Modifier.width(8.dp))
                                FilledIconButton(onClick = {
                                    val item = newShoppingItem.trim()
                                    if (item.isNotBlank()) { onUpdate(card.copy(shoppingItems = card.shoppingItems + item)); newShoppingItem = "" }
                                }) { Icon(Icons.Default.Add, null) }
                            }
                            if (card.shoppingItems.isEmpty()) {
                                Text(tr("Nákupní seznam je prázdný."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else card.shoppingItems.forEachIndexed { index, item ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.ShoppingCart, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(item, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { onUpdate(card.copy(shoppingItems = card.shoppingItems.filterIndexed { i, _ -> i != index })) }) {
                                        Icon(Icons.Default.Check, tr("Koupeno"), tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { onUpdate(card.copy(shoppingItems = card.shoppingItems.filterIndexed { i, _ -> i != index })) }) {
                                        Icon(Icons.Default.Delete, tr("Smazat"), tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                DetailAccordionHeader(tr("Smazat kartu"), Icons.Default.Delete, deleteExpanded, destructive = true) {
                    deleteExpanded = !deleteExpanded
                }
            }
            if (deleteExpanded) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(tr("Tato akce kartu trvale odstraní."), color = MaterialTheme.colorScheme.onErrorContainer)
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = { showDelete = true }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = Color.White)) {
                                Icon(Icons.Default.Delete, null); Spacer(Modifier.width(8.dp)); Text(tr("Smazat kartu"))
                            }
                        }
                    }
                }
            }
        }
    }

    if (fullDetailPhotoSide.isNotBlank()) {
        val fullPath = if (fullDetailPhotoSide == "back") card.detailBackPhotoPath else card.detailPhotoPath
        if (fullPath.isNotBlank()) {
            ZoomablePhotoDialog(
                title = if (fullDetailPhotoSide == "back") tr("Zadní strana") else tr("Přední strana"),
                photoPath = fullPath,
                onClose = { fullDetailPhotoSide = "" }
            )
        } else LaunchedEffect(fullDetailPhotoSide) { fullDetailPhotoSide = "" }
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text(tr("Smazat kartu")) },
            text = { Text(tr("Tato akce kartu trvale odstraní.")) },
            confirmButton = { TextButton(onClick = { showDelete = false; onDelete() }) { Text(tr("Smazat"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text(tr("Zrušit")) } }
        )
    }

    if (detailCropPhotoPath.isNotBlank()) {
        CardPhotoCropDialog(
            photoPath = detailCropPhotoPath,
            onCancel = { File(detailCropPhotoPath).delete(); detailCropPhotoPath = ""; detailCropPhotoSide = "" },
            onConfirm = { centerX, centerY, zoom ->
                val path = detailCropPhotoPath
                if (cropCardPhoto(path, centerX, centerY, zoom)) {
                    when (detailCropPhotoSide) {
                        "front" -> { if (card.frontPhotoPath.isNotBlank() && card.frontPhotoPath != path) File(card.frontPhotoPath).delete(); onUpdate(card.copy(frontPhotoPath = path)) }
                        "back" -> { if (card.backPhotoPath.isNotBlank() && card.backPhotoPath != path) File(card.backPhotoPath).delete(); onUpdate(card.copy(backPhotoPath = path)) }
                        "detail", "detail_front" -> { if (card.detailPhotoPath.isNotBlank() && card.detailPhotoPath != path) File(card.detailPhotoPath).delete(); onUpdate(card.copy(detailPhotoPath = path)) }
                        "detail_back" -> { if (card.detailBackPhotoPath.isNotBlank() && card.detailBackPhotoPath != path) File(card.detailBackPhotoPath).delete(); onUpdate(card.copy(detailBackPhotoPath = path)) }
                    }
                } else File(path).delete()
                detailCropPhotoPath = ""; detailCropPhotoSide = ""
            }
        )
    }
}

@Composable
private fun DetailAccordionHeader(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, expanded: Boolean, destructive: Boolean = false, onClick: () -> Unit) {
    val content = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = content)
            Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null, tint = content)
        }
    }
}

@Composable
private fun ZoomablePhotoDialog(title: String, photoPath: String, onClose: () -> Unit) {
    val bmp = remember(photoPath) { runCatching { BitmapFactory.decodeFile(photoPath) }.getOrNull() }
    var scale by remember(photoPath) { mutableFloatStateOf(1f) }
    var offset by remember(photoPath) { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 6f)
        offset = if (scale <= 1.01f) Offset.Zero else offset + panChange
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column {
                Text(tr("Přibližujte dvěma prsty a posouváním zobrazte malé údaje."), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().heightIn(min = 260.dp, max = 560.dp).background(Color.Black, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = title,
                            modifier = Modifier.fillMaxSize().transformable(transformState).graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(tr("Zavřít")) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReorderScreen(
    cards: List<LoyaltyCard>,
    selectedCardId: String,
    onBack: () -> Unit,
    onCardsChanged: (List<LoyaltyCard>) -> Unit
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { PurpleTopBar(tr("Změnit pořadí"), onBack) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Text(
                "Dlouhým stiskem karty se sem dostaneš. Pomocí šipek ji přesuň na požadovanou pozici v dvousloupcovém přehledu.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                modifier = Modifier.padding(16.dp)
            )
            LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(cards, key = { it.id }) { card ->
                    val index = cards.indexOfFirst { it.id == card.id }
                    val selected = card.id == selectedCardId
                    Card(
                        modifier = Modifier.fillMaxWidth().then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)) else Modifier),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(58.dp).background(cardDisplayColor(card), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) { CardFacePreview(card, large = false) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(card.storeName, fontWeight = FontWeight.SemiBold)
                                if (card.customName.isNotBlank()) Text(card.customName, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            IconButton(
                                enabled = index > 0,
                                onClick = {
                                    if (index > 0) {
                                        val updated = cards.toMutableList()
                                        Collections.swap(updated, index, index - 1)
                                        onCardsChanged(updated)
                                    }
                                }
                            ) { Icon(Icons.Default.KeyboardArrowUp, "Nahoru") }
                            IconButton(
                                enabled = index < cards.lastIndex,
                                onClick = {
                                    if (index < cards.lastIndex) {
                                        val updated = cards.toMutableList()
                                        Collections.swap(updated, index, index + 1)
                                        onCardsChanged(updated)
                                    }
                                }
                            ) { Icon(Icons.Default.KeyboardArrowDown, "Dolů") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackupScreen(
    cards: List<LoyaltyCard>,
    repo: CardRepository,
    onCards: () -> Unit,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
    onImported: (List<LoyaltyCard>) -> Unit
) {
    val context = LocalContext.current
    var status by remember { mutableStateOf<String?>(null) }
    var pendingBackup by remember { mutableStateOf("") }

    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(pendingBackup.toByteArray(Charsets.UTF_8)) }
                    ?: error("Soubor nelze otevřít")
            }.onSuccess { status = "Záloha byla uložena." }
                .onFailure { status = "Zálohu se nepodařilo uložit." }
        }
    }

    val restoreBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Soubor nelze otevřít")
                repo.importBackup(text)
            }.onSuccess { imported ->
                onImported(imported)
                status = "Obnoveno ${imported.size} karet."
            }.onFailure { status = "Soubor není platná záloha StoKaret." }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SimplePurpleTopBar(tr("Záloha")) },
        bottomBar = { MainBottomBar(2, onCards = onCards, onAdd = onAdd, onBackup = {}, onSettings = onSettings) }
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text(tr("Záloha a obnova"), fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("Přenese všechny uložené karty včetně pořadí, poznámek a typu kódu na nové zařízení.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Backup, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tr("Vytvořit zálohu"), fontWeight = FontWeight.Bold)
                                Text("${cards.size} uložených karet", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Button(
                            onClick = {
                                pendingBackup = repo.exportBackup(cards)
                                val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
                                createBackup.launch("StoKaret_backup_$date.stokaret")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White
                            )
                        ) { Text(tr("Uložit zálohu")) }
                    }
                }
            }
            item {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Restore, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tr("Obnovit ze zálohy"), fontWeight = FontWeight.Bold)
                                Text(".stokaret", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        OutlinedButton(
                            onClick = { restoreBackup.launch(arrayOf("application/octet-stream", "application/json", "text/plain", "*/*")) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                        ) {
                            Text(tr("Vybrat zálohu"))
                        }
                    }
                }
            }
            status?.let { msg -> item { Text(msg, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(
    language: AppLanguage,
    cardColumns: Int,
    appAccent: AppAccent,
    themeMode: AppThemeMode,
    ownerName: String,
    maximizeCardBrightness: Boolean,
    onMaximizeCardBrightnessChanged: (Boolean) -> Unit,
    onOwnerNameChanged: (String) -> Unit,
    onThemeModeChanged: (AppThemeMode) -> Unit,
    onAccentChanged: (AppAccent) -> Unit,
    onCardColumnsChanged: (Int) -> Unit,
    onLanguageChanged: (AppLanguage) -> Unit,
    onCards: () -> Unit,
    onAdd: () -> Unit,
    onBackup: () -> Unit,
    backupCards: List<LoyaltyCard>,
    backupRepo: CardRepository,
    onBackupImported: (List<LoyaltyCard>) -> Unit
) {
    val context = LocalContext.current
    var langOpen by rememberSaveable { mutableStateOf(false) }
    var appearanceOpen by rememberSaveable { mutableStateOf(false) }
    var cardsOpen by rememberSaveable { mutableStateOf(false) }
    var sharingOpen by rememberSaveable { mutableStateOf(false) }
    var feedbackOpen by rememberSaveable { mutableStateOf(false) }
    var backupOpen by rememberSaveable { mutableStateOf(false) }
    var aboutOpen by rememberSaveable { mutableStateOf(false) }
    var ownerDraft by remember(ownerName) { mutableStateOf(ownerName) }
    var backupStatus by remember { mutableStateOf<String?>(null) }
    var backupPayload by remember { mutableStateOf("") }
    val saveBackupFile = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(backupPayload.toByteArray(Charsets.UTF_8)) }
                ?: error("Soubor nelze otevřít")
        }.onSuccess { backupStatus = "Záloha byla uložena." }
            .onFailure { backupStatus = "Zálohu se nepodařilo uložit." }
    }
    val loadBackupFile = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) runCatching {
            val payload = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Soubor nelze otevřít")
            backupRepo.importBackup(payload)
        }.onSuccess { imported ->
            onBackupImported(imported)
            backupStatus = "Obnoveno ${imported.size} karet."
        }.onFailure { backupStatus = "Soubor není platná záloha StoKaret." }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SimplePurpleTopBar(tr("Nastavení")) },
        bottomBar = { MainBottomBar(3, onCards = onCards, onAdd = onAdd, onBackup = onBackup, onSettings = {}) }
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                SettingsAccordion(tr("Jazyk"), Icons.Default.Language, langOpen, { langOpen = !langOpen }) {
                    AppLanguage.entries.forEach { lang ->
                        Row(Modifier.fillMaxWidth().clickable { onLanguageChanged(lang) }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(lang.flag, fontSize = 24.sp); Spacer(Modifier.width(12.dp))
                            Text(lang.label, modifier = Modifier.weight(1f), fontWeight = if (language == lang) FontWeight.Bold else FontWeight.Normal)
                            if (language == lang) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            item {
                SettingsAccordion(tr("Vzhled"), Icons.Default.Palette, appearanceOpen, { appearanceOpen = !appearanceOpen }) {
                    Text(tr("Motiv"), fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(selected = themeMode == mode, onClick = { onThemeModeChanged(mode) }, label = { Text(tr(mode.labelCs)) }, leadingIcon = if (themeMode == mode) {{ Icon(Icons.Default.Check, null) }} else null)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(tr("Barva aplikace"), fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        AppAccent.entries.forEach { accent ->
                            val c = Color(AndroidColor.parseColor(accent.hex))
                            Surface(modifier = Modifier.size(42.dp).then(if (appAccent == accent) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier).clickable { onAccentChanged(accent) }, shape = CircleShape, color = c) {
                                if (appAccent == accent) Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(tr(appAccent.labelCs), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
            }
            item {
                SettingsAccordion(tr("Karty a zobrazení"), Icons.Outlined.CreditCard, cardsOpen, { cardsOpen = !cardsOpen }) {
                    Text(tr("Počet sloupců"), fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(2, 3).forEach { count ->
                            FilterChip(selected = cardColumns == count, onClick = { onCardColumnsChanged(count) }, label = { Text("$count") }, leadingIcon = if (cardColumns == count) {{ Icon(Icons.Default.Check, null) }} else null)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider()
                    ListItem(
                        headlineContent = { Text(tr("Zvýšit jas při zobrazení karty"), fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text(tr("Při otevření detailu karty nastaví displej na maximální jas.")) },
                        leadingContent = { Icon(Icons.Default.BrightnessHigh, null, tint = MaterialTheme.colorScheme.primary) },
                        trailingContent = { Switch(checked = maximizeCardBrightness, onCheckedChange = onMaximizeCardBrightnessChanged) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                    HorizontalDivider()
                    ListItem(
                        headlineContent = { Text(tr("Automatické rozpoznání QR kódů"), fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text(tr("QR i běžné 1D kódy aplikace rozpozná automaticky při skenování i z galerie.")) },
                        leadingContent = { Icon(Icons.Default.QrCodeScanner, null, tint = MaterialTheme.colorScheme.primary) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                }
            }
            item {
                SettingsAccordion(tr("Sdílení"), Icons.Default.Share, sharingOpen, { sharingOpen = !sharingOpen }) {
                    OutlinedTextField(value = ownerDraft, onValueChange = { ownerDraft = it }, label = { Text(tr("Jméno vlastníka karet")) }, modifier = Modifier.fillMaxWidth(), singleLine = true, trailingIcon = {
                        IconButton(onClick = { onOwnerNameChanged(ownerDraft.trim()) }) { Icon(Icons.Default.Save, tr("Uložit")) }
                    })
                    Spacer(Modifier.height(6.dp))
                    Text(tr("Jméno, které se zobrazí na sdíleném obrázku karty."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
            }
            item {
                SettingsAccordion(tr("Zpětná vazba"), Icons.Default.Email, feedbackOpen, { feedbackOpen = !feedbackOpen }) {
                    Text(tr("Máte nápad, co by aplikace StoKaret měla umět? Chybí vám některá funkce nebo chcete přidat další obchod či věrnostní kartu mezi připravené šablony? Kontaktujte nás. Vaše náměty pomohou aplikaci dále vylepšovat a rozšiřovat."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = {
                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:carbik@gmail.com?subject=${Uri.encode("StoKaret aplikace")}")
                            putExtra(Intent.EXTRA_SUBJECT, "StoKaret aplikace")
                        }
                        runCatching { context.startActivity(intent) }
                    }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White)) {
                        Icon(Icons.Default.Email, null); Spacer(Modifier.width(8.dp)); Text(tr("Napsat e-mail"))
                    }
                }
            }
            item {
                SettingsAccordion(tr("Záloha a obnovení"), Icons.Default.Backup, backupOpen, { backupOpen = !backupOpen }) {
                    Text(tr("Záloha věrnostních karet. Osobní doklady se z bezpečnostních důvodů nezálohují."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(14.dp))
                    Text("Vytvořit zálohu", fontWeight = FontWeight.SemiBold)
                    Text("${backupCards.size} uložených karet", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            backupPayload = backupRepo.exportBackup(backupCards)
                            val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
                            saveBackupFile.launch("StoKaret_backup_$date.stokaret")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Backup, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Uložit zálohu")
                    }
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(14.dp))
                    Text("Obnovit ze zálohy", fontWeight = FontWeight.SemiBold)
                    Text("Vyberte dříve uložený soubor .stokaret", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { loadBackupFile.launch(arrayOf("application/octet-stream", "application/json", "text/plain", "*/*")) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Restore, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Vybrat zálohu")
                    }
                    backupStatus?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            item {
                SettingsAccordion(tr("O aplikaci"), Icons.Default.Info, aboutOpen, { aboutOpen = !aboutOpen }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(painter = painterResource(R.drawable.ic_launcher), contentDescription = "StoKaret", modifier = Modifier.size(58.dp), contentScale = ContentScale.Fit)
                        Spacer(Modifier.width(14.dp))
                        Column { Text("StoKaret 1.6.36", fontWeight = FontWeight.Bold, fontSize = 18.sp); Text("Offline správce věrnostních karet", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Vývoj, zabezpečení a aktualizace", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Zdrojový kód aplikace je dostupný ve veřejném repozitáři GitHub. GitHub Actions automaticky ověřuje sestavení a testy aplikace, CodeQL analyzuje zdrojový kód a Dependabot sleduje známé zranitelnosti a nové verze použitých komponent. Tyto kontroly pomáhají udržovat aplikaci bezpečnou, nejsou však zárukou úplné bezpečnosti.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Při spuštění aplikace se automaticky kontroluje dostupnost nové verze v GitHub Releases. Aktualizaci lze zkontrolovat také ručně. Stažení podepsaného APK probíhá přes prohlížeč a instalaci potvrzuje uživatel. Android ověřuje podpis aktualizace. Karty ani osobní doklady se při kontrole aktualizací na GitHub neodesílají.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/carbik007/StoKaret-Android"))) }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Projekt na GitHubu") }
                    ManualUpdateButton()
                    Spacer(Modifier.height(14.dp))
                    Text("Ochrana osobních dokladů", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Fotografie osobních dokladů jsou uloženy v šifrovaném úložišti aplikace přímo v telefonu. Přístup do části Osobní je chráněn biometrickým ověřením nebo zabezpečením zařízení. Při prohlížení dokladů aplikace blokuje snímky obrazovky. Doklady nejsou zahrnuty do běžné zálohy věrnostních karet a aplikace je sama neodesílá na server. Pokud doklad vědomě sdílíte, vznikne dočasná kopie pro předání vybrané aplikaci; další nakládání s ní závisí na příjemci. Při odinstalování aplikace mohou být místně uložené doklady nenávratně ztraceny.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(14.dp))
                    Text(
                        tr("Pokud je pro vás aplikace StoKaret užitečná a chcete ocenit čas věnovaný jejímu vývoji a dalšímu vylepšování, můžete autora dobrovolně podpořit prostřednictvím PayPal. Každá podpora pomáhá udržovat aplikaci a rozvíjet nové funkce. Děkuji."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val donateUri = Uri.parse("https://www.paypal.com/donate?hosted_button_id=JNVXC647V7PP8")
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, donateUri)) }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0070BA), contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Favorite, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Podpořit přes PayPal"))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsAccordion(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, expanded: Boolean, onToggle: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null)
        }
        if (expanded) {
            HorizontalDivider()
            Column(Modifier.fillMaxWidth().padding(14.dp), content = content)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimplePurpleTopBar(title: String) {
    TopAppBar(
        title = { Text(title, fontWeight = FontWeight.Bold) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PurpleTopBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(title, fontWeight = FontWeight.Bold) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}

private const val CARD_PHOTO_ASPECT = 1.586f

@Composable
private fun DetailPhotoTile(
    title: String,
    photoPath: String,
    modifier: Modifier = Modifier,
    onCapture: () -> Unit,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        val bmp = remember(photoPath) {
            if (photoPath.isNotBlank()) runCatching { BitmapFactory.decodeFile(photoPath) }.getOrNull() else null
        }
        Card(
            modifier = Modifier.fillMaxWidth().aspectRatio(CARD_PHOTO_ASPECT).clickable {
                if (bmp != null) onOpen() else onCapture()
            },
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.PhotoCamera, null, modifier = Modifier.size(30.dp))
                }
            }
        }
        OutlinedButton(onClick = onCapture, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.PhotoCamera, null)
            Spacer(Modifier.width(6.dp))
            Text(if (photoPath.isBlank()) tr("Vyfotit") else tr("Vyfotit znovu"), fontSize = 12.sp)
        }
        if (photoPath.isNotBlank()) {
            TextButton(onClick = onRemove, modifier = Modifier.fillMaxWidth()) {
                Text(tr("Odebrat"), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun CardFacePreview(card: LoyaltyCard, large: Boolean) {
    val photo = remember(card.frontPhotoPath) {
        if (card.frontPhotoPath.isNotBlank()) runCatching { BitmapFactory.decodeFile(card.frontPhotoPath) }.getOrNull() else null
    }
    if (photo != null) {
        Image(
            bitmap = photo.asImageBitmap(),
            contentDescription = card.storeName,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    } else {
        BrandLogo(card.storeId, card.storeName, cardDisplayColor(card), large = large, customLogoPath = card.customLogoPath)
    }
}

@Composable
private fun CardPhotoCropDialog(
    photoPath: String,
    fullScreen: Boolean = false,
    onCancel: () -> Unit,
    onConfirm: (centerX: Float, centerY: Float, zoom: Float) -> Unit,
    freeAspect: Boolean = false,
    onConfirmFlexible: ((Float, Float, Float, Float) -> Unit)? = null
) {
    var rotationKey by remember(photoPath) { mutableIntStateOf(0) }
    val bitmap = remember(photoPath, rotationKey) { runCatching { BitmapFactory.decodeFile(photoPath) }.getOrNull() }
    if (bitmap == null) {
        LaunchedEffect(photoPath, rotationKey) { onCancel() }
        return
    }
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val bmpW = bitmap.width.toFloat()
    val bmpH = bitmap.height.toFloat()

    fun baseCrop(): Pair<Float, Float> {
        val aspect = bmpW / bmpH
        return if (aspect >= CARD_PHOTO_ASPECT) {
            val h = bmpH * 0.86f
            h * CARD_PHOTO_ASPECT to h
        } else {
            val w = bmpW * 0.86f
            w to w / CARD_PHOTO_ASPECT
        }
    }

    val base = remember(photoPath, rotationKey) { baseCrop() }
    var zoom by remember(photoPath, rotationKey) { mutableFloatStateOf(1f) }
    var freeW by remember(photoPath, rotationKey) { mutableFloatStateOf(bmpW * 0.86f) }
    var freeH by remember(photoPath, rotationKey) { mutableFloatStateOf(bmpH * 0.86f) }
    var centerX by remember(photoPath, rotationKey) { mutableFloatStateOf(bmpW / 2f) }
    var centerY by remember(photoPath, rotationKey) { mutableFloatStateOf(bmpH / 2f) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }

    fun cropSize(z: Float): Pair<Float, Float> =
        if (freeAspect) freeW to freeH else base.first / z to base.second / z

    fun clampCenter(z: Float, cx: Float, cy: Float): Pair<Float, Float> {
        val (cw, ch) = cropSize(z)
        return cx.coerceIn(cw / 2f, bmpW - cw / 2f) to
            cy.coerceIn(ch / 2f, bmpH - ch / 2f)
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val newZoom = (zoom * zoomChange).coerceIn(1f, 4f)
        if (freeAspect && zoomChange != 1f) {
            freeW = (freeW * zoomChange).coerceIn(bmpW * 0.08f, bmpW)
            freeH = (freeH * zoomChange).coerceIn(bmpH * 0.08f, bmpH)
            val bounds = clampCenter(zoom, centerX, centerY)
            centerX = bounds.first; centerY = bounds.second
        }
        val vw = viewport.width.coerceAtLeast(1).toFloat()
        val vh = viewport.height.coerceAtLeast(1).toFloat()
        val movedX = centerX + panChange.x * (bmpW / vw)
        val movedY = centerY + panChange.y * (bmpH / vh)
        val clamped = clampCenter(newZoom, movedX, movedY)
        zoom = newZoom
        centerX = clamped.first
        centerY = clamped.second
    }

    AlertDialog(
        modifier = if (fullScreen) Modifier.fillMaxWidth().fillMaxHeight(0.94f) else Modifier,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = !fullScreen),
        onDismissRequest = onCancel,
        title = { Text(if (freeAspect) "Oříznout fotografii dokladu" else tr("Oříznout fotografii karty")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (freeAspect) "Posuňte výřez prstem. Tažením rohů měníte nezávisle jeho šířku a výšku, například pro cestovní pas." else tr("Posuňte obdélník na okraje karty. Sevřením nebo rozevřením prstů měníte jeho velikost; poměr stran karty zůstává zachovaný."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(bmpW / bmpH)
                        .background(Color.Black, RoundedCornerShape(12.dp))
                        .onSizeChanged { viewport = it }
                        .transformable(transformState)
                        .pointerInput(photoPath, rotationKey, viewport) {
                            var corner = -1
                            detectDragGestures(
                                onDragStart = { pos ->
                                    val (cw, ch) = cropSize(zoom)
                                    val sx = size.width.toFloat() / bmpW
                                    val sy = size.height.toFloat() / bmpH
                                    val l = (centerX - cw / 2f) * sx
                                    val r = (centerX + cw / 2f) * sx
                                    val t = (centerY - ch / 2f) * sy
                                    val b = (centerY + ch / 2f) * sy
                                    val corners = listOf(Offset(l,t),Offset(r,t),Offset(l,b),Offset(r,b))
                                    corner = corners.indexOfFirst { (it-pos).getDistance() < 65.dp.toPx() }
                                },
                                onDragEnd = { corner = -1 },
                                onDragCancel = { corner = -1 }
                            ) { change, dragAmount ->
                                if (corner >= 0) {
                                    val signX = if (corner % 2 == 0) -1f else 1f
                                    val signY = if (corner < 2) -1f else 1f
                                    val dx = dragAmount.x * bmpW / size.width.coerceAtLeast(1)
                                    val dy = dragAmount.y * bmpH / size.height.coerceAtLeast(1)
                                    if (freeAspect) {
                                        val oldW = freeW
                                        val oldH = freeH
                                        freeW = (freeW + signX * dx).coerceIn(bmpW * 0.08f, bmpW)
                                        freeH = (freeH + signY * dy).coerceIn(bmpH * 0.08f, bmpH)
                                        val clamped = clampCenter(zoom,
                                            centerX + signX * (freeW - oldW) / 2f,
                                            centerY + signY * (freeH - oldH) / 2f)
                                        centerX = clamped.first; centerY = clamped.second
                                        change.consume()
                                    } else {
                                    val factor = (signX * dx / base.first + signY * dy / base.second) / 2f
                                    val newZoom = (zoom / (1f + 2f * factor).coerceAtLeast(0.25f)).coerceIn(1f,4f)
                                    val clamped = clampCenter(newZoom, centerX + dx / 2f, centerY + dy / 2f)
                                    zoom = newZoom; centerX = clamped.first; centerY = clamped.second
                                    change.consume()
                                    }
                                } else {
                                    val clamped = clampCenter(zoom, centerX + dragAmount.x * bmpW / size.width.coerceAtLeast(1), centerY + dragAmount.y * bmpH / size.height.coerceAtLeast(1))
                                    centerX = clamped.first; centerY = clamped.second
                                    change.consume()
                                }
                            }
                        }
                ) {
                    drawImage(image = image, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
                    val (cw, ch) = cropSize(zoom)
                    val sx = size.width / bmpW
                    val sy = size.height / bmpH
                    val left = (centerX - cw / 2f) * sx
                    val top = (centerY - ch / 2f) * sy
                    val right = (centerX + cw / 2f) * sx
                    val bottom = (centerY + ch / 2f) * sy
                    val shade = Color.Black.copy(alpha = 0.48f)
                    drawRect(shade, Offset.Zero, androidx.compose.ui.geometry.Size(size.width, top.coerceAtLeast(0f)))
                    drawRect(shade, Offset(0f, bottom), androidx.compose.ui.geometry.Size(size.width, (size.height - bottom).coerceAtLeast(0f)))
                    drawRect(shade, Offset(0f, top), androidx.compose.ui.geometry.Size(left.coerceAtLeast(0f), (bottom - top).coerceAtLeast(0f)))
                    drawRect(shade, Offset(right, top), androidx.compose.ui.geometry.Size((size.width - right).coerceAtLeast(0f), (bottom - top).coerceAtLeast(0f)))
                    drawRect(
                        Color.White,
                        Offset(left, top),
                        androidx.compose.ui.geometry.Size((right - left).coerceAtLeast(1f), (bottom - top).coerceAtLeast(1f)),
                        style = Stroke(width = 3.dp.toPx())
                    )
                    listOf(Offset(left,top), Offset(right,top), Offset(left,bottom), Offset(right,bottom)).forEach { point ->
                        drawCircle(Color.White, radius = 10.dp.toPx(), center = point)
                        drawCircle(Color(0xFF1565C0), radius = 6.dp.toPx(), center = point)
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (rotateCardPhoto90(photoPath)) {
                            rotationKey += 1
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Otočit o 90°"))
                }
                if (!freeAspect) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Velikost výřezu"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${(100f / zoom).roundToInt()} %", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Slider(
                    value = zoom,
                    onValueChange = { value ->
                        val newZoom = value.coerceIn(1f, 4f)
                        val clamped = clampCenter(newZoom, centerX, centerY)
                        zoom = newZoom
                        centerX = clamped.first
                        centerY = clamped.second
                    },
                    valueRange = 1f..4f
                )
                }
            }
        },
        confirmButton = { Button(onClick = {
            if (freeAspect && onConfirmFlexible != null) onConfirmFlexible(centerX, centerY, freeW, freeH)
            else onConfirm(centerX, centerY, zoom)
        }) { Text(tr("Použít ořez")) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(tr("Zrušit")) } }
    )
}

private fun cropPersonalPhoto(path: String, centerX: Float, centerY: Float, width: Float, height: Float): Boolean =
    runCatching {
        val bitmap = BitmapFactory.decodeFile(path) ?: return false
        val w = width.roundToInt().coerceIn(1, bitmap.width)
        val h = height.roundToInt().coerceIn(1, bitmap.height)
        val left = (centerX - w / 2f).roundToInt().coerceIn(0, bitmap.width - w)
        val top = (centerY - h / 2f).roundToInt().coerceIn(0, bitmap.height - h)
        val cropped = Bitmap.createBitmap(bitmap, left, top, w, h)
        File(path).outputStream().use { cropped.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        if (cropped !== bitmap) cropped.recycle()
        bitmap.recycle()
        true
    }.getOrDefault(false)

private fun normalizeCardPhotoOrientation(path: String): Boolean {
    return runCatching {
        var bitmap = BitmapFactory.decodeFile(path) ?: return false
        val exif = runCatching { ExifInterface(path) }.getOrNull()
        val orientation = exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            ?: ExifInterface.ORIENTATION_NORMAL
        val rotation = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (rotation != 0f) {
            val m = Matrix().apply { postRotate(rotation) }
            val rotated = android.graphics.Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
            if (rotated !== bitmap) bitmap.recycle()
            bitmap = rotated
        }
        if (bitmap.height > bitmap.width) {
            val m = Matrix().apply { postRotate(90f) }
            val rotated = android.graphics.Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
            if (rotated !== bitmap) bitmap.recycle()
            bitmap = rotated
        }
        File(path).outputStream().use { out ->
            bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 96, out)
        }
        bitmap.recycle()
        true
    }.getOrDefault(false)
}

private fun rotateCardPhoto90(path: String): Boolean {
    return runCatching {
        val bitmap = BitmapFactory.decodeFile(path) ?: return false
        val matrix = Matrix().apply { postRotate(90f) }
        val rotated = android.graphics.Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        File(path).outputStream().use { out ->
            rotated.compress(android.graphics.Bitmap.CompressFormat.JPEG, 96, out)
        }
        if (rotated !== bitmap) rotated.recycle()
        bitmap.recycle()
        true
    }.getOrDefault(false)
}

private fun cropCardPhoto(path: String, centerX: Float, centerY: Float, zoom: Float): Boolean {
    return runCatching {
        val bitmap = BitmapFactory.decodeFile(path) ?: return false
        val bmpAspect = bitmap.width.toFloat() / bitmap.height.toFloat()
        val baseW: Float
        val baseH: Float
        if (bmpAspect >= CARD_PHOTO_ASPECT) {
            baseH = bitmap.height.toFloat() * 0.86f
            baseW = baseH * CARD_PHOTO_ASPECT
        } else {
            baseW = bitmap.width.toFloat() * 0.86f
            baseH = baseW / CARD_PHOTO_ASPECT
        }
        val z = zoom.coerceIn(1f, 5f)
        val cropW = (baseW / z).roundToInt().coerceIn(1, bitmap.width)
        val cropH = (baseH / z).roundToInt().coerceIn(1, bitmap.height)
        val left = (centerX - cropW / 2f).roundToInt().coerceIn(0, bitmap.width - cropW)
        val top = (centerY - cropH / 2f).roundToInt().coerceIn(0, bitmap.height - cropH)
        val cropped = android.graphics.Bitmap.createBitmap(bitmap, left, top, cropW, cropH)
        File(path).outputStream().use { out ->
            cropped.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, out)
        }
        if (cropped !== bitmap) cropped.recycle()
        bitmap.recycle()
        true
    }.getOrDefault(false)
}

@Composable
private fun CardPhotoCapture(label: String, photoPath: String, modifier: Modifier = Modifier, onCapture: () -> Unit, onRemove: () -> Unit) {
    Card(modifier = modifier, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val bmp = remember(photoPath) { if (photoPath.isNotBlank()) runCatching { BitmapFactory.decodeFile(photoPath) }.getOrNull() else null }
            if (bmp != null) {
                Image(bitmap = bmp.asImageBitmap(), contentDescription = label, modifier = Modifier.fillMaxWidth().height(90.dp), contentScale = ContentScale.Crop)
            } else {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(90.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                        .clickable(onClick = onCapture),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.PhotoCamera, null, modifier = Modifier.size(32.dp))
                }
            }
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            OutlinedButton(onClick = onCapture, modifier = Modifier.fillMaxWidth()) { Text(if (photoPath.isBlank()) tr("Vyfotit") else tr("Vyfotit znovu"), fontSize = 12.sp) }
            if (photoPath.isNotBlank()) TextButton(onClick = onRemove) { Text(tr("Odebrat"), fontSize = 12.sp) }
        }
    }
}

@Composable
private fun CardPhotoPreview(label: String, photoPath: String, modifier: Modifier = Modifier) {
    if (photoPath.isBlank()) { Spacer(modifier); return }
    val bmp = remember(photoPath) { runCatching { BitmapFactory.decodeFile(photoPath) }.getOrNull() } ?: run { Spacer(modifier); return }
    Card(modifier = modifier, shape = RoundedCornerShape(14.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(bitmap = bmp.asImageBitmap(), contentDescription = label, modifier = Modifier.fillMaxWidth().height(120.dp), contentScale = ContentScale.Crop)
            Text(label, modifier = Modifier.padding(6.dp), fontSize = 12.sp)
        }
    }
}

private fun createCardPhotoTarget(context: Context, side: String): Pair<String, Uri> {
    val dir = File(context.filesDir, "card_photos").apply { mkdirs() }
    val file = File(dir, "${side}_${UUID.randomUUID()}.jpg")
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    return file.absolutePath to uri
}

@Composable
private fun BrandLogo(storeId: String, storeName: String, background: Color, large: Boolean, customLogoPath: String = "") {
    if (customLogoPath.isNotBlank()) {
        val bitmap = remember(customLogoPath) { runCatching { BitmapFactory.decodeFile(customLogoPath) }.getOrNull() }
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = storeName,
                modifier = Modifier
                    .fillMaxWidth(if (large) 0.96f else 0.94f)
                    .fillMaxHeight(if (large) 0.84f else 0.82f),
                contentScale = ContentScale.Fit
            )
            return
        }
    }
    val preset = Stores.presets.firstOrNull { it.id == storeId }
    val rasterLogo = preset?.logoRes
    if (rasterLogo != null) {
        Image(
            painter = painterResource(rasterLogo),
            contentDescription = storeName,
            modifier = Modifier
                .fillMaxWidth(
                    when (storeId) {
                        "yvesrocher", "enapo", "cinemacity", "orlen", "costacoffee", "rockpoint", "salomon", "grandoptical", "stoklasa", "innogy", "euc_klinika", "leoexpress", "ugo", "istore", "sparkys", "intersport" -> 1.0f
                        "starbucks" -> if (large) 1.0f else 0.99f
                        "tchibo", "mcdonalds", "halfprice", "dracik", "tescoma", "omv" -> if (large) 1.0f else 0.98f
                        else -> if (large) 0.96f else 0.94f
                    }
                )
                .fillMaxHeight(
                    when (storeId) {
                        "yvesrocher" -> if (large) 1.0f else 0.98f
                        "enapo", "cinemacity", "orlen", "costacoffee", "rockpoint", "salomon", "grandoptical", "stoklasa", "innogy", "euc_klinika", "leoexpress", "ugo", "istore", "sparkys", "intersport" -> if (large) 1.0f else 1.0f
                        "starbucks" -> if (large) 0.99f else 0.95f
                        "tchibo", "mcdonalds", "halfprice", "dracik", "tescoma", "omv" -> if (large) 0.96f else 0.92f
                        else -> if (large) 0.84f else 0.82f
                    }
                ),
            contentScale = ContentScale.Fit
        )
    } else {
        val fg = if (background.luminance() > .55f) Color.Black else Color.White
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = preset?.badge ?: "+",
                color = fg,
                fontWeight = FontWeight.Black,
                fontSize = if (large) 30.sp else 18.sp
            )
            if (large || storeName != "Jiný obchod") {
                Text(
                    text = storeName,
                    color = fg,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (large) 15.sp else 10.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

private fun cardDisplayColor(card: LoyaltyCard): Color {
    val preset = Stores.presets.firstOrNull { it.id == card.storeId }
    val hex = if (card.storeId == "other" || preset == null) card.colorHex else preset.colorHex
    return parseColor(hex, StokaretPurple)
}

private fun categoryLabel(cs: String, lang: AppLanguage): String {
    val en = mapOf("Potraviny" to "Groceries", "Drogerie" to "Drugstores", "Lékárny" to "Pharmacies", "Elektro" to "Electronics", "Sport" to "Sport", "Dům a zahrada" to "Home & garden", "Móda" to "Fashion", "Ostatní" to "Other", "Chovatelské" to "Pet stores", "Čerpací stanice" to "Fuel", "Zábava" to "Entertainment", "Knihy" to "Books", "Hračky" to "Toys", "Gastronomie" to "Food & drink", "Zdraví" to "Health")
    val sk = mapOf("Potraviny" to "Potraviny", "Drogerie" to "Drogérie", "Lékárny" to "Lekárne", "Elektro" to "Elektro", "Sport" to "Šport", "Dům a zahrada" to "Dom a záhrada", "Móda" to "Móda", "Ostatní" to "Ostatné", "Chovatelské" to "Chovateľské", "Čerpací stanice" to "Čerpacie stanice", "Zábava" to "Zábava", "Knihy" to "Knihy", "Hračky" to "Hračky", "Gastronomie" to "Gastronómia", "Zdraví" to "Zdravie")
    val pl = mapOf("Potraviny" to "Spożywcze", "Drogerie" to "Drogerie", "Lékárny" to "Apteki", "Elektro" to "Elektronika", "Sport" to "Sport", "Dům a zahrada" to "Dom i ogród", "Móda" to "Moda", "Ostatní" to "Inne", "Chovatelské" to "Zoologiczne", "Čerpací stanice" to "Stacje paliw", "Zábava" to "Rozrywka", "Knihy" to "Książki", "Hračky" to "Zabawki", "Gastronomie" to "Gastronomia", "Zdraví" to "Zdrowie")
    val de = mapOf("Potraviny" to "Lebensmittel", "Drogerie" to "Drogerien", "Lékárny" to "Apotheken", "Elektro" to "Elektronik", "Sport" to "Sport", "Dům a zahrada" to "Haus & Garten", "Móda" to "Mode", "Ostatní" to "Sonstiges", "Chovatelské" to "Tierbedarf", "Čerpací stanice" to "Tankstellen", "Zábava" to "Unterhaltung", "Knihy" to "Bücher", "Hračky" to "Spielzeug", "Gastronomie" to "Gastronomie", "Auto" to "Auto", "Cestování" to "Reisen", "Zdraví" to "Gesundheit")
    val fr = mapOf("Potraviny" to "Alimentation", "Drogerie" to "Drogueries", "Lékárny" to "Pharmacies", "Elektro" to "Électronique", "Sport" to "Sport", "Dům a zahrada" to "Maison & jardin", "Móda" to "Mode", "Ostatní" to "Autres", "Chovatelské" to "Animaux", "Čerpací stanice" to "Stations-service", "Zábava" to "Divertissement", "Knihy" to "Livres", "Hračky" to "Jouets", "Gastronomie" to "Restauration", "Auto" to "Auto", "Cestování" to "Voyage", "Zdraví" to "Santé")
    val es = mapOf("Potraviny" to "Alimentación", "Drogerie" to "Droguerías", "Lékárny" to "Farmacias", "Elektro" to "Electrónica", "Sport" to "Deporte", "Dům a zahrada" to "Hogar y jardín", "Móda" to "Moda", "Ostatní" to "Otros", "Chovatelské" to "Mascotas", "Čerpací stanice" to "Gasolineras", "Zábava" to "Entretenimiento", "Knihy" to "Libros", "Hračky" to "Juguetes", "Gastronomie" to "Gastronomía", "Auto" to "Automóvil", "Cestování" to "Viajes", "Zdraví" to "Salud")
    return when(lang) { AppLanguage.CS -> cs; AppLanguage.EN -> en[cs] ?: cs; AppLanguage.SK -> sk[cs] ?: cs; AppLanguage.PL -> pl[cs] ?: cs; AppLanguage.DE -> de[cs] ?: cs; AppLanguage.FR -> fr[cs] ?: cs; AppLanguage.ES -> es[cs] ?: cs }
}

private fun saveCustomLogo(context: Context, uri: Uri): String? = runCatching {
    val dir = File(context.filesDir, "custom_logos").apply { mkdirs() }
    val target = File(dir, "logo_${UUID.randomUUID()}.img")
    context.contentResolver.openInputStream(uri)?.use { input ->
        target.outputStream().use { output -> input.copyTo(output) }
    } ?: return@runCatching null
    if (BitmapFactory.decodeFile(target.absolutePath) == null) {
        target.delete()
        null
    } else target.absolutePath
}.getOrNull()

private fun parseColor(hex: String, fallback: Color): Color =
    runCatching { Color(AndroidColor.parseColor(hex)) }.getOrDefault(fallback)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun shareCardForStokaret(context: Context, card: LoyaltyCard, ownerName: String) {
    runCatching {
        val repo = CardRepository(context)
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val safe = card.storeName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(40).ifBlank { "card" }
        val file = File(dir, "StoKaret_${safe}.stokaretcard")
        file.writeText(repo.exportSharedCard(card, ownerName))
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.stokaret.card"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "StoKaret – ${card.storeName}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "StoKaret"))
    }
}

private fun shareCardAsImage(context: Context, card: LoyaltyCard, ownerName: String) {
    runCatching {
        val bitmap = createShareCardBitmap(context, card, ownerName)
        val dir = File(context.cacheDir, "shared_images").apply { mkdirs() }
        val safe = card.storeName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(40).ifBlank { "card" }
        val file = File(dir, "StoKaret_${safe}.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "StoKaret – ${card.storeName}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "StoKaret"))
    }
}

private fun createShareCardBitmap(context: Context, card: LoyaltyCard, ownerName: String): Bitmap {
    val width = 1080
    val height = 1350
    val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(out)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    canvas.drawColor(AndroidColor.WHITE)

    val margin = 70f
    val header = RectF(margin, 70f, width - margin, 465f)
    paint.color = runCatching { AndroidColor.parseColor(card.colorHex) }.getOrDefault(AndroidColor.WHITE)
    canvas.drawRoundRect(header, 38f, 38f, paint)

    val logo = loadShareLogo(context, card)
    if (logo != null) {
        val maxW = header.width() * 0.86f
        val maxH = header.height() * 0.72f
        val scale = min(maxW / logo.width, maxH / logo.height)
        val dw = logo.width * scale
        val dh = logo.height * scale
        val dst = RectF(header.centerX() - dw / 2, header.centerY() - dh / 2, header.centerX() + dw / 2, header.centerY() + dh / 2)
        paint.color = AndroidColor.WHITE
        canvas.drawBitmap(logo, null, dst, paint)
    } else {
        paint.color = if (androidx.core.graphics.ColorUtils.calculateLuminance(paint.color) > .55) AndroidColor.BLACK else AndroidColor.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = 70f
        canvas.drawText(card.storeName, header.centerX(), header.centerY() + 24f, paint)
    }

    paint.textAlign = Paint.Align.CENTER
    paint.typeface = Typeface.DEFAULT_BOLD
    paint.color = AndroidColor.rgb(30,30,30)
    paint.textSize = 50f
    canvas.drawText(card.storeName, width / 2f, 545f, paint)

    val code = BarcodeUtils.generate(card.cardNumber, card.barcodeFormat, 1200, 420)
    val codeMaxW = 900f
    val codeMaxH = if (card.barcodeFormat == "QR_CODE") 580f else 350f
    val codeScale = min(codeMaxW / code.width, codeMaxH / code.height)
    val cw = code.width * codeScale
    val ch = code.height * codeScale
    val codeTop = 610f
    val codeDst = RectF(width/2f-cw/2f, codeTop, width/2f+cw/2f, codeTop+ch)
    canvas.drawBitmap(code, null, codeDst, paint)

    paint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    paint.textSize = 38f
    canvas.drawText(card.cardNumber, width/2f, codeDst.bottom + 58f, paint)

    paint.typeface = Typeface.DEFAULT
    paint.textSize = 36f
    paint.color = AndroidColor.rgb(70,70,70)
    val ownerText = if (ownerName.isBlank()) "Vlastník: —" else "Vlastník: ${ownerName.trim()}"
    canvas.drawText(ownerText, width/2f, 1240f, paint)
    paint.textSize = 28f
    paint.color = AndroidColor.rgb(120,120,120)
    canvas.drawText("StoKaret", width/2f, 1300f, paint)
    return out
}

private fun loadShareLogo(context: Context, card: LoyaltyCard): Bitmap? {
    if (card.customLogoPath.isNotBlank()) {
        BitmapFactory.decodeFile(card.customLogoPath)?.let { return it }
    }
    val res = Stores.presets.firstOrNull { it.id == card.storeId }?.logoRes ?: return null
    BitmapFactory.decodeResource(context.resources, res)?.let { return it }
    val drawable = ContextCompat.getDrawable(context, res) ?: return null
    val w = max(1, drawable.intrinsicWidth)
    val h = max(1, drawable.intrinsicHeight)
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bmp ->
        val c = android.graphics.Canvas(bmp)
        drawable.setBounds(0, 0, w, h)
        drawable.draw(c)
    }
}

/** Approximate automatic document crop: trims the camera background and normalizes portrait captures to landscape. */
private fun normalizeDocumentPhoto(source: Bitmap, rotatePortrait: Boolean): ByteArray {
    val oriented = if (rotatePortrait && source.height > source.width) {
        Bitmap.createBitmap(source, 0, 0, source.width, source.height, Matrix().apply { postRotate(90f) }, true)
    } else source
    // Conservative centered crop to common ID-card aspect ratio. A precise edge detector would
    // require a dedicated computer-vision implementation; preserve margins to avoid lost text.
    val targetRatio = 1.586f
    val ratio = oriented.width.toFloat() / oriented.height
    val cropW = if (ratio > targetRatio) (oriented.height * targetRatio).roundToInt() else oriented.width
    val cropH = if (ratio < targetRatio) (oriented.width / targetRatio).roundToInt() else oriented.height
    val cropped = Bitmap.createBitmap(oriented, ((oriented.width-cropW)/2).coerceAtLeast(0), ((oriented.height-cropH)/2).coerceAtLeast(0), cropW.coerceAtLeast(1), cropH.coerceAtLeast(1))
    return java.io.ByteArrayOutputStream().also { cropped.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun PersonalScreen(
    unlocked: Boolean,
    documents: List<PersonalVault.Document>,
    vault: PersonalVault,
    onChange: (List<PersonalVault.Document>) -> Unit,
    onCards: () -> Unit,
    onAdd: () -> Unit,
    onPersonal: () -> Unit,
    onSettings: () -> Unit
) {
    val context = LocalContext.current
    val types = listOf("Občanský průkaz", "Cestovní pas", "Řidičský průkaz", "Průkaz zdravotní pojišťovny", "Technický průkaz", "Průkaz ZTP", "Studentský průkaz", "Zaměstnanecký průkaz", "Jiný doklad")
    var selected by remember { mutableStateOf<PersonalVault.Document?>(null) }
    var action by remember { mutableStateOf<PersonalVault.Document?>(null) }
    var renameDoc by remember { mutableStateOf<PersonalVault.Document?>(null) }
    var renameText by remember { mutableStateOf("") }
    var tagDoc by remember { mutableStateOf<PersonalVault.Document?>(null) }
    var tagText by remember { mutableStateOf("") }
    var tagSelected by remember { mutableStateOf(setOf<String>()) }
    var newDocAwaitingTags by remember { mutableStateOf<String?>(null) }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var exportConfirm by remember { mutableStateOf(false) }
    var exportMessage by remember { mutableStateOf<String?>(null) }
    var expiryDoc by remember { mutableStateOf<PersonalVault.Document?>(null) }
    var expiryValue by remember { mutableStateOf("") }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    var ocrDoc by remember { mutableStateOf<PersonalVault.Document?>(null) }
    var ocrText by remember { mutableStateOf("") }
    var ocrBusy by remember { mutableStateOf(false) }
    var protectedBackupMode by remember { mutableStateOf<String?>(null) }
    var backupPassword by remember { mutableStateOf("") }
    var backupPasswordRepeat by remember { mutableStateOf("") }
    var backupFileData by remember { mutableStateOf<ByteArray?>(null) }
    var backupResult by remember { mutableStateOf<String?>(null) }
    var chooseType by remember { mutableStateOf(false) }
    var cameraSide by remember { mutableStateOf("front") }
    var cameraPath by remember { mutableStateOf<String?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var cropPending by remember { mutableStateOf<String?>(null) }
    var cropDocId by remember { mutableStateOf<String?>(null) }
    var cropSide by remember { mutableStateOf("front") }
    val allExistingTags = documents.flatMap { it.tags }.distinct().sorted()
    fun openTagEditor(doc: PersonalVault.Document, isNew: Boolean = false) {
        tagDoc = doc
        tagSelected = doc.tags.toSet()
        tagText = ""
        if (isNew) newDocAwaitingTags = doc.id
    }
    val blue = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White)
    val shareChooserTitle = tr("Sdílet")
    fun shareDocumentPhoto(docId: String, side: String) {
        val bytes = vault.photo(docId, side) ?: return
        runCatching {
            val dir = File(context.cacheDir, "personal_share").apply { mkdirs() }
            // Share only the selected decrypted image, never the vault storage file.
            val output = File(dir, "document_${UUID.randomUUID()}.jpg")
            output.outputStream().use { stream -> bytes.compress(Bitmap.CompressFormat.JPEG, 95, stream) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", output)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, shareChooserTitle))
        }
    }
    fun storePhoto(doc: PersonalVault.Document, side: String, bytes: ByteArray) {
        vault.setPhoto(doc.id, side, bytes)
        val changed = when (side) {
            "front" -> doc.copy(front = true)
            "back" -> doc.copy(back = true)
            else -> doc.copy(extraPhotos = max(doc.extraPhotos, side.removePrefix("extra_").toIntOrNull() ?: 0))
        }
        onChange(documents.filterNot { it.id == doc.id } + changed)
        selected = changed
    }
    fun prepareCrop(doc: PersonalVault.Document, side: String, bmp: Bitmap, rotatePortrait: Boolean) {
        val oriented = if (rotatePortrait && bmp.height > bmp.width) {
            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(90f) }, true)
        } else bmp
        val file = File(context.cacheDir, "personal_crop_${UUID.randomUUID()}.jpg")
        file.outputStream().use { oriented.compress(Bitmap.CompressFormat.JPEG, 96, it) }
        if (oriented !== bmp) oriented.recycle()
        cropDocId = doc.id; cropSide = side; cropPending = file.absolutePath
    }
    val protectedBackupSave = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val data = backupFileData
        if (uri != null && data != null) {
            backupResult = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(data) }
                    ?: error("Nelze vytvořit soubor")
                "Šifrovaná záloha byla uložena. Heslo bezpečně uschovejte."
            }.getOrElse { "Zálohu se nepodařilo uložit: ${it.localizedMessage}" }
        }
        backupFileData = null
    }
    val protectedBackupOpen = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            backupResult = runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Soubor nelze otevřít")
                val result = vault.importProtected(bytes, backupPassword.toCharArray())
                onChange(result)
                "Doklady byly obnoveny. Celkem v úložišti: ${result.size}."
            }.getOrElse { "Obnovení selhalo (nesprávné heslo nebo poškozený soubor): ${it.localizedMessage}" }
        }
        backupPassword = ""
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) {
            var exported = 0
            var errors = 0
            val names = mutableSetOf<String>()
            for (doc in documents) {
                val sides = listOf("front" to "predni", "back" to "zadni") +
                    (1..doc.extraPhotos).map { "extra_$it" to "priloha_$it" }
                for ((side, suffix) in sides) {
                    if (side == "front" && !doc.front || side == "back" && !doc.back) continue
                    val bitmap = vault.photo(doc.id, side)
                    if (bitmap == null) { errors++; continue }
                    val clean = doc.title.trim().replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").take(90).ifBlank { "doklad" }
                    var name = "${clean}_${suffix}.jpg"
                    var counter = 2
                    while (!names.add(name)) { name = "${clean}_${suffix}_${counter++}.jpg" }
                    try {
                        val target = android.provider.DocumentsContract.createDocument(
                            context.contentResolver, android.provider.DocumentsContract.buildDocumentUriUsingTree(
                                tree, android.provider.DocumentsContract.getTreeDocumentId(tree)
                            ), "image/jpeg", name
                        ) ?: error("Nelze vytvořit soubor")
                        context.contentResolver.openOutputStream(target)?.use {
                            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) error("Zápis obrázku selhal")
                        } ?: error("Nelze otevřít výstupní soubor")
                        exported++
                    } catch (_: Exception) { errors++ }
                }
            }
            exportMessage = "Exportováno obrázků: $exported" +
                if (errors > 0) "\nNepodařilo se exportovat: $errors" else ""
        }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val doc = selected
        if (uri != null && doc != null) runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching
            prepareCrop(doc, cameraSide, bmp, false)
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val doc = selected
        val path = cameraPath
        if (ok && doc != null && path != null) runCatching {
            val bytes = File(path).readBytes()
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val sample = (max(bounds.outWidth, bounds.outHeight) / 2600).coerceAtLeast(1)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@runCatching
            // Camera JPEG pixels may already be landscape; only apply its EXIF orientation.
            val exifOrientation = runCatching { ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            val degrees = when (exifOrientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            val oriented = if (degrees != 0f) Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(degrees) }, true) else bmp
            prepareCrop(doc, cameraSide, oriented, false)
        }
        path?.let { File(it).delete() }; cameraPath = null; cameraUri = null
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) cameraUri?.let { camera.launch(it) }
        else { cameraPath?.let { File(it).delete() }; cameraPath = null; cameraUri = null }
    }
    fun takePhoto(doc: PersonalVault.Document, side: String) {
        selected = doc; cameraSide = side
        val dir = File(context.cacheDir, "personal_camera").apply { mkdirs() }
        val file = File(dir, "capture_${UUID.randomUUID()}.jpg")
        cameraPath = file.absolutePath
        cameraUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) camera.launch(cameraUri!!)
        else permission.launch(Manifest.permission.CAMERA)
    }
    Scaffold(topBar = { SimplePurpleTopBar(tr("Osobní")) }, bottomBar = { MainBottomBar(2, onCards, onAdd, onPersonal, onSettings) }) { padding ->
        if (!unlocked) {
            Column(Modifier.fillMaxSize().padding(padding).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Default.Lock, null, Modifier.size(54.dp)); Spacer(Modifier.height(12.dp))
                Text(tr("Pro zobrazení osobních dokladů je nutné ověření."))
                Spacer(Modifier.height(16.dp)); Button(onClick = onPersonal, colors = blue) { Text(tr("Odemknout")) }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(padding).padding(12.dp)) {
                Text(tr("Osobní doklady"), fontWeight = FontWeight.Bold, fontSize = 22.sp)
                Text(tr("Fotografie dokladů nenahrazují úředně platné doklady."), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("TAGy", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { exportConfirm = true },
                        shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Default.IosShare, null, Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Export")
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(selected = selectedTag == null,
                            onClick = { selectedTag = null }, label = { Text("Všechny") })
                    }
                    items(allExistingTags) { tag ->
                        FilterChip(selected = selectedTag == tag,
                            onClick = { selectedTag = if (selectedTag == tag) null else tag },
                            label = { Text(tag) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { protectedBackupMode = "save" },
                        modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Default.Lock, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp)); Text("Záloha dokladů", maxLines = 1)
                    }
                    OutlinedButton(onClick = { protectedBackupMode = "restore" },
                        modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Default.Restore, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp)); Text("Obnovit", maxLines = 1)
                    }
                }
                val visibleDocs = documents.filter { selectedTag == null || selectedTag in it.tags }
                LazyVerticalGrid(columns = GridCells.Fixed(2), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    items(visibleDocs.size) { i ->
                        val doc = visibleDocs[i]
                        val thumbnail = remember(doc.id, doc.front, doc.back) { vault.photo(doc.id, "front") ?: vault.photo(doc.id, "back") }
                        Card(Modifier.fillMaxWidth().height(145.dp).combinedClickable(
                            onClick = { if (doc.front || doc.back) { openPersonalDocument(context, doc.id, if (doc.front) "front" else "back") } else selected = doc },
                            onLongClick = { action = doc }
                        ), shape = RoundedCornerShape(16.dp)) {
                            Box(Modifier.fillMaxSize()) {
                                if (thumbnail != null) Image(thumbnail.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                else Icon(Icons.Default.Badge, null, Modifier.align(Alignment.Center).size(48.dp), tint = MaterialTheme.colorScheme.primary)
                                Box(Modifier.fillMaxWidth().align(Alignment.BottomCenter).background(Color.Black.copy(alpha = 0.72f)).padding(8.dp)) {
                                    Column {
                                        Text(tr(doc.title), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 2)
                                        if (doc.tags.isNotEmpty()) Text(doc.tags.joinToString(" · "), color = Color(0xFFBBDEFB), fontSize = 10.sp, maxLines = 1)
                                        if (doc.expiry.isNotBlank()) Text("Platnost: ${doc.expiry}", color = Color(0xFFFFE0B2), fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth().height(145.dp).clickable { chooseType = true }, shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Icon(Icons.Default.Add, null, Modifier.size(42.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(tr("Přidat doklad"), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
    if (chooseType && unlocked) AlertDialog(onDismissRequest = { chooseType = false }, title = { Text(tr("Přidat doklad")) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            types.forEach { t -> Button(onClick = {
                val doc = PersonalVault.Document(UUID.randomUUID().toString(), t, t, "", "", false, false)
                onChange(documents + doc); chooseType = false; openTagEditor(doc, isNew = true)
            }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Badge, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(tr(t), modifier = Modifier.weight(1f))
                    Icon(Icons.Default.ChevronRight, null, Modifier.size(18.dp))
                }
            }; Spacer(Modifier.height(7.dp)) }
        }
    }, confirmButton = { Button(onClick = { chooseType = false }, colors = blue) { Text(tr("Zrušit")) } })
    selected?.let { doc ->
        if (unlocked) AlertDialog(onDismissRequest = { selected = null }, title = { Text(tr(doc.title)) }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (doc.expiry.isNotBlank()) Text("Platnost: ${doc.expiry}", fontWeight = FontWeight.SemiBold)
                if (doc.note.isNotBlank()) Text("Poznámka / OCR: ${doc.note.take(250)}", maxLines = 5)
                (listOf("front" to "Přední strana", "back" to "Zadní strana") +
                    (1..doc.extraPhotos).map { "extra_$it" to "Další fotografie $it" } +
                    listOf("extra_${doc.extraPhotos + 1}" to "Přidat další fotografii")).forEach { (s, label) ->
                    Text(tr(label), fontWeight = FontWeight.SemiBold)
                    val preview = remember(doc.id, s, doc.front, doc.back) { vault.photo(doc.id, s) }
                    if (preview != null) Image(preview.asImageBitmap(), null, Modifier.fillMaxWidth().height(90.dp).clickable { openPersonalDocument(context, doc.id, s); selected = null }, contentScale = ContentScale.Fit)
                    Button(onClick = { takePhoto(doc, s) }, colors = blue, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.PhotoCamera, null); Spacer(Modifier.width(8.dp)); Text(tr("Vyfotit")) }
                    Button(onClick = { cameraSide = s; gallery.launch("image/*") }, colors = blue, modifier = Modifier.fillMaxWidth()) { Text(tr("Vybrat z galerie"), color = Color.White) }
                }
            }
        }, confirmButton = { Button(onClick = { selected = null }, colors = blue) { Text(tr("Zavřít")) } })
    }
    action?.let { doc ->
        AlertDialog(onDismissRequest = { action = null }, title = { Text(tr(doc.title)) }, text = {
            Column {
                OutlinedButton(onClick = { selected = doc; action = null }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text(tr("Vyfotit znova")) }
                Spacer(Modifier.height(8.dp))
                Button(onClick = { renameDoc = doc; renameText = doc.title; action = null },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("Změnit popis") }
                Spacer(Modifier.height(8.dp))
                Button(onClick = { openTagEditor(doc); action = null },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("Upravit TAGy") }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { expiryDoc = doc; expiryValue = doc.expiry; action = null },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Default.Event, null); Spacer(Modifier.width(8.dp)); Text("Datum platnosti")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = {
                    ocrDoc = doc; ocrText = ""; ocrBusy = true; action = null
                    val bitmap = vault.photo(doc.id, "front") ?: vault.photo(doc.id, "back")
                    if (bitmap == null) { ocrBusy = false; ocrText = "Nejprve přidejte fotografii dokladu." }
                    else {
                        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                        recognizer.process(InputImage.fromBitmap(bitmap, 0))
                            .addOnSuccessListener { result -> ocrText = result.text; ocrBusy = false }
                            .addOnFailureListener { ocrText = "Rozpoznání se nezdařilo: ${it.localizedMessage}"; ocrBusy = false }
                            .addOnCompleteListener { recognizer.close() }
                    }
                }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Default.DocumentScanner, null); Spacer(Modifier.width(8.dp)); Text("Rozpoznat text (OCR)")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { vault.delete(doc.id); onChange(documents.filterNot { it.id == doc.id }); action = null }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text(tr("Smazat")) }
            }
        }, confirmButton = { Button(onClick = { action = null }, colors = blue) { Text(tr("Zrušit"), color = Color.White) } })
    }
    expiryDoc?.let { doc ->
        AlertDialog(onDismissRequest = { expiryDoc = null },
            title = { Text("Platnost dokladu") },
            text = {
                Column {
                    Text("Datum ve formátu RRRR-MM-DD. Před vypršením aplikace zobrazí upozornění, pokud jsou povolena oznámení.")
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = expiryValue, onValueChange = { expiryValue = it },
                        label = { Text("Datum platnosti") }, singleLine = true)
                    if (android.os.Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        TextButton(onClick = { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                            Text("Povolit upozornění v Androidu")
                        }
                    }
                    TextButton(onClick = {
                        val cal = java.util.Calendar.getInstance()
                        DatePickerDialog(context, { _, year, month, day ->
                            expiryValue = "%04d-%02d-%02d".format(Locale.ROOT, year, month + 1, day)
                        }, cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH),
                            cal.get(java.util.Calendar.DAY_OF_MONTH)).show()
                    }) { Text("Vybrat v kalendáři") }
                }
            },
            confirmButton = { TextButton(onClick = {
                val value = expiryValue.trim()
                val valid = value.isBlank() || runCatching {
                    val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { isLenient = false }
                    format.parse(value) != null
                }.getOrDefault(false)
                if (valid) { onChange(documents.map { if (it.id == doc.id) it.copy(expiry = value) else it }); expiryDoc = null }
            }) { Text("Uložit") } },
            dismissButton = { TextButton(onClick = { expiryDoc = null }) { Text("Zrušit") } })
    }
    ocrDoc?.let { doc ->
        AlertDialog(onDismissRequest = { ocrDoc = null }, title = { Text("OCR – rozpoznaný text") },
            text = {
                Column {
                    Text("Text zůstává v telefonu. Zkontrolujte správnost údajů před uložením.")
                    Spacer(Modifier.height(8.dp))
                    if (ocrBusy) CircularProgressIndicator()
                    else OutlinedTextField(value = ocrText, onValueChange = { ocrText = it },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp), maxLines = 12)
                }
            },
            confirmButton = { TextButton(onClick = {
                onChange(documents.map { if (it.id == doc.id) it.copy(note = ocrText.take(6000)) else it })
                ocrDoc = null
            }, enabled = !ocrBusy && ocrText.isNotBlank()) { Text("Uložit jako poznámku") } },
            dismissButton = { TextButton(onClick = { ocrDoc = null }) { Text("Zrušit") } })
    }
    protectedBackupMode?.let { mode ->
        AlertDialog(onDismissRequest = { protectedBackupMode = null; backupPassword = "" },
            title = { Text(if (mode == "save") "Šifrovaná záloha dokladů" else "Obnovit osobní doklady") },
            text = {
                Column {
                    Text("Archiv chráněný heslem obsahuje citlivé fotografie a údaje. Heslo nelze obnovit. Záloha věrnostních karet zůstává oddělená.")
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = backupPassword, onValueChange = { backupPassword = it },
                        label = { Text("Heslo (alespoň 10 znaků)") },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                    if (mode == "save") OutlinedTextField(value = backupPasswordRepeat,
                        onValueChange = { backupPasswordRepeat = it }, label = { Text("Potvrzení hesla") },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                }
            },
            confirmButton = { Button(onClick = {
                if (mode == "save") {
                    backupResult = runCatching {
                        backupFileData = vault.exportProtected(backupPassword.toCharArray())
                        protectedBackupSave.launch("StoKaret_osobni_${System.currentTimeMillis()}.skpv")
                        ""
                    }.getOrElse { "Zálohu nelze vytvořit: ${it.localizedMessage}" }.ifBlank { null }
                } else protectedBackupOpen.launch(arrayOf("*/*"))
                protectedBackupMode = null
                if (mode == "save") { backupPassword = ""; backupPasswordRepeat = "" }
            }, enabled = backupPassword.length >= 10 && (mode != "save" || backupPassword == backupPasswordRepeat)) {
                Text(if (mode == "save") "Uložit archiv" else "Vybrat archiv")
            } },
            dismissButton = { TextButton(onClick = { protectedBackupMode = null; backupPassword = "" }) { Text("Zrušit") } })
    }
    backupResult?.let { message ->
        AlertDialog(onDismissRequest = { backupResult = null }, title = { Text("Záloha dokladů") },
            text = { Text(message) }, confirmButton = { TextButton(onClick = { backupResult = null }) { Text("OK") } })
    }
    tagDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = {
                if (newDocAwaitingTags == doc.id) { selected = doc; newDocAwaitingTags = null }
                tagDoc = null
            },
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (newDocAwaitingTags == doc.id) "TAGy nového dokladu" else "Upravit TAGy") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Vyberte existující TAGy. Každý TAG lze zapnout nebo vypnout samostatně.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    if (allExistingTags.isEmpty()) {
                        Text("Zatím nejsou vytvořené žádné TAGy.", fontSize = 13.sp)
                    } else {
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            allExistingTags.forEach { tag ->
                                FilterChip(
                                    selected = tag in tagSelected,
                                    onClick = {
                                        tagSelected = if (tag in tagSelected) tagSelected - tag
                                            else tagSelected + tag
                                    },
                                    label = { Text(tag) },
                                    leadingIcon = if (tag in tagSelected) {
                                        { Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }
                                    } else null
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = tagText, onValueChange = { tagText = it },
                        label = { Text("Nový TAG") },
                        supportingText = { Text("Více nových TAGů oddělte čárkou.") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            IconButton(onClick = {
                                tagSelected = tagSelected + tagText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                tagText = ""
                            }, enabled = tagText.isNotBlank()) { Icon(Icons.Default.Add, "Přidat TAG") }
                        }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val newTags = tagText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    val tags = (tagSelected + newTags).distinct().sorted()
                    val updated = doc.copy(tags = tags)
                    onChange(documents.map { if (it.id == doc.id) updated else it })
                    if (newDocAwaitingTags == doc.id) {
                        selected = updated
                        newDocAwaitingTags = null
                    }
                    tagDoc = null
                }, shape = RoundedCornerShape(12.dp)) { Text("Uložit") }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (newDocAwaitingTags == doc.id) { selected = doc; newDocAwaitingTags = null }
                    tagDoc = null
                }) { Text("Zrušit") }
            }
        )
    }
    if (exportConfirm) AlertDialog(
        onDismissRequest = { exportConfirm = false },
        title = { Text("Hromadný export dokladů") },
        text = { Text("Všechny uložené přední a zadní strany dokladů budou exportovány jako nešifrované JPG soubory do vybrané složky telefonu. Název souboru vychází z popisu dokladu. K exportovaným souborům mohou mít přístup i jiné aplikace. Pokračovat?") },
        confirmButton = { TextButton(onClick = { exportConfirm = false; folderPicker.launch(null) }) { Text("Vybrat složku") } },
        dismissButton = { TextButton(onClick = { exportConfirm = false }) { Text("Zrušit") } }
    )
    exportMessage?.let { message ->
        AlertDialog(onDismissRequest = { exportMessage = null },
            title = { Text("Výsledek exportu") }, text = { Text(message) },
            confirmButton = { TextButton(onClick = { exportMessage = null }) { Text("OK") } })
    }
    renameDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { renameDoc = null },
            title = { Text("Změnit popis") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Popis dokladu") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val title = renameText.trim()
                    if (title.isNotEmpty()) {
                        onChange(documents.map { if (it.id == doc.id) it.copy(title = title) else it })
                        renameDoc = null
                    }
                }, enabled = renameText.isNotBlank()) { Text("Uložit") }
            },
            dismissButton = { TextButton(onClick = { renameDoc = null }) { Text("Zrušit") } }
        )
    }
    cropPending?.let { path ->
        CardPhotoCropDialog(
            photoPath = path,
            fullScreen = true,
            freeAspect = true,
            onConfirmFlexible = { x, y, w, h ->
                val doc = documents.firstOrNull { it.id == cropDocId }
                if (cropPersonalPhoto(path, x, y, w, h) && doc != null) {
                    storePhoto(doc, cropSide, File(path).readBytes())
                }
                File(path).delete(); cropPending = null; cropDocId = null
            },
            onCancel = { File(path).delete(); cropPending = null; cropDocId = null },
            onConfirm = { x, y, zoom ->
                val doc = documents.firstOrNull { it.id == cropDocId }
                if (cropCardPhoto(path, x, y, zoom) && doc != null) {
                    storePhoto(doc, cropSide, File(path).readBytes())
                }
                File(path).delete(); cropPending = null; cropDocId = null
            }
        )
    }

}

private fun openPersonalDocument(context: Context, id: String, side: String) {
    context.startActivity(Intent(context, PersonalDocumentViewerActivity::class.java).apply {
        putExtra("document_id", id)
        putExtra("document_side", side)
    })
}
