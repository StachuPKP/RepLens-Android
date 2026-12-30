package com.local.replens.ui.screens.diet

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import com.local.replens.ui.components.safeNavigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.local.replens.ui.components.safeStatusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.local.replens.core.Formatters
import com.local.replens.data.model.FavoriteMealInsertDto
import com.local.replens.data.model.MealInsertDto
import com.local.replens.data.model.MealSource
import com.local.replens.data.model.OpenFoodFactsProduct
import com.local.replens.data.network.OpenFoodFactsApi
import com.local.replens.data.network.SupabaseModule
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.domain.AnalyticsEngine
import com.local.replens.domain.BadgeTone
import com.local.replens.ui.components.ButtonSize
import com.local.replens.ui.components.ButtonVariant
import com.local.replens.ui.components.EmptyStateView
import com.local.replens.ui.components.ErrorBanner
import com.local.replens.ui.components.RepLensBadge
import com.local.replens.ui.components.RepLensBareInput
import com.local.replens.ui.components.RepLensButton
import com.local.replens.ui.components.RepLensCard
import com.local.replens.ui.components.RepLensIconButton
import com.local.replens.ui.components.RepLensInput
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

private val GRAM_PRESETS = listOf(50, 100, 150, 200, 250)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BarcodeScannerSheet(
    visible: Boolean,
    userId: String?,
    targetDate: LocalDate,
    onClose: () -> Unit,
    onSaved: () -> Unit,
    onFallbackToManual: (barcode: String) -> Unit,
) {
    if (!visible) return

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val context = LocalContext.current
        val haptics = LocalHaptics.current
        val scope = rememberCoroutineScope()

        var hasCameraPermission by remember {
            mutableStateOf(
                ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED,
            )
        }
        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted ->
            hasCameraPermission = granted
        }

        val scanLock = remember { AtomicBoolean(false) }
        var torchOn by remember { mutableStateOf(false) }
        var manualCodeOpen by remember { mutableStateOf(false) }
        var manualCode by remember { mutableStateOf("") }

        var fetching by remember { mutableStateOf(false) }
        var scannedBarcode by remember { mutableStateOf<String?>(null) }
        var product by remember { mutableStateOf<OpenFoodFactsProduct?>(null) }
        var notFound by remember { mutableStateOf(false) }

        var customName by remember { mutableStateOf("") }
        var grams by remember { mutableStateOf("100") }
        var saveAsFavorite by remember { mutableStateOf(false) }
        var saving by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf<String?>(null) }

        fun lookupBarcode(code: String) {
            val clean = code.trim()
            if (clean.isEmpty()) return
            scanLock.set(true)
            torchOn = false
            scannedBarcode = clean
            fetching = true
            notFound = false
            product = null
            errorMessage = null

            scope.launch {
                try {
                    val found = OpenFoodFactsApi.fetchProduct(clean)
                    if (found == null) {
                        haptics?.warning()
                        notFound = true
                    } else {
                        product = found
                        customName = if (!found.brand.isNullOrBlank()) {
                            "${found.name} (${found.brand})"
                        } else {
                            found.name
                        }
                        grams = (found.servingGrams ?: 100).toString()
                    }
                } catch (e: Exception) {
                    haptics?.warning()
                    errorMessage = SupabaseModule.describeError(e)
                } finally {
                    fetching = false
                }
            }
        }

        fun resetScanner() {
            haptics?.selection()
            scanLock.set(false)
            scannedBarcode = null
            product = null
            notFound = false
            errorMessage = null
            saveAsFavorite = false
        }

        val gramValue = max(0.0, Formatters.parseDecimal(grams) ?: 0.0)
        val factor = gramValue / 100.0
        val computedKcal = product?.let { AnalyticsEngine.roundMacro(it.per100g.kcal * factor) } ?: 0.0
        val computedProtein = product?.let { AnalyticsEngine.roundMacro(it.per100g.protein * factor) } ?: 0.0
        val computedCarbs = product?.let { AnalyticsEngine.roundMacro(it.per100g.carbs * factor) } ?: 0.0
        val computedFat = product?.let { AnalyticsEngine.roundMacro(it.per100g.fat * factor) } ?: 0.0

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(RepLensColors.Bg)
                .safeStatusBarsPadding()
                .safeNavigationBarsPadding()
                .imePadding(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Skaner kodów kreskowych", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text)
                    Text("Skaner EAN / UPC · baza Open Food Facts", fontSize = 12.sp, color = RepLensColors.TextDim)
                }
                Spacer(Modifier.width(12.dp))
                RepLensIconButton(icon = Icons.Default.Close, contentDescription = "Zamknij", onClick = onClose)
            }
            HorizontalDivider(color = RepLensColors.LineSubtle)

            val activeCode = scannedBarcode
            if (activeCode == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                ) {
                    if (!hasCameraPermission) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        ) {
                            RepLensCard {
                                EmptyStateView(
                                    icon = Icons.Default.QrCodeScanner,
                                    title = "Wymagany dostęp do aparatu",
                                    description = "Zezwól aplikacji RepLens na użycie aparatu, aby błyskawicznie skanować kody EAN z opakowań produktów.",
                                    action = {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            RepLensButton(
                                                title = "Włącz aparat",
                                                size = ButtonSize.LG,
                                                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            RepLensButton(
                                                title = "Wpisz kod EAN ręcznie",
                                                variant = ButtonVariant.SECONDARY,
                                                icon = Icons.Default.Keyboard,
                                                onClick = { manualCodeOpen = true },
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .border(1.dp, RepLensColors.Line, RoundedCornerShape(24.dp))
                                .background(Color.Black),
                        ) {
                            CameraBarcodePreview(
                                torchOn = torchOn,
                                onBarcodeDetected = { raw ->
                                    if (scanLock.compareAndSet(false, true)) {
                                        haptics?.success()
                                        lookupBarcode(raw)
                                    }
                                },
                            )

                            // Aiming reticle overlay
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 270.dp, height = 165.dp)
                                        .clip(RoundedCornerShape(22.dp))
                                        .border(2.dp, RepLensColors.Accent.copy(alpha = 0.85f), RoundedCornerShape(22.dp))
                                        .background(Color.Black.copy(alpha = 0.16f)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.86f)
                                            .height(2.dp)
                                            .background(RepLensColors.Accent.copy(alpha = 0.65f)),
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.72f))
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = "Nakieruj ramkę na kod kreskowy produktu",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = RepLensColors.Text,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RepLensButton(
                                title = if (torchOn) "Wyłącz latarkę" else "Latarka",
                                variant = if (torchOn) ButtonVariant.PRIMARY else ButtonVariant.SECONDARY,
                                icon = if (torchOn) Icons.Default.FlashOff else Icons.Default.FlashOn,
                                onClick = { torchOn = !torchOn },
                                modifier = Modifier.weight(1f),
                            )
                            RepLensButton(
                                title = "Wpisz kod",
                                variant = ButtonVariant.SECONDARY,
                                icon = Icons.Default.Keyboard,
                                onClick = { manualCodeOpen = !manualCodeOpen },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    if (manualCodeOpen) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(RepLensColors.Surface)
                                .border(1.dp, RepLensColors.Line, RoundedCornerShape(16.dp))
                                .padding(10.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(RepLensColors.SurfaceDeep)
                                    .border(1.dp, RepLensColors.Line, RoundedCornerShape(11.dp))
                                    .padding(horizontal = 12.dp),
                            ) {
                                RepLensBareInput(
                                    value = manualCode,
                                    onValueChange = { manualCode = it },
                                    placeholder = "Wpisz kod EAN (np. 5900512300108)",
                                    fontSize = 14.sp,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Search,
                                    ),
                                    keyboardActions = KeyboardActions(onSearch = { lookupBarcode(manualCode) }),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            RepLensButton(
                                title = "Szukaj",
                                size = ButtonSize.SM,
                                onClick = { lookupBarcode(manualCode) },
                            )
                        }
                    }
                }
            } else {
                // Scanned result view
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    val foundProduct = product
                    when {
                        fetching -> {
                            RepLensCard {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                ) {
                                    CircularProgressIndicator(color = RepLensColors.Accent)
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = "Szukam kodu $activeCode w Open Food Facts…",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = RepLensColors.Text,
                                    )
                                }
                            }
                        }

                        notFound -> {
                            RepLensCard {
                                EmptyStateView(
                                    icon = Icons.Default.QrCodeScanner,
                                    title = "Nie znaleziono produktu w bazie",
                                    description = "Kod $activeCode nie figuruje jeszcze w bazie Open Food Facts. Możesz jednym dotknięciem wpisać wartości z etykiety ręcznie.",
                                )
                                RepLensButton(
                                    title = "Wpisz wartości z opakowania ręcznie",
                                    size = ButtonSize.LG,
                                    icon = Icons.Default.EditNote,
                                    onClick = {
                                        onClose()
                                        onFallbackToManual(activeCode)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(8.dp))
                                RepLensButton(
                                    title = "Skanuj inny kod",
                                    variant = ButtonVariant.SECONDARY,
                                    icon = Icons.Default.Refresh,
                                    onClick = ::resetScanner,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        foundProduct != null -> {
                            RepLensCard(
                                containerColor = RepLensColors.Accent.copy(alpha = 0.11f),
                                borderColor = RepLensColors.Accent.copy(alpha = 0.35f),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    RepLensBadge("EAN: ${foundProduct.barcode}", tone = BadgeTone.ACCENT)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(RepLensColors.SurfaceDeep)
                                            .clickable { resetScanner() }
                                            .padding(horizontal = 9.dp, vertical = 5.dp),
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Skanuj inny", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Accent)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(foundProduct.name, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text)
                                if (!foundProduct.brand.isNullOrBlank()) {
                                    Text("Marka: ${foundProduct.brand}", fontSize = 12.sp, color = RepLensColors.TextSecondary)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(RepLensColors.SurfaceDeep)
                                        .padding(horizontal = 11.dp, vertical = 8.dp),
                                ) {
                                    Text("W 100 g:", fontSize = 12.sp, color = RepLensColors.TextMuted)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${Formatters.formatNumber(foundProduct.per100g.kcal, 0)} kcal · " +
                                            "B: ${Formatters.formatNumber(foundProduct.per100g.protein, 1)}g · " +
                                            "W: ${Formatters.formatNumber(foundProduct.per100g.carbs, 1)}g · " +
                                            "T: ${Formatters.formatNumber(foundProduct.per100g.fat, 1)}g",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RepLensColors.Text,
                                        textAlign = TextAlign.End,
                                    )
                                }
                            }

                            RepLensInput(
                                value = customName,
                                onValueChange = { customName = it },
                                label = "Nazwa w dzienniku",
                                placeholder = foundProduct.name,
                            )

                            RepLensCard {
                                RepLensInput(
                                    value = grams,
                                    onValueChange = { grams = Formatters.sanitizeDecimalInput(it) },
                                    label = "Zjedzona gramatura (g / ml)",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                )
                                Spacer(Modifier.height(10.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    foundProduct.servingGrams?.let { srv ->
                                        val active = gramValue == srv.toDouble()
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(if (active) RepLensColors.Accent else RepLensColors.Accent.copy(alpha = 0.12f))
                                                .border(1.dp, RepLensColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(11.dp))
                                                .clickable {
                                                    haptics?.selection()
                                                    grams = srv.toString()
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                text = "1 porcja (${srv}g)",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (active) Color.Black else RepLensColors.Accent,
                                            )
                                        }
                                    }
                                    for (preset in GRAM_PRESETS) {
                                        val active = gramValue == preset.toDouble()
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(if (active) RepLensColors.Accent else RepLensColors.SurfaceDeep)
                                                .border(
                                                    1.dp,
                                                    if (active) RepLensColors.Accent else RepLensColors.Line,
                                                    RoundedCornerShape(11.dp),
                                                )
                                                .clickable {
                                                    haptics?.selection()
                                                    grams = preset.toString()
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                text = "${preset}g",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (active) Color.Black else RepLensColors.TextSecondary,
                                            )
                                        }
                                    }
                                }
                            }

                            RepLensCard {
                                Text(
                                    text = "WYLICZONE DLA ${Formatters.formatNumber(gramValue, 0)} G",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RepLensColors.TextDim,
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "${Formatters.formatNumber(computedKcal, 0)} kcal",
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = RepLensColors.Accent,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(
                                            "Białko" to computedProtein,
                                            "Węgle" to computedCarbs,
                                            "Tłuszcz" to computedFat,
                                        ).forEach { (lbl, v) ->
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(11.dp))
                                                    .background(RepLensColors.SurfaceDeep)
                                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                            ) {
                                                Text(lbl, fontSize = 10.sp, color = RepLensColors.TextDim)
                                                Text("${Formatters.formatNumber(v, 1)}g", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text)
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(RepLensColors.Surface)
                                    .border(1.dp, RepLensColors.Line, RoundedCornerShape(18.dp))
                                    .clickable {
                                        haptics?.selection()
                                        saveAsFavorite = !saveAsFavorite
                                    }
                                    .padding(16.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (saveAsFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = null,
                                        tint = if (saveAsFavorite) RepLensColors.Accent else RepLensColors.TextMuted,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text("Zapisz też w Ulubionych", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (saveAsFavorite) RepLensColors.Accent else RepLensColors.SurfaceDeep)
                                        .border(
                                            1.dp,
                                            if (saveAsFavorite) RepLensColors.Accent else RepLensColors.Line,
                                            RoundedCornerShape(8.dp),
                                        ),
                                ) {
                                    if (saveAsFavorite) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            errorMessage?.let { ErrorBanner(it) }

                            RepLensButton(
                                title = "Dodaj posiłek do dziennika",
                                size = ButtonSize.LG,
                                loading = saving,
                                onClick = {
                                    val uid = userId ?: return@RepLensButton
                                    if (gramValue <= 0.0) {
                                        haptics?.warning()
                                        errorMessage = "Podaj gramaturę większą od 0 g."
                                        return@RepLensButton
                                    }
                                    val baseTitle = customName.trim().ifEmpty { foundProduct.name }
                                    val displayTitle = "$baseTitle (${Formatters.formatNumber(gramValue, 0)}g)"

                                    saving = true
                                    scope.launch {
                                        try {
                                            RepLensRepository.insertMeal(
                                                MealInsertDto(
                                                    userId = uid,
                                                    eatenAt = Formatters.buildEatenAtForDate(targetDate),
                                                    name = displayTitle,
                                                    source = MealSource.BARCODE,
                                                    kcal = computedKcal,
                                                    protein = computedProtein,
                                                    carbs = computedCarbs,
                                                    fat = computedFat,
                                                    barcode = foundProduct.barcode,
                                                    rawInput = "${foundProduct.barcode} · ${Formatters.formatNumber(gramValue, 0)}g",
                                                ),
                                            )
                                            if (saveAsFavorite) {
                                                runCatching {
                                                    RepLensRepository.insertFavoriteMeal(
                                                        FavoriteMealInsertDto(
                                                            userId = uid,
                                                            name = displayTitle,
                                                            source = MealSource.BARCODE,
                                                            kcal = computedKcal,
                                                            protein = computedProtein,
                                                            carbs = computedCarbs,
                                                            fat = computedFat,
                                                            rawInput = foundProduct.barcode,
                                                        ),
                                                    )
                                                }
                                            }
                                            haptics?.success()
                                            onSaved()
                                            onClose()
                                        } catch (e: Exception) {
                                            haptics?.warning()
                                            errorMessage = SupabaseModule.describeError(e)
                                        } finally {
                                            saving = false
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        errorMessage != null -> {
                            RepLensCard {
                                ErrorBanner(errorMessage.orEmpty())
                                Spacer(Modifier.height(10.dp))
                                RepLensButton(
                                    title = "Wpisz wartości ręcznie",
                                    icon = Icons.Default.EditNote,
                                    onClick = {
                                        onClose()
                                        onFallbackToManual(activeCode)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(8.dp))
                                RepLensButton(
                                    title = "Spróbuj ponownie",
                                    variant = ButtonVariant.SECONDARY,
                                    onClick = ::resetScanner,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraBarcodePreview(
    torchOn: Boolean,
    onBarcodeDetected: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(torchOn, cameraRef) {
        runCatching { cameraRef?.cameraControl?.enableTorch(torchOn) }
    }

    DisposableEffect(lifecycleOwner) {
        val executor = Executors.newSingleThreadExecutor()
        val scanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                    Barcode.FORMAT_EAN_13,
                    Barcode.FORMAT_EAN_8,
                    Barcode.FORMAT_UPC_A,
                    Barcode.FORMAT_UPC_E,
                )
                .build(),
        )
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)

        val listener = Runnable {
            runCatching {
                val provider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                analysis.setAnalyzer(executor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage == null) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    val input = InputImage.fromMediaImage(
                        mediaImage,
                        imageProxy.imageInfo.rotationDegrees,
                    )
                    scanner.process(input)
                        .addOnSuccessListener { barcodes ->
                            val value = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                            if (!value.isNullOrBlank()) {
                                mainExecutor.execute { onBarcodeDetected(value) }
                            }
                        }
                        .addOnCompleteListener {
                            imageProxy.close()
                        }
                }

                provider.unbindAll()
                cameraRef = provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                )
            }
        }
        cameraProviderFuture.addListener(listener, mainExecutor)

        onDispose {
            runCatching { cameraProviderFuture.get().unbindAll() }
            runCatching { scanner.close() }
            executor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize(),
    )
}
