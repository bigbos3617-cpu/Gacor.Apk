package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Light Slate studio palette matching original Tailwind CSS config
val Slate50 = Color(0xFFF8FAFC)
val Slate100 = Color(0xFFF1F5F9)
val Slate200 = Color(0xFFE2E8F0)
val Slate300 = Color(0xFFCBD5E1)
val Slate400 = Color(0xFF94A3B8)
val Slate500 = Color(0xFF64748B)
val Slate600 = Color(0xFF475569)
val Slate700 = Color(0xFF334155)
val Slate800 = Color(0xFF1E293B)
val Slate900 = Color(0xFF0F172A)
val Slate950 = Color(0xFF020617)
val PureWhite = Color(0xFFFFFFFF)

val Blue500 = Color(0xFF3B82F6)
val Blue600 = Color(0xFF2563EB)
val Blue700 = Color(0xFF1D4ED8)
val Blue400 = Color(0xFF60A5FA)

val Emerald50 = Color(0xFFECFDF5)
val Emerald200 = Color(0xFFA7F3D0)
val Emerald400 = Color(0xFF34D399)
val Emerald700 = Color(0xFF047857)
val Emerald800 = Color(0xFF065F46)
val Emerald950 = Color(0xFF022C22)

val Amber50 = Color(0xFFFFFBEB)
val Amber200 = Color(0xFFFDE68A)
val Amber400 = Color(0xFFFBBF24)
val Amber700 = Color(0xFFB45309)
val Amber900 = Color(0xFF78350F)
val Amber950 = Color(0xFF451A03)

val Red50 = Color(0xFFFEF2F2)
val Red200 = Color(0xFFFECACA)
val Red400 = Color(0xFFF87171)
val Red700 = Color(0xFFB91C1C)
val Red800 = Color(0xFF991B1B)
val Red950 = Color(0xFF450A0A)

@Immutable
data class StudioColors(
    val border: Color,
    val subtleSurface: Color,
    val diffAddBg: Color,
    val diffAddText: Color,
    val diffAddGutter: Color,
    val diffRemoveBg: Color,
    val diffRemoveText: Color,
    val diffRemoveGutter: Color,
    val statusCreated: Color,
    val statusModified: Color,
    val statusDeleted: Color,
    val warningBg: Color,
    val warningBorder: Color,
    val warningText: Color,
    val successBg: Color,
    val successBorder: Color,
    val successText: Color,
    val errorBg: Color,
    val errorBorder: Color,
    val errorText: Color,
    val linkBlue: Color
)

val LightStudioColors = StudioColors(
    border = Slate200,
    subtleSurface = Slate50,
    diffAddBg = Emerald50,
    diffAddText = Color(0xFF022C22),
    diffAddGutter = Color(0xCC047857),
    diffRemoveBg = Red50,
    diffRemoveText = Color(0xFF450A0A),
    diffRemoveGutter = Color(0xCCB91C1C),
    statusCreated = Emerald700,
    statusModified = Amber700,
    statusDeleted = Red700,
    warningBg = Amber50,
    warningBorder = Amber200,
    warningText = Amber900,
    successBg = Emerald50,
    successBorder = Emerald200,
    successText = Emerald800,
    errorBg = Red50,
    errorBorder = Red200,
    errorText = Red800,
    linkBlue = Blue700
)

val DarkStudioColors = StudioColors(
    border = Slate800,
    subtleSurface = Slate900,
    diffAddBg = Color(0x59022C22),
    diffAddText = Color(0xFFD1FAE5),
    diffAddGutter = Color(0xCC34D399),
    diffRemoveBg = Color(0x59450A0A),
    diffRemoveText = Color(0xFFFEE2E2),
    diffRemoveGutter = Color(0xCCF87171),
    statusCreated = Emerald400,
    statusModified = Amber400,
    statusDeleted = Red400,
    warningBg = Color(0x80451A03),
    warningBorder = Color(0x9978350F),
    warningText = Amber200,
    successBg = Color(0x66022C22),
    successBorder = Color(0x99065F46),
    successText = Emerald200,
    errorBg = Color(0x66450A0A),
    errorBorder = Color(0x99991B1B),
    errorText = Red200,
    linkBlue = Blue400
)
