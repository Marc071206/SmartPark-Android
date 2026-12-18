package com.example.smartpark.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartpark.ui.theme.*

/*
 * Shared building blocks so every screen has the same header, cards, buttons,
 * status pills and empty states. Change the look here, not per screen.
 */

/**
 * Blue gradient header used at the top of every screen. Draws behind the
 * status bar. [onBack] shows a back arrow; [actions] go on the right;
 * [content] (optional) is shown under the title, e.g. a summary line.
 */
@Composable
fun AppHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(Brush.linearGradient(listOf(BrandPrimary, BrandPrimaryDark)))
            .statusBarsPadding()
            .padding(start = if (onBack != null) 4.dp else 20.dp, end = 8.dp, top = 8.dp, bottom = 20.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                }
                Column(
                    Modifier
                        .weight(1f)
                        .padding(vertical = 4.dp)
                ) {
                    subtitle?.let {
                        Text(
                            it,
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        title,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, content = actions)
            }
            if (content != null) {
                Column(
                    Modifier.padding(start = if (onBack != null) 16.dp else 0.dp, end = 12.dp, top = 8.dp),
                    content = content
                )
            }
        }
    }
}

/** White icon button for use in [AppHeader] actions. */
@Composable
fun HeaderAction(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(icon, contentDescription = contentDescription, tint = Color.White)
    }
}

/** Standard white rounded card. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = CardDefaults.cardColors(containerColor = CardSurface)
    val elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = colors,
            elevation = elevation
        ) { Column(Modifier.padding(contentPadding), content = content) }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = colors,
            elevation = elevation
        ) { Column(Modifier.padding(contentPadding), content = content) }
    }
}

/** Small uppercase label above a group of content. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = TextMuted,
        letterSpacing = 1.sp,
        modifier = modifier.padding(bottom = 8.dp)
    )
}

/** Rounded square with a tinted background and an icon in the middle. */
@Composable
fun IconBadge(icon: ImageVector, tint: Color, size: Dp = 40.dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(tint.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

/** Pill-shaped status label, e.g. "Active", "Paid", "Full". */
@Composable
fun StatusPill(text: String, color: Color, background: Color = color.copy(alpha = 0.12f), icon: ImageVector? = null) {
    Surface(color = background, shape = CircleShape) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            if (icon != null) {
                Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            } else {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(text, color = color, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
    }
}

/** Icon + label on the left, value on the right; for detail/receipt lists. */
@Composable
fun InfoRow(
    label: String,
    value: String,
    icon: ImageVector? = null,
    valueColor: Color = TextPrimary,
    emphasize: Boolean = false
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = TextMuted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(label, color = TextMuted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(
            value,
            color = valueColor,
            style = if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.End
        )
    }
}

/** Main call-to-action button: full width, 52dp tall, optional icon. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    containerColor: Color = BrandPrimary
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = Color.White),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
        } else {
            if (icon != null) {
                Icon(icon, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Secondary outlined button matching [PrimaryButton]'s size and shape. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    contentColor: Color = BrandPrimary
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (enabled) contentColor.copy(alpha = 0.5f) else DividerColor),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}

/** Centered icon, title, message and optional button for empty lists/screens. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconBadge(icon, BrandPrimary, size = 72.dp)
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = TextPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = TextMuted, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            Button(onClick = onAction, shape = MaterialTheme.shapes.medium) {
                Text(actionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Full-area loading spinner. */
@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = BrandPrimary)
    }
}

/** Colored message box for errors, warnings, success or info. */
@Composable
fun MessageBanner(text: String, color: Color, icon: ImageVector, modifier: Modifier = Modifier) {
    Surface(
        color = color.copy(alpha = 0.1f),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(text, color = color, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Text color and background for each parking zone, shared by every screen. */
fun zoneColors(zone: String): Pair<Color, Color> = when (zone) {
    "A" -> Color(0xFF1D4ED8) to Color(0xFFDBEAFE)
    "B" -> Color(0xFFC2410C) to Color(0xFFFFEDD5)
    else -> Color(0xFF7E22CE) to Color(0xFFF3E8FF)
}

/** Square zone badge ("A", "B", "C"). */
@Composable
fun ZoneBadge(zone: String, size: Dp = 44.dp) {
    val (text, bg) = zoneColors(zone)
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(zone, color = text, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp)
    }
}

/** Shared money formatting, e.g. "RM12.50". */
fun formatRm(amount: Double): String = String.format(java.util.Locale.US, "RM%.2f", amount)

/**
 * Slot availability as (text color, background, label):
 * green = plenty, orange = filling up (< 15% free), red = full.
 */
fun availabilityStatus(available: Int, total: Int): Triple<Color, Color, String> {
    val ratio = if (total > 0) available.toFloat() / total else 0f
    return when {
        available <= 0 -> Triple(StatusFull, StatusFullBg, "Full")
        ratio < 0.15f -> Triple(StatusLimited, StatusLimitedBg, "Filling up")
        else -> Triple(StatusAvailable, StatusAvailableBg, "Available")
    }
}

/** Rounded filter chip used for every filter/tab row in the app. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppFilterChip(
    label: String,
    selected: Boolean,
    icon: ImageVector? = null,
    selectedColor: Color = BrandPrimary,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        leadingIcon = icon?.let { { Icon(it, null, Modifier.size(16.dp)) } },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = selectedColor,
            selectedLabelColor = Color.White,
            selectedLeadingIconColor = Color.White,
            iconColor = TextMuted
        )
    )
}
