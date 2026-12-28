package com.workshop.ledger.ui.theme

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.sp
import com.workshop.ledger.R
import com.workshop.ledger.domain.StayarDomainHelpers
import kotlinx.coroutines.delay

@Immutable
data class StayarColors(
    val isDark: Boolean,
    val bg: Color,
    val bgElev: Color,
    val bgElev2: Color,
    val border: Color,
    val borderStrong: Color,
    val text: Color,
    val textDim: Color,
    val textMute: Color,
    val accent: Color,
    val accent2: Color,
    val onAccent: Color,
    val success: Color,
    val danger: Color,
    val warn: Color,
    val info: Color,
    // Stayar v2 semantic tokens
    val isSunMode: Boolean = false,
    val isOled: Boolean = false,
    val brandGold: Color = accent2,
    val credit: Color = success,
    val creditTint: Color = success.copy(alpha = 0.12f),
    val debit: Color = danger,
    val debitAccent: Color = danger,
    val debitTint: Color = danger.copy(alpha = 0.12f),
    val warnTint: Color = warn.copy(alpha = 0.16f),
    val attHalf: Color = accent2,
    val onAttHalf: Color = onAccent,
    val attHours: Color = info,
    val onAttHours: Color = onAccent,
    // Architectural tokens from tokens.css / app.css
    val creditBorder: Color = success,
    val warnBorder: Color = warn,
    val sbxBg: Color = warnTint,
    val primaryBg: Color = text,
    val primaryInk: Color = bgElev,
    val primaryLip: Color = text,
    val fabBg: Color = brandGold,
    val fabInk: Color = Color.White,
    val fabLip: Color = accent2,
    val keyBg: Color = bgElev,
    val keyBorder: Color = borderStrong,
    val keyLip: Color = borderStrong,
    val roleMaster: Color = Color(0xFFD97706),
    val roleApprentice: Color = Color(0xFF0D9488),
    val roleCustom: Color = Color(0xFF7C3AED),
    val lineDraft: Color = borderStrong,
    val lineSaved: Color = border,
    val lineFinal: Color = text,
    val focusRing: Color = accent
)

@Immutable
data class StayarA11yConfig(
    val textScalePct: Int = 130,
    val gloveMode: Boolean = false,
    val density: String = "M", // S | M | L
    val reduceMotion: Boolean = false,
    val isSunMode: Boolean = false,
    val isOled: Boolean = false
) {
    val minTouchTarget: Dp
        get() = if (gloveMode) 56.dp else 48.dp

    val cardBorderWidth: Dp
        get() = if (isSunMode) 2.dp else 1.dp

    val cardPadding: Dp
        get() = when (density) {
            "S" -> 12.dp
            "L" -> 20.dp
            else -> 16.dp
        }

    val itemSpacing: Dp
        get() = when (density) {
            "S" -> 6.dp
            "L" -> 14.dp
            else -> 10.dp
        }
}

val LightStayarPalette = StayarColors(
    isDark = false,
    bg = Color(0xFFF6F5F2),
    bgElev = Color(0xFFFFFFFF),
    bgElev2 = Color(0xFFEFEDE8),
    border = Color(0xFFE2E8F0),
    borderStrong = Color(0xFF64748B),
    text = Color(0xFF0F172A),
    textDim = Color(0xFF334155),
    textMute = Color(0xFF526071),
    accent = Color(0xFF1E3A8A),
    accent2 = Color(0xFF9A4206),
    onAccent = Color(0xFFFFFFFF),
    success = Color(0xFF065F46),
    danger = Color(0xFF9F1239),
    warn = Color(0xFF78350F),
    info = Color(0xFF0F766E),
    isSunMode = false,
    isOled = false,
    brandGold = Color(0xFF9A4206),
    credit = Color(0xFF065F46),
    creditTint = Color(0xFFECFDF5),
    debit = Color(0xFF9F1239),
    debitAccent = Color(0xFFBE123C),
    debitTint = Color(0xFFFFF1F2),
    warnTint = Color(0xFFFEF3C7),
    attHalf = Color(0xFFB45309),
    onAttHalf = Color(0xFFFFFFFF),
    attHours = Color(0xFF0F766E),
    onAttHours = Color(0xFFFFFFFF),
    creditBorder = Color(0xFF059669),
    warnBorder = Color(0xFFB45309),
    sbxBg = Color(0xFFFDE68A),
    primaryBg = Color(0xFF0F172A),
    primaryInk = Color(0xFFFFFFFF),
    primaryLip = Color(0xFF020617),
    fabBg = Color(0xFFB45309),
    fabInk = Color(0xFFFFFFFF),
    fabLip = Color(0xFF78350F),
    keyBg = Color(0xFFFFFFFF),
    keyBorder = Color(0xFFCBD5E1),
    keyLip = Color(0xFF94A3B8),
    roleMaster = Color(0xFF9A4206),
    roleApprentice = Color(0xFF0F766E),
    roleCustom = Color(0xFF7C3AED),
    lineDraft = Color(0xFF334155),
    lineSaved = Color(0xFFE2E8F0),
    lineFinal = Color(0xFF0F172A),
    focusRing = Color(0xFF1E3A8A)
)

val DarkStayarPalette = StayarColors(
    isDark = true,
    bg = Color(0xFF0B0F19),
    bgElev = Color(0xFF111827),
    bgElev2 = Color(0xFF1E293B),
    border = Color(0xFF1E293B),
    borderStrong = Color(0xFF64748B),
    text = Color(0xFFF1F5F9),
    textDim = Color(0xFFCBD5E1),
    textMute = Color(0xFF94A3B8),
    accent = Color(0xFF60A5FA),
    accent2 = Color(0xFFF59E0B),
    onAccent = Color(0xFF0B0F19),
    success = Color(0xFF34D399),
    danger = Color(0xFFFB7185),
    warn = Color(0xFFFBBF24),
    info = Color(0xFF2DD4BF),
    isSunMode = false,
    isOled = false,
    brandGold = Color(0xFFF59E0B),
    credit = Color(0xFF34D399),
    creditTint = Color(0xFF10B981).copy(alpha = 0.14f),
    debit = Color(0xFFFDA4AF),
    debitAccent = Color(0xFFFB7185),
    debitTint = Color(0xFFF43F5E).copy(alpha = 0.16f),
    warnTint = Color(0xFFF59E0B).copy(alpha = 0.16f),
    attHalf = Color(0xFFF59E0B),
    onAttHalf = Color(0xFF0B0F19),
    attHours = Color(0xFF2DD4BF),
    onAttHours = Color(0xFF0B0F19),
    creditBorder = Color(0xFF10B981),
    warnBorder = Color(0xFFF59E0B),
    sbxBg = Color(0xFF78350F),
    primaryBg = Color(0xFFF1F5F9),
    primaryInk = Color(0xFF0B0F19),
    primaryLip = Color(0xFF94A3B8),
    fabBg = Color(0xFFF59E0B),
    fabInk = Color(0xFF0B0F19),
    fabLip = Color(0xFF78350F),
    keyBg = Color(0xFF1E293B),
    keyBorder = Color(0xFF334155),
    keyLip = Color(0xFF020617),
    roleMaster = Color(0xFFF59E0B),
    roleApprentice = Color(0xFF2DD4BF),
    roleCustom = Color(0xFFA78BFA),
    lineDraft = Color(0xFF94A3B8),
    lineSaved = Color(0xFF334155),
    lineFinal = Color(0xFFF1F5F9),
    focusRing = Color(0xFFFBBF24)
)

val OledStayarPalette = DarkStayarPalette.copy(
    isOled = true,
    bg = Color(0xFF000000),
    bgElev = Color(0xFF0A0A0A),
    bgElev2 = Color(0xFF141414),
    border = Color(0xFF262626),
    borderStrong = Color(0xFF64748B),
    lineSaved = Color(0xFF262626),
    keyBg = Color(0xFF141414),
    keyBorder = Color(0xFF333333),
    keyLip = Color(0xFF000000),
    primaryBg = Color(0xFFF1F5F9),
    primaryInk = Color(0xFF000000),
    primaryLip = Color(0xFF737373),
    fabBg = Color(0xFFF59E0B),
    fabInk = Color(0xFF000000),
    fabLip = Color(0xFF78350F)
)

val SunStayarPalette = StayarColors(
    isDark = false,
    bg = Color(0xFFFFFFFF),
    bgElev = Color(0xFFFFFFFF),
    bgElev2 = Color(0xFFFFFFFF),
    border = Color(0xFF000000),
    borderStrong = Color(0xFF000000),
    text = Color(0xFF000000),
    textDim = Color(0xFF000000),
    textMute = Color(0xFF000000),
    accent = Color(0xFF000000),
    accent2 = Color(0xFF000000),
    onAccent = Color(0xFFFFFFFF),
    success = Color(0xFF000000),
    danger = Color(0xFF000000),
    warn = Color(0xFF000000),
    info = Color(0xFF000000),
    isSunMode = true,
    isOled = false,
    brandGold = Color(0xFF000000),
    credit = Color(0xFF000000),
    creditTint = Color(0xFFFFFFFF),
    debit = Color(0xFF000000),
    debitAccent = Color(0xFF000000),
    debitTint = Color(0xFFFFFFFF),
    warnTint = Color(0xFFFFFFFF),
    attHalf = Color(0xFF000000),
    onAttHalf = Color(0xFFFFFFFF),
    attHours = Color(0xFF000000),
    onAttHours = Color(0xFFFFFFFF),
    creditBorder = Color(0xFF000000),
    warnBorder = Color(0xFF000000),
    sbxBg = Color(0xFFFFFFFF),
    primaryBg = Color(0xFF000000),
    primaryInk = Color(0xFFFFFFFF),
    primaryLip = Color(0xFF000000),
    fabBg = Color(0xFF000000),
    fabInk = Color(0xFFFFFFFF),
    fabLip = Color(0xFF000000),
    keyBg = Color(0xFFFFFFFF),
    keyBorder = Color(0xFF000000),
    keyLip = Color(0xFF000000),
    roleMaster = Color(0xFF000000),
    roleApprentice = Color(0xFF000000),
    roleCustom = Color(0xFF000000),
    lineDraft = Color(0xFF000000),
    lineSaved = Color(0xFF000000),
    lineFinal = Color(0xFF000000),
    focusRing = Color(0xFF000000)
)

val LocalStayarColors = staticCompositionLocalOf { LightStayarPalette }

val LocalPrivacyMode = compositionLocalOf { false }

val LocalStayarA11y = staticCompositionLocalOf { StayarA11yConfig() }

val StayarMotionEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

val VazirmatnFontFamily = FontFamily(
    Font(R.font.vazirmatn, FontWeight.Normal),
    Font(R.font.vazirmatn, FontWeight.Medium),
    Font(R.font.vazirmatn, FontWeight.SemiBold),
    Font(R.font.vazirmatn, FontWeight.Bold),
    Font(R.font.vazirmatn, FontWeight.ExtraBold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold)
)

val StayarShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val StayarTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = VazirmatnFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 20.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = VazirmatnFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = VazirmatnFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = VazirmatnFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = VazirmatnFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = VazirmatnFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = VazirmatnFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = VazirmatnFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

val NumericTextStyle = TextStyle(
    fontFamily = VazirmatnFontFamily,
    fontFeatureSettings = "tnum",
    fontWeight = FontWeight.Bold
)

val MonoCodeTextStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontFeatureSettings = "tnum",
    fontWeight = FontWeight.Medium
)

fun isAmbientLightSensorAvailable(context: Context): Boolean {
    val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
    return sm.getDefaultSensor(Sensor.TYPE_LIGHT) != null
}

private fun isSystemReduceMotionEnabled(context: Context): Boolean {
    return runCatching {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1.0f
        )
        scale <= 0.0f
    }.getOrDefault(false)
}

@Composable
fun StayarTheme(
    themeMode: String = "light",
    privacyMode: Boolean = false,
    sunMode: String = "off",
    oledMode: Boolean = false,
    textScalePct: Int = 130,
    gloveMode: Boolean = false,
    density: String = "M",
    reduceMotionOverride: Boolean? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()

    var sunState by remember { mutableStateOf(StayarDomainHelpers.SunState()) }
    var lastLux by remember { mutableStateOf<Long?>(null) }

    DisposableEffect(sunMode, context) {
        if (sunMode != "auto") {
            sunState = StayarDomainHelpers.SunState()
            lastLux = null
            onDispose { }
        } else {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val lightSensor = sm?.getDefaultSensor(Sensor.TYPE_LIGHT)
            if (sm == null || lightSensor == null) {
                sunState = StayarDomainHelpers.SunState()
                lastLux = null
                onDispose { }
            } else {
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent?) {
                        val lux = (event?.values?.firstOrNull() ?: return).toLong()
                        lastLux = lux
                        sunState = StayarDomainHelpers.SunHysteresis.sunStep(
                            sunState,
                            lux,
                            System.currentTimeMillis()
                        )
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                sm.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
                onDispose { sm.unregisterListener(listener) }
            }
        }
    }

    LaunchedEffect(sunMode, sunState.candidateTarget, sunState.candidateSinceMs) {
        if (sunMode == "auto" && sunState.candidateTarget != null && sunState.candidateSinceMs != null) {
            delay(StayarDomainHelpers.SunHysteresis.HOLD_MS + 50L)
            val lux = lastLux ?: return@LaunchedEffect
            sunState = StayarDomainHelpers.SunHysteresis.sunStep(
                sunState,
                lux,
                System.currentTimeMillis()
            )
        }
    }

    val autoSunTriggered = sunState.active
    val effectiveSun = (sunMode == "on") || (sunMode == "auto" && autoSunTriggered)
    val useDark = !effectiveSun && when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }
    val palette = when {
        effectiveSun -> SunStayarPalette
        useDark && oledMode -> OledStayarPalette
        useDark -> DarkStayarPalette
        else -> LightStayarPalette
    }

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.accent2,
            onSecondary = palette.onAccent,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.bgElev,
            onSurface = palette.text,
            surfaceVariant = palette.bgElev2,
            onSurfaceVariant = palette.textDim,
            outline = palette.borderStrong,
            outlineVariant = palette.border,
            error = palette.debitAccent,
            onError = palette.onAccent
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.accent2,
            onSecondary = palette.onAccent,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.bgElev,
            onSurface = palette.text,
            surfaceVariant = palette.bgElev2,
            onSurfaceVariant = palette.textDim,
            outline = palette.borderStrong,
            outlineVariant = palette.border,
            error = palette.debitAccent,
            onError = Color.White
        )
    }

    val effectiveReduceMotion = reduceMotionOverride ?: remember(context) { isSystemReduceMotionEnabled(context) }
    val scaleFactor = when (textScalePct) {
        115 -> 1.15f
        130 -> 1.30f
        else -> 1.0f
    }
    val curDensity = LocalDensity.current
    val scaledDensity = remember(curDensity, scaleFactor) {
        Density(
            density = curDensity.density,
            fontScale = curDensity.fontScale * scaleFactor
        )
    }
    val a11yConfig = remember(textScalePct, gloveMode, density, effectiveReduceMotion, effectiveSun, palette.isOled) {
        StayarA11yConfig(
            textScalePct = textScalePct,
            gloveMode = gloveMode,
            density = density,
            reduceMotion = effectiveReduceMotion,
            isSunMode = effectiveSun,
            isOled = palette.isOled
        )
    }

    CompositionLocalProvider(
        LocalStayarColors provides palette,
        LocalPrivacyMode provides privacyMode,
        LocalStayarA11y provides a11yConfig,
        LocalDensity provides scaledDensity,
        LocalLayoutDirection provides LayoutDirection.Rtl
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StayarTypography,
            shapes = StayarShapes,
            content = content
        )
    }
}
