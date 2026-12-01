package com.phoneclear.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.phoneclear.data.JunkCategory
import com.phoneclear.data.JunkItem
import com.phoneclear.data.JunkScanner
import com.phoneclear.data.ScanProgress
import com.phoneclear.data.formatSize
import com.phoneclear.ui.CenteredMessage
import com.phoneclear.ui.PermissionCard
import com.phoneclear.ui.ScreenScaffold
import com.phoneclear.ui.rememberStoragePermission
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Max files shown in an expanded category, so old phones don't lag. */
private const val MAX_VISIBLE_ITEMS = 300

@Composable
fun CleanerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val perm = rememberStoragePermission()

    var items by remember { mutableStateOf<List<JunkItem>?>(null) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var expanded by remember { mutableStateOf(setOf<JunkCategory>()) }
    var progress by remember { mutableStateOf<ScanProgress?>(null) }
    var scanJob by remember { mutableStateOf<Job?>(null) }
    var confirm by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun startScan() {
        scanJob?.cancel()
        items = null
        scanJob = scope.launch {
            progress = ScanProgress("", 0, 0)
            val found = withContext(Dispatchers.IO) {
                JunkScanner.scan(context, perm.granted) { progress = it }
            }
            items = found
            selected = found.filter { it.category.selectedByDefault }.map { it.path }.toSet()
            progress = null
        }
    }

    fun deleteSelected() = scope.launch {
        val all = items ?: return@launch
        val toDelete = all.filter { it.path in selected }
        progress = ScanProgress("Удаление…", 0, 0)
        val freed = withContext(Dispatchers.IO) { JunkScanner.delete(toDelete) }
        val legacy = withContext(Dispatchers.IO) { JunkScanner.clearSystemCachesLegacy(context) }
        progress = null
        items = all.filter { it.path !in selected }
        selected = emptySet()
        message = buildString {
            append("Освобождено: ${formatSize(freed + legacy)}")
            if (legacy > 0) append("\n(из них ${formatSize(legacy)} — системный кэш всех приложений)")
        }
    }

    val list = items
    val selectedItems = list?.filter { it.path in selected }.orEmpty()
    val selectedBytes = selectedItems.sumOf { it.size }

    ScreenScaffold(
        title = "Очистка мусора",
        onBack = onBack,
        bottomBar = {
            if (list != null && list.isNotEmpty() && progress == null) {
                Surface(shadowElevation = 8.dp) {
                    Button(
                        onClick = { confirm = true },
                        enabled = selectedItems.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp),
                    ) {
                        Text("Удалить выбранное · ${formatSize(selectedBytes)}")
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (!perm.granted) {
                Column(Modifier.padding(16.dp)) {
                    PermissionCard(
                        "Без доступа к файлам можно очистить только кэш самого PhoneClear. " +
                            "Разрешите доступ, чтобы найти миниатюры, временные файлы и старые APK.",
                        "Разрешить доступ",
                        perm.request,
                    )
                }
            }

            val p = progress
            when {
                p != null -> ScanProgressView(p)
                list == null -> Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "Найдём файлы, которые можно безопасно удалить. Перед удалением вы увидите полный список.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = { startScan() }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Text("Начать сканирование")
                    }
                }
                list.isEmpty() -> CenteredMessage("Мусор не найден — всё чисто! ✨")
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        Text(
                            "Найдено: ${formatSize(list.sumOf { it.size })}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        OutlinedButton(onClick = { startScan() }) { Text("Сканировать заново") }
                    }
                    val groups = list.groupBy { it.category }
                    JunkCategory.entries.filter { it in groups }.forEach { cat ->
                        val catItems = groups.getValue(cat)
                        val isOpen = cat in expanded
                        item(key = cat.name) {
                            CategoryHeader(
                                category = cat,
                                items = catItems,
                                selected = selected,
                                expanded = isOpen,
                                onToggleExpand = {
                                    expanded = if (isOpen) expanded - cat else expanded + cat
                                },
                                onToggleAll = { selectAll ->
                                    val paths = catItems.map { it.path }
                                    selected = if (selectAll) selected + paths else selected - paths.toSet()
                                },
                            )
                        }
                        if (isOpen) {
                            items(catItems.sortedByDescending { it.size }.take(MAX_VISIBLE_ITEMS), key = { it.path }) { item ->
                                ItemRow(item, item.path in selected) { checked ->
                                    selected = if (checked) selected + item.path else selected - item.path
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Удалить ${selectedItems.size} объектов?") },
            text = { Text("Будет освобождено ${formatSize(selectedBytes)}. Это действие нельзя отменить.") },
            confirmButton = {
                TextButton(onClick = { confirm = false; deleteSelected() }) { Text("Удалить") }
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

@Composable
fun ScanProgressView(p: ScanProgress) {
    Column(Modifier.fillMaxWidth().padding(24.dp)) {
        Text("Сканирование…", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        Text("Проверено объектов: ${p.filesScanned} · найдено ${formatSize(p.foundBytes)}")
        Text(
            p.currentPath,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CategoryHeader(
    category: JunkCategory,
    items: List<JunkItem>,
    selected: Set<String>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleAll: (Boolean) -> Unit,
) {
    val count = items.count { it.path in selected }
    val state = when (count) {
        0 -> ToggleableState.Off
        items.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
    Card(Modifier.fillMaxWidth().clickable(onClick = onToggleExpand)) {
        Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TriStateCheckbox(state = state, onClick = { onToggleAll(state != ToggleableState.On) })
            Column(Modifier.weight(1f)) {
                Text(category.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    category.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "${items.size} шт. · ${formatSize(items.sumOf { it.size })}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (expanded) "Свернуть" else "Показать файлы",
            )
        }
    }
}

@Composable
fun ItemRow(item: JunkItem, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChecked(!checked) }.padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onChecked)
        Column(Modifier.weight(1f)) {
            Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            Text(
                item.file.parent ?: "",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(formatSize(item.size), style = MaterialTheme.typography.labelMedium)
    }
}
