package com.phoneclear.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.phoneclear.data.Permissions
import com.phoneclear.data.openSafely
import android.content.Intent
import android.provider.Settings

class PermissionState(granted: Boolean, val request: () -> Unit) {
    var granted by mutableStateOf(granted)
}

/** Storage access state. Rechecked when the user returns from settings. */
@Composable
fun rememberStoragePermission(): PermissionState {
    val context = LocalContext.current
    lateinit var state: PermissionState
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        state.granted = Permissions.hasStorage(context)
    }
    state = remember {
        PermissionState(Permissions.hasStorage(context)) {
            val intent = Permissions.storageSettingsIntent(context)
            if (intent != null) {
                context.openSafely(intent, Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            } else {
                launcher.launch(Permissions.legacyStoragePermissions)
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { state.granted = Permissions.hasStorage(context) }
    return state
}

/** Access to usage stats (needed for the apps screen). */
@Composable
fun rememberUsagePermission(): PermissionState {
    val context = LocalContext.current
    val state = remember {
        PermissionState(Permissions.hasUsageAccess(context)) {
            context.openSafely(Permissions.usageAccessIntent())
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { state.granted = Permissions.hasUsageAccess(context) }
    return state
}
