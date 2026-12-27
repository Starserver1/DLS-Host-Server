package com.DLS.Host.ir.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.DLS.Host.ir.remote.ApkDownloadState
import com.DLS.Host.ir.remote.ApkUpdateInstaller
import com.DLS.Host.ir.remote.RemoteControl
import com.DLS.Host.ir.ui.theme.LocalAppPalette
import com.DLS.Host.ir.ui.theme.RedDanger
import com.DLS.Host.ir.ui.theme.SurfaceElevated
import com.DLS.Host.ir.ui.theme.SurfaceSolid
import com.DLS.Host.ir.ui.theme.TextPrimary
import com.DLS.Host.ir.ui.theme.appBackdrop
import com.DLS.Host.ir.ui.theme.glassBorderBrush
import com.DLS.Host.ir.ui.theme.tr
import com.DLS.Host.ir.ui.theme.pressBounce
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/** صفحه قفل و آپدیت جای برنامه را می‌گیرد و قابل رد کردن نیست؛ زنگوله پیام‌های مدیر بالای همه صفحات است. */
@Composable
fun RemoteGate(content: @Composable () -> Unit) {
    val remote by RemoteControl.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val update = remote.update

    when {
        remote.locked -> {
            BackHandler {}
            FullScreenNotice(
                title = tr("برنامه قفل است", "App locked"),
                body = tr("دسترسی به برنامه توسط مدیر بسته شده است.", "Access has been disabled by the administrator.")
            ) {
                Button(onClick = { RemoteControl.refreshNow() }, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("بررسی دوباره", "Check again"))
                }
            }
        }

        update != null -> {
            // قابل رد کردن نیست: تا نسخه نصب‌شده جدید شود (یا مدیر آپدیت را از سرور بردارد) همین‌جا می‌ماند
            BackHandler {}
            val openFailed = tr("لینک دانلود باز نشد", "Could not open the download link")
            val scope = remember { kotlinx.coroutines.MainScope() }
            val downloadState by ApkUpdateInstaller.state.collectAsStateWithLifecycle()
            val directApk = remember(update.link) { ApkUpdateInstaller.isDirectApkLink(update.link) }

            FullScreenNotice(
                title = tr("نسخه جدید آماده است", "Update available"),
                body = update.notes.ifBlank { tr("برای ادامه، نسخه جدید را نصب کنید.", "Install the new version to continue.") }
            ) {
                if (directApk) {
                    when (val s = downloadState) {
                        is ApkDownloadState.Idle, is ApkDownloadState.Failed -> {
                            if (s is ApkDownloadState.Failed) Text(s.message, color = MaterialTheme.colorScheme.error)
                            Button(
                                onClick = { scope.launch { ApkUpdateInstaller.download(context, update.link) } },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(tr("دانلود و نصب", "Download & Install")) }
                        }
                        is ApkDownloadState.Downloading -> {
                            Text(tr("در حال دانلود... ${s.percent}%", "Downloading... ${s.percent}%"))
                        }
                        ApkDownloadState.ReadyToInstall -> {
                            Button(
                                onClick = { ApkUpdateInstaller.promptInstall(context) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(tr("نصب (تایید نهایی با خود اندروید است)", "Install (final confirmation is Android's own)")) }
                        }
                    }
                } else {
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.link)))
                            }.onFailure { Toast.makeText(context, openFailed, Toast.LENGTH_LONG).show() }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr("دانلود نسخه جدید", "Download")) }
                }
            }
        }

        else -> content()
    }
}

/** زنگوله پیام‌های مدیر؛ داخل هدر داشبورد قرار می‌گیرد تا روی چیزی نیفتد. */
@Composable
fun AdminMessagesBell(modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val remote by RemoteControl.state.collectAsStateWithLifecycle()
    val unreadCount = remote.unreadCount
    val palette = LocalAppPalette.current

    Box(modifier = modifier.size(44.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .pressBounce()
                .clip(CircleShape)
                .background(SurfaceElevated)
                .border(1.dp, glassBorderBrush(palette), CircleShape)
                .clickable { open = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Notifications,
                contentDescription = tr("پیام‌های مدیر", "Admin messages"),
                tint = TextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
        if (unreadCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(17.dp)
                    .clip(CircleShape)
                    .background(RedDanger),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (unreadCount > 9) "9+" else unreadCount.toString(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    lineHeight = 10.sp
                )
            }
        }
    }

    if (open) {
        val formatter = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()) }
        AlertDialog(
            containerColor = SurfaceSolid,
            onDismissRequest = { open = false; RemoteControl.markAllRead() },
            title = { Text(tr("پیام‌های مدیر", "Admin messages")) },
            text = {
                if (remote.history.isEmpty()) {
                    Text(tr("پیامی نیست.", "No messages yet."))
                } else {
                    Column(
                        modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        remote.history.forEach { item ->
                            Column {
                                Text(item.message.title, fontWeight = FontWeight.Bold)
                                Text(item.message.text)
                                Text(
                                    formatter.format(Date(item.receivedAt)),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false; RemoteControl.markAllRead() }) {
                    Text(tr("بستن", "Close"))
                }
            }
        )
    }
}

@Composable
private fun FullScreenNotice(title: String, body: String, actions: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize().appBackdrop(LocalAppPalette.current),
        color = Color.Transparent,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            Text(body, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            actions()
        }
    }
}
