package com.example.smartpark.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import com.example.smartpark.data.model.PaymentMethod
import com.example.smartpark.ui.theme.*

private fun fallbackIconVector(type: String) = when (type) {
    "card" -> Icons.Filled.CreditCard
    "bank" -> Icons.Filled.AccountBalance
    "ewallet" -> Icons.Filled.AccountBalanceWallet
    "qr" -> Icons.Filled.QrCode2
    else -> Icons.Filled.Payments
}

private fun fallbackIconColor(type: String) = when (type) {
    "card" -> BrandPrimary
    "bank" -> BrandAccent
    "ewallet" -> WarningAmber
    "qr" -> AiAccent
    else -> TextMuted
}

/**
 * A payment method's icon: the admin-uploaded image if there is one,
 * otherwise a colored square with an icon for its type. Used everywhere a
 * payment method is shown.
 */
@Composable
fun PaymentMethodIcon(method: PaymentMethod, size: Dp) {
    if (!method.iconUrl.isNullOrBlank()) {
        AsyncImage(
            model = method.iconUrl,
            contentDescription = method.name,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.25f))
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.25f))
                .background(fallbackIconColor(method.type)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                fallbackIconVector(method.type),
                contentDescription = method.name,
                tint = Color.White,
                modifier = Modifier.size(size * 0.6f)
            )
        }
    }
}
