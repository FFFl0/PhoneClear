package com.phoneclear.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.phoneclear.data.JunkItem
import com.phoneclear.data.JunkScanner
import com.phoneclear.data.ScanProgress
import com.phoneclear.data.formatSize
import com.phoneclear.ui.CenteredMessage
import com.phoneclear.ui.PermissionCard
import com.phoneclear.ui.ScreenScaffold
import com.phoneclear.ui.rememberStoragePermission
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MB = 1024L * 1024
private val THRESHOLDS = listOf(10 * MB, 50 * MB, 100 * MB, 500 * MB)

@Composable
fun LargeFilesScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val perm = rememberStoragePermission()
    var minSize by remember { mutableLongStateOf(50 * MB) }
    var files by remember { mutableStateOf<List<JunkItem>?>(null) }
    var progress by remember { mutableStateOf<ScanProgress?>(null) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirm by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(minSize, perm.granted) {
        if (!perm.granted) return@LaunchedEffect
        files = null
        selected = emptySet()
        progress = ScanProgress("", 0, 0)
        files = withContext(Dispatchers.IO) { JunkScanner.findLargeFiles(minSize) { progress = it } }
        progress = null
    }

    val list = files
    val chosen = list?.filter { it.path in selected }.orEmpty()
    val chosenBytes = chosen.sumOf { it.size }

    ScreenScaffold(
        "Большие файлы",
        onBack,
        bottomBar = {
            if (chosen.isNotEmpty()) {
                Surface(shadowElevation = 8.dp) {
                    Button(
                        onClick = { confirm = true },
                        modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp),
                    ) { Text("Удалить ${chosen.size} файл(ов) · ${formatSize(chosenBytes)}") }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (!perm.granted) {
                Column(Modifier.padding(16.dp)) {
                    PermissionCard(
                        "Для поиска больших файлов нужен доступ к файлам телефона.",
                        "Разрешить доступ",
                        perm.request,
                    )
                }
                return@Column
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                THRESHOLDS.forEach { t ->
                    FilterChip(
                        selected = t == minSize,
                        onClick = { minSize = t },
                        label = { Text("от ${formatSize(t)}") },
                    )
                }
            }
            val p = progress
            when {
                p != null -> ScanProgressView(p)
                list.isNullOrEmpty() -> CenteredMessage("Файлов больше ${formatSize(minSize)} не найдено")
                else -> LazyColumn(contentPadding = PaddingValues(bottom = 16.dp, end = 16.dp)) {
                    item {
                        Text(
                            "Найдено ${list.size} файлов · ${formatSize(list.sumOf { it.size })}. " +
                                "Проверьте внимательно: это могут быть ваши фото, видео и документы.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
                        )
                    }
                    items(list, key = { it.path }) { item ->
                        ItemRow(item, item.path in selected) { checked ->
                            selected = if (checked) selected + item.path else selected - item.path
                        }
                    }
                }
            }
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Удалить ${chosen.size} файл(ов)?") },
            text = { Text("Будет освобождено ${formatSize(chosenBytes)}. Файлы будут удалены безвозвратно.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    scope.launch {
                        val freed = withContext(Dispatchers.IO) { JunkScanner.delete(chosen) }
                        files = list?.filter { it.path !in selected }
                        selected = emptySet()
                        message = "Освобождено: ${formatSize(freed)}"
                    }
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Отмена") } },
        )
    }
    message?.let {
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text("Готово!") },
            text = { Text(it) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } },
        )
    }
}
