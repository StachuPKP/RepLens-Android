package com.local.replens.ui.screens.auth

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import com.local.replens.ui.components.safeNavigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.local.replens.ui.components.safeStatusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.replens.R
import com.local.replens.data.network.SupabaseModule
import com.local.replens.ui.components.ButtonSize
import com.local.replens.ui.components.ErrorBanner
import com.local.replens.ui.components.RepLensBareInput
import com.local.replens.ui.components.RepLensButton
import com.local.replens.ui.components.RepLensCard
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import com.local.replens.ui.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(authViewModel: AuthViewModel) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()

    var isLogin by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    fun submit() {
        errorMessage = null
        infoMessage = null

        if (!SupabaseModule.isConfigured) {
            haptics?.warning()
            errorMessage = "Brak konfiguracji Supabase. Uzupełnij SUPABASE_URL oraz SUPABASE_PUBLISHABLE_KEY w pliku local.properties."
            return
        }
        if (email.isBlank() || password.isEmpty()) {
            haptics?.warning()
            errorMessage = "Wpisz adres e-mail oraz hasło."
            return
        }
        if (password.length < 6) {
            haptics?.warning()
            errorMessage = "Hasło musi mieć co najmniej 6 znaków."
            return
        }

        submitting = true
        scope.launch {
            try {
                if (isLogin) {
                    val res = authViewModel.signIn(email, password)
                    if (res.error != null) {
                        haptics?.warning()
                        errorMessage = res.error
                    } else {
                        haptics?.success()
                    }
                } else {
                    val res = authViewModel.signUp(email, password)
                    if (res.error != null) {
                        haptics?.warning()
                        errorMessage = res.error
                    } else if (res.needsConfirmation) {
                        haptics?.success()
                        infoMessage = "Konto utworzone! Sprawdź skrzynkę e-mail i kliknij link aktywacyjny (lub wyłącz „Confirm email” w Supabase Auth)."
                        isLogin = true
                    } else {
                        haptics?.success()
                    }
                }
            } finally {
                submitting = false
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(RepLensColors.Bg)
            .safeStatusBarsPadding()
            .safeNavigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
    ) {
        // Brand Logo
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(80.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(RepLensColors.Accent.copy(alpha = 0.15f))
                .border(1.dp, RepLensColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(24.dp)),
        ) {
            Icon(
                imageVector = Icons.Default.FitnessCenter,
                contentDescription = null,
                tint = RepLensColors.Accent,
                modifier = Modifier.size(40.dp),
            )
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.app_name),
            fontSize = 36.sp,
            fontWeight = FontWeight.ExtraBold,
            color = RepLensColors.Text,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.app_tagline),
            fontSize = 14.sp,
            color = RepLensColors.TextMuted,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(26.dp))

        if (!SupabaseModule.isConfigured) {
            RepLensCard(
                containerColor = RepLensColors.Warmup.copy(alpha = 0.11f),
                borderColor = RepLensColors.Warmup.copy(alpha = 0.4f),
                modifier = Modifier.padding(bottom = 16.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = RepLensColors.Warmup,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.auth_missing_config_title),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = RepLensColors.Warmup,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = stringResource(R.string.auth_missing_config_desc),
                            fontSize = 12.sp,
                            color = RepLensColors.TextSecondary,
                        )
                    }
                }
            }
        }

        RepLensCard(padding = 20.dp) {
            // Segmented Login / Register switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(RepLensColors.SurfaceDeep)
                    .padding(4.dp),
            ) {
                listOf(true to stringResource(R.string.auth_login), false to stringResource(R.string.auth_register))
                    .forEach { (loginMode, label) ->
                        val active = isLogin == loginMode
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (active) RepLensColors.Accent else Color.Transparent)
                                .clickable {
                                    haptics?.selection()
                                    isLogin = loginMode
                                    errorMessage = null
                                },
                        ) {
                            Text(
                                text = label,
                                fontSize = 14.sp,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (active) Color.Black else RepLensColors.TextMuted,
                            )
                        }
                    }
            }

            Spacer(Modifier.height(16.dp))

            // Email field
            Text(
                text = stringResource(R.string.auth_email_label),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = RepLensColors.TextMuted,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(RepLensColors.SurfaceDeep)
                    .border(1.dp, RepLensColors.Line, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Email,
                    contentDescription = null,
                    tint = RepLensColors.TextMuted,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                RepLensBareInput(
                    value = email,
                    onValueChange = { email = it },
                    placeholder = "twoj@email.pl",
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(14.dp))

            // Password field
            Text(
                text = stringResource(R.string.auth_password_label),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = RepLensColors.TextMuted,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(RepLensColors.SurfaceDeep)
                    .border(1.dp, RepLensColors.Line, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = RepLensColors.TextMuted,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                RepLensBareInput(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "Minimum 6 znaków",
                    visualTransformation = if (showPassword) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { submit() }),
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (showPassword) "Ukryj hasło" else "Pokaż hasło",
                    tint = RepLensColors.TextMuted,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable {
                            haptics?.selection()
                            showPassword = !showPassword
                        },
                )
            }

            errorMessage?.let {
                Spacer(Modifier.height(14.dp))
                ErrorBanner(it)
            }

            infoMessage?.let { msg ->
                Spacer(Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(RepLensColors.Accent.copy(alpha = 0.12f))
                        .border(1.dp, RepLensColors.Accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = RepLensColors.Accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = msg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = RepLensColors.AccentBright,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            RepLensButton(
                title = if (isLogin) {
                    stringResource(R.string.auth_submit_login)
                } else {
                    stringResource(R.string.auth_submit_register)
                },
                size = ButtonSize.LG,
                loading = submitting,
                onClick = ::submit,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.auth_security_footer),
            fontSize = 12.sp,
            color = RepLensColors.TextDim,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp,
        )
    }
}
