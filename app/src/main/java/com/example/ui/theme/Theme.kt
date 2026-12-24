package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class GitForgeExtendedColors(
    val commitGreen: Color,
    val branchAmber: Color,
    val folderBlue: Color,
    val syntaxPurple: Color,
    val diffDelete: Color,
    val borderHairline: Color,
    val codeSurface: Color
)

val LocalGitForgeColors = staticCompositionLocalOf {
    GitForgeExtendedColors(
        commitGreen = CommitEmerald,
        branchAmber = BranchAmber,
        folderBlue = FolderSky,
        syntaxPurple = SyntaxPurple,
        diffDelete = DangerCoral,
        borderHairline = ObsidianOutline,
        codeSurface = ObsidianBg
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF132D54),
    onPrimaryContainer = Color(0xFFD2E4FF),
    secondary = CommitEmerald,
    onSecondary = Color(0xFF04210B),
    secondaryContainer = Color(0xFF12331C),
    onSecondaryContainer = Color(0xFFA9F5B4),
    tertiary = BranchAmber,
    onTertiary = Color(0xFF2B1300),
    tertiaryContainer = Color(0xFF3A220D),
    onTertiaryContainer = Color(0xFFFFD9BE),
    background = ObsidianBg,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutline,
    error = DangerCoral,
    onError = Color.White,
    errorContainer = Color(0xFF3D1418),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val LightColorScheme = lightColorScheme(
    primary = ElectricBlueDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE8FF),
    onPrimaryContainer = Color(0xFF001D49),
    secondary = CommitEmeraldDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6F5DD),
    onSecondaryContainer = Color(0xFF00210B),
    tertiary = BranchAmberDark,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE4D1),
    onTertiaryContainer = Color(0xFF341100),
    background = DaylightBg,
    onBackground = DaylightTextPrimary,
    surface = DaylightSurface,
    onSurface = DaylightTextPrimary,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = DaylightTextSecondary,
    surfaceContainerHigh = DaylightSurfaceHigh,
    outline = DaylightOutline,
    outlineVariant = DaylightOutline,
    error = DangerCoralDark,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun GitForgeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) {
        GitForgeExtendedColors(
            commitGreen = CommitEmerald,
            branchAmber = BranchAmber,
            folderBlue = FolderSky,
            syntaxPurple = SyntaxPurple,
            diffDelete = DangerCoral,
            borderHairline = ObsidianOutline,
            codeSurface = Color(0xFF0A0E14)
        )
    } else {
        GitForgeExtendedColors(
            commitGreen = CommitEmeraldDark,
            branchAmber = BranchAmberDark,
            folderBlue = ElectricBlueDark,
            syntaxPurple = Color(0xFF8250DF),
            diffDelete = DangerCoralDark,
            borderHairline = DaylightOutline,
            codeSurface = Color(0xFFF3F6FA)
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalGitForgeColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
