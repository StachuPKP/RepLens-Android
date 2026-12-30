package com.local.replens.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.local.replens.ui.components.safeStatusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.replens.domain.BadgeTone
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors

enum class ButtonVariant { PRIMARY, SECONDARY, OUTLINE, GHOST, DANGER }
enum class ButtonSize { SM, MD, LG }

@Composable
fun RepLensButton(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.PRIMARY,
    size: ButtonSize = ButtonSize.MD,
    icon: ImageVector? = null,
    loading: Boolean = false,
    enabled: Boolean = true,
) {
    val haptics = LocalHaptics.current
    val height = when (size) {
        ButtonSize.SM -> 40.dp
        ButtonSize.MD -> 48.dp
        ButtonSize.LG -> 54.dp
    }
    val shape = RoundedCornerShape(if (size == ButtonSize.SM) 12.dp else 16.dp)
    val fontSize = when (size) {
        ButtonSize.SM -> 13.sp
        ButtonSize.MD -> 14.sp
        ButtonSize.LG -> 16.sp
    }
    val iconSize = when (size) {
        ButtonSize.SM -> 16.dp
        ButtonSize.MD -> 17.dp
        ButtonSize.LG -> 20.dp
    }

    val containerColor = when (variant) {
        ButtonVariant.PRIMARY -> RepLensColors.Accent
        ButtonVariant.SECONDARY -> RepLensColors.Surface2
        ButtonVariant.OUTLINE -> Color.Transparent
        ButtonVariant.GHOST -> Color.Transparent
        ButtonVariant.DANGER -> RepLensColors.Danger.copy(alpha = 0.14f)
    }
    val contentColor = when (variant) {
        ButtonVariant.PRIMARY -> Color.Black
        ButtonVariant.SECONDARY -> RepLensColors.Text
        ButtonVariant.OUTLINE -> RepLensColors.Text
        ButtonVariant.GHOST -> RepLensColors.TextSecondary
        ButtonVariant.DANGER -> RepLensColors.Danger
    }
    val border = when (variant) {
        ButtonVariant.OUTLINE -> BorderStroke(1.dp, RepLensColors.Line)
        ButtonVariant.DANGER -> BorderStroke(1.dp, RepLensColors.Danger.copy(alpha = 0.35f))
        else -> null
    }

    Button(
        onClick = {
            haptics?.selection()
            onClick()
        },
        enabled = enabled && !loading,
        shape = shape,
        border = border,
        contentPadding = PaddingValues(
            horizontal = when (size) {
                ButtonSize.SM -> 11.dp
                ButtonSize.MD -> 13.dp
                ButtonSize.LG -> 16.dp
            },
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.45f),
            disabledContentColor = contentColor.copy(alpha = 0.55f),
        ),
        modifier = modifier.height(height),
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = contentColor,
                strokeWidth = 2.2.dp,
                modifier = Modifier.size(18.dp),
            )
        } else {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = title,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun RepLensIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = RepLensColors.Text,
    containerColor: Color = RepLensColors.Surface2,
    size: Dp = 42.dp,
) {
    val haptics = LocalHaptics.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .clickable {
                haptics?.selection()
                onClick()
            },
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun RepLensCard(
    modifier: Modifier = Modifier,
    containerColor: Color = RepLensColors.Surface,
    borderColor: Color = RepLensColors.Line,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(22.dp))
            .padding(padding),
        content = content,
    )
}

@Composable
fun RepLensBareInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    fontSize: TextUnit = 16.sp,
    fontWeight: FontWeight = FontWeight.Normal,
    textColor: Color = RepLensColors.Text,
    textAlign: TextAlign = TextAlign.Start,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        cursorBrush = SolidColor(RepLensColors.Accent),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        textStyle = TextStyle(
            color = textColor,
            fontSize = fontSize,
            lineHeight = if (singleLine) TextUnit.Unspecified else (fontSize.value + 5f).sp,
            fontWeight = fontWeight,
            textAlign = textAlign,
        ),
        modifier = modifier,
        decorationBox = { innerTextField ->
            Box(
                contentAlignment = when (textAlign) {
                    TextAlign.Center -> Alignment.Center
                    TextAlign.End -> Alignment.CenterEnd
                    else -> Alignment.CenterStart
                },
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        color = RepLensColors.TextDim,
                        fontSize = fontSize,
                        lineHeight = if (singleLine) TextUnit.Unspecified else (fontSize.value + 5f).sp,
                        fontWeight = fontWeight,
                        textAlign = textAlign,
                        maxLines = if (singleLine) 1 else 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                innerTextField()
            }
        },
    )
}

@Composable
fun RepLensInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    hint: String? = null,
    multiline: Boolean = false,
    fontSize: TextUnit = if (multiline) 14.sp else 16.sp,
    fontWeight: FontWeight = FontWeight.Normal,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = RepLensColors.TextMuted,
            )
        }
        Box(
            contentAlignment = if (multiline) Alignment.TopStart else Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = if (multiline) 88.dp else 52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(RepLensColors.Surface)
                .border(1.dp, RepLensColors.Line, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = if (multiline) 12.dp else 0.dp),
        ) {
            RepLensBareInput(
                value = value,
                onValueChange = onValueChange,
                placeholder = placeholder,
                fontSize = fontSize,
                fontWeight = fontWeight,
                singleLine = !multiline,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (!hint.isNullOrBlank()) {
            Text(
                text = hint,
                style = MaterialTheme.typography.labelSmall,
                color = RepLensColors.TextDim,
            )
        }
    }
}

@Composable
fun RepLensChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    neutralSelected: Boolean = false,
) {
    val haptics = LocalHaptics.current
    val bg = when {
        selected && neutralSelected -> RepLensColors.TextSecondary
        selected -> RepLensColors.Accent
        else -> RepLensColors.Surface
    }
    val border = when {
        selected && neutralSelected -> RepLensColors.TextSecondary
        selected -> RepLensColors.Accent
        else -> RepLensColors.Line
    }
    val textColor = if (selected) Color.Black else RepLensColors.TextSecondary

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .clickable {
                haptics?.selection()
                onClick()
            }
            .padding(horizontal = 15.dp),
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = textColor,
        )
    }
}

@Composable
fun RepLensBadge(
    label: String,
    modifier: Modifier = Modifier,
    tone: BadgeTone = BadgeTone.NEUTRAL,
) {
    val (bg, fg) = when (tone) {
        BadgeTone.ACCENT -> RepLensColors.Accent.copy(alpha = 0.16f) to RepLensColors.Accent
        BadgeTone.WARNING -> RepLensColors.Warmup.copy(alpha = 0.16f) to RepLensColors.Warmup
        BadgeTone.NEUTRAL -> RepLensColors.Surface2 to RepLensColors.TextSecondary
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
        )
    }
}

@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 8.dp),
    ) {
        Text(
            text = title.uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp,
            color = RepLensColors.TextDim,
        )
        action?.invoke()
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    description: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 28.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(RepLensColors.Surface2),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = RepLensColors.TextMuted,
                modifier = Modifier.size(26.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = RepLensColors.Text,
            textAlign = TextAlign.Center,
        )
        if (!description.isNullOrBlank()) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = RepLensColors.TextDim,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth()) { action() }
        }
    }
}

@Composable
fun LoadingScreen(label: String = "Ładowanie RepLens…") {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(RepLensColors.Bg),
    ) {
        CircularProgressIndicator(color = RepLensColors.Accent)
        Spacer(Modifier.height(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = RepLensColors.TextDim,
        )
    }
}

@Composable
fun RepLensStepper(
    value: Int,
    onChange: (Int) -> Unit,
    min: Int = 1,
    max: Int = 20,
    suffix: String? = null,
) {
    val haptics = LocalHaptics.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(RepLensColors.Surface2),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clickable {
                    val next = (value - 1).coerceIn(min, max)
                    if (next != value) {
                        haptics?.selection()
                        onChange(next)
                    }
                },
        ) {
            Text("−", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
        }
        Text(
            text = if (suffix != null) "$value $suffix" else "$value",
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            color = RepLensColors.Text,
            textAlign = TextAlign.Center,
            modifier = Modifier.defaultMinSize(minWidth = 36.dp),
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clickable {
                    val next = (value + 1).coerceIn(min, max)
                    if (next != value) {
                        haptics?.selection()
                        onChange(next)
                    }
                },
        ) {
            Text("+", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
        }
    }
}

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    large: Boolean = false,
    onBack: (() -> Unit)? = null,
    backLabel: String = "Wróć",
    right: (@Composable RowScope.() -> Unit)? = null,
) {
    val haptics = LocalHaptics.current
    Surface(color = RepLensColors.Bg) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .safeStatusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            if (onBack != null || right != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 42.dp),
                ) {
                    if (onBack != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    haptics?.selection()
                                    onBack()
                                }
                                .padding(end = 10.dp, top = 4.dp, bottom = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = backLabel,
                                tint = RepLensColors.Accent,
                                modifier = Modifier.size(26.dp),
                            )
                            Text(
                                text = backLabel,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = RepLensColors.Accent,
                            )
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    if (right != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            content = right,
                        )
                    }
                }
            }
            Text(
                text = title,
                style = if (large) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineSmall,
                color = RepLensColors.Text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = RepLensColors.TextDim,
                )
            }
        }
    }
    HorizontalDivider(color = RepLensColors.LineSubtle, thickness = 1.dp)
}

@Composable
fun ErrorBanner(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(RepLensColors.Danger.copy(alpha = 0.12f))
            .border(1.dp, RepLensColors.Danger.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(
            text = message,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFFFCA5A5),
        )
    }
}
