package com.phoneclear.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.phoneclear.Screen
import com.phoneclear.data.DeviceInfo
import com.phoneclear.data.JunkCategory
import com.phoneclear.data.JunkScanner
import com.phoneclear.data.MemoryBooster
import com.phoneclear.data.formatSize
import com.phoneclear.ui.ScreenScaffold
import com.phoneclear.ui.UsageBar
import com.phoneclear.ui.rememberStoragePermission
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(onOpen: (Screen) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storagePerm = rememberStoragePermission()

    var storage by remember { mutableStateOf(DeviceInfo.storage()) }
    var ram by remember { mutableStateOf(DeviceInfo.ram(context)) }
    var busyText by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        storage = DeviceInfo.storage()
        ram = DeviceInfo.ram(context)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh() }
    // Update RAM figures every few seconds while the screen is open
    LaunchedEffect(Unit) {
        while (true) {
            delay(3000)
            if (busyText == null) refresh()
        }
    }

    fun quickOptimize() = scope.launch {
        busyText = "Освобождаю оперативную память…"
        val boost = withContext(Dispatchers.Default) { MemoryBooster.boost(context) }

        busyText = "Ищу мусор…"
        val safeCategories = setOf(
            JunkCategory.APP_CACHE, JunkCategory.THUMBNAILS, JunkCategory.TEMP, JunkCategory.EMPTY_DIRS
        )
        val freedDisk = withContext(Dispatchers.IO) {
            val junk = JunkScanner.scan(context, storagePerm.granted) { }
                .filter { it.category in safeCategories }
            busyText = "Удаляю мусор…"
            JunkScanner.delete(junk) + JunkScanner.clearSystemCachesLegacy(context)
        }
        refresh()
        busyText = null
        result = buildString {
            append("Освобождено места: ${formatSize(freedDisk)}\n")
            append("Освобождено RAM: ${formatSize(boost.freedBytes)}\n")
            append("Остановлено фоновых приложений: ${boost.appsStopped}")
            if (!storagePerm.granted) {
                append("\n\nДайте доступ к файлам, чтобы находить больше мусора.")
            }
        }
    }

    ScreenScaffold(title = "PhoneClear", onBack = null) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    UsageBar("Память телефона", storage)
                    UsageBar("Оперативная память (RAM)", ram)
                }
            }

            Button(
                onClick = { quickOptimize() },
                enabled = busyText == null,
                modifier = Modifier.fillMaxWidth().height(64.dp),
            ) {
                if (busyText != null) {
                    CircularProgressIndicator(
                        Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(busyText!!)
                } else {
                    Text("⚡ Оптимизировать в 1 касание", style = MaterialTheme.typography.titleMedium)
                }
            }

            if (DeviceInfo.isLowRamDevice(context) || ram.total < 2L * 1024 * 1024 * 1024) {
                Text(
                    "Ваш телефон с небольшим объёмом RAM. Больше всего помогут: удаление неиспользуемых " +
                        "приложений и отключение анимаций (раздел «Советы»).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text("Инструменты", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            ToolRow(Icons.Filled.Delete, "Очистка мусора", "Кэш, миниатюры, временные файлы, APK") { onOpen(Screen.CLEANER) }
            ToolRow(Icons.Filled.Refresh, "Ускорение", "Освободить оперативную память") { onOpen(Screen.BOOST) }
            ToolRow(Icons.AutoMirrored.Filled.List, "Приложения", "Неиспользуемые и самые тяжёлые приложения") { onOpen(Screen.APPS) }
            ToolRow(Icons.Filled.Search, "Большие файлы", "Найти файлы, которые занимают много места") { onOpen(Screen.LARGE_FILES) }
            ToolRow(Icons.Filled.Build, "Советы по ускорению", "Настройки, которые реально помогают") { onOpen(Screen.TIPS) }
            ToolRow(Icons.Filled.Info, "Важно знать", "Что приложение может и чего не может") { result = ABOUT_TEXT }
        }
    }

    result?.let { text ->
        AlertDialog(
            onDismissRequest = { result = null },
            confirmButton = { TextButton(onClick = { result = null }) { Text("OK") } },
            title = { Text(if (text == ABOUT_TEXT) "Важно знать" else "Готово!") },
            text = { Text(text) },
        )
    }
}

@Composable
private fun ToolRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private const val ABOUT_TEXT =
    "PhoneClear не показывает выдуманные цифры — только то, что реально освобождено.\n\n" +
        "• Начиная с Android 8 система не позволяет обычным приложениям очищать кэш ДРУГИХ приложений. " +
        "Для этого в разделе «Приложения» есть сортировка по кэшу и кнопка, открывающая настройки " +
        "приложения, где кэш очищается одним нажатием.\n\n" +
        "• Android сам управляет оперативной памятью. «Ускорение» останавливает фоновые процессы, " +
        "но часть приложений система запустит снова. Самый надёжный способ освободить RAM — удалить " +
        "или отключить ненужные приложения.\n\n" +
        "• Файлы удаляются только после вашего подтверждения (кроме безопасной быстрой оптимизации: " +
        "кэш, миниатюры, временные файлы и пустые папки)."
