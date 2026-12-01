package com.phoneclear.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.phoneclear.data.BoostResult
import com.phoneclear.data.DeviceInfo
import com.phoneclear.data.MemoryBooster
import com.phoneclear.data.formatSize
import com.phoneclear.data.openSafely
import com.phoneclear.ui.ScreenScaffold
import com.phoneclear.ui.UsageBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BoostScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ram by remember { mutableStateOf(DeviceInfo.ram(context)) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<BoostResult?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            ram = DeviceInfo.ram(context)
            delay(2000)
        }
    }

    ScreenScaffold("Ускорение", onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(Modifier.fillMaxWidth()) {
                UsageBar("Оперативная память", ram, Modifier.padding(16.dp))
            }

            Button(
                onClick = {
                    scope.launch {
                        busy = true
                        result = withContext(Dispatchers.Default) { MemoryBooster.boost(context) }
                        ram = DeviceInfo.ram(context)
                        busy = false
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text(if (busy) "Освобождаю память…" else "Освободить оперативную память") }

            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())

            result?.let { r ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "Освобождено ${formatSize(r.freedBytes)}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text("Остановлены фоновые процессы ${r.appsStopped} приложений")
                    }
                }
            }

            Text("Как это работает", style = MaterialTheme.typography.titleMedium)
            Text(
                "PhoneClear останавливает фоновые процессы установленных вами приложений. " +
                    "Открытое приложение, лаунчер и клавиатура не затрагиваются.\n\n" +
                    "Некоторые приложения (мессенджеры, соцсети) система запустит снова. " +
                    "Если какое-то приложение постоянно «висит» в фоне, лучше остановить его " +
                    "принудительно или удалить — в разделе «Приложения».",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = { context.openSafely(Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Открыть список приложений системы") }
        }
    }
}
