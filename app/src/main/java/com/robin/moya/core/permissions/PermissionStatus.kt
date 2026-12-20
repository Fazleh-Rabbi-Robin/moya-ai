package com.robin.moya.core.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

data class PermissionStatus(
    val microphone: Boolean,
    val notificationAccess: Boolean,
)

fun readPermissionStatus(context: Context): PermissionStatus {
    val mic = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECORD_AUDIO,
    ) == PackageManager.PERMISSION_GRANTED
    val notif = NotificationManagerCompat
        .getEnabledListenerPackages(context)
        .contains(context.packageName)
    return PermissionStatus(microphone = mic, notificationAccess = notif)
}

/** Live permission status; refreshes every time the app comes back to the foreground. */
@Composable
fun rememberPermissionStatus(): State<PermissionStatus> {
    val activity = LocalContext.current as ComponentActivity
    val status = remember { mutableStateOf(readPermissionStatus(activity)) }
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                status.value = readPermissionStatus(activity)
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }
    return status
}
