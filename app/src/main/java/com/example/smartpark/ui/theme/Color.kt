package com.example.smartpark.ui.theme

import androidx.compose.ui.graphics.Color

// ===== SmartPark brand palette ("modern blue") =====
// Every screen uses these instead of hard-coded colors, so the whole app
// changes together when the palette is tuned here.

val BrandPrimary = Color(0xFF1A56DB)           // main blue: buttons, selected chips, headers
val BrandPrimaryDark = Color(0xFF1E3A8A)       // gradient end / pressed
val BrandPrimaryContainer = Color(0xFFE1EAFD)  // soft blue backgrounds
val BrandAccent = Color(0xFF0E9F8E)            // teal: secondary actions, highlights
val BrandAccentContainer = Color(0xFFD9F4F0)

val AiAccent = Color(0xFF7C3AED)               // purple: everything AI-related
val AiAccentContainer = Color(0xFFEDE5FE)

val AppBackground = Color(0xFFF6F8FB)          // screen background
val CardSurface = Color(0xFFFFFFFF)
val DividerColor = Color(0xFFE5E9F0)

val TextPrimary = Color(0xFF0F172A)
val TextSecondary = Color(0xFF334155)
val TextMuted = Color(0xFF64748B)

// Slot availability / status
val StatusAvailable = Color(0xFF15803D)
val StatusAvailableBg = Color(0xFFDCFCE7)
val StatusLimited = Color(0xFFC2410C)
val StatusLimitedBg = Color(0xFFFFEDD5)
val StatusFull = Color(0xFFB91C1C)
val StatusFullBg = Color(0xFFFEE2E2)
val WarningAmber = Color(0xFFD97706)
