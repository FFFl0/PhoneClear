package com.phoneclear.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.phoneclear.data.openSafely
import com.phoneclear.ui.ScreenScaffold

private class Tip(val title: String, val text: String, val button: String? = null, val intent: (() -> Intent)? = null)

private val tips = listOf(
    Tip(
        "1. Отключите или ускорьте анимации",
        "Самый заметный эффект на старом телефоне. Включите «Для разработчиков» (7 раз нажмите на " +
            "«Номер сборки» в разделе «О телефоне»), затем установите «Анимация окон», «Анимация переходов» " +
            "и «Длительность анимации» на 0.5x или «Без анимации».",
        "Открыть «Для разработчиков»",
    ) { Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) },
    Tip(
        "2. Удалите неиспользуемые приложения",
        "Каждое приложение может работать в фоне, занимать память и садить батарею. " +
            "В разделе «Приложения» PhoneClear покажет те, что вы давно не открывали.",
    ),
    Tip(
        "3. Отключите ненужные предустановленные приложения",
        "Системные приложения нельзя удалить, но многие можно «Отключить» в их настройках — " +
            "они перестанут запускаться и обновляться.",
        "Открыть список приложений",
    ) { Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS) },
    Tip(
        "4. Держите свободными хотя бы 10–15% памяти",
        "Когда память почти заполнена, телефон сильно тормозит. Используйте «Очистку мусора» и " +
            "«Большие файлы», перенесите фото и видео в облако или на компьютер.",
        "Открыть хранилище",
    ) { Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) },
    Tip(
        "5. Используйте Lite-версии приложений",
        "Facebook Lite, Messenger Lite, Google Go, Gmail Go, YouTube через браузер и т.п. — они " +
            "в разы легче и созданы для слабых телефонов.",
    ),
    Tip(
        "6. Уберите живые обои и лишние виджеты",
        "Живые обои и виджеты с погодой/новостями постоянно расходуют процессор и RAM. " +
            "Поставьте обычную картинку и уберите лишние виджеты с рабочего стола.",
    ),
    Tip(
        "7. Ограничьте автосинхронизацию",
        "Отключите синхронизацию аккаунтов и сервисов, которыми не пользуетесь.",
        "Открыть аккаунты",
    ) { Intent(Settings.ACTION_SYNC_SETTINGS) },
    Tip(
        "8. Включите режим энергосбережения",
        "Ограничивает фоновую работу приложений — телефон работает плавнее и дольше.",
        "Открыть энергосбережение",
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
        else Intent(Settings.ACTION_SETTINGS)
    },
    Tip(
        "9. Перезагружайте телефон раз в несколько дней",
        "Перезагрузка очищает память от «зависших» процессов и утечек — это просто, но помогает.",
    ),
    Tip(
        "10. Последнее средство — сброс настроек",
        "Если телефон всё равно очень медленный, сделайте резервную копию и выполните сброс до " +
            "заводских настроек. После этого устанавливайте только нужные приложения.",
    ),
)

@Composable
fun TipsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    ScreenScaffold("Советы по ускорению", onBack) { padding ->
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(tips) { tip ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tip.title, style = MaterialTheme.typography.titleMedium)
                        Text(tip.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (tip.button != null && tip.intent != null) {
                            OutlinedButton(onClick = { context.openSafely(tip.intent.invoke()) }) { Text(tip.button) }
                        }
                    }
                }
            }
        }
    }
}
