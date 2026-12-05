package com.dokkl.gagyebu.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/*
 * 피치 + 민트 테마.
 * 폰 배경화면 색을 따라가는 동적 색상(Android 12+)은 쓰지 않는다. 어느 폰에서나 같은 앱 색을 보여 주기 위해서다.
 * 글자색은 배경 대비 4.5:1 안팎이 되도록 골랐다.
 */

private val LightColors = lightColorScheme(
    primary = Color(0xFFB85A45),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBCF),
    onPrimaryContainer = Color(0xFF3A0B02),
    secondary = Color(0xFF2A7F6C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDF1E5),
    onSecondaryContainer = Color(0xFF00382D),
    tertiary = Color(0xFF86691C),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEFC2),
    onTertiaryContainer = Color(0xFF2B2000),
    background = Color(0xFFFFF8F3),
    onBackground = Color(0xFF2E211D),
    surface = Color(0xFFFFF8F3),
    onSurface = Color(0xFF2E211D),
    surfaceVariant = Color(0xFFF7E4DC),
    onSurfaceVariant = Color(0xFF6E5850),
    surfaceTint = Color(0xFFB85A45),
    outline = Color(0xFFA38E86),
    outlineVariant = Color(0xFFEBD7CF),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFF1EA),
    surfaceContainer = Color(0xFFFCEBE3),
    surfaceContainerHigh = Color(0xFFF9E5DC),
    surfaceContainerHighest = Color(0xFFF4DED4),
    surfaceBright = Color(0xFFFFF8F3),
    surfaceDim = Color(0xFFEAD6CD),
    inverseSurface = Color(0xFF443631),
    inverseOnSurface = Color(0xFFFFEDE6),
    inversePrimary = Color(0xFFFFB4A0),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB4A0),
    onPrimary = Color(0xFF5D1707),
    primaryContainer = Color(0xFF7B2E1E),
    onPrimaryContainer = Color(0xFFFFDBCF),
    secondary = Color(0xFF8ED7C3),
    onSecondary = Color(0xFF003829),
    secondaryContainer = Color(0xFF13503F),
    onSecondaryContainer = Color(0xFFCDF1E5),
    tertiary = Color(0xFFE8C46C),
    onTertiary = Color(0xFF3F2E00),
    tertiaryContainer = Color(0xFF5B4400),
    onTertiaryContainer = Color(0xFFFFEFC2),
    background = Color(0xFF1C1513),
    onBackground = Color(0xFFF1DFD9),
    surface = Color(0xFF1C1513),
    onSurface = Color(0xFFF1DFD9),
    surfaceVariant = Color(0xFF53433D),
    onSurfaceVariant = Color(0xFFD8C2BA),
    surfaceTint = Color(0xFFFFB4A0),
    outline = Color(0xFFA08C84),
    outlineVariant = Color(0xFF53433D),
    surfaceContainerLowest = Color(0xFF160F0D),
    surfaceContainerLow = Color(0xFF241B18),
    surfaceContainer = Color(0xFF29201C),
    surfaceContainerHigh = Color(0xFF342A26),
    surfaceContainerHighest = Color(0xFF3F3430),
    surfaceBright = Color(0xFF443A36),
    surfaceDim = Color(0xFF1C1513),
    inverseSurface = Color(0xFFF1DFD9),
    inverseOnSurface = Color(0xFF3A2E2A),
    inversePrimary = Color(0xFFB85A45),
)

/** 의미가 정해진 색 (수입·지출 금액, 요약 카드 배경). 라이트·다크에서 값이 다르다. */
@Immutable
data class AppColors(
    val income: Color,
    val expense: Color,
    val summaryStart: Color,
    val summaryEnd: Color,
)

private val LightAppColors = AppColors(
    income = Color(0xFF1F7D67),
    expense = Color(0xFFC24E43),
    summaryStart = Color(0xFFFFE6DC),
    summaryEnd = Color(0xFFDDF4EC),
)

private val DarkAppColors = AppColors(
    income = Color(0xFF7FD8BF),
    expense = Color(0xFFFF9A8C),
    summaryStart = Color(0xFF41291F),
    summaryEnd = Color(0xFF1C3A32),
)

private val LocalAppColors = staticCompositionLocalOf { LightAppColors }

val AppTheme: AppColors
    @Composable @ReadOnlyComposable get() = LocalAppColors.current

/** 수입 금액 색 */
val IncomeColor: Color
    @Composable @ReadOnlyComposable get() = LocalAppColors.current.income

/** 지출 금액 색 */
val ExpenseColor: Color
    @Composable @ReadOnlyComposable get() = LocalAppColors.current.expense

/** 모서리를 크게 둥글린다. Card 는 medium, 다이얼로그는 extraLarge 를 쓴다. */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun GagyebuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalAppColors provides if (darkTheme) DarkAppColors else LightAppColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
