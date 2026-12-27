package com.DLS.Host.ir.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.DLS.Host.ir.data.AppLanguage
import com.DLS.Host.ir.data.AppThemeMode
import com.DLS.Host.ir.data.IndexPriority
import com.DLS.Host.ir.data.ServerConfig
import com.DLS.Host.ir.ui.theme.LocalBottomBarPadding
import com.DLS.Host.ir.ui.theme.SurfaceSolid
import com.DLS.Host.ir.ui.theme.JetBrainsMonoFontFamily
import com.DLS.Host.ir.ui.theme.MintContainer
import com.DLS.Host.ir.ui.theme.MintPrimary
import com.DLS.Host.ir.ui.theme.OnMintPrimary
import com.DLS.Host.ir.ui.theme.RedDanger
import com.DLS.Host.ir.ui.theme.SurfaceBorder
import com.DLS.Host.ir.ui.theme.SurfaceCard
import com.DLS.Host.ir.ui.theme.SurfaceDivider
import com.DLS.Host.ir.ui.theme.SurfaceElevated
import com.DLS.Host.ir.ui.theme.TextPrimary
import com.DLS.Host.ir.ui.theme.TextSecondary
import com.DLS.Host.ir.ui.theme.localizedLabel
import com.DLS.Host.ir.ui.theme.tr

@Composable
fun SettingsScreen(
    state: ServerUiState,
    onUpdateConfig: ((ServerConfig) -> ServerConfig, Boolean) -> Unit,
    onResetStarterProject: () -> Unit,
    onReopenInitialSetup: () -> Unit,
    onClearLogs: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isFa = state.config.language == AppLanguage.FA
    var portInput by remember(state.config.port) { mutableStateOf(state.config.port.toString()) }
    var showResetConfirm by remember { mutableStateOf(false) }
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onUpdateConfig({ it.copy(runInBackground = true) }, false)
        if (!granted) {
            onShowToast(
                if (isFa) "برای نمایش اعلان پس‌زمینه، مجوز اعلان را فعال کنید"
                else "Enable notification permission for background status"
            )
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp + LocalBottomBarPadding.current),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(
                    tr("تنظیمات پیشرفته سرور", "Advanced Server Settings"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontSize = 19.sp
                )
                Text(
                    tr("زبان، تم ظاهری، پیکربندی HTTP، شبکه، PHP و دیتابیس", "Language, theme, HTTP, network, PHP & database"),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // هشدار ثابت درباره نسخه رسمی
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(RedDanger.copy(alpha = 0.12f))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(tr("⚠️ هشدار", "⚠️ Warning"), color = RedDanger, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    tr(
                        "نسخه رسمی را فقط و فقط از مایکت دانلود کنید. به برنامه‌های دیگری که غیررسمی هستند و ادعای رسمی بودن دارند توجه نکنید.",
                        "Download the official version only from Myket. Ignore other unofficial apps that claim to be official."
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(tr("نسخه ", "Version ") + com.DLS.Host.ir.BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodySmall)
            }
        }

        item { GitHubBackupCard(onShowToast) }

        // Language & Theme Appearance Card
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Palette, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                        Text(tr("زبان و ظاهر برنامه", "Language & Appearance"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    }

                    // Language Picker Row (Persian / Arabic / Urdu / English)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Language, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                            Text(tr("زبان:", "Language:"), style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val langItems = listOf(
                                Triple(AppLanguage.FA, "فارسی", "زبان برنامه روی فارسی (RTL) قرار گرفت"),
                                Triple(AppLanguage.AR, "العربية", "تم تغيير لغة التطبيق إلى العربية (RTL)"),
                                Triple(AppLanguage.UR, "اردو", "ایپ کی زبان اردو (RTL) پر سیٹ کر دی گئی ہے"),
                                Triple(AppLanguage.EN, "English", "App language switched to English (LTR)")
                            )
                            langItems.forEach { (lang, label, toast) ->
                                FilterChip(
                                    selected = state.config.language == lang,
                                    onClick = {
                                        onUpdateConfig({ it.copy(language = lang) }, false)
                                        onShowToast(toast)
                                    },
                                    label = { Text(label, fontWeight = FontWeight.Medium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MintContainer,
                                        selectedLabelColor = MintPrimary
                                    ),
                                    modifier = Modifier.testTag("lang_${lang.code}_chip")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = SurfaceDivider)

                    // Theme Swatch Selector (Dark / Light / Light Blue & Pink)
                    Text(tr("تم ظاهری", "App Theme"), style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.Medium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ThemeSwatchCard(
                            title = tr("تاریک", "Dark"),
                            selected = state.config.themeMode == AppThemeMode.DARK,
                            previewBrush = Brush.linearGradient(
                                colors = listOf(Color(0xFF090B0A), Color(0xFF141917))
                            ),
                            dotColor = Color(0xFF7AD6AC),
                            secondaryDot = Color(0xFF6DA8F7),
                            onClick = {
                                onUpdateConfig({ it.copy(themeMode = AppThemeMode.DARK) }, false)
                                onShowToast(if (isFa) "تم تاریک فعال شد" else "Dark theme enabled")
                            },
                            testTag = "theme_dark_card",
                            modifier = Modifier.width(118.dp)
                        )
                        ThemeSwatchCard(
                            title = tr("روشن", "Light"),
                            selected = state.config.themeMode == AppThemeMode.LIGHT,
                            previewBrush = Brush.linearGradient(
                                colors = listOf(Color(0xFFF2F6F4), Color(0xFFFFFFFF))
                            ),
                            dotColor = Color(0xFF0F8A5F),
                            secondaryDot = Color(0xFF2563EB),
                            onClick = {
                                onUpdateConfig({ it.copy(themeMode = AppThemeMode.LIGHT) }, false)
                                onShowToast(if (isFa) "تم روشن فعال شد" else "Light theme enabled")
                            },
                            testTag = "theme_light_card",
                            modifier = Modifier.width(118.dp)
                        )
                        ThemeSwatchCard(
                            title = tr("آبی و صورتی", "Blue & Pink"),
                            selected = state.config.themeMode == AppThemeMode.LIGHT_BLUE_PINK,
                            previewBrush = Brush.linearGradient(
                                colors = listOf(Color(0xFFCAE7FF), Color(0xFFF4E6FA), Color(0xFFFFCCE4)),
                                start = Offset.Zero,
                                end = Offset(180f, 140f)
                            ),
                            dotColor = Color(0xFF2E7CE6),
                            secondaryDot = Color(0xFFEC4899),
                            onClick = {
                                onUpdateConfig({ it.copy(themeMode = AppThemeMode.LIGHT_BLUE_PINK) }, false)
                                onShowToast(if (isFa) "تم ترکیبی روشن آبی و صورتی فعال شد" else "Light Blue & Pink theme enabled")
                            },
                            testTag = "theme_blue_pink_card",
                            modifier = Modifier.width(118.dp)
                        )
                        ThemeSwatchCard(
                            title = tr("نئون بنفش", "Midnight Neon"),
                            selected = state.config.themeMode == AppThemeMode.MIDNIGHT_NEON,
                            previewBrush = Brush.linearGradient(
                                colors = listOf(Color(0xFF0A0A12), Color(0xFF2A1C52), Color(0xFF123238)),
                                start = Offset.Zero,
                                end = Offset(180f, 140f)
                            ),
                            dotColor = Color(0xFFB388FF),
                            secondaryDot = Color(0xFF4DD8E6),
                            onClick = {
                                onUpdateConfig({ it.copy(themeMode = AppThemeMode.MIDNIGHT_NEON) }, false)
                                onShowToast(if (isFa) "تم نئون بنفش فعال شد" else "Midnight Neon theme enabled")
                            },
                            testTag = "theme_midnight_neon_card",
                            modifier = Modifier.width(118.dp)
                        )
                        ThemeSwatchCard(
                            title = tr("غروب کهربایی", "Sunset Ember"),
                            selected = state.config.themeMode == AppThemeMode.SUNSET_EMBER,
                            previewBrush = Brush.linearGradient(
                                colors = listOf(Color(0xFF140D0B), Color(0xFF4A2410), Color(0xFF3A1824)),
                                start = Offset.Zero,
                                end = Offset(180f, 140f)
                            ),
                            dotColor = Color(0xFFFF9D5C),
                            secondaryDot = Color(0xFFF2789F),
                            onClick = {
                                onUpdateConfig({ it.copy(themeMode = AppThemeMode.SUNSET_EMBER) }, false)
                                onShowToast(if (isFa) "تم غروب کهربایی فعال شد" else "Sunset Ember theme enabled")
                            },
                            testTag = "theme_sunset_ember_card",
                            modifier = Modifier.width(118.dp)
                        )
                        ThemeSwatchCard(
                            title = tr("اقیانوس فیروزه‌ای", "Ocean Teal"),
                            selected = state.config.themeMode == AppThemeMode.OCEAN_TEAL,
                            previewBrush = Brush.linearGradient(
                                colors = listOf(Color(0xFFEFFBFA), Color(0xFFCCF2EB))
                            ),
                            dotColor = Color(0xFF0D9488),
                            secondaryDot = Color(0xFF2487C9),
                            onClick = {
                                onUpdateConfig({ it.copy(themeMode = AppThemeMode.OCEAN_TEAL) }, false)
                                onShowToast(if (isFa) "تم اقیانوس فیروزه‌ای فعال شد" else "Ocean Teal theme enabled")
                            },
                            testTag = "theme_ocean_teal_card",
                            modifier = Modifier.width(118.dp)
                        )
                        ThemeSwatchCard(
                            title = tr("سحابی کهکشانی", "Galaxy Nebula"),
                            selected = state.config.themeMode == AppThemeMode.GALAXY_NEBULA,
                            previewBrush = Brush.linearGradient(
                                colors = listOf(Color(0xFF080414), Color(0xFF3B0764), Color(0xFF0C4A6E))
                            ),
                            dotColor = Color(0xFFE879F9),
                            secondaryDot = Color(0xFF38BDF8),
                            onClick = {
                                onUpdateConfig({ it.copy(themeMode = AppThemeMode.GALAXY_NEBULA) }, false)
                                onShowToast(if (isFa) "تم سحابی کهکشانی فعال شد" else "Galaxy Nebula theme enabled")
                            },
                            testTag = "theme_galaxy_nebula_card",
                            modifier = Modifier.width(118.dp)
                        )
                        ThemeSwatchCard(
                            title = tr("آندرومدا", "Andromeda"),
                            selected = state.config.themeMode == AppThemeMode.GALAXY_ANDROMEDA,
                            previewBrush = Brush.linearGradient(
                                colors = listOf(Color(0xFF030612), Color(0xFF1E3A8A), Color(0xFF3B1F6B))
                            ),
                            dotColor = Color(0xFF93C5FD),
                            secondaryDot = Color(0xFFA78BFA),
                            onClick = {
                                onUpdateConfig({ it.copy(themeMode = AppThemeMode.GALAXY_ANDROMEDA) }, false)
                                onShowToast(if (isFa) "تم آندرومدا فعال شد" else "Andromeda theme enabled")
                            },
                            testTag = "theme_galaxy_andromeda_card",
                            modifier = Modifier.width(118.dp)
                        )
                        ThemeSwatchCard(
                            title = tr("شفق کیهانی", "Cosmic Aurora"),
                            selected = state.config.themeMode == AppThemeMode.GALAXY_AURORA,
                            previewBrush = Brush.linearGradient(
                                colors = listOf(Color(0xFF020B10), Color(0xFF0F766E), Color(0xFF1E1B4B))
                            ),
                            dotColor = Color(0xFF5EEAD4),
                            secondaryDot = Color(0xFF22D3EE),
                            onClick = {
                                onUpdateConfig({ it.copy(themeMode = AppThemeMode.GALAXY_AURORA) }, false)
                                onShowToast(if (isFa) "تم شفق کیهانی فعال شد" else "Cosmic Aurora theme enabled")
                            },
                            testTag = "theme_galaxy_aurora_card",
                            modifier = Modifier.width(118.dp)
                        )
                        ThemeSwatchCard(
                            title = tr("غروب مریخ", "Mars Dusk"),
                            selected = state.config.themeMode == AppThemeMode.MARS_DUSK,
                            previewBrush = Brush.linearGradient(
                                colors = listOf(Color(0xFF0E0403), Color(0xFF3A130A), Color(0xFF3A130A))
                            ),
                            dotColor = Color(0xFFFB7A4B),
                            secondaryDot = Color(0xFFFDBA74),
                            onClick = {
                                onUpdateConfig({ it.copy(themeMode = AppThemeMode.MARS_DUSK) }, false)
                                onShowToast(if (isFa) "تم غروب مریخ فعال شد" else "Mars Dusk theme enabled")
                            },
                            testTag = "theme_mars_card",
                            modifier = Modifier.width(118.dp)
                        )
                        ThemeSwatchCard(
                            title = tr("حلقه‌های زحل", "Saturn Rings"),
                            selected = state.config.themeMode == AppThemeMode.SATURN_RINGS,
                            previewBrush = Brush.linearGradient(
                                colors = listOf(Color(0xFF0B0A05), Color(0xFF2A2310), Color(0xFF2A2310))
                            ),
                            dotColor = Color(0xFFFDE68A),
                            secondaryDot = Color(0xFFFEF3C7),
                            onClick = {
                                onUpdateConfig({ it.copy(themeMode = AppThemeMode.SATURN_RINGS) }, false)
                                onShowToast(if (isFa) "تم حلقه‌های زحل فعال شد" else "Saturn Rings theme enabled")
                            },
                            testTag = "theme_saturn_card",
                            modifier = Modifier.width(118.dp)
                        )
                        ThemeSwatchCard(
                            title = tr("درخشش زهره", "Venus Glow"),
                            selected = state.config.themeMode == AppThemeMode.VENUS_GLOW,
                            previewBrush = Brush.linearGradient(
                                colors = listOf(Color(0xFF0C0700), Color(0xFF3D2A05), Color(0xFF3D2A05))
                            ),
                            dotColor = Color(0xFFFACC15),
                            secondaryDot = Color(0xFFFB923C),
                            onClick = {
                                onUpdateConfig({ it.copy(themeMode = AppThemeMode.VENUS_GLOW) }, false)
                                onShowToast(if (isFa) "تم درخشش زهره فعال شد" else "Venus Glow theme enabled")
                            },
                            testTag = "theme_venus_card",
                            modifier = Modifier.width(118.dp)
                        )
                        ThemeSwatchCard(
                            title = tr("ژرفای نپتون", "Neptune Deep"),
                            selected = state.config.themeMode == AppThemeMode.NEPTUNE_DEEP,
                            previewBrush = Brush.linearGradient(
                                colors = listOf(Color(0xFF01040E), Color(0xFF0A1F4F), Color(0xFF0A1F4F))
                            ),
                            dotColor = Color(0xFF60A5FA),
                            secondaryDot = Color(0xFF38BDF8),
                            onClick = {
                                onUpdateConfig({ it.copy(themeMode = AppThemeMode.NEPTUNE_DEEP) }, false)
                                onShowToast(if (isFa) "تم ژرفای نپتون فعال شد" else "Neptune Deep theme enabled")
                            },
                            testTag = "theme_neptune_card",
                            modifier = Modifier.width(118.dp)
                        )
                    }
                }
            }
        }

        // Network & Port Card
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(tr("شبکه و پورت (HTTP)", "Network & Port (HTTP)"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = portInput,
                                onValueChange = { if (it.length <= 5 && it.all(Char::isDigit)) portInput = it },
                                label = { Text("Port") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("port_input_field")
                            )
                        }
                        Button(
                            onClick = {
                                val parsed = portInput.toIntOrNull()
                                if (parsed == null || parsed !in 1024..65535) {
                                    onShowToast(
                                        if (isFa) "پورت باید بین ۱۰۲۴ تا ۶۵۵۳۵ باشد"
                                        else "Port must be between 1024 and 65535"
                                    )
                                } else {
                                    onUpdateConfig({ it.copy(port = parsed) }, true)
                                    onShowToast(
                                        if (isFa) "پورت سرور روی $parsed ذخیره شد"
                                        else "Server port set to $parsed"
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                            modifier = Modifier.height(50.dp)
                        ) { Text(tr("اعمال", "Apply")) }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(8080, 8000, 3000, 8888, 5000).forEach { p ->
                            FilterChip(
                                selected = state.config.port == p,
                                onClick = {
                                    portInput = p.toString()
                                    onUpdateConfig({ it.copy(port = p) }, true)
                                },
                                label = { Text(":$p", fontFamily = JetBrainsMonoFontFamily) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MintContainer,
                                    selectedLabelColor = MintPrimary
                                )
                            )
                        }
                    }

                    HorizontalDivider(color = SurfaceDivider)

                    SettingToggleRow(
                        title = tr("دسترسی در شبکه محلی (LAN / 0.0.0.0)", "Allow LAN Access (0.0.0.0)"),
                        subtitle = tr("آدرس شبکه: http://${state.lanIp}:${state.config.port}", "LAN URL: http://${state.lanIp}:${state.config.port}"),
                        checked = state.config.bindLan,
                        onCheckedChange = { enabled -> onUpdateConfig({ it.copy(bindLan = enabled) }, true) }
                    )

                    SettingToggleRow(
                        title = tr("اجرای خودکار هنگام باز شدن برنامه", "Auto-start on App Launch"),
                        subtitle = tr("روشن شدن خودکار وب‌سرور در شروع اپ", "Automatically start HTTP server when opened"),
                        checked = state.config.autoStart,
                        onCheckedChange = { enabled -> onUpdateConfig({ it.copy(autoStart = enabled) }, false) }
                    )

                    SettingToggleRow(
                        title = tr("اجرا در پس‌زمینه (حتی با بستن برنامه)", "Run in Background (When Closed)"),
                        subtitle = tr("نگه‌داشتن سرور فعال از طریق سرویس پیش‌زمینه اندروید", "Keep server alive via Android foreground service"),
                        checked = state.config.runInBackground,
                        onCheckedChange = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onUpdateConfig({ it.copy(runInBackground = enable) }, false)
                            }
                        }
                    )
                }
            }
        }

        // Engine & Routing Card
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("موتور سرویس‌دهی و مسیریابی", "Engine & Routing"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)

                    SettingToggleRow(
                        title = "PHP",
                        subtitle = tr("اجرای تگ‌های <?php ... ?> و <?= ... ?> به‌صورت داخلی", "Execute <?php ... ?> and <?= ... ?> tags internally"),
                        checked = state.config.phpLiteEnabled,
                        onCheckedChange = { v -> onUpdateConfig({ it.copy(phpLiteEnabled = v) }, false) }
                    )
                    HorizontalDivider(color = SurfaceDivider)
                    SettingToggleRow(
                        title = tr("دیتابیس محلی SQLite", "Local SQLite Database"),
                        subtitle = tr("فعال‌سازی موتور پایگاه داده داخلی", "Enable built-in SQLite engine"),
                        checked = state.config.databaseEnabled,
                        onCheckedChange = { v -> onUpdateConfig({ it.copy(databaseEnabled = v) }, false) }
                    )
                    HorizontalDivider(color = SurfaceDivider)
                    SettingToggleRow(
                        title = tr("کنسول تحت وب phpMyAdmin", "Web phpMyAdmin Console"),
                        subtitle = tr("دسترسی در مسیر /phpmyadmin", "Accessible at /phpmyadmin"),
                        checked = state.config.phpMyAdminEnabled,
                        onCheckedChange = { v -> onUpdateConfig({ it.copy(phpMyAdminEnabled = v) }, false) }
                    )
                    HorizontalDivider(color = SurfaceDivider)
                    SettingToggleRow(
                        title = tr("فهرست‌برداری خودکار پوشه‌ها", "Directory Listing"),
                        subtitle = tr("نمایش لیست فایل‌ها هنگام نبود index", "List files when no index page exists"),
                        checked = state.config.directoryListing,
                        onCheckedChange = { v -> onUpdateConfig({ it.copy(directoryListing = v) }, false) }
                    )
                    HorizontalDivider(color = SurfaceDivider)
                    SettingToggleRow(
                        title = tr("حالت SPA Fallback", "SPA Fallback Mode"),
                        subtitle = tr("ارسال مسیرهای بدون فایل به index.html (React/Vue)", "Route unknown paths to index.html (React/Vue)"),
                        checked = state.config.spaFallback,
                        onCheckedChange = { v -> onUpdateConfig({ it.copy(spaFallback = v) }, false) }
                    )
                    HorizontalDivider(color = SurfaceDivider)
                    SettingToggleRow(
                        title = tr("فعال‌سازی هدرهای CORS", "Enable CORS Headers"),
                        subtitle = tr("مجوز دسترسی API برای درخواست‌های کراس-دامنه", "Allow cross-origin API requests"),
                        checked = state.config.corsEnabled,
                        onCheckedChange = { v -> onUpdateConfig({ it.copy(corsEnabled = v) }, false) }
                    )
                    HorizontalDivider(color = SurfaceDivider)
                    SettingToggleRow(
                        title = tr("Live Reload خودکار", "Auto Live Reload"),
                        subtitle = tr("رفرش خودکار صفحات HTML پس از ذخیره فایل", "Auto-refresh HTML pages when files change"),
                        checked = state.config.liveReloadEnabled,
                        onCheckedChange = { v -> onUpdateConfig({ it.copy(liveReloadEnabled = v) }, false) }
                    )
                    HorizontalDivider(color = SurfaceDivider)
                    SettingToggleRow(
                        title = tr("سی‌پنل وب داخلی (/cpanel)", "Built-in Web cPanel (/cpanel)"),
                        subtitle = tr("مدیریت کامل هاست از مرورگر لوکال یا لینک عمومی", "Control host from local browser or public tunnel"),
                        checked = state.config.cpanelEnabled,
                        onCheckedChange = { v -> onUpdateConfig({ it.copy(cpanelEnabled = v) }, false) }
                    )

                    HorizontalDivider(color = SurfaceDivider)
                    Text(tr("اولویت فایل پیش‌فرض", "Default Index Priority"), style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IndexPriority.entries.forEach { prio ->
                            FilterChip(
                                selected = state.config.indexPriority == prio,
                                onClick = { onUpdateConfig({ it.copy(indexPriority = prio) }, false) },
                                label = { Text(prio.localizedLabel(), fontSize = 11.5.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MintContainer,
                                    selectedLabelColor = MintPrimary
                                )
                            )
                        }
                    }
                }
            }
        }

        // WAMP / phpMyAdmin Login Credentials Card
        item {
            var userInput by remember(state.config.dbAdminUser) { mutableStateOf(state.config.dbAdminUser) }
            var passInput by remember(state.config.dbAdminPassword) { mutableStateOf(state.config.dbAdminPassword) }

            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        tr("ورود و رمز phpMyAdmin (پیش‌فرض WAMP)", "phpMyAdmin Login (WAMP Default)"),
                        style = MaterialTheme.typography.titleSmall,
                        color = MintPrimary
                    )

                    SettingToggleRow(
                        title = tr("نیاز به صفحه ورود (Login)", "Require Login Screen"),
                        subtitle = tr("نمایش فرم ورود مشابه WAMP هنگام باز کردن /phpmyadmin", "Show WAMP-style login form for /phpmyadmin"),
                        checked = state.config.dbAdminRequireLogin,
                        onCheckedChange = { v -> onUpdateConfig({ it.copy(dbAdminRequireLogin = v) }, false) }
                    )

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = userInput,
                            onValueChange = { userInput = it },
                            label = { Text("Username (default: root)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = passInput,
                            onValueChange = { passInput = it },
                            label = { Text("Password (leave empty for WAMP default)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val u = userInput.trim().ifBlank { "root" }
                                onUpdateConfig({ it.copy(dbAdminUser = u, dbAdminPassword = passInput) }, false)
                                onShowToast(
                                    if (isFa) "مشخصات ورود phpMyAdmin ذخیره شد"
                                    else "phpMyAdmin credentials saved"
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                            modifier = Modifier.height(48.dp)
                        ) { Text(tr("ذخیره رمز", "Save"), fontWeight = FontWeight.Bold) }

                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable {
                                    userInput = "root"
                                    passInput = ""
                                    onUpdateConfig({ it.copy(dbAdminUser = "root", dbAdminPassword = "") }, false)
                                    onShowToast(
                                        if (isFa) "به پیش‌فرض WAMP (root بدون رمز) بازنشانی شد"
                                        else "Reset to WAMP default (root / empty password)"
                                    )
                                },
                            shape = RoundedCornerShape(999.dp),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, SurfaceBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tr("پیش‌فرض WAMP", "WAMP Default"), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }

        // Maintenance Card
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("نگهداری", "Maintenance"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable { showResetConfirm = true },
                            shape = RoundedCornerShape(999.dp),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, SurfaceBorder)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(tr("بازنشانی پروژه نمونه", "Reset Demo Files"), style = MaterialTheme.typography.labelMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable(onClick = onClearLogs),
                            shape = RoundedCornerShape(999.dp),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, RedDanger.copy(alpha = 0.35f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(tr("پاک کردن لاگ‌ها", "Clear Logs"), style = MaterialTheme.typography.labelMedium, color = RedDanger, maxLines = 1)
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable(onClick = onReopenInitialSetup)
                            .testTag("reopen_initial_setup_button"),
                        shape = RoundedCornerShape(999.dp),
                        color = MintContainer,
                        border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.3f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                tr("اجرای مجدد صفحه نصب اولیه ماژول‌ها", "Re-open Initial Module Setup"),
                                style = MaterialTheme.typography.labelMedium,
                                color = MintPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(10.dp)) }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = SurfaceSolid,
            title = { Text(tr("بازنشانی فایل‌های نمونه؟", "Reset Starter Project?")) },
            text = {
                Text(
                    tr(
                        "فایل‌های پیش‌فرض index.html، style.css، app.js و info.php دوباره نوشته می‌شوند.",
                        "Default index.html, style.css, app.js and info.php files will be overwritten."
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetStarterProject()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary)
                ) { Text(tr("تایید", "Reset")) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text(tr("انصراف", "Cancel")) }
            }
        )
    }
}

@Composable
private fun ThemeSwatchCard(
    title: String,
    selected: Boolean,
    previewBrush: Brush,
    dotColor: Color,
    secondaryDot: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MintContainer else SurfaceElevated,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MintPrimary else SurfaceBorder)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(previewBrush)
                    .border(1.dp, Color.Black.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                    .padding(6.dp)
            ) {
                Row(
                    modifier = Modifier.align(Alignment.BottomStart),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(dotColor))
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(secondaryDot))
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = dotColor,
                        modifier = Modifier
                            .size(16.dp)
                            .align(Alignment.TopEnd)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MintPrimary else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnMintPrimary,
                checkedTrackColor = MintPrimary
            )
        )
    }
}
