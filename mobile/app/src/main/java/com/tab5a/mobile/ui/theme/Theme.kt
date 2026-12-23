package com.tab5a.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.R

val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold)
)

private val Tab5aTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.15).sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.2.sp
    )
)

private val TabkhaColorScheme = lightColorScheme(
    primary = PomegranateRuby,
    onPrimary = Tab5aSurface,
    primaryContainer = RosewaterWash,
    onPrimaryContainer = PomegranateDark,
    secondary = ToastedPistachio,
    onSecondary = Tab5aSurface,
    secondaryContainer = PistachioWash,
    onSecondaryContainer = ToastedPistachio,
    tertiary = PotBrown,
    onTertiary = TahiniIvory,
    tertiaryContainer = TahiniIvory,
    onTertiaryContainer = PotBrown,
    background = Tab5aBackground,
    onBackground = Tab5aTextPrimary,
    surface = Tab5aSurface,
    onSurface = Tab5aTextPrimary,
    surfaceVariant = Tab5aFieldBackground,
    onSurfaceVariant = Tab5aTextSecondary,
    outline = Tab5aBorder,
    errorContainer = Tab5aErrorContainer,
    onErrorContainer = Tab5aOnError
)

@Composable
fun Tab5aTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TabkhaColorScheme,
        typography = Tab5aTypography,
        content = content
    )
}