package com.example.contentwatchtimetracker

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(refreshTick: Int) {
    val context = LocalContext.current
    val usageOn = remember(refreshTick) { UsageRepository.hasUsagePermission(context) }
    val swipeOn = remember(refreshTick) { isSwipeServiceEnabled(context) }
    var showConfirm by remember { mutableStateOf(false) }
    var cleared by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Permissions", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))

                Text("Usage Access: ${if (usageOn) "On" else "Off"}")
                Text(
                    "Lets the app read how long each app was open. Needed for all reports.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(4.dp))
                OutlinedButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }) { Text("Open Usage Access settings") }

                Spacer(Modifier.height(12.dp))

                Text("Swipe counting: ${if (swipeOn) "On" else "Off"}")
                Text(
                    "Uses Android's Accessibility service to notice scrolls in Instagram and " +
                            "YouTube so Reels and Shorts can be counted. Optional.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(4.dp))
                OutlinedButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) { Text("Open Accessibility settings") }
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Privacy", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text("What is collected", style = MaterialTheme.typography.labelLarge)
                Text(
                    "How long each app is used, and the time of each swipe in Instagram " +
                            "and YouTube Reels/Shorts.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                Text("What is not collected", style = MaterialTheme.typography.labelLarge)
                Text(
                    "Video content, text on screen, messages, passwords or account details. " +
                            "The swipe service only watches scroll events in two apps.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                Text("Where it is stored", style = MaterialTheme.typography.labelLarge)
                Text(
                    "Only on this phone. The app has no internet permission, no accounts " +
                            "and no server.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Your data", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Deletes all swipe records saved by this app. App usage time comes " +
                            "from Android itself and is not affected.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = { showConfirm = true }) { Text("Clear stored swipe data") }
                if (cleared) {
                    Spacer(Modifier.height(8.dp))
                    Text("Swipe data cleared.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Clear swipe data?") },
            text = { Text("This permanently deletes all saved swipe counts and cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    SwipeStore.get(context).clear()
                    cleared = true
                    showConfirm = false
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text("Cancel") }
            }
        )
    }
}