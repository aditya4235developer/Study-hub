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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.fillMaxWidth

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
        val mathWakeUp = intent.getBooleanExtra("math_wake_up", false)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF00E5FF),
                background = Color.Black,
                surface = Color(0xFF0E1420),
                onBackground = Color.White,
                onSurface = Color.White
            )) {
                val problems = remember { if (mathWakeUp) MathChallenge.generate("basic_arithmetic", 3) else emptyList() }
                var index by remember { mutableIntStateOf(0) }
                var answer by remember { mutableStateOf("") }
                var error by remember { mutableStateOf("") }
                val unlocked = !mathWakeUp || index >= problems.size
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(label, fontSize = 28.sp)
                    Text("Time to wake up", modifier = Modifier.padding(vertical = 20.dp))
                    if (mathWakeUp && !unlocked) {
                        Text("Wake-up challenge · Problem ${index + 1} / 3", fontWeight = FontWeight.Bold)
                        Text(problems[index].prompt, color = Color(0xFF00E5FF), modifier = Modifier.padding(vertical = 12.dp))
                        OutlinedTextField(
                            value = answer,
                            onValueChange = { answer = it; error = "" },
                            label = { Text("Answer") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (error.isNotBlank()) Text(error, color = Color(0xFFFF6B6B))
                        Button(onClick = {
                            if (MathChallenge.isCorrect(answer, problems[index].answer)) {
                                index++
                                answer = ""
                            } else error = "Incorrect answer. Try again."
                        }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Text("Check answer") }
                    }
                    Button(
                        enabled = unlocked,
                        onClick = { control(AlarmForegroundService.ACTION_STOP) }
                    ) { Text("Dismiss") }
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
