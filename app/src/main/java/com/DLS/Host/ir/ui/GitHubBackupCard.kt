package com.DLS.Host.ir.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.DLS.Host.ir.data.GitHubBackup
import com.DLS.Host.ir.ui.theme.tr
import kotlinx.coroutines.launch

@Composable
fun GitHubBackupCard(onShowToast: (String) -> Unit) {
    val context = LocalContext.current.applicationContext
    // scope برنامه، تا با اسکرول یا خروج از صفحه کار نیمه‌تمام نماند
    val scope = remember { kotlinx.coroutines.MainScope() }
    var repo by remember { mutableStateOf(GitHubBackup.repo(context)) }
    var token by remember { mutableStateOf(GitHubBackup.token(context)) }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }

    fun run(restore: Boolean) {
        busy = true
        scope.launch {
            val result = if (restore) GitHubBackup.restore(context, repo.trim(), token.trim())
            else GitHubBackup.backup(context, repo.trim(), token.trim())
            busy = false
            onShowToast(result.getOrElse { it.message ?: "خطا" })
        }
    }

    SectionCard(cornerRadius = 18.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("پشتیبان‌گیری در گیت‌هاب", "GitHub backup"))
            OutlinedTextField(repo, { repo = it }, label = { Text("user/private-repo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(token, { token = it }, label = { Text("Fine-grained token") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val ready = !busy && repo.isNotBlank() && token.isNotBlank()
                Button(onClick = { run(false) }, enabled = ready) { Text(tr("پشتیبان بگیر", "Back up")) }
                OutlinedButton(onClick = { confirm = true }, enabled = ready) { Text(tr("برگردان", "Restore")) }
            }
            if (busy) Text(tr("در حال انجام…", "Working…"))
        }
    }

    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        text = { Text(tr("فایل‌های هم‌نام سایت با نسخه پشتیبان جایگزین می‌شوند (دیتابیس تغییر نمی‌کند). ادامه؟", "Site files with the same name will be overwritten (database is not changed). Continue?")) },
        confirmButton = { TextButton(onClick = { confirm = false; run(true) }) { Text(tr("بله", "Yes")) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(tr("خیر", "No")) } }
    )
}
