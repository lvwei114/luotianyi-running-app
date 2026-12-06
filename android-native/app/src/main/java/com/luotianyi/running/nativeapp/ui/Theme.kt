package com.luotianyi.running.nativeapp.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp

val LuoBlue = Color(0xFF66CCFF)
val RunOrange = Color(0xFF298AB5)
val AppBackground = Color(0xFFF0F6F8)
val AppSurface = Color(0x99FFFFFF)

private val Colors = lightColorScheme(
    primary = LuoBlue, onPrimary = Color(0xFF002C43),
    primaryContainer = LuoBlue.copy(alpha = .16f), onPrimaryContainer = Color(0xFF286483),
    secondary = RunOrange, onSecondary = Color(0xFF3B1700),
    secondaryContainer = LuoBlue.copy(alpha = .16f), onSecondaryContainer = Color(0xFF286483),
    tertiary = LuoBlue, onTertiary = Color(0xFF002C43),
    tertiaryContainer = LuoBlue.copy(alpha = .16f), onTertiaryContainer = Color(0xFF286483),
    inversePrimary = LuoBlue, surfaceTint = LuoBlue,
    background = AppBackground, surface = AppSurface,
    surfaceContainer = AppSurface, surfaceContainerLowest = AppSurface, surfaceContainerLow = AppSurface,
    surfaceContainerHigh = AppSurface, surfaceContainerHighest = AppSurface, surfaceVariant = AppSurface,
    onBackground = Color(0xFF253D50), onSurface = Color(0xFF253D50),
    onSurfaceVariant = Color(0xFF587387), outline = Color(0xFFBDD3DF),
)

@Composable
fun LuotianyiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = androidx.compose.material3.Typography(
        headlineMedium = androidx.compose.ui.text.TextStyle(fontSize=24.sp,lineHeight=32.sp,fontWeight=androidx.compose.ui.text.font.FontWeight.Bold),
        titleLarge = androidx.compose.ui.text.TextStyle(fontSize=20.sp,lineHeight=28.sp,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold),
        titleMedium = androidx.compose.ui.text.TextStyle(fontSize=15.sp,lineHeight=22.sp,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold),
        bodyLarge = androidx.compose.ui.text.TextStyle(fontSize=14.sp,lineHeight=22.sp),
        bodyMedium = androidx.compose.ui.text.TextStyle(fontSize=13.sp,lineHeight=20.sp),
        bodySmall = androidx.compose.ui.text.TextStyle(fontSize=11.sp,lineHeight=18.sp)
    ), content = content)
}
