package com.DLS.Host.ir.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.DLS.Host.ir.data.CronJob
import com.DLS.Host.ir.data.CronTargetType
import com.DLS.Host.ir.ui.theme.SurfaceSolid
import com.DLS.Host.ir.ui.theme.SurfaceBorder
import com.DLS.Host.ir.ui.theme.RedDanger
import com.DLS.Host.ir.ui.theme.LocalAppPalette
import com.DLS.Host.ir.ui.theme.OnMintPrimary
import com.DLS.Host.ir.ui.theme.MintPrimary
import com.DLS.Host.ir.ui.theme.JetBrainsMonoFontFamily
import com.DLS.Host.ir.ui.theme.SurfaceCard
import com.DLS.Host.ir.ui.theme.SurfaceElevated
import com.DLS.Host.ir.ui.theme.TextMuted
import com.DLS.Host.ir.ui.theme.TextPrimary
import com.DLS.Host.ir.ui.theme.TextSecondary
import com.DLS.Host.ir.ui.theme.AmberStatus
import com.DLS.Host.ir.ui.theme.appBackdrop
import com.DLS.Host.ir.ui.theme.isPersian
import com.DLS.Host.ir.ui.theme.tr
import java.util.UUID

@Composable
fun CronJobsScreen(
    state: ServerUiState,
    onAddCronJob: (CronJob) -> Unit,
    onToggleCronJob: (String, Boolean) -> Unit,
    onRunCronNow: (String) -> Unit,
    onDeleteCronJob: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalAppPalette.current
    var showAddDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .appBackdrop(palette)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("cron_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = tr("بازگشت", "Back"),
                        tint = TextPrimary
                    )
                }
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MintPrimary)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        tr("زمان‌بند کارها (Cron Jobs)", "Local Cron Jobs"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        tr("اجرای دوره‌ای اسکریپت‌ها و بکاپ دیتابیس", "Periodic script runner & DB backups"),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SurfaceBorder, RoundedCornerShape(16.dp))
                    ) {
                        Text(
                            text = tr(
                                "کارهای زمان‌بندی‌شده تا زمانی که برنامه باز است یا سرویس پس‌زمینه سرور فعال است اجرا می‌شوند (در صورت بستن برنامه و غیرفعال بودن پس‌زمینه، متوقف می‌شوند).",
                                "Scheduled jobs run while the app is open or the background server service is active (paused by Android if both are stopped)."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            lineHeight = 20.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                if (state.cronJobs.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(SurfaceCard)
                                .border(1.dp, SurfaceBorder, RoundedCornerShape(20.dp))
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                tr("هنوز کاری زمان‌بندی نشده", "No cron jobs scheduled"),
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                tr("برای تعریف اجرای خودکار دکمه + را بزنید", "Tap + to add an automated job"),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                items(state.cronJobs, key = { it.id }) { job ->
                    val statusColor = when (job.lastStatus) {
                        "OK" -> MintPrimary
                        "ERROR" -> RedDanger
                        else -> AmberStatus
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(SurfaceCard)
                            .border(1.dp, SurfaceBorder, RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = job.name,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                val typeLabel = if (isPersian()) job.targetType.labelFa else job.targetType.labelEn
                                Text(
                                    text = "$typeLabel • ${formatInterval(job.intervalSeconds)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = job.enabled,
                                onCheckedChange = { onToggleCronJob(job.id, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = OnMintPrimary,
                                    checkedTrackColor = MintPrimary
                                )
                            )
                        }

                        if (job.targetType != CronTargetType.DB_BACKUP && job.targetPath.isNotBlank()) {
                            Text(
                                text = "/public_html/${job.targetPath.trimStart('/')}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = MintPrimary
                            )
                        }

                        if (job.lastRunAt.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SurfaceElevated,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "${job.lastStatus} • ${job.lastRunAt}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor
                                    )
                                    if (job.lastOutput.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = job.lastOutput,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp,
                                            color = TextSecondary,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { onRunCronNow(job.id) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("run_cron_${job.id}")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(tr("اجرای الان", "Run Now"), color = MintPrimary)
                            }
                            IconButton(
                                onClick = { onDeleteCronJob(job.id) },
                                modifier = Modifier.testTag("delete_cron_${job.id}")
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = tr("حذف", "Delete"), tint = RedDanger)
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = MintPrimary,
            contentColor = OnMintPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_cron_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = tr("افزودن کار زمان‌بندی‌شده", "Add Cron Job"))
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var targetType by remember { mutableStateOf(CronTargetType.PHP) }
        var targetPath by remember { mutableStateOf("info.php") }
        var intervalSec by remember { mutableLongStateOf(60L) }
        val intervals = listOf(15L, 30L, 60L, 300L, 3600L)

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = SurfaceSolid,
            title = { Text(tr("افزودن کار زمان‌بندی‌شده", "New Cron Job"), color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(tr("نام کار (مثال: بکاپ شبانه)", "Job Name")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(tr("نوع اجرا:", "Target Type:"), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(CronTargetType.entries) { type ->
                            val sel = targetType == type
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) MintPrimary else SurfaceElevated,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, if (sel) MintPrimary else SurfaceBorder, RoundedCornerShape(10.dp))
                                    .clickable {
                                        targetType = type
                                        targetPath = when (type) {
                                            CronTargetType.PHP -> "info.php"
                                            CronTargetType.PYTHON -> "python_demo.py"
                                            CronTargetType.NODE -> "app.js"
                                            CronTargetType.DB_BACKUP -> ""
                                        }
                                    }
                            ) {
                                Text(
                                    text = if (isPersian()) type.labelFa else type.labelEn,
                                    color = if (sel) OnMintPrimary else TextPrimary,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    if (targetType != CronTargetType.DB_BACKUP) {
                        OutlinedTextField(
                            value = targetPath,
                            onValueChange = { targetPath = it },
                            label = { Text(tr("مسیر فایل در public_html", "Relative path in public_html")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Text(tr("فاصله زمانی:", "Interval:"), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(intervals) { sec ->
                            val sel = intervalSec == sec
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) MintPrimary else SurfaceElevated,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, if (sel) MintPrimary else SurfaceBorder, RoundedCornerShape(10.dp))
                                    .clickable { intervalSec = sec }
                            ) {
                                Text(
                                    text = formatInterval(sec),
                                    color = if (sel) OnMintPrimary else TextPrimary,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalName = name.trim().ifBlank {
                            if (targetType == CronTargetType.DB_BACKUP) "DB Backup" else targetPath.ifBlank { "Cron Job" }
                        }
                        onAddCronJob(
                            CronJob(
                                id = UUID.randomUUID().toString(),
                                name = finalName,
                                targetType = targetType,
                                targetPath = targetPath.trim(),
                                intervalSeconds = intervalSec,
                                enabled = true
                            )
                        )
                        showAddDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary)
                ) {
                    Text(tr("ذخیره", "Save"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(tr("انصراف", "Cancel"), color = TextSecondary)
                }
            }
        )
    }
}

private fun formatInterval(sec: Long): String = when {
    sec < 60 -> "${sec}s"
    sec < 3600 -> "${sec / 60}m"
    else -> "${sec / 3600}h"
}
