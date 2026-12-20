package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// =====================================================================
// Flobiz / myBillBook-aligned Enterprise Design Tokens (+ Dark Mode)
// =====================================================================

// Primary Brand Indigo-Violet
val FlobizPrimary = Color(0xFF4C3CCE)
val FlobizPrimaryDark = Color(0xFF392BB0)
val FlobizSecondary = Color(0xFF6F62D8)
val FlobizPrimaryContainer = Color(0xFFEDECFA)
val FlobizOnPrimaryContainer = Color(0xFF231982)
val FlobizLight = Color(0xFFF1F0FC)
val FlobizDisabled = Color(0xFFDAD6F5)

// Secondary Action / BillBook CTA Accent (WCAG 2.2 AA >= 4.5:1 on white)
val BillbookOrange = Color(0xFFB45309)
val BillbookBrightOrange = Color(0xFFEF7338)
val BillbookOrangeContainer = Color(0xFFFFF3EC)
val BillbookOnOrangeContainer = Color(0xFF7C2D12)

// Links & Messaging
val LinkBlue = Color(0xFF0C8CE9)
val WhatsAppTeal = Color(0xFF128C7E)
val WhatsAppTealContainer = Color(0xFFE6F4F1)

// Semantic Financial States (Collect / Pay / Warning — WCAG 2.2 AA >= 4.5:1 on white)
val CollectGreen = Color(0xFF15803D)
val CollectGreenContainer = Color(0xFFDAF4D1)
val CollectGreenTint = Color(0xFFF0FBED)
val CollectGreenOnContainer = Color(0xFF0B531B)

val PayRed = Color(0xFFC62828)
val PayRedContainer = Color(0xFFF5D4D1)
val PayRedTint = Color(0xFFFDF6F6)
val PayRedOnContainer = Color(0xFF7F1D1D)

val WarningAmber = Color(0xFFE8B76F)
val WarningTint = Color(0xFFFFFCE0)
val WarningOnContainer = Color(0xFF78350F)

// Light Surfaces, Borders & Ink Hierarchy
val CanvasBg = Color(0xFFF5F7FB)
val BorderCardBg = Color(0xFFF7F7FE)
val PureSheet = Color(0xFFFFFFFF)
val SubtleSurface = Color(0xFFF2F2F2)
val BorderLight = Color(0xFFEBEFF5)
val DividerLight = Color(0xFFDCDCE2)
val InputBorder = Color(0xFFD3D3D3)
val InkPrimary = Color(0xFF353452)
val InkSecondary = Color(0xFF5E5D70)
val InkMuted = Color(0xFF6B6A7E)

// Harmonized Dark Mode Surfaces & Tokens
val DarkBg = Color(0xFF0E101A)
val DarkSurface = Color(0xFF171928)
val DarkSurfaceVariant = Color(0xFF222538)
val DarkBorder = Color(0xFF2D3148)
val DarkInkPrimary = Color(0xFFF3F4FA)
val DarkInkSecondary = Color(0xFFA4A6BA)
val DarkPrimary = Color(0xFF8B7FF0)
val DarkPrimaryContainer = Color(0xFF2B2464)
val DarkCollectGreen = Color(0xFF4ADE80)
val DarkCollectContainer = Color(0xFF113820)
val DarkPayRed = Color(0xFFF87171)
val DarkPayContainer = Color(0xFF45191A)
val DarkWarningAmber = Color(0xFFFBBF24)
val DarkWarningContainer = Color(0xFF452E0D)

// Backward-compatible semantic aliases
val IndigoSlate = FlobizPrimary
val IndigoSlateDark = FlobizPrimaryDark
val IndigoContainerLight = FlobizPrimaryContainer
val OnIndigoContainerLight = FlobizOnPrimaryContainer
val SaffronAmber = BillbookOrange
val SaffronContainerLight = BillbookOrangeContainer
val OnSaffronContainerLight = BillbookOnOrangeContainer
val EmeraldCollect = CollectGreen
val EmeraldContainerLight = CollectGreenContainer
val OnEmeraldContainerLight = CollectGreenOnContainer
val TerracottaPay = PayRed
val TerracottaContainerLight = PayRedContainer
val OnTerracottaContainerLight = PayRedOnContainer
val AlabasterBg = CanvasBg
val StoneSurfaceVariant = SubtleSurface
val WarmInk = InkPrimary
val MutedInk = InkSecondary
val HairlineStone = BorderLight
val DarkMutedInk = DarkInkSecondary
