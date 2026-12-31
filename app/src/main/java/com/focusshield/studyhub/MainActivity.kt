package com.focusshield.studyhub

import android.content.Intent
import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FocusShieldApp() }
    }
}

private val accentOptions = listOf(
    "Cyan" to Color(0xFF00E5FF),
    "Indigo" to Color(0xFF7C83FF),
    "Mint" to Color(0xFF00E6A0),
    "Violet" to Color(0xFFBB86FC)
)

@Composable
private fun FocusShieldApp() {
    val context = LocalContext.current
    SideEffect { AppContextHolder.context = context.applicationContext }
    val prefs = remember { context.getSharedPreferences("focusshield", Context.MODE_PRIVATE) }
    var content by remember { mutableStateOf(ContentStore.load(context)) }
    var page by remember { mutableStateOf("Home") }
    var theme by remember { mutableStateOf(prefs.getString("theme", "AMOLED") ?: "AMOLED") }
    var accentName by remember { mutableStateOf(prefs.getString("accent", "Cyan") ?: "Cyan") }
    var accentHex by remember { mutableStateOf(prefs.getString("accent_hex", "") ?: "") }
    var rawUrl by remember { mutableStateOf(ContentStore.rawUrl(context)) }
    var loading by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var selectedClass by remember { mutableStateOf(0) }
    var selectedSubject by remember { mutableStateOf(0) }
    var selectedChapter by remember { mutableStateOf<JsonObject?>(null) }
    var sessionActive by remember { mutableStateOf(prefs.getBoolean("session_active", false)) }
    var challenge by remember { mutableStateOf<List<MathProblem>?>(null) }
    var challengeAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val scope = rememberCoroutineScope()
    val accent = remember(accentName, accentHex) {
        parseColor(accentHex) ?: accentOptions.firstOrNull { it.first == accentName }?.second ?: accentOptions.first().second
    }
    val background = if (theme == "AMOLED") Color.Black else Color(0xFF101116)

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent,
            secondary = Color(0xFF8187FF),
            background = background,
            surface = if (theme == "AMOLED") Color(0xFF101116) else Color(0xFF191A21),
            onPrimary = Color.Black,
            onBackground = Color(0xFFF2F2F7),
            onSurface = Color(0xFFF2F2F7)
        )
    ) {
        Scaffold(
            containerColor = background,
            topBar = {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("FOCUSSHIELD", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Text("Study Hub", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    if (loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    else TextButton(onClick = {
                        loading = true
                        scope.launch {
                            val result = runCatching {
                                withContext(Dispatchers.IO) { ContentStore.refresh(context, rawUrl) }
                            }
                            result.onSuccess {
                                content = it
                                notice = "Study content refreshed."
                            }.onFailure { notice = it.message ?: "Refresh failed." }
                            loading = false
                        }
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Text(" Refresh")
                    }
                }
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    listOf(
                        Triple("Home", Icons.Default.Home, "Home"),
                        Triple("Study", Icons.Default.LibraryBooks, "Library"),
                        Triple("Tools", Icons.Default.Calculate, "Tools"),
                        Triple("Focus", Icons.Default.Shield, "Focus"),
                        Triple("Settings", Icons.Default.Settings, "Settings")
                    ).forEach { (label, icon, destination) ->
                        NavigationBarItem(
                            selected = page == destination || (destination == "Tools" && page == "Music"),
                            onClick = { page = destination },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        ) { insets ->
            Column(
                Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)
            ) {
                if (notice.isNotBlank() && page != "Settings" && page != "Admin") {
                    Text(notice, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                }
                when (page) {
                    "Home" -> Dashboard(content, accent, sessionActive, onNavigate = { page = it })
                    "Library" -> LibraryScreen(
                        content, selectedClass, selectedSubject,
                        onClass = { selectedClass = it; selectedSubject = 0 },
                        onSubject = { selectedSubject = it },
                        onChapter = { selectedChapter = it; page = "Chapter" }
                    )
                    "Chapter" -> selectedChapter?.let { ChapterScreen(it, accent) } ?: run { page = "Library" }
                    "Tools" -> ToolsScreen(onCalculator = { page = "Calculator" }, onMusic = { page = "Music" })
                    "Music" -> MusicScreen(content)
                    "Calculator" -> CalculatorScreen()
                    "Focus" -> FocusScreen(
                        content = content,
                        active = sessionActive,
                        onStart = {
                            syncFocusConfig(content, prefs)
                            prefs.edit().putBoolean("session_active", true).apply()
                            sessionActive = true
                        },
                        onStop = {
                            val level = selectedMathLevel(content, selectedClass)
                            challenge = MathChallenge.generate(level)
                            challengeAction = {
                                prefs.edit().putBoolean("session_active", false).apply()
                                sessionActive = false
                            }
                        },
                        onSettingChange = { key, value ->
                            val level = selectedMathLevel(content, selectedClass)
                            challenge = MathChallenge.generate(level)
                            challengeAction = {
                                content.getAsJsonObject("app_config").getAsJsonObject("focus_shield")
                                    .addProperty(key, value)
                                ContentStore.save(context, content)
                                syncFocusConfig(content, prefs)
                            }
                        },
                        onAccessibility = {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    )
                    "Settings" -> SettingsScreen(
                        theme, accentName, accentHex, rawUrl, notice,
                        onTheme = {
                            theme = it
                            prefs.edit().putString("theme", it).apply()
                        },
                        onAccent = {
                            accentName = it
                            accentHex = ""
                            prefs.edit().putString("accent", it).remove("accent_hex").apply()
                        },
                        onAccentHex = { accentHex = it },
                        onSaveAccent = {
                            if (parseColor(accentHex) != null) {
                                prefs.edit().putString("accent_hex", accentHex).apply()
                                notice = "Accent color updated."
                            } else notice = "Enter a valid hex color such as #00E5FF."
                        },
                        onRawUrl = { rawUrl = it },
                        onSaveUrl = {
                            if (rawUrl.startsWith("https://")) {
                                ContentStore.saveRawUrl(context, rawUrl)
                                notice = "Raw URL saved."
                            } else notice = "Enter an HTTPS URL."
                        },
                        onAdmin = { page = "AdminLogin" }
                    )
                    "AdminLogin" -> AdminLoginScreen(
                        content = content,
                        onCancel = { page = "Settings" },
                        onSuccess = { page = "Admin" }
                    )
                    "Admin" -> AdminScreen(
                        content = content,
                        publishNotice = notice,
                        onContentChange = {
                            content = it
                            ContentStore.save(context, content)
                        },
                        onFocusConfigSave = { updated, mathLevel, adminClassIndex ->
                            challenge = MathChallenge.generate(selectedMathLevel(content, selectedClass))
                            challengeAction = {
                                content.getAsJsonObject("app_config").add("focus_shield", updated)
                                content.array("classes").getOrNull(adminClassIndex)?.asJsonObject
                                    ?.addProperty("math_lock_level", mathLevel)
                                ContentStore.save(context, content)
                                syncFocusConfig(content, prefs)
                            }
                        },
                        onPublish = { token, repo ->
                            loading = true
                            scope.launch {
                                val result = runCatching {
                                    withContext(Dispatchers.IO) { publishContent(content, token, repo) }
                                }
                                notice = result.fold({ "Published to GitHub." }, { it.message ?: "Publish failed." })
                                loading = false
                            }
                        },
                        onExit = { page = "Settings" }
                    )
                    else -> {
                        page = "Home"
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
        if (challenge != null) {
            MathChallengeDialog(
                problems = challenge!!,
                onCancel = { challenge = null; challengeAction = null },
                onSuccess = {
                    challenge = null
                    challengeAction?.invoke()
                    challengeAction = null
                }
            )
        }
    }
}

@Composable
private fun Dashboard(content: JsonObject, accent: Color, active: Boolean, onNavigate: (String) -> Unit) {
    val quotes = content.array("daily_quotes")
    val quote = if (quotes.size() == 0) "Small, focused steps build extraordinary results." else
        quotes.get((LocalDate.now().dayOfYear - 1) % quotes.size()).asString
    Text("Your focus, your future.", fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
    Text("One distraction-free session at a time.", color = Color.LightGray, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
    content.getAsJsonObject("app_config")?.get("announcement")?.asString?.takeIf { it.isNotBlank() }?.let {
        HubCard(accent) {
            Text("ANNOUNCEMENT", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(it, modifier = Modifier.padding(top = 8.dp))
        }
    }
    HubCard(accent) {
        Text("DAILY MOTIVATION", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("“$quote”", fontSize = 18.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp))
    }
    HubCard(accent) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Shield, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (active) "Focus session active" else "Ready to focus", fontWeight = FontWeight.Bold)
                Text(if (active) "Distraction blocking is on." else "Set up FocusShield before your next study block.", color = Color.LightGray)
            }
            TextButton(onClick = { onNavigate("Focus") }) { Text(if (active) "View" else "Start") }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        QuickCard("Study library", "Classes 6–12 + JEE", accent, Modifier.weight(1f)) { onNavigate("Library") }
        QuickCard("Study tools", "Calculator & music", accent, Modifier.weight(1f)) { onNavigate("Tools") }
    }
}

@Composable
private fun LibraryScreen(
    content: JsonObject,
    selectedClass: Int,
    selectedSubject: Int,
    onClass: (Int) -> Unit,
    onSubject: (Int) -> Unit,
    onChapter: (JsonObject) -> Unit
) {
    val classes = content.array("classes")
    Text("Study library", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 12.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        classes.forEachIndexed { index, item ->
            val name = item.asJsonObject.string("name")
            FilterChip(selected = selectedClass == index, onClick = { onClass(index) }, label = { Text(name) })
        }
    }
    val currentClass = classes.getOrNull(selectedClass)?.asJsonObject
    val subjects = currentClass?.array("subjects") ?: JsonArray()
    Text("Subjects", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        subjects.forEachIndexed { index, item ->
            FilterChip(
                selected = selectedSubject == index,
                onClick = { onSubject(index) },
                label = { Text(item.asJsonObject.string("name")) }
            )
        }
    }
    val subject = subjects.getOrNull(selectedSubject)?.asJsonObject
    Text("Chapters", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
    subject?.string("ncert_book_url")?.takeIf { it.isNotBlank() }?.let { url ->
        OutlinedButton(onClick = { openUrl(url) }, modifier = Modifier.fillMaxWidth()) { Text("Open subject NCERT book") }
    }
    (subject?.array("chapters") ?: JsonArray()).forEach { element ->
        val chapter = element.asJsonObject
        HubCard(MaterialTheme.colorScheme.primary) {
            Text(chapter.string("title"), fontWeight = FontWeight.SemiBold)
            TextButton(onClick = { onChapter(chapter) }) { Text("Open chapter resources") }
        }
    }
}

@Composable
private fun ChapterScreen(chapter: JsonObject, accent: Color) {
    Text(chapter.string("title"), fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 14.dp))
    val actions = listOf(
        "Video Lectures" to "video_url",
        "NCERT / PDF" to "pdf_url",
        "Mind Maps & Flowcharts" to "mindmap_url",
        "Formula Sheets" to "formula_url",
        "PYQs" to "pyq_url"
    )
    actions.forEach { (title, key) ->
        val url = chapter.string(key)
        if (url.isNotBlank()) {
            HubCard(accent) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Button(onClick = { openUrl(url) }) { Text("Open") }
                }
            }
        }
    }
}

@Composable
private fun ToolsScreen(onCalculator: () -> Unit, onMusic: () -> Unit) {
    Text("Study tools", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 10.dp))
    HubCard(MaterialTheme.colorScheme.primary) {
        Text("Scientific calculator", fontWeight = FontWeight.Bold)
        Text("Arithmetic, trigonometry, logarithms and more.", color = Color.LightGray)
        Button(onClick = onCalculator, modifier = Modifier.padding(top = 8.dp)) { Text("Open calculator") }
    }
    HubCard(MaterialTheme.colorScheme.primary) {
        Text("Study music hub", fontWeight = FontWeight.Bold)
        Text("Lo-Fi, gamma waves, rain, brown noise and motivation.", color = Color.LightGray)
        Button(onClick = onMusic, modifier = Modifier.padding(top = 8.dp)) { Text("Browse music") }
    }
}

@Composable
private fun MusicScreen(content: JsonObject) {
    Text("Study music", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 10.dp))
    content.array("study_music").forEach { item ->
        val music = item.asJsonObject
        HubCard(MaterialTheme.colorScheme.primary) {
            Text(music.string("title"), fontWeight = FontWeight.Bold)
            Text(music.string("category"), color = MaterialTheme.colorScheme.primary)
            OutlinedButton(onClick = { openUrl(music.string("url")) }, modifier = Modifier.padding(top = 8.dp)) {
                Icon(Icons.Default.MusicNote, contentDescription = null)
                Text("  Listen")
            }
        }
    }
}

@Composable
private fun CalculatorScreen() {
    var expression by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    Text("Scientific calculator", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 12.dp))
    OutlinedTextField(expression, { expression = it }, label = { Text("Expression (angles in degrees)") }, modifier = Modifier.fillMaxWidth())
    Text(result, color = MaterialTheme.colorScheme.primary, fontSize = 20.sp, modifier = Modifier.padding(vertical = 12.dp))
    val keys = listOf("7", "8", "9", "/", "sin(", "4", "5", "6", "*", "cos(", "1", "2", "3", "-", "tan(", "0", ".", "(", ")", "+", "sqrt(", "^", "log(", "⌫", "=")
    keys.chunked(5).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { key ->
                OutlinedButton(
                    onClick = {
                        when (key) {
                            "=" -> result = runCatching {
                                val value = CalculatorEngine(expression).evaluate()
                                if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
                            }.getOrElse { "Error: ${it.message}" }
                            "⌫" -> expression = expression.dropLast(1)
                            else -> expression += key
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(key) }
            }
            repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun FocusScreen(
    content: JsonObject,
    active: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onSettingChange: (String, Boolean) -> Unit,
    onAccessibility: () -> Unit
) {
    val focus = content.getAsJsonObject("app_config")?.getAsJsonObject("focus_shield")
    Text("FocusShield", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
    HubCard(MaterialTheme.colorScheme.primary) {
        Text(if (active) "Study session is active" else "Start a focused study session", fontWeight = FontWeight.Bold)
        Text(
            if (active) "Stopping early requires completing all 10 math problems." else "Distracting apps and short-form video are blocked during your session.",
            color = Color.LightGray, modifier = Modifier.padding(vertical = 8.dp)
        )
        Button(onClick = if (active) onStop else onStart, modifier = Modifier.fillMaxWidth()) {
            Text(if (active) "Stop session · Math unlock required" else "Start study session")
        }
    }
    OutlinedButton(onClick = onAccessibility, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.Shield, contentDescription = null)
        Text("  Open Accessibility settings")
    }
    Text(
        "Enable FocusShield in Accessibility settings so Android can detect blocked apps.",
        color = Color.Gray,
        fontSize = 12.sp,
        modifier = Modifier.padding(top = 6.dp)
    )
    Text("Session protections", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
    listOf(
        "block_yt_shorts" to "Block YouTube Shorts",
        "block_instagram_reels" to "Block Instagram Reels"
    ).forEach { (key, label) ->
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f))
            Switch(
                checked = focus?.get(key)?.asBoolean ?: (key != "allow_yt_search"),
                onCheckedChange = { onSettingChange(key, it) }
            )
        }
    }
}

@Composable
private fun SettingsScreen(
    theme: String,
    accentName: String,
    accentHex: String,
    rawUrl: String,
    notice: String,
    onTheme: (String) -> Unit,
    onAccent: (String) -> Unit,
    onAccentHex: (String) -> Unit,
    onSaveAccent: () -> Unit,
    onRawUrl: (String) -> Unit,
    onSaveUrl: () -> Unit,
    onAdmin: () -> Unit
) {
    Text("Settings", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 12.dp))
    Text("Display", fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
        listOf("AMOLED", "Dark").forEach { option ->
            FilterChip(selected = theme == option, onClick = { onTheme(option) }, label = { Text(option) })
        }
    }
    Text("Accent color", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        accentOptions.forEach { (name, color) ->
            FilterChip(selected = accentName == name, onClick = { onAccent(name) }, label = { Text(name, color = color) })
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(accentHex, onAccentHex, label = { Text("Custom hex") }, modifier = Modifier.weight(1f))
        TextButton(onClick = onSaveAccent) { Text("Apply") }
    }
    HorizontalDivider(Modifier.padding(vertical = 14.dp))
    Text("GitHub Raw content URL", fontWeight = FontWeight.Bold)
    OutlinedTextField(rawUrl, onRawUrl, label = { Text("HTTPS URL to study_content.json") }, modifier = Modifier.fillMaxWidth())
    Button(onClick = onSaveUrl, modifier = Modifier.padding(top = 6.dp)) { Text("Save URL") }
    if (notice.isNotBlank()) Text(notice, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
    HorizontalDivider(Modifier.padding(vertical = 14.dp))
    OutlinedButton(onClick = onAdmin, modifier = Modifier.fillMaxWidth()) { Text("Admin Login") }
    Text("Accessibility permissions can be managed from FocusShield.", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun AdminLoginScreen(
    content: JsonObject,
    onCancel: () -> Unit,
    onSuccess: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    Text("Admin login", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
    Text("Only the admin email configured in study content can enter.", color = Color.LightGray)
    OutlinedTextField(email, { email = it }, label = { Text("Admin email") }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
    Button(onClick = {
        val expected = content.getAsJsonObject("app_config")?.string("admin_email").orEmpty()
        if (email.trim().equals(expected, ignoreCase = true) && expected.isNotBlank()) onSuccess()
        else error = "That email does not match the configured admin email."
    }, modifier = Modifier.fillMaxWidth()) { Text("Continue") }
    if (error.isNotBlank()) Text(error, color = Color(0xFFFF6B6B), modifier = Modifier.padding(top = 8.dp))
    TextButton(onClick = onCancel) { Text("Cancel") }
}

@Composable
private fun AdminScreen(
    content: JsonObject,
    publishNotice: String,
    onContentChange: (JsonObject) -> Unit,
    onFocusConfigSave: (JsonObject, String, Int) -> Unit,
    onPublish: (String, String) -> Unit,
    onExit: () -> Unit
) {
    var announcement by remember(content) {
        mutableStateOf(content.getAsJsonObject("app_config")?.string("announcement").orEmpty())
    }
    var quotes by remember(content) {
        mutableStateOf(content.array("daily_quotes").joinToString("\n") { it.asString })
    }
    var musicLines by remember(content) {
        mutableStateOf(content.array("study_music").joinToString("\n") {
            val obj = it.asJsonObject
            "${obj.string("title")}|${obj.string("category")}|${obj.string("url")}"
        })
    }
    var token by remember { mutableStateOf("") }
    var repo by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var classIndex by remember { mutableStateOf(0) }
    var subjectIndex by remember { mutableStateOf(0) }
    var chapterIndex by remember { mutableStateOf(-1) }
    val classes = content.array("classes")
    val klass = classes.getOrNull(classIndex)?.asJsonObject
    val subjects = klass?.array("subjects") ?: JsonArray()
    val subject = subjects.getOrNull(subjectIndex)?.asJsonObject
    val chapters = subject?.array("chapters") ?: JsonArray()
    var mathLevel by remember(classIndex, klass) {
        mutableStateOf(klass?.string("math_lock_level") ?: "basic_arithmetic")
    }
    val focusConfig = content.getAsJsonObject("app_config")?.getAsJsonObject("focus_shield")
    var blockShorts by remember(content) { mutableStateOf(focusConfig?.get("block_yt_shorts")?.asBoolean ?: true) }
    var blockReels by remember(content) { mutableStateOf(focusConfig?.get("block_instagram_reels")?.asBoolean ?: true) }
    var blockedApps by remember(content) {
        mutableStateOf(focusConfig?.array("default_blocked_apps")?.joinToString("\n") { it.asString }.orEmpty())
    }

    Text("Admin dashboard", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
    TextButton(onClick = onExit) { Text("Sign out") }
    OutlinedTextField(announcement, { announcement = it }, label = { Text("Announcement") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(quotes, { quotes = it }, label = { Text("Daily quotes · one per line") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    OutlinedTextField(musicLines, { musicLines = it }, label = { Text("Music · title|category|url per line") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    Button(onClick = {
        content.getAsJsonObject("app_config").addProperty("announcement", announcement)
        content.add("daily_quotes", JsonArray().also { array -> quotes.lines().filter(String::isNotBlank).forEach(array::add) })
        val music = JsonArray()
        musicLines.lines().map { it.split('|', limit = 3) }.filter { it.size == 3 && it[0].isNotBlank() }.forEach {
            music.add(JsonObject().also { item ->
                item.addProperty("title", it[0].trim())
                item.addProperty("category", it[1].trim())
                item.addProperty("url", it[2].trim())
            })
        }
        content.add("study_music", music)
        onContentChange(content)
        message = "Dashboard content saved locally."
    }, modifier = Modifier.padding(top = 8.dp)) { Text("Save dashboard content") }

    HorizontalDivider(Modifier.padding(vertical = 16.dp))
    Text("FocusShield configuration", fontWeight = FontWeight.Bold, fontSize = 18.sp)
    AdminToggle("Block YouTube Shorts", blockShorts) { blockShorts = it }
    AdminToggle("Block Instagram Reels", blockReels) { blockReels = it }
    OutlinedTextField(
        blockedApps,
        { blockedApps = it },
        label = { Text("Blocked app package names · one per line") },
        modifier = Modifier.fillMaxWidth()
    )
    Button(onClick = {
        val updated = focusConfig?.deepCopy()?.asJsonObject ?: JsonObject()
        updated.addProperty("block_yt_shorts", blockShorts)
        updated.addProperty("block_instagram_reels", blockReels)
        updated.add("default_blocked_apps", JsonArray().also { array ->
            blockedApps.lines().map(String::trim).filter(String::isNotEmpty).forEach(array::add)
        })
        onFocusConfigSave(updated, mathLevel, classIndex)
        message = "Complete the math unlock to apply FocusShield settings."
    }, modifier = Modifier.padding(top = 6.dp)) { Text("Save FocusShield settings · Math unlock") }
    Text("Math unlock level for ${klass?.string("name") ?: "selected class"}", fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("basic_arithmetic", "pre_algebra", "algebra_equations", "higher_math", "jee_math").forEach { level ->
            FilterChip(selected = mathLevel == level, onClick = { mathLevel = level }, label = { Text(level.replace('_', ' ')) })
        }
    }

    HorizontalDivider(Modifier.padding(vertical = 16.dp))
    Text("Chapter manager", fontWeight = FontWeight.Bold, fontSize = 18.sp)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        classes.forEachIndexed { index, item ->
            FilterChip(selected = classIndex == index, onClick = { classIndex = index; subjectIndex = 0; chapterIndex = -1 }, label = { Text(item.asJsonObject.string("name")) })
        }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        subjects.forEachIndexed { index, item ->
            FilterChip(selected = subjectIndex == index, onClick = { subjectIndex = index; chapterIndex = -1 }, label = { Text(item.asJsonObject.string("name")) })
        }
    }
    chapters.forEachIndexed { index, item ->
        TextButton(onClick = { chapterIndex = index }) { Text(item.asJsonObject.string("title")) }
    }
    TextButton(onClick = {
        val newChapter = JsonObject().also {
            it.addProperty("title", "New chapter")
            listOf("video_url", "pdf_url", "mindmap_url", "formula_url", "pyq_url").forEach { key -> it.addProperty(key, "") }
        }
        chapters.add(newChapter)
        chapterIndex = chapters.size() - 1
    }) { Text("+ Add chapter") }
    if (chapterIndex in 0 until chapters.size()) {
        ChapterEditor(
            chapter = chapters[chapterIndex].asJsonObject,
            onSave = { updated ->
                chapters.set(chapterIndex, updated)
                onContentChange(content)
                message = "Chapter saved locally."
            },
            onDelete = {
                chapters.remove(chapterIndex)
                chapterIndex = -1
                onContentChange(content)
                message = "Chapter deleted."
            }
        )
    }

    HorizontalDivider(Modifier.padding(vertical = 16.dp))
    Text("Publish to GitHub", fontWeight = FontWeight.Bold, fontSize = 18.sp)
    OutlinedTextField(token, { token = it }, label = { Text("Personal access token") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
    OutlinedTextField(repo, { repo = it }, label = { Text("Repository · owner/name") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    Button(onClick = {
        if (token.isBlank() || !repo.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+"))) {
            message = "Enter a token and repository in owner/name format."
        } else {
            onPublish(token, repo)
            token = ""
        }
    }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Publish to Students") }
    if (publishNotice.isNotBlank()) Text(publishNotice, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 8.dp))
    if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 8.dp))
}

@Composable
private fun AdminToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ChapterEditor(chapter: JsonObject, onSave: (JsonObject) -> Unit, onDelete: () -> Unit) {
    var title by remember(chapter) { mutableStateOf(chapter.string("title")) }
    val fields = listOf(
        "video_url" to "Video URL",
        "pdf_url" to "NCERT / PDF URL",
        "mindmap_url" to "Mind map URL",
        "formula_url" to "Formula sheet URL",
        "pyq_url" to "PYQ URL"
    )
    val values = remember(chapter) { mutableStateListOf(*fields.map { chapter.string(it.first) }.toTypedArray()) }
    OutlinedTextField(title, { title = it }, label = { Text("Chapter title") }, modifier = Modifier.fillMaxWidth())
    fields.forEachIndexed { index, field ->
        OutlinedTextField(values[index], { values[index] = it }, label = { Text(field.second) }, modifier = Modifier.fillMaxWidth().padding(top = 5.dp))
    }
    Row {
        Button(onClick = {
            val updated = JsonObject()
            updated.addProperty("title", title)
            fields.forEachIndexed { index, field -> updated.addProperty(field.first, values[index]) }
            onSave(updated)
        }) { Text("Save chapter") }
        TextButton(onClick = onDelete) { Text("Delete") }
    }
}

@Composable
private fun MathChallengeDialog(
    problems: List<MathProblem>,
    onCancel: () -> Unit,
    onSuccess: () -> Unit
) {
    val answers = remember(problems) { mutableStateListOf(*List(problems.size) { "" }.toTypedArray()) }
    var error by remember(problems) { mutableStateOf("") }
    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(Color(0xFF050509)).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Strict unlock", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("Solve all 10 problems", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Every answer must be correct before this change can be unlocked.", color = Color.LightGray)
            problems.forEachIndexed { index, problem ->
                Text("${index + 1}. ${problem.prompt}", fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
                OutlinedTextField(
                    value = answers[index],
                    onValueChange = { answers[index] = it },
                    label = { Text("Answer") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (error.isNotBlank()) Text(error, color = Color(0xFFFF6B6B))
            Button(onClick = {
                if (problems.indices.all { MathChallenge.isCorrect(answers[it], problems[it].answer) }) onSuccess()
                else error = "Some answers are missing or incorrect. Try again."
            }, modifier = Modifier.fillMaxWidth()) { Text("Verify all answers") }
            TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Cancel and keep the current state")
            }
        }
    }
}

@Composable
private fun HubCard(accent: Color, content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.15f))
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun QuickCard(title: String, subtitle: String, accent: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.padding(vertical = 6.dp),
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = accent)
            Text(subtitle, color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

private fun openUrl(url: String) {
    val context = AppContextHolder.context ?: return
    val uri = Uri.parse(url)
    if (uri.scheme != "https" && uri.scheme != "http") {
        Toast.makeText(context, "This resource link is invalid.", Toast.LENGTH_LONG).show()
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No browser or app can open this resource.", Toast.LENGTH_LONG).show()
    }
}

private object AppContextHolder {
    var context: android.content.Context? = null
}

private fun parseColor(value: String): Color? =
    runCatching { Color(android.graphics.Color.parseColor(value.trim())) }.getOrNull()

private fun JsonObject.string(key: String): String =
    get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty()

private fun JsonObject.array(key: String): JsonArray =
    get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: JsonArray()

private fun JsonArray.getOrNull(index: Int) = if (index in 0 until size()) get(index) else null

private fun syncFocusConfig(content: JsonObject, prefs: android.content.SharedPreferences) {
    val config = content.getAsJsonObject("app_config")?.getAsJsonObject("focus_shield") ?: return
    val blocked = config.array("default_blocked_apps").mapNotNull { runCatching { it.asString }.getOrNull() }.toSet()
    prefs.edit()
        .putBoolean("block_yt_shorts", config.get("block_yt_shorts")?.asBoolean ?: true)
        .putBoolean("allow_yt_search", config.get("allow_yt_search")?.asBoolean ?: true)
        .putBoolean("block_instagram_reels", config.get("block_instagram_reels")?.asBoolean ?: true)
        .putStringSet("blocked_apps", blocked)
        .apply()
}

private fun selectedMathLevel(content: JsonObject, selectedClass: Int): String =
    content.array("classes").getOrNull(selectedClass)?.asJsonObject?.string("math_lock_level") ?: "basic_arithmetic"

private suspend fun publishContent(content: JsonObject, token: String, repository: String) {
    require(token.isNotBlank()) { "GitHub token is required." }
    val client = OkHttpClient()
    val gson = Gson()
    val base = "https://api.github.com/repos/$repository/contents/study_content.json"
    fun request(url: String) = Request.Builder()
        .url(url)
        .header("Accept", "application/vnd.github+json")
        .header("Authorization", "Bearer $token")
        .header("X-GitHub-Api-Version", "2022-11-28")
    val sha = client.newCall(request(base).get().build()).execute().use { response ->
        when {
            response.code == 404 -> null
            !response.isSuccessful -> error("Could not read the latest GitHub file (HTTP ${response.code}).")
            else -> gson.fromJson(response.body?.string(), JsonObject::class.java)
                ?.string("sha")?.takeIf { it.isNotBlank() }
                ?: error("GitHub did not return the current file SHA.")
        }
    }
    val encoded = Base64.getEncoder().encodeToString(gson.toJson(content).toByteArray(Charsets.UTF_8))
    val payload = JsonObject().apply {
        addProperty("message", "Update study content")
        addProperty("content", encoded)
        if (sha != null) addProperty("sha", sha)
    }
    val body = gson.toJson(payload).toRequestBody("application/json; charset=utf-8".toMediaType())
    client.newCall(request(base).put(body).build()).execute().use { response ->
        if (!response.isSuccessful) {
            val details = response.body?.string()?.take(300).orEmpty()
            error("GitHub publish failed (HTTP ${response.code})${if (details.isNotBlank()) ": $details" else "."}")
        }
    }
}
