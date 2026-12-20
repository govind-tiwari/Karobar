package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val HeadingFontFamily =
  FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
  )

val BodyFontFamily =
  FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold),
  )

val NumericFontFamily =
  FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
  )

// Flobiz / myBillBook Exact Typographic Hierarchy
val FlobizX1 = TextStyle(fontFamily = HeadingFontFamily, fontWeight = FontWeight.Bold, fontSize = 25.sp, lineHeight = 35.sp)
val FlobizX2 = TextStyle(fontFamily = HeadingFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 26.sp)
val FlobizX3 = TextStyle(fontFamily = HeadingFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp)
val FlobizH1 = TextStyle(fontFamily = HeadingFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 29.sp)
val FlobizH2 = TextStyle(fontFamily = HeadingFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 25.sp)
val FlobizH3 = TextStyle(fontFamily = HeadingFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp)
val FlobizH4 = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp)
val FlobizH5 = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 17.sp)
val FlobizH6 = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 15.sp)
val FlobizH7 = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 9.sp, lineHeight = 13.sp)
val FlobizBody1 = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 23.sp)
val FlobizBody2 = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp)
val FlobizBody3 = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp)
val FlobizBody4 = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.Normal, fontSize = 11.sp, lineHeight = 15.sp)
val FlobizBody5 = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.Normal, fontSize = 9.sp, lineHeight = 13.sp)

val LekhaTypography =
  Typography(
    displayLarge = FlobizX1.copy(letterSpacing = (-0.4).sp),
    headlineMedium = FlobizH1,
    headlineSmall = FlobizH2,
    titleLarge = FlobizH3,
    titleMedium = FlobizH4,
    titleSmall = FlobizH5,
    bodyLarge = FlobizBody2,
    bodyMedium = FlobizBody3.copy(fontSize = 13.sp, lineHeight = 18.sp),
    bodySmall = FlobizBody4.copy(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = FlobizH5.copy(fontSize = 13.sp),
    labelMedium = FlobizH6.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
    labelSmall = FlobizH7.copy(fontSize = 11.sp, lineHeight = 15.sp),
  )

val TabularMoneyLarge =
  TextStyle(
    fontFamily = NumericFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 21.sp,
    lineHeight = 28.sp,
    fontFeatureSettings = "tnum",
  )

val TabularMoneyMedium =
  TextStyle(
    fontFamily = NumericFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.sp,
    lineHeight = 21.sp,
    fontFeatureSettings = "tnum",
  )

val TabularMoneySmall =
  TextStyle(
    fontFamily = NumericFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontFeatureSettings = "tnum",
  )
