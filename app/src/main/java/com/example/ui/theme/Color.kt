package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.example.data.AppThemeMode

@Immutable
data class AppPalette(
    val mode: AppThemeMode,
    val isLight: Boolean,
    val obsidianBg: Color,
    val navBarSurface: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val surfaceInput: Color,
    val surfaceBorder: Color,
    val surfaceDivider: Color,
    val mintPrimary: Color,
    val mintPrimaryPressed: Color,
    val onMintPrimary: Color,
    val mintContainer: Color,
    val mintSubtle: Color,
    val amberStatus: Color,
    val amberContainer: Color,
    val redDanger: Color,
    val redContainer: Color,
    val blueMetric: Color,
    val blueContainer: Color,
    val purpleTag: Color,
    val pinkAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val switchTrackOff: Color,
    val switchThumbOff: Color,
    val switchTrackOn: Color,
    val switchThumbOn: Color,
    val navActivePill: Color,
    val navActiveIconTint: Color,
    val metricTrackBg: Color,
    val bgGradientColors: List<Color> = emptyList(),
    /** رنگ مات برای دیالوگ و اسنک‌بار تا متن روی آن‌ها خوانا بماند. */
    val surfaceSolid: Color = surfaceCard,
    /** پالت کهکشانی: ستاره و باند کهکشانی روی پس‌زمینه کشیده می‌شود. */
    val galaxy: Boolean = false,
    /** رنگ سیاره‌ی بزرگ پس‌زمینه (null یعنی سیاره‌ای نیست). */
    val planetColor: Color? = null,
    val planetRing: Boolean = false
)

// 1. Core Obsidian & Emerald dark theme
val DarkAppPalette = AppPalette(
    mode = AppThemeMode.DARK,
    isLight = false,
    obsidianBg = Color(0xFF05070F),
    navBarSurface = Color(0xFF0D1110),
    surfaceCard = Color(0xFF151A28),
    surfaceElevated = Color(0xFF1F2537),
    surfaceInput = Color(0xFF0F1311),
    surfaceBorder = Color(0xFF232B28),
    surfaceDivider = Color(0xFF1E2623),
    mintPrimary = Color(0xFF64D2FF),
    mintPrimaryPressed = Color(0xFF40BFEF),
    onMintPrimary = Color(0xFF00202E),
    mintContainer = Color(0xFF0F3345),
    mintSubtle = Color(0xFF0C2433),
    amberStatus = Color(0xFFFFD60A),
    amberContainer = Color(0xFF28200D),
    redDanger = Color(0xFFFF6961),
    redContainer = Color(0xFF2C1616),
    blueMetric = Color(0xFF7D9BFF),
    blueContainer = Color(0xFF1A2250),
    purpleTag = Color(0xFFB39DFF),
    pinkAccent = Color(0xFFF472B6),
    textPrimary = Color(0xFFF5F7FF),
    textSecondary = Color(0xFFB4BCD0),
    textMuted = Color(0xFF7F879C),
    switchTrackOff = Color(0xFF3A3F52),
    switchThumbOff = Color(0xFFFFFFFF),
    switchTrackOn = Color(0xFF30D158),
    switchThumbOn = Color(0xFFFFFFFF),
    navActivePill = Color(0xFFD9E6DF),
    navActiveIconTint = Color(0xFF082217),
    metricTrackBg = Color(0x26FFFFFF),
    bgGradientColors = listOf(Color(0xFF05070F), Color(0xFF0A1024), Color(0xFF05070F))
)

// 2. Crisp Clean Light Emerald theme
val LightAppPalette = AppPalette(
    mode = AppThemeMode.LIGHT,
    isLight = true,
    obsidianBg = Color(0xFFFAF1EF),
    navBarSurface = Color(0xFFF3E7E4),
    surfaceCard = Color(0xFFF5E8E6),
    surfaceElevated = Color(0xFFEEDDDA),
    surfaceInput = Color(0xFFFBF5F3),
    surfaceBorder = Color(0xFFD9C3BD),
    surfaceDivider = Color(0xFFE8D8D4),
    mintPrimary = Color(0xFFB4530A),
    mintPrimaryPressed = Color(0xFF93430A),
    onMintPrimary = Color(0xFFFFFFFF),
    mintContainer = Color(0xFFF6DFCF),
    mintSubtle = Color(0xFFFBEDE3),
    amberStatus = Color(0xFFB7791F),
    amberContainer = Color(0xFFFEF3C7),
    redDanger = Color(0xFFC93636),
    redContainer = Color(0xFFFEEAEA),
    blueMetric = Color(0xFF2563EB),
    blueContainer = Color(0xFFDBEAFE),
    purpleTag = Color(0xFF7C3AED),
    pinkAccent = Color(0xFFDB2777),
    textPrimary = Color(0xFF1F1713),
    textSecondary = Color(0xFF5C4B45),
    textMuted = Color(0xFF857069),
    switchTrackOff = Color(0xFFD9C3BD),
    switchThumbOff = Color(0xFFFFFFFF),
    switchTrackOn = Color(0xFFB4530A),
    switchThumbOn = Color(0xFFFFFFFF),
    navActivePill = Color(0xFFEBCFC6),
    navActiveIconTint = Color(0xFF3A1D0E),
    metricTrackBg = Color(0xFFDCC1BA)
)

// 3. Airy Light Blue + Blossom Pink combined theme
val LightBluePinkPalette = AppPalette(
    mode = AppThemeMode.LIGHT_BLUE_PINK,
    isLight = true,
    obsidianBg = Color(0xFFEFF4FC),
    navBarSurface = Color(0xFFFDF8FC),
    surfaceCard = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF2ECFA),
    surfaceInput = Color(0xFFF4F8FF),
    surfaceBorder = Color(0xFFDAD0EE),
    surfaceDivider = Color(0xFFEBE2F6),
    mintPrimary = Color(0xFF2E7CE6),
    mintPrimaryPressed = Color(0xFF1D64CC),
    onMintPrimary = Color(0xFFFFFFFF),
    mintContainer = Color(0xFFDFEEFF),
    mintSubtle = Color(0xFFFDEBF4),
    amberStatus = Color(0xFFC46D1B),
    amberContainer = Color(0xFFFFF1DC),
    redDanger = Color(0xFFD13F6B),
    redContainer = Color(0xFFFEE6EE),
    blueMetric = Color(0xFF2563EB),
    blueContainer = Color(0xFFDAEAFE),
    purpleTag = Color(0xFFEC4899),
    pinkAccent = Color(0xFFEC4899),
    textPrimary = Color(0xFF1A223B),
    textSecondary = Color(0xFF515B7B),
    textMuted = Color(0xFF7B85A3),
    switchTrackOff = Color(0xFFD3CAE4),
    switchThumbOff = Color(0xFFFFFFFF),
    switchTrackOn = Color(0xFFEC4899),
    switchThumbOn = Color(0xFFFFFFFF),
    navActivePill = Color(0xFFFAD6EA),
    navActiveIconTint = Color(0xFF1D4ED8),
    metricTrackBg = Color(0xFFE5DEF2),
    bgGradientColors = listOf(
        Color(0xFFE0F1FF), // Sky mist blue
        Color(0xFFF5ECFB), // Soft airy lavender blend
        Color(0xFFFFE2F0)  // Blossom pink
    )
)

// 4. Midnight Neon — dark, electric purple + cyan on near-black
val MidnightNeonPalette = AppPalette(
    mode = AppThemeMode.MIDNIGHT_NEON,
    isLight = false,
    obsidianBg = Color(0xFF0A0A12),
    navBarSurface = Color(0xFF0E0E1A),
    surfaceCard = Color(0xFF15152A),
    surfaceElevated = Color(0xFF1C1C36),
    surfaceInput = Color(0xFF11111F),
    surfaceBorder = Color(0xFF2B2B4D),
    surfaceDivider = Color(0xFF212140),
    mintPrimary = Color(0xFFB388FF),
    mintPrimaryPressed = Color(0xFF9566E6),
    onMintPrimary = Color(0xFF1A0B33),
    mintContainer = Color(0xFF2A1C52),
    mintSubtle = Color(0xFF201540),
    amberStatus = Color(0xFFFFD166),
    amberContainer = Color(0xFF332A10),
    redDanger = Color(0xFFFF6B9D),
    redContainer = Color(0xFF331320),
    blueMetric = Color(0xFF4DD8E6),
    blueContainer = Color(0xFF123238),
    purpleTag = Color(0xFFB388FF),
    pinkAccent = Color(0xFFFF6B9D),
    textPrimary = Color(0xFFEDEBFF),
    textSecondary = Color(0xFFA7A3D1),
    textMuted = Color(0xFF706C98),
    switchTrackOff = Color(0xFF32324F),
    switchThumbOff = Color(0xFFA7A3D1),
    switchTrackOn = Color(0xFFB388FF),
    switchThumbOn = Color(0xFF1A0B33),
    navActivePill = Color(0xFFDFD4FF),
    navActiveIconTint = Color(0xFF1A0B33),
    metricTrackBg = Color(0xFF26264A),
    bgGradientColors = listOf(
        Color(0xFF0A0A12),
        Color(0xFF151129),
        Color(0xFF0E1A2B)
    )
)

// 5. Sunset Ember — dark, warm amber/rose glow
val SunsetEmberPalette = AppPalette(
    mode = AppThemeMode.SUNSET_EMBER,
    isLight = false,
    obsidianBg = Color(0xFF140D0B),
    navBarSurface = Color(0xFF190F0C),
    surfaceCard = Color(0xFF221410),
    surfaceElevated = Color(0xFF2B1915),
    surfaceInput = Color(0xFF1A0F0C),
    surfaceBorder = Color(0xFF3A2219),
    surfaceDivider = Color(0xFF301C15),
    mintPrimary = Color(0xFFFF9D5C),
    mintPrimaryPressed = Color(0xFFE6823E),
    onMintPrimary = Color(0xFF331400),
    mintContainer = Color(0xFF4A2410),
    mintSubtle = Color(0xFF331D10),
    amberStatus = Color(0xFFFFC14D),
    amberContainer = Color(0xFF3A2A0C),
    redDanger = Color(0xFFFF6B6B),
    redContainer = Color(0xFF3A1414),
    blueMetric = Color(0xFFF2789F),
    blueContainer = Color(0xFF3A1824),
    purpleTag = Color(0xFFD98CFF),
    pinkAccent = Color(0xFFF2789F),
    textPrimary = Color(0xFFFBEDE6),
    textSecondary = Color(0xFFCBA896),
    textMuted = Color(0xFF8F6F60),
    switchTrackOff = Color(0xFF42281F),
    switchThumbOff = Color(0xFFCBA896),
    switchTrackOn = Color(0xFFFF9D5C),
    switchThumbOn = Color(0xFF331400),
    navActivePill = Color(0xFFFFDCC2),
    navActiveIconTint = Color(0xFF331400),
    metricTrackBg = Color(0xFF3A2419),
    bgGradientColors = listOf(
        Color(0xFF140D0B),
        Color(0xFF291409),
        Color(0xFF1C0E18)
    )
)

// 6. Ocean Teal — light, fresh aqua/teal
val OceanTealPalette = AppPalette(
    mode = AppThemeMode.OCEAN_TEAL,
    isLight = true,
    obsidianBg = Color(0xFFEFFBFA),
    navBarSurface = Color(0xFFFFFFFF),
    surfaceCard = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFE2F5F2),
    surfaceInput = Color(0xFFF2FBFA),
    surfaceBorder = Color(0xFFC9E9E4),
    surfaceDivider = Color(0xFFDCF0EC),
    mintPrimary = Color(0xFF0D9488),
    mintPrimaryPressed = Color(0xFF0B7D73),
    onMintPrimary = Color(0xFFFFFFFF),
    mintContainer = Color(0xFFCCF2EB),
    mintSubtle = Color(0xFFE3F8F4),
    amberStatus = Color(0xFFB7791F),
    amberContainer = Color(0xFFFEF3C7),
    redDanger = Color(0xFFDC4446),
    redContainer = Color(0xFFFCE8E8),
    blueMetric = Color(0xFF2487C9),
    blueContainer = Color(0xFFDAF0FC),
    purpleTag = Color(0xFF7C3AED),
    pinkAccent = Color(0xFF0EA5A5),
    textPrimary = Color(0xFF0F2A27),
    textSecondary = Color(0xFF3F615C),
    textMuted = Color(0xFF6E8D88),
    switchTrackOff = Color(0xFFC9E9E4),
    switchThumbOff = Color(0xFFFFFFFF),
    switchTrackOn = Color(0xFF0D9488),
    switchThumbOn = Color(0xFFFFFFFF),
    navActivePill = Color(0xFFC2EEE7),
    navActiveIconTint = Color(0xFF0B3B36),
    metricTrackBg = Color(0xFFD4EDE8)
)

/** سازنده‌ی پالت‌های کهکشانی تاریک؛ سطوح شیشه‌ای بعداً با glass() روی آن اعمال می‌شود. */
private fun galaxyPalette(
    mode: AppThemeMode,
    base: Color,
    gradient: List<Color>,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    accent: Color,
    amber: Color,
    planet: Color? = null,
    ring: Boolean = false
) = AppPalette(
    mode = mode,
    isLight = false,
    obsidianBg = base,
    navBarSurface = base,
    surfaceCard = base,
    surfaceElevated = base,
    surfaceInput = base,
    surfaceBorder = primary.copy(alpha = 0.35f),
    surfaceDivider = primary.copy(alpha = 0.15f),
    mintPrimary = primary,
    mintPrimaryPressed = primary,
    onMintPrimary = base,
    mintContainer = primary.copy(alpha = 0.22f),
    mintSubtle = primary.copy(alpha = 0.10f),
    amberStatus = amber,
    amberContainer = amber.copy(alpha = 0.18f),
    redDanger = Color(0xFFFF6B8A),
    redContainer = Color(0x33FF6B8A),
    blueMetric = secondary,
    blueContainer = secondary.copy(alpha = 0.20f),
    purpleTag = tertiary,
    pinkAccent = accent,
    textPrimary = Color(0xFFF4F1FF),
    textSecondary = Color(0xFFBDB8E0),
    textMuted = Color(0xFF8A86B3),
    switchTrackOff = Color(0xFF3A3A5C),
    switchThumbOff = Color(0xFFFFFFFF),
    switchTrackOn = primary,
    switchThumbOn = base,
    navActivePill = primary.copy(alpha = 0.20f),
    navActiveIconTint = primary,
    metricTrackBg = Color(0x26FFFFFF),
    bgGradientColors = gradient,
    galaxy = true,
    planetColor = planet,
    planetRing = ring
)

/** ۷. سحابی کهکشانی — بنفش و صورتی درخشان روی فضای عمیق. */
val GalaxyNebulaPalette = galaxyPalette(
    mode = AppThemeMode.GALAXY_NEBULA,
    base = Color(0xFF080414),
    gradient = listOf(Color(0xFF080414), Color(0xFF1C0A3A), Color(0xFF060A26)),
    primary = Color(0xFFE879F9),
    secondary = Color(0xFF38BDF8),
    tertiary = Color(0xFF8B5CF6),
    accent = Color(0xFFF472B6),
    amber = Color(0xFFFBBF24)
)

/** ۸. آندرومدا — آبی یخی و بنفش عمیق، مثل کهکشان مارپیچی. */
val GalaxyAndromedaPalette = galaxyPalette(
    mode = AppThemeMode.GALAXY_ANDROMEDA,
    base = Color(0xFF030612),
    gradient = listOf(Color(0xFF030612), Color(0xFF0C1B45), Color(0xFF1A1040)),
    primary = Color(0xFF93C5FD),
    secondary = Color(0xFF60A5FA),
    tertiary = Color(0xFFA78BFA),
    accent = Color(0xFF67E8F9),
    amber = Color(0xFFFDE68A)
)

/** ۹. شفق کیهانی — سبز-فیروزه‌ای مثل شفق قطبی در آسمان شب. */
val GalaxyAuroraPalette = galaxyPalette(
    mode = AppThemeMode.GALAXY_AURORA,
    base = Color(0xFF020B10),
    gradient = listOf(Color(0xFF020B10), Color(0xFF07302E), Color(0xFF0B1435)),
    primary = Color(0xFF5EEAD4),
    secondary = Color(0xFF22D3EE),
    tertiary = Color(0xFF818CF8),
    accent = Color(0xFF4ADE80),
    amber = Color(0xFFFCD34D)
)

/** ۱۰. غروب مریخ — نارنجی-قرمز خاک سرخ. */
val MarsDuskPalette = galaxyPalette(
    mode = AppThemeMode.MARS_DUSK,
    base = Color(0xFF0E0403),
    gradient = listOf(Color(0xFF0E0403), Color(0xFF3A130A), Color(0xFF120806)),
    primary = Color(0xFFFB7A4B),
    secondary = Color(0xFFF59E0B),
    tertiary = Color(0xFFB45309),
    accent = Color(0xFFFCA5A5),
    amber = Color(0xFFFDBA74),
    planet = Color(0xFFC2410C)
)

/** ۱۱. حلقه‌های زحل — طلایی با حلقه‌ی مایل دور سیاره. */
val SaturnRingsPalette = galaxyPalette(
    mode = AppThemeMode.SATURN_RINGS,
    base = Color(0xFF0B0A05),
    gradient = listOf(Color(0xFF0B0A05), Color(0xFF2A2310), Color(0xFF0D0B06)),
    primary = Color(0xFFFDE68A),
    secondary = Color(0xFFD6B36A),
    tertiary = Color(0xFFA8895A),
    accent = Color(0xFFFEF3C7),
    amber = Color(0xFFFBBF24),
    planet = Color(0xFFE3C07A),
    ring = true
)

/** ۱۲. درخشش زهره — زرد-طلایی غلیظ مثل جو ابری زهره. */
val VenusGlowPalette = galaxyPalette(
    mode = AppThemeMode.VENUS_GLOW,
    base = Color(0xFF0C0700),
    gradient = listOf(Color(0xFF0C0700), Color(0xFF3D2A05), Color(0xFF140A02)),
    primary = Color(0xFFFACC15),
    secondary = Color(0xFFFB923C),
    tertiary = Color(0xFFEAB308),
    accent = Color(0xFFFEF08A),
    amber = Color(0xFFFDE047),
    planet = Color(0xFFEAB308)
)

/** ۱۳. ژرفای نپتون — آبی عمیق با سیاره‌ی آبی‌تیره. */
val NeptuneDeepPalette = galaxyPalette(
    mode = AppThemeMode.NEPTUNE_DEEP,
    base = Color(0xFF01040E),
    gradient = listOf(Color(0xFF01040E), Color(0xFF0A1F4F), Color(0xFF04101F)),
    primary = Color(0xFF60A5FA),
    secondary = Color(0xFF3B82F6),
    tertiary = Color(0xFF6366F1),
    accent = Color(0xFF38BDF8),
    amber = Color(0xFFA5F3FC),
    planet = Color(0xFF1D4ED8)
)

/** سطوح مات پالت را به «شیشه» نیمه‌شفاف تبدیل می‌کند. */
private fun AppPalette.glass(): AppPalette {
    val w = Color.White
    return if (isLight) copy(
        surfaceSolid = surfaceCard,
        surfaceCard = w.copy(alpha = 0.55f),
        surfaceElevated = w.copy(alpha = 0.72f),
        surfaceInput = w.copy(alpha = 0.65f),
        surfaceBorder = w.copy(alpha = 0.90f),
        surfaceDivider = textPrimary.copy(alpha = 0.08f),
        navBarSurface = w.copy(alpha = 0.45f),
        navActivePill = mintPrimary.copy(alpha = 0.18f),
        navActiveIconTint = mintPrimary
    ) else copy(
        surfaceSolid = surfaceCard,
        surfaceCard = w.copy(alpha = 0.06f),
        surfaceElevated = w.copy(alpha = 0.11f),
        surfaceInput = Color.Black.copy(alpha = 0.28f),
        surfaceBorder = w.copy(alpha = 0.15f),
        surfaceDivider = w.copy(alpha = 0.09f),
        navBarSurface = w.copy(alpha = 0.09f),
        navActivePill = w.copy(alpha = 0.16f),
        navActiveIconTint = mintPrimary
    )
}

private val glassPalettes: Map<AppThemeMode, AppPalette> = listOf(
    DarkAppPalette, LightAppPalette, LightBluePinkPalette,
    MidnightNeonPalette, SunsetEmberPalette, OceanTealPalette,
    GalaxyNebulaPalette, GalaxyAndromedaPalette, GalaxyAuroraPalette,
    MarsDuskPalette, SaturnRingsPalette, VenusGlowPalette, NeptuneDeepPalette
).associate { it.mode to it.glass() }

// اگر تمی در نقشه نباشد، به تم تاریک برمی‌گردد و برنامه کرش نمی‌کند
fun paletteFor(mode: AppThemeMode): AppPalette = glassPalettes[mode] ?: glassPalettes.getValue(AppThemeMode.DARK)

// Snapshot-backed active palette so every screen using theme tokens updates instantaneously
var activeAppPalette: AppPalette by mutableStateOf(paletteFor(AppThemeMode.DARK))
    internal set

val ObsidianBg: Color get() = activeAppPalette.obsidianBg
val NavBarSurface: Color get() = activeAppPalette.navBarSurface
val SurfaceCard: Color get() = activeAppPalette.surfaceCard
val SurfaceSolid: Color get() = activeAppPalette.surfaceSolid
val SurfaceElevated: Color get() = activeAppPalette.surfaceElevated
val SurfaceInput: Color get() = activeAppPalette.surfaceInput
val SurfaceBorder: Color get() = activeAppPalette.surfaceBorder
val SurfaceDivider: Color get() = activeAppPalette.surfaceDivider

val MintPrimary: Color get() = activeAppPalette.mintPrimary
val MintPrimaryPressed: Color get() = activeAppPalette.mintPrimaryPressed
val OnMintPrimary: Color get() = activeAppPalette.onMintPrimary
val MintContainer: Color get() = activeAppPalette.mintContainer
val MintSubtle: Color get() = activeAppPalette.mintSubtle

val AmberStatus: Color get() = activeAppPalette.amberStatus
val AmberContainer: Color get() = activeAppPalette.amberContainer

val RedDanger: Color get() = activeAppPalette.redDanger
val RedContainer: Color get() = activeAppPalette.redContainer

val BlueMetric: Color get() = activeAppPalette.blueMetric
val BlueContainer: Color get() = activeAppPalette.blueContainer

val PurpleTag: Color get() = activeAppPalette.purpleTag
val PinkAccent: Color get() = activeAppPalette.pinkAccent

val TextPrimary: Color get() = activeAppPalette.textPrimary
val TextSecondary: Color get() = activeAppPalette.textSecondary
val TextMuted: Color get() = activeAppPalette.textMuted

val SwitchTrackOff: Color get() = activeAppPalette.switchTrackOff
val SwitchThumbOff: Color get() = activeAppPalette.switchThumbOff
val SwitchTrackOn: Color get() = activeAppPalette.switchTrackOn
val SwitchThumbOn: Color get() = activeAppPalette.switchThumbOn
val NavActivePill: Color get() = activeAppPalette.navActivePill
val NavActiveIconTint: Color get() = activeAppPalette.navActiveIconTint
val MetricTrackBg: Color get() = activeAppPalette.metricTrackBg
