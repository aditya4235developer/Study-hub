package com.focusshield.studyhub

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class AlarmRingingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        val label = intent.getStringExtra("label") ?: "Morning alarm"
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF00E5FF))) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(label, fontSize = 28.sp)
                    Text("Time to wake up", modifier = Modifier.padding(vertical = 20.dp))
                    Button(onClick = { control(AlarmForegroundService.ACTION_STOP) }) { Text("Dismiss") }
                    Button(
                        onClick = { control(AlarmForegroundService.ACTION_SNOOZE) },
                        modifier = Modifier.padding(top = 8.dp)
                    ) { Text("Snooze · 5 min") }
                }
            }
        }
    }

    private fun control(action: String) {
        startService(Intent(this, AlarmForegroundService::class.java).setAction(action))
        finish()
    }
}
