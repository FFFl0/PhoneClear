package com.phoneclear.ui.screens

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.phoneclear.data.AppEntry
import com.phoneclear.data.AppsRepository
import com.phoneclear.data.daysWord
import com.phoneclear.data.formatSize
import com.phoneclear.data.openSafely
import com.phoneclear.ui.CenteredMessage
import com.phoneclear.ui.PermissionCard
import com.phoneclear.ui.ScreenScaffold
import com.phoneclear.ui.rememberUsagePermission
import com.phoneclear.ui.theme.Orange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val UNUSED_DAYS = 30

private enum class AppsFilter(val title: String) {
    UNUSED("Не использую 30+ дней"),
    BY_SIZE("Самые тяжёлые"),
    BY_CACHE("Больше всего кэша"),
    ALL("Все"),
}

@Composable
fun AppsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val usage = rememberUsagePermission()
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    var filter by remember { mutableStateOf(AppsFilter.UNUSED) }
    // Incremented on return from settings / uninstall: reload the list
    var reloadKey by remember { mutableIntStateOf(0) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { reloadKey++ }
    LaunchedEffect(reloadKey, usage.granted) {
        apps = withContext(Dispatchers.IO) { AppsRepository.loadApps(context, includeSystem = false) }
    }

    val sizesAvailable = usage.granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
    val filters = AppsFilter.entries.filter {
        when (it) {
            AppsFilter.UNUSED -> usage.granted
            AppsFilter.BY_CACHE -> sizesAvailable
            else -> true
        }
    }
    val active = if (filter in filters) filter else filters.first()

    ScreenScaffold("Приложения", onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (!usage.granted) {
                Box(Modifier.padding(16.dp)) {
                    PermissionCard(
                        "Чтобы узнать, какими приложениями вы давно не пользуетесь и сколько места они " +
                            "занимают, включите для PhoneClear «Доступ к истории использования».",
                        "Открыть настройки",
                        usage.request,
                    )
                }
            }

            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                filters.forEach { f ->
                    FilterChip(selected = f == active, onClick = { filter = f }, label = { Text(f.title) })
                }
            }

            val list = apps
            if (list == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                return@Column
            }

            val shown = when (active) {
                AppsFilter.UNUSED -> list.filter { it.idleDays() >= UNUSED_DAYS }.sortedByDescending { it.idleDays() }
                AppsFilter.BY_SIZE -> list.sortedByDescending { it.totalBytes }
                AppsFilter.BY_CACHE -> list.filter { it.cacheBytes > 0 }.sortedByDescending { it.cacheBytes }
                AppsFilter.ALL -> list.sortedBy { it.label.lowercase() }
            }

            if (shown.isEmpty()) {
                CenteredMessage(
                    if (active == AppsFilter.UNUSED) "Нет приложений, которые вы не открывали больше $UNUSED_DAYS дней 👍"
                    else "Список пуст"
                )
                return@Column
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    val hint = when (active) {
                        AppsFilter.UNUSED ->
                            "${shown.size} приложений не открывались больше месяца · ${formatSize(shown.sumOf { it.totalBytes })}. " +
                                "Удалите ненужные — это лучший способ ускорить телефон."
                        AppsFilter.BY_CACHE ->
                            "Android не позволяет приложениям чистить чужой кэш. Нажмите «Настройки» → " +
                                "«Хранилище» → «Очистить кэш». Это безопасно: данные и вход в аккаунт сохранятся."
                        else -> "Всего приложений: ${shown.size}"
                    }
                    Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(shown, key = { it.packageName }) { app ->
                    AppRow(
                        app = app,
                        showUsage = usage.granted,
                        showSizes = sizesAvailable,
                        onUninstall = { context.openSafely(AppsRepository.uninstallIntent(app.packageName), null) },
                        onDetails = { context.openSafely(AppsRepository.detailsIntent(app.packageName)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AppRow(
    app: AppEntry,
    showUsage: Boolean,
    showSizes: Boolean,
    onUninstall: () -> Unit,
    onDetails: () -> Unit,
) {
    val context = LocalContext.current
    var icon by remember(app.packageName) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(app.packageName) {
        icon = withContext(Dispatchers.IO) {
            try {
                context.packageManager.getApplicationIcon(app.packageName).toBitmap(96, 96).asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp)) {
                    icon?.let { Image(it, null, Modifier.fillMaxSize()) }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (showUsage) {
                        val days = app.idleDays()
                        val usageText = when {
                            app.lastUsed == 0L -> "Не открывалось с установки (${daysWord(days)})"
                            days == 0L -> "Использовалось сегодня"
                            else -> "Не использовалось ${daysWord(days)}"
                        }
                        Text(
                            usageText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (days >= UNUSED_DAYS) Orange else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val sizeText = if (showSizes) {
                        "Размер ${formatSize(app.totalBytes)} · кэш ${formatSize(app.cacheBytes)}"
                    } else {
                        "Размер APK ${formatSize(app.appBytes)}"
                    }
                    Text(sizeText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDetails) { Text("Настройки") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = onUninstall) { Text("Удалить") }
            }
        }
    }
}
