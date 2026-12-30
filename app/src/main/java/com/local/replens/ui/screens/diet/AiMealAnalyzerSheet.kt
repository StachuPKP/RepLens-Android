package com.local.replens.ui.screens.diet

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import com.local.replens.ui.components.safeNavigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.local.replens.ui.components.safeStatusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.local.replens.core.CompressedPhoto
import com.local.replens.core.Formatters
import com.local.replens.core.ImageCompressor
import com.local.replens.data.model.AiAnalyzedMeal
import com.local.replens.data.model.AiConfidence
import com.local.replens.data.model.FavoriteMealInsertDto
import com.local.replens.data.model.MealInsertDto
import com.local.replens.data.model.MealItem
import com.local.replens.data.model.MealSource
import com.local.replens.data.network.AiNutritionApi
import com.local.replens.data.network.SupabaseModule
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.domain.AnalyticsEngine
import com.local.replens.domain.BadgeTone
import com.local.replens.ui.components.ButtonSize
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
import java.io.File
import java.time.LocalDate
import kotlin.math.roundToInt

private val AI_PORTION_MULTIPLIERS = listOf(0.5, 0.75, 1.0, 1.25, 1.5)

private fun confidenceBadge(c: AiConfidence): Pair<String, BadgeTone> = when (c) {
    AiConfidence.HIGH -> "Wysoka pewność AI" to BadgeTone.ACCENT
    AiConfidence.MEDIUM -> "Średnia pewność AI" to BadgeTone.WARNING
    AiConfidence.LOW -> "Niska pewność AI — zweryfikuj" to BadgeTone.NEUTRAL
}

@Composable
fun AiMealAnalyzerSheet(
    visible: Boolean,
    userId: String?,
    targetDate: LocalDate,
    onClose: () -> Unit,
    onSaved: () -> Unit,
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

        var photo by remember { mutableStateOf<CompressedPhoto?>(null) }
        var compressing by remember { mutableStateOf(false) }
        var textContext by remember { mutableStateOf("") }
        var analyzing by remember { mutableStateOf(false) }

        var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

        var analysis by remember { mutableStateOf<AiAnalyzedMeal?>(null) }
        var multiplier by remember { mutableDoubleStateOf(1.0) }
        var mealName by remember { mutableStateOf("") }
        var kcal by remember { mutableStateOf("") }
        var protein by remember { mutableStateOf("") }
        var carbs by remember { mutableStateOf("") }
        var fat by remember { mutableStateOf("") }
        var saveAsFavorite by remember { mutableStateOf(false) }
        var saving by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf<String?>(null) }

        fun processPickedUri(uri: Uri) {
            errorMessage = null
            compressing = true
            scope.launch {
                try {
                    photo = ImageCompressor.compressMealPhoto(context, uri)
                    haptics?.success()
                } catch (e: Exception) {
                    haptics?.warning()
                    errorMessage = SupabaseModule.describeError(e)
                } finally {
                    compressing = false
                }
            }
        }

        val cameraLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.TakePicture(),
        ) { success ->
            val uri = pendingCaptureUri
            if (success && uri != null) {
                processPickedUri(uri)
            }
        }

        fun launchCameraCapture() {
            runCatching {
                val dir = File(context.cacheDir, "captures").apply { mkdirs() }
                val file = File(dir, "meal_${System.currentTimeMillis()}.jpg")
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file,
                )
                pendingCaptureUri = uri
                cameraLauncher.launch(uri)
            }.onFailure {
                haptics?.warning()
                errorMessage = "Nie udało się uruchomić aparatu: ${it.message}"
            }
        }

        val cameraPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted ->
            if (granted) {
                launchCameraCapture()
            } else {
                haptics?.warning()
                errorMessage = "Brak dostępu do aparatu. Zezwól na użycie aparatu w ustawieniach Androida."
            }
        }

        val galleryLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            if (uri != null) processPickedUri(uri)
        }

        fun applyMultiplier(factor: Double) {
            val data = analysis ?: return
            haptics?.selection()
            multiplier = factor
            kcal = Formatters.toEditableInput(AnalyticsEngine.roundMacro(data.total.kcal * factor))
            protein = Formatters.toEditableInput(AnalyticsEngine.roundMacro(data.total.protein * factor))
            carbs = Formatters.toEditableInput(AnalyticsEngine.roundMacro(data.total.carbs * factor))
            fat = Formatters.toEditableInput(AnalyticsEngine.roundMacro(data.total.fat * factor))
        }

        val previewBitmap = remember(photo) {
            photo?.jpegBytes?.let { bytes ->
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }
        }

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    if (analysis != null) {
                        RepLensIconButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Wróć do zdjęcia i opisu",
                            onClick = {
                                analysis = null
                                errorMessage = null
                            },
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Column {
                        Text(
                            text = if (analysis != null) "Weryfikacja analizy AI" else "Analiza posiłku AI",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = RepLensColors.Text,
                        )
                        Text(
                            text = if (analysis != null) {
                                "Sprawdź składniki, dopasuj porcję i zapisz"
                            } else {
                                "Gemini AI · zdjęcie, opis lub oba naraz"
                            },
                            fontSize = 12.sp,
                            color = RepLensColors.TextDim,
                        )
                    }
                }
                RepLensIconButton(icon = Icons.Default.Close, contentDescription = "Zamknij", onClick = onClose)
            }
            HorizontalDivider(color = RepLensColors.LineSubtle)

            val currentAnalysis = analysis
            if (currentAnalysis == null) {
                // STEP 1: Capture & Context
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    val currentPhoto = photo
                    if (currentPhoto != null && previewBitmap != null) {
                        RepLensCard(padding = 12.dp) {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = "Zdjęcie posiłku",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                RepLensBadge(
                                    label = "Skompresowano: ${currentPhoto.width}×${currentPhoto.height}px (~${currentPhoto.approxKb} KB)",
                                    tone = BadgeTone.ACCENT,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(RepLensColors.Danger.copy(alpha = 0.14f))
                                        .clickable {
                                            haptics?.selection()
                                            photo = null
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = RepLensColors.Danger, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Usuń", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Danger)
                                }
                            }
                        }
                    } else {
                        RepLensCard {
                            Text("1. Zdjęcie posiłku (opcjonalne)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                            Spacer(Modifier.height(12.dp))
                            if (compressing) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 20.dp),
                                ) {
                                    CircularProgressIndicator(color = RepLensColors.Accent)
                                    Spacer(Modifier.height(8.dp))
                                    Text("Kompresja zdjęcia do 1024px…", fontSize = 12.sp, color = RepLensColors.TextMuted)
                                }
                            } else {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 96.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(RepLensColors.Accent.copy(alpha = 0.11f))
                                            .border(1.dp, RepLensColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                            .clickable {
                                                haptics?.selection()
                                                val granted = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.CAMERA,
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (granted) {
                                                    launchCameraCapture()
                                                } else {
                                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                                }
                                            },
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(12.dp),
                                        ) {
                                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(26.dp))
                                            Spacer(Modifier.height(6.dp))
                                            Text("Zrób zdjęcie", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Accent)
                                        }
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 96.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(RepLensColors.SurfaceDeep)
                                            .border(1.dp, RepLensColors.Line, RoundedCornerShape(16.dp))
                                            .clickable {
                                                haptics?.selection()
                                                galleryLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                                )
                                            },
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(12.dp),
                                        ) {
                                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = RepLensColors.Text, modifier = Modifier.size(26.dp))
                                            Spacer(Modifier.height(6.dp))
                                            Text("Z galerii", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    RepLensCard {
                        Text(
                            text = if (photo != null) {
                                "2. Kontekst dla AI (opcjonalny, ma priorytet nad zdjęciem)"
                            } else {
                                "2. Opis posiłku (możesz analizować sam tekst bez zdjęcia)"
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = RepLensColors.Text,
                        )
                        Spacer(Modifier.height(10.dp))
                        RepLensInput(
                            value = textContext,
                            onValueChange = { textContext = it },
                            placeholder = "np. 200g fileta z kurczaka z Air Fryera bez oleju, 80g ryżu basmati, sos zero",
                            hint = "Podane tutaj gramatury i informacja o tłuszczu mają pierwszeństwo przed samym zdjęciem.",
                            multiline = true,
                        )
                    }

                    errorMessage?.let { ErrorBanner(it) }

                    RepLensButton(
                        title = if (analyzing) "Analizuję w Gemini AI…" else "Analizuj posiłek z AI",
                        size = ButtonSize.LG,
                        icon = Icons.Default.AutoAwesome,
                        loading = analyzing,
                        enabled = !compressing,
                        onClick = {
                            errorMessage = null
                            if (photo == null && textContext.isBlank()) {
                                haptics?.warning()
                                errorMessage = "Zrób zdjęcie posiłku, wybierz z galerii lub wpisz opis tekstowy."
                                return@RepLensButton
                            }
                            haptics?.impactLight()
                            analyzing = true
                            scope.launch {
                                try {
                                    val data = AiNutritionApi.analyzeMeal(
                                        imageBase64 = photo?.base64,
                                        mimeType = photo?.mimeType ?: "image/jpeg",
                                        textContext = textContext.trim().ifEmpty { null },
                                    )
                                    analysis = data
                                    multiplier = 1.0
                                    mealName = data.mealName
                                    kcal = Formatters.toEditableInput(AnalyticsEngine.roundMacro(data.total.kcal))
                                    protein = Formatters.toEditableInput(AnalyticsEngine.roundMacro(data.total.protein))
                                    carbs = Formatters.toEditableInput(AnalyticsEngine.roundMacro(data.total.carbs))
                                    fat = Formatters.toEditableInput(AnalyticsEngine.roundMacro(data.total.fat))
                                    haptics?.success()
                                } catch (e: Exception) {
                                    haptics?.warning()
                                    errorMessage = SupabaseModule.describeError(e)
                                } finally {
                                    analyzing = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                // STEP 2: Verification & Save
                val (confLabel, confTone) = confidenceBadge(currentAnalysis.confidence)
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    RepLensCard(
                        containerColor = RepLensColors.Accent.copy(alpha = 0.11f),
                        borderColor = RepLensColors.Accent.copy(alpha = 0.35f),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            RepLensBadge(confLabel, tone = confTone)
                            photo?.let {
                                Text("~${it.approxKb} KB JPEG", fontSize = 11.sp, color = RepLensColors.TextMuted)
                            }
                        }
                        if (currentAnalysis.notes.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(7.dp))
                                Text(currentAnalysis.notes, fontSize = 12.sp, color = RepLensColors.TextSecondary)
                            }
                        }
                    }

                    RepLensInput(
                        value = mealName,
                        onValueChange = { mealName = it },
                        label = "Nazwa posiłku",
                        placeholder = "Nazwa posiłku",
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("MNOŻNIK ZJEDZONEJ PORCJI", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.TextDim)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (factor in AI_PORTION_MULTIPLIERS) {
                                val active = multiplier == factor
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (active) RepLensColors.Accent else RepLensColors.Surface)
                                        .border(
                                            1.dp,
                                            if (active) RepLensColors.Accent else RepLensColors.Line,
                                            RoundedCornerShape(11.dp),
                                        )
                                        .clickable { applyMultiplier(factor) },
                                ) {
                                    Text(
                                        text = "${Formatters.formatNumber(factor)}x",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (active) Color.Black else RepLensColors.TextSecondary,
                                    )
                                }
                            }
                        }
                    }

                    RepLensCard {
                        Text("Podsumowanie makro (możesz skorygować)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                        Spacer(Modifier.height(10.dp))
                        RepLensInput(
                            value = kcal,
                            onValueChange = { kcal = Formatters.sanitizeDecimalInput(it) },
                            label = "Kalorie (kcal)",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(
                                Triple("Białko (g)", protein) { v: String -> protein = Formatters.sanitizeDecimalInput(v) },
                                Triple("Węgle (g)", carbs) { v: String -> carbs = Formatters.sanitizeDecimalInput(v) },
                                Triple("Tłuszcze (g)", fat) { v: String -> fat = Formatters.sanitizeDecimalInput(v) },
                            ).forEach { (lbl, cur, setter) ->
                                Column(Modifier.weight(1f)) {
                                    Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = RepLensColors.TextMuted)
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(RepLensColors.SurfaceDeep)
                                            .border(1.dp, RepLensColors.Line, RoundedCornerShape(14.dp)),
                                    ) {
                                        RepLensBareInput(
                                            value = cur,
                                            onValueChange = setter,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            textAlign = TextAlign.Center,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (currentAnalysis.items.isNotEmpty()) {
                        RepLensCard {
                            Text(
                                text = "ROZPOZNANE SKŁADNIKI (${currentAnalysis.items.size})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.TextDim,
                            )
                            Spacer(Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (item in currentAnalysis.items) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(RepLensColors.SurfaceDeep)
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(item.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                                            Text(
                                                text = "~${(item.estimatedGrams * multiplier).roundToInt()} g · " +
                                                    "B: ${Formatters.formatNumber(item.protein * multiplier, 1)}g · " +
                                                    "W: ${Formatters.formatNumber(item.carbs * multiplier, 1)}g · " +
                                                    "T: ${Formatters.formatNumber(item.fat * multiplier, 1)}g",
                                                fontSize = 11.sp,
                                                color = RepLensColors.TextDim,
                                            )
                                        }
                                        Text(
                                            text = "${(item.kcal * multiplier).roundToInt()} kcal",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = RepLensColors.Accent,
                                        )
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
                        title = "Zapisz posiłek",
                        size = ButtonSize.LG,
                        loading = saving,
                        onClick = {
                            errorMessage = null
                            val uid = userId ?: return@RepLensButton
                            val trimmed = mealName.trim()
                            if (trimmed.isEmpty()) {
                                haptics?.warning()
                                errorMessage = "Podaj nazwę posiłku."
                                return@RepLensButton
                            }
                            val finalKcal = AnalyticsEngine.roundMacro(Formatters.parseDecimal(kcal) ?: 0.0)
                            val finalProtein = AnalyticsEngine.roundMacro(Formatters.parseDecimal(protein) ?: 0.0)
                            val finalCarbs = AnalyticsEngine.roundMacro(Formatters.parseDecimal(carbs) ?: 0.0)
                            val finalFat = AnalyticsEngine.roundMacro(Formatters.parseDecimal(fat) ?: 0.0)

                            val scaledItems = currentAnalysis.items.map { item ->
                                MealItem(
                                    name = item.name,
                                    estimatedGrams = (item.estimatedGrams * multiplier).roundToInt().toDouble(),
                                    kcal = AnalyticsEngine.roundMacro(item.kcal * multiplier),
                                    protein = AnalyticsEngine.roundMacro(item.protein * multiplier),
                                    carbs = AnalyticsEngine.roundMacro(item.carbs * multiplier),
                                    fat = AnalyticsEngine.roundMacro(item.fat * multiplier),
                                )
                            }

                            saving = true
                            scope.launch {
                                try {
                                    val uploadedPath = photo?.jpegBytes?.let { bytes ->
                                        RepLensRepository.uploadMealPhoto(uid, bytes)
                                    }
                                    RepLensRepository.insertMeal(
                                        MealInsertDto(
                                            userId = uid,
                                            eatenAt = Formatters.buildEatenAtForDate(targetDate),
                                            name = trimmed,
                                            source = MealSource.AI_PHOTO,
                                            kcal = finalKcal,
                                            protein = finalProtein,
                                            carbs = finalCarbs,
                                            fat = finalFat,
                                            items = scaledItems,
                                            rawInput = textContext.trim().ifEmpty { if (photo != null) "[Zdjęcie posiłku]" else null },
                                            aiNotes = currentAnalysis.notes.ifBlank { null },
                                            confidence = currentAnalysis.confidence,
                                            photoPath = uploadedPath,
                                        ),
                                    )
                                    if (saveAsFavorite) {
                                        runCatching {
                                            RepLensRepository.insertFavoriteMeal(
                                                FavoriteMealInsertDto(
                                                    userId = uid,
                                                    name = trimmed,
                                                    kcal = finalKcal,
                                                    protein = finalProtein,
                                                    carbs = finalCarbs,
                                                    fat = finalFat,
                                                    items = scaledItems,
                                                    rawInput = textContext.trim().ifEmpty { null },
                                                    aiNotes = currentAnalysis.notes.ifBlank { null },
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

                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}
