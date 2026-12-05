package com.example.ui.theme

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

data class LgPalette(
    val obsidianBg: Color,
    val tealAmbient: Color,
    val panelSlate: Color,
    val elevatedSlate: Color,
    val borderHairline: Color,
    val turquoise: Color,
    val turquoiseDeep: Color,
    val cyanGlow: Color,
    val gold: Color,
    val goldBright: Color,
    val goldDark: Color,
    val crimson: Color,
    val amberWarn: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val primaryContainer: Color,
    val secondaryContainer: Color
)

enum class LgThemePreset(val id: String, val label: String, val palette: LgPalette) {
    COBALT_AMBER(
        id = "cobalt_amber",
        label = "Midnight Cobalt & Gold",
        palette = LgPalette(
            obsidianBg = Color(0xFF050C1DL),
            tealAmbient = Color(0xFF0E2148L),
            panelSlate = Color(0xFF091630L),
            elevatedSlate = Color(0xFF10254DL),
            borderHairline = Color(0xFF234B8EL),
            turquoise = Color(0xFF38B6FFL),
            turquoiseDeep = Color(0xFF10427AL),
            cyanGlow = Color(0xFF66D1FFL),
            gold = Color(0xFFFFBC42L),
            goldBright = Color(0xFFFFDF8EL),
            goldDark = Color(0xFFB87914L),
            crimson = Color(0xFFFF5C7AL),
            amberWarn = Color(0xFFFFA93AL),
            inkPrimary = Color(0xFFF3F8FFL),
            inkSecondary = Color(0xFFA9C3E8L),
            inkMuted = Color(0xFF6E8DB8L),
            primaryContainer = Color(0xFF103266L),
            secondaryContainer = Color(0xFF3F2B0DL)
        )
    ),
    ROYAL_VIOLET(
        id = "royal_violet",
        label = "Royal Amethyst & Gold",
        palette = LgPalette(
            obsidianBg = Color(0xFF0B0618L),
            tealAmbient = Color(0xFF231147L),
            panelSlate = Color(0xFF130B29L),
            elevatedSlate = Color(0xFF1E1340L),
            borderHairline = Color(0xFF493085L),
            turquoise = Color(0xFFC07BFFL),
            turquoiseDeep = Color(0xFF4D2287L),
            cyanGlow = Color(0xFFD9A7FFL),
            gold = Color(0xFFF5CE6EL),
            goldBright = Color(0xFFFFE8A6L),
            goldDark = Color(0xFFA87B22L),
            crimson = Color(0xFFFF5E8AL),
            amberWarn = Color(0xFFF7B24FL),
            inkPrimary = Color(0xFFF8F4FFL),
            inkSecondary = Color(0xFFC5B5E3L),
            inkMuted = Color(0xFF8B79B0L),
            primaryContainer = Color(0xFF32175EL),
            secondaryContainer = Color(0xFF3B2C12L)
        )
    ),
    EMERALD_MATRIX(
        id = "emerald_matrix",
        label = "Emerald Quant & Platinum",
        palette = LgPalette(
            obsidianBg = Color(0xFF04120CL),
            tealAmbient = Color(0xFF0D3322L),
            panelSlate = Color(0xFF081F15L),
            elevatedSlate = Color(0xFF103021L),
            borderHairline = Color(0xFF1E6343L),
            turquoise = Color(0xFF14F195L),
            turquoiseDeep = Color(0xFF0C5939L),
            cyanGlow = Color(0xFF5CFFB8L),
            gold = Color(0xFFD8E6DFL),
            goldBright = Color(0xFFF4FBF7L),
            goldDark = Color(0xFF829E91L),
            crimson = Color(0xFFFF637BL),
            amberWarn = Color(0xFFF5B841L),
            inkPrimary = Color(0xFFF2FBF6L),
            inkSecondary = Color(0xFFA4CCB8L),
            inkMuted = Color(0xFF69967FL),
            primaryContainer = Color(0xFF0C402AL),
            secondaryContainer = Color(0xFF243830L)
        )
    ),
    CRIMSON_CARBON(
        id = "crimson_carbon",
        label = "Crimson Carbon & Champagne",
        palette = LgPalette(
            obsidianBg = Color(0xFF12060AL),
            tealAmbient = Color(0xFF36101BL),
            panelSlate = Color(0xFF1C0A10L),
            elevatedSlate = Color(0xFF2B1119L),
            borderHairline = Color(0xFF6E253AL),
            turquoise = Color(0xFFFF5277L),
            turquoiseDeep = Color(0xFF7A1731L),
            cyanGlow = Color(0xFFFF85A1L),
            gold = Color(0xFFFFCE73L),
            goldBright = Color(0xFFFFE6B0L),
            goldDark = Color(0xFFB37D24L),
            crimson = Color(0xFFFF3B5CL),
            amberWarn = Color(0xFFFFAC4BL),
            inkPrimary = Color(0xFFFFF5F7L),
            inkSecondary = Color(0xFFDDB2BEL),
            inkMuted = Color(0xFFA37280L),
            primaryContainer = Color(0xFF4F1324L),
            secondaryContainer = Color(0xFF402C12L)
        )
    ),
    SOLAR_COPPER(
        id = "solar_copper",
        label = "Solar Copper & Bronze Noir",
        palette = LgPalette(
            obsidianBg = Color(0xFF130C06L),
            tealAmbient = Color(0xFF38200DL),
            panelSlate = Color(0xFF1E130AL),
            elevatedSlate = Color(0xFF2E1E10L),
            borderHairline = Color(0xFF704620L),
            turquoise = Color(0xFFFF9233L),
            turquoiseDeep = Color(0xFF7D3D0AL),
            cyanGlow = Color(0xFFFFB56BL),
            gold = Color(0xFFFFD56BL),
            goldBright = Color(0xFFFFEBA8L),
            goldDark = Color(0xFFB5801CL),
            crimson = Color(0xFFFF5E6CL),
            amberWarn = Color(0xFFFFB74DL),
            inkPrimary = Color(0xFFFFF8F0L),
            inkSecondary = Color(0xFFDCC0A6L),
            inkMuted = Color(0xFFA38267L),
            primaryContainer = Color(0xFF4D290DL),
            secondaryContainer = Color(0xFF423010L)
        )
    ),
    ARCTIC_FROST(
        id = "arctic_frost",
        label = "Arctic Slate & Ice Cyan",
        palette = LgPalette(
            obsidianBg = Color(0xFF0A1017L),
            tealAmbient = Color(0xFF18293AL),
            panelSlate = Color(0xFF101A26L),
            elevatedSlate = Color(0xFF192838L),
            borderHairline = Color(0xFF335270L),
            turquoise = Color(0xFF5CE1FFL),
            turquoiseDeep = Color(0xFF195870L),
            cyanGlow = Color(0xFF9AF0FFL),
            gold = Color(0xFFDCEBFFL),
            goldBright = Color(0xFFF5FAFFL),
            goldDark = Color(0xFF8AA4C2L),
            crimson = Color(0xFFFF6B81L),
            amberWarn = Color(0xFFFFC15EL),
            inkPrimary = Color(0xFFF5FAFFL),
            inkSecondary = Color(0xFFB4C9DFL),
            inkMuted = Color(0xFF7A94B0L),
            primaryContainer = Color(0xFF163C52L),
            secondaryContainer = Color(0xFF25354AL)
        )
    ),
    CYBER_MAGENTA(
        id = "cyber_magenta",
        label = "Cyber Magenta & Neon Cyan",
        palette = LgPalette(
            obsidianBg = Color(0xFF0E0517L),
            tealAmbient = Color(0xFF2E0D42L),
            panelSlate = Color(0xFF170924L),
            elevatedSlate = Color(0xFF26103BL),
            borderHairline = Color(0xFF6E258AL),
            turquoise = Color(0xFF2CF6FFL),
            turquoiseDeep = Color(0xFF105D70L),
            cyanGlow = Color(0xFF8CF9FFL),
            gold = Color(0xFFFF52D9L),
            goldBright = Color(0xFFFF9CEBL),
            goldDark = Color(0xFFA61D8AL),
            crimson = Color(0xFFFF4D6DL),
            amberWarn = Color(0xFFFFBA42L),
            inkPrimary = Color(0xFFFDF5FFL),
            inkSecondary = Color(0xFFD6B5E8L),
            inkMuted = Color(0xFF9B75B3L),
            primaryContainer = Color(0xFF113F52L),
            secondaryContainer = Color(0xFF4D1347L)
        )
    ),
    OCEANIC_GOLD(
        id = "oceanic_gold",
        label = "Bright Turquoise & Gold",
        palette = LgPalette(
            obsidianBg = Color(0xFF03141BL),
            tealAmbient = Color(0xFF0C3B48L),
            panelSlate = Color(0xFF07232EL),
            elevatedSlate = Color(0xFF0E3442L),
            borderHairline = Color(0xFF1E8499L),
            turquoise = Color(0xFF00FFF0L),
            turquoiseDeep = Color(0xFF0E6E78L),
            cyanGlow = Color(0xFF52FFFFL),
            gold = Color(0xFFFFD447L),
            goldBright = Color(0xFFFFEE88L),
            goldDark = Color(0xFFC98F1EL),
            crimson = Color(0xFFFF6B81L),
            amberWarn = Color(0xFFFFC154L),
            inkPrimary = Color(0xFFF6FCFFL),
            inkSecondary = Color(0xFFB5DCE8L),
            inkMuted = Color(0xFF78AAB8L),
            primaryContainer = Color(0xFF0C4C52L),
            secondaryContainer = Color(0xFF423210L)
        )
    )
}

object LgThemeState {
    var activeTheme by mutableStateOf(LgThemePreset.OCEANIC_GOLD)
}

object AppThemePrefs {
    private const val PREFS_NAME = "lg_theme_prefs"
    private const val KEY_PRESET = "active_theme_preset"

    fun load(context: Context): LgThemePreset {
        val id = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PRESET, LgThemePreset.OCEANIC_GOLD.id)
        return LgThemePreset.entries.firstOrNull { it.id == id } ?: LgThemePreset.OCEANIC_GOLD
    }

    fun save(context: Context, preset: LgThemePreset) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PRESET, preset.id)
            .apply()
    }
}

object LgColors {
    private val palette: LgPalette
        get() = LgThemeState.activeTheme.palette

    val ObsidianBg: Color
        get() = palette.obsidianBg
    val PanelSlate: Color
        get() = palette.panelSlate
    val ElevatedSlate: Color
        get() = palette.elevatedSlate
    val TealAmbient: Color
        get() = palette.tealAmbient
    val Turquoise: Color
        get() = palette.turquoise
    val CyanGlow: Color
        get() = palette.cyanGlow
    val Gold: Color
        get() = palette.gold
    val GoldBright: Color
        get() = palette.goldBright
    val GoldDark: Color
        get() = palette.goldDark
    val Crimson: Color
        get() = palette.crimson
    val AmberWarn: Color
        get() = palette.amberWarn
    val InkPrimary: Color
        get() = palette.inkPrimary
    val InkSecondary: Color
        get() = palette.inkSecondary
    val InkMuted: Color
        get() = palette.inkMuted
    val BorderHairline: Color
        get() = palette.borderHairline
}

val OrbitronFontFamily = FontFamily(
    Font(R.font.orbitron, FontWeight.Normal),
    Font(R.font.orbitron, FontWeight.Medium),
    Font(R.font.orbitron, FontWeight.SemiBold),
    Font(R.font.orbitron, FontWeight.Bold),
    Font(R.font.orbitron, FontWeight.ExtraBold),
    Font(R.font.orbitron, FontWeight.Black)
)

val LgBrandFontFamily = OrbitronFontFamily

val TradingViewFontFamily = FontFamily(
    Font(R.font.archivo_black, FontWeight.Normal),
    Font(R.font.archivo_black, FontWeight.SemiBold),
    Font(R.font.archivo_black, FontWeight.Bold),
    Font(R.font.archivo_black, FontWeight.ExtraBold)
)

val RussoOneFontFamily = FontFamily(
    Font(R.font.russo_one, FontWeight.Normal),
    Font(R.font.russo_one, FontWeight.Medium),
    Font(R.font.russo_one, FontWeight.SemiBold),
    Font(R.font.russo_one, FontWeight.Bold),
    Font(R.font.russo_one, FontWeight.ExtraBold)
)

val ChakraPetchFontFamily = FontFamily(
    Font(R.font.chakra_petch, FontWeight.Normal),
    Font(R.font.chakra_petch, FontWeight.SemiBold),
    Font(R.font.chakra_petch, FontWeight.Bold),
    Font(R.font.chakra_petch, FontWeight.ExtraBold)
)

val DmSansFontFamily = FontFamily(
    Font(R.font.dm_sans, FontWeight.Normal),
    Font(R.font.dm_sans, FontWeight.Medium),
    Font(R.font.dm_sans, FontWeight.SemiBold)
)

val DmMonoFontFamily = FontFamily(
    Font(R.font.dm_mono, FontWeight.Normal),
    Font(R.font.dm_mono, FontWeight.Medium)
)

/** Official-style NiceHash typography (Open Sans) & signature Yellow/Charcoal brand tokens. */
val NiceHashFontFamily = FontFamily(
    Font(R.font.open_sans, FontWeight.Normal),
    Font(R.font.open_sans, FontWeight.Medium),
    Font(R.font.open_sans, FontWeight.SemiBold),
    Font(R.font.open_sans, FontWeight.Bold),
    Font(R.font.open_sans, FontWeight.ExtraBold)
)

object NiceHashColors {
    val Yellow = Color(0xFFFBC241L)
    val YellowBright = Color(0xFFFFD86BL)
    val YellowDeep = Color(0xFFD89A16L)
    val Charcoal = Color(0xFF141414L)
    val CardDark = Color(0xFF1A1B1FL)
    val CardElevated = Color(0xFF23252BL)
    val BorderHairline = Color(0xFF333640L)
    val InkWhite = Color(0xFFF5F7F8L)
    val InkSecondary = Color(0xFFC5CCD4L)
    val InkMuted = Color(0xFF8E97A3L)
    val ProfitTeal = Color(0xFF1CE8D0L)
    val LossRed = Color(0xFFFF5A6EL)
}

val TabLabelTextStyle = TextStyle(
    fontFamily = TradingViewFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 10.5.sp,
    letterSpacing = 0.25.sp,
    lineHeight = 14.sp
)

val DropdownTabTextStyle = TextStyle(
    fontFamily = TradingViewFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 13.5.sp,
    letterSpacing = 0.2.sp,
    lineHeight = 18.sp
)

private fun lgDisplayStyle(size: Double, spacing: Double, lineHeight: Int) = TextStyle(
    fontFamily = TradingViewFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = size.sp,
    letterSpacing = spacing.sp,
    lineHeight = lineHeight.sp
)

private val LgTypography = Typography(
    displayLarge = lgDisplayStyle(35.0, -0.5, 41),
    displayMedium = lgDisplayStyle(29.0, -0.4, 35),
    displaySmall = lgDisplayStyle(24.0, -0.3, 30),
    headlineLarge = lgDisplayStyle(27.0, -0.3, 33),
    headlineMedium = lgDisplayStyle(22.0, -0.25, 28),
    headlineSmall = lgDisplayStyle(18.0, -0.2, 24),
    titleLarge = lgDisplayStyle(16.5, -0.15, 22),
    titleMedium = lgDisplayStyle(14.5, -0.1, 20),
    titleSmall = lgDisplayStyle(12.5, 0.0, 17),
    bodyLarge = TextStyle(
        fontFamily = ChakraPetchFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = ChakraPetchFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = ChakraPetchFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = TradingViewFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        letterSpacing = 0.15.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = DmMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp
    ),
    labelSmall = TextStyle(
        fontFamily = DmMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 14.sp
    )
)

private val LgShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp)
)

private fun lgDarkColorScheme(p: LgPalette) = darkColorScheme(
    primary = p.turquoise,
    onPrimary = p.obsidianBg,
    primaryContainer = p.primaryContainer,
    onPrimaryContainer = p.cyanGlow,
    secondary = p.gold,
    onSecondary = p.obsidianBg,
    secondaryContainer = p.secondaryContainer,
    onSecondaryContainer = p.goldBright,
    tertiary = p.cyanGlow,
    onTertiary = p.obsidianBg,
    background = p.obsidianBg,
    onBackground = p.inkPrimary,
    surface = p.panelSlate,
    onSurface = p.inkPrimary,
    surfaceVariant = p.elevatedSlate,
    onSurfaceVariant = p.inkSecondary,
    outline = p.borderHairline,
    error = p.crimson,
    onError = p.obsidianBg
)

@Composable
fun LgDigitalTheme(
    theme: LgThemePreset = LgThemeState.activeTheme,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = lgDarkColorScheme(theme.palette),
        typography = LgTypography,
        shapes = LgShapes,
        content = content
    )
}
