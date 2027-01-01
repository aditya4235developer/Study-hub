package com.focusshield.studyhub

import android.content.Intent
import android.content.ActivityNotFoundException
import android.content.Context
import android.app.Activity
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.app.TimePickerDialog
import android.app.NotificationManager
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 501)
        }
        setContent { FocusShieldApp() }
    }
}

private val accentOptions = listOf(
    "Cyan" to Color(0xFF00E5FF),
    "Indigo" to Color(0xFF7C83FF),
    "Mint" to Color(0xFF00E6A0),
    "Violet" to Color(0xFFBB86FC)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FocusShieldApp() {
    val context = LocalContext.current
    SideEffect { AppContextHolder.context = context.applicationContext }
    val prefs = remember { context.getSharedPreferences("focusshield", Context.MODE_PRIVATE) }
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "home"
    var content by remember { mutableStateOf(ContentStore.load(context)) }
    var theme by remember { mutableStateOf(prefs.getString("theme", "AMOLED") ?: "AMOLED") }
    var accentName by remember { mutableStateOf(prefs.getString("accent", "Cyan") ?: "Cyan") }
    var accentHex by remember { mutableStateOf(prefs.getString("accent_hex", "") ?: "") }
    var rawUrl by remember { mutableStateOf(ContentStore.rawUrl(context)) }
    var loading by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var showSplash by remember { mutableStateOf(true) }
    var splashAlphaTarget by remember { mutableStateOf(0f) }
    var selectedClass by remember { mutableStateOf(0) }
    var selectedSubject by remember { mutableStateOf(0) }
    var selectedChapter by remember { mutableStateOf<JsonObject?>(null) }
    var selectedPdfPath by remember { mutableStateOf<String?>(null) }
    var sessionActive by remember { mutableStateOf(StudyPersistence.sessionActive(context)) }
    var strictMode by remember { mutableStateOf(StudyPersistence.strictMode(context)) }
    var dndGranted by remember { mutableStateOf(StudyPersistence.notificationPolicyGranted(context)) }
    var showMathUnlockDialog by remember { mutableStateOf(false) }
    var mathProblems by remember { mutableStateOf(emptyList<MathProblem>()) }
    var mathProblemIndex by remember { mutableStateOf(0) }
    var mathAnswer by remember { mutableStateOf("") }
    var mathError by remember { mutableStateOf("") }
    var unlockAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        splashAlphaTarget = 1f
        delay(800)
        splashAlphaTarget = 0f
        delay(400)
        showSplash = false
    }
    LaunchedEffect("session-state") {
        while (true) {
            sessionActive = StudyPersistence.sessionActive(context)
            strictMode = StudyPersistence.strictMode(context)
            dndGranted = StudyPersistence.notificationPolicyGranted(context)
            delay(2_000)
        }
    }
    val accent = remember(accentName, accentHex) {
        parseColor(accentHex) ?: accentOptions.firstOrNull { it.first == accentName }?.second ?: accentOptions.first().second
    }
    val background = if (theme == "AMOLED") Color.Black else Color(0xFF101116)

    fun endSession() {
        val startedAt = prefs.getLong("session_started_at", 0L)
        if (startedAt > 0L) StudyPersistence.addCompletedStudy(context, (System.currentTimeMillis() - startedAt) / 1000)
        StudyPersistence.setManualSession(context, false)
        prefs.edit().remove("session_started_at").apply()
        sessionActive = StudyPersistence.sessionActive(context)
        if (!prefs.getBoolean("routine_active", false)) StudyPersistence.setDoNotDisturb(context, false)
    }

    fun requestMathUnlock(action: () -> Unit) {
        mathProblems = MathChallenge.generate(selectedMathLevel(content, selectedClass), 10)
        mathProblemIndex = 0
        mathAnswer = ""
        mathError = ""
        unlockAction = action
        showMathUnlockDialog = true
    }

    fun startSession() {
        if (!StudyPersistence.notificationPolicyGranted(context)) {
            StudyPersistence.requestNotificationPolicy(context)
            notice = "Allow FocusShield DND access, then start the session again."
            return
        }
        syncFocusConfig(content, prefs)
        StudyPersistence.setManualSession(context, true)
        prefs.edit().putLong("session_started_at", System.currentTimeMillis()).apply()
        StudyPersistence.setDoNotDisturb(context, true)
        sessionActive = true
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent,
            secondary = Color(0xFFFFB300),
            background = background,
            surface = Color(0xFF0E1420),
            onPrimary = Color.White,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        BackHandler(enabled = route != "home") {
            if (!nav.popBackStack()) nav.navigate("home")
        }
        Scaffold(
            containerColor = background,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("FOCUSSHIELD", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text(routeTitle(route), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    },
                    navigationIcon = {
                        if (route != "home") {
                            TextButton(onClick = { if (!nav.popBackStack()) nav.navigate("home") }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                    },
                    actions = {
                        if (loading) CircularProgressIndicator(Modifier.padding(horizontal = 14.dp).size(22.dp), strokeWidth = 2.dp)
                        else TextButton(onClick = {
                            loading = true
                            scope.launch {
                                val result = runCatching {
                                    withContext(Dispatchers.IO) { ContentStore.refresh(context, rawUrl) }
                                }
                                result.onSuccess { content = it; notice = "Study content refreshed." }
                                    .onFailure { notice = it.message ?: "Refresh failed." }
                                loading = false
                            }
                        }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh content")
                            Text(" Refresh")
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    listOf(
                        Triple("Home", Icons.Default.Home, "home"),
                        Triple("Library", Icons.Default.LibraryBooks, "subjects"),
                        Triple("Focus", Icons.Default.Shield, "focus"),
                        Triple("Insights", Icons.Default.Calculate, "analytics")
                    ).forEach { (label, icon, destination) ->
                        NavigationBarItem(
                            selected = route == destination ||
                                (destination == "subjects" && route in setOf("chapters", "chapter")) ||
                                (destination == "analytics" && route == "analytics"),
                            onClick = { nav.navigateRoot(destination) },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        ) { insets ->
            Box(Modifier.fillMaxSize().padding(insets)) {
                NavHost(navController = nav, startDestination = "home", modifier = Modifier.fillMaxSize()) {
                    composable("home") {
                        ScrollablePage(notice) { Dashboard(content, accent, sessionActive) { nav.navigate(it) } }
                    }
                    composable("subjects") {
                        ScrollablePage(notice) {
                            LibraryScreen(content, selectedClass, onClass = { selectedClass = it; selectedSubject = 0 }) {
                                selectedSubject = it
                                nav.navigate("chapters")
                            }
                        }
                    }
                    composable("chapters") {
                        ScrollablePage(notice) {
                            ChapterListScreen(content, selectedClass, selectedSubject, accent) {
                                selectedChapter = it
                                nav.navigate("chapter")
                            }
                        }
                    }
                    composable("chapter") {
                        ScrollablePage(notice) {
                            selectedChapter?.let { chapter ->
                                ChapterScreen(chapter, accent) { path ->
                                    selectedPdfPath = path
                                    nav.navigate("pdf-viewer")
                                }
                            } ?: TextButton(onClick = { nav.popBackStack() }) {
                                Text("Chapter unavailable · go back")
                            }
                        }
                    }
                    composable("pdf-viewer") {
                        selectedPdfPath?.let { PdfViewerScreen(it) }
                            ?: Text("PDF unavailable. Go back and download it again.")
                    }
                    composable("tools") { ScrollablePage(notice) { ToolsScreen({ nav.navigate("calculator") }, { nav.navigate("music") }) } }
                    composable("calculator") { ScrollablePage(notice) { CalculatorScreen() } }
                    composable("music") { ScrollablePage(notice) { MusicScreen(content) } }
                    composable("vault") { ScrollablePage(notice) { VaultScreen() } }
                    composable("focus") {
                        ScrollablePage(notice) { FocusScreen(
                            content = content,
                            active = sessionActive,
                            strictMode = strictMode,
                            dndGranted = dndGranted,
                            onStart = ::startSession,
                            onStop = {
                                val stop = { endSession() }
                                if (StudyPersistence.strictMode(context)) requestMathUnlock(stop) else stop()
                            },
                            onStrictModeChange = { enabled ->
                                if (enabled) {
                                    StudyPersistence.setStrictMode(context, true)
                                    strictMode = true
                                } else {
                                    requestMathUnlock {
                                        StudyPersistence.setStrictMode(context, false)
                                        strictMode = false
                                        endSession()
                                        context.getSharedPreferences("focusshield", Context.MODE_PRIVATE)
                                            .edit().putBoolean("routine_active", false).putStringSet("active_routine_ids", emptySet()).apply()
                                        StudyPersistence.setDoNotDisturb(context, false)
                                    }
                                }
                            },
                            onDndPermission = { StudyPersistence.requestNotificationPolicy(context) },
                            onAccessibility = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                        ) }
                    }
                    composable("settings") {
                        ScrollablePage(notice) { SettingsScreen(
                            theme, accentName, accentHex, rawUrl, notice,
                            onTheme = { theme = it; prefs.edit().putString("theme", it).apply() },
                            onAccent = { accentName = it; accentHex = ""; prefs.edit().putString("accent", it).remove("accent_hex").apply() },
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
                            onAdmin = { nav.navigate("admin-login") }
                        ) }
                    }
                    composable("admin-login") {
                        ScrollablePage(notice) { AdminLoginScreen(content, onCancel = { nav.popBackStack() }, onSuccess = { nav.navigate("admin") }) }
                    }
                    composable("admin") {
                        ScrollablePage(notice) { AdminScreen(
                            content = content,
                            publishNotice = notice,
                            onContentChange = { content = it; ContentStore.save(context, it) },
                            onFocusConfigSave = { updated, mathLevel, adminClassIndex ->
                                requestMathUnlock {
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
                            onExit = { nav.popBackStack() }
                        ) }
                    }
                    composable("timer") {
                        ScrollablePage(notice) { TimerScreen(
                            active = sessionActive,
                            onStartStudy = ::startSession,
                            onStopStudy = {
                                val stop = { endSession() }
                                if (StudyPersistence.strictMode(context)) requestMathUnlock(stop) else stop()
                            }
                        ) }
                    }
                    composable("analytics") { ScrollablePage(notice) { AnalyticsScreen(StudyPersistence.analytics(context)) } }
                    composable("tasks") {
                        ScrollablePage(notice) { TasksScreen(
                            tasks = StudyPersistence.readArray(context, todayTasksKey()),
                            onTasksChanged = { StudyPersistence.writeArray(context, todayTasksKey(), it) }
                        ) }
                    }
                    composable("routine") { ScrollablePage(notice) { RoutineScreen() } }
                    composable("alarm") { ScrollablePage(notice) { MorningAlarmScreen() } }
                }
            }
        }
        if (showSplash) {
            val logoAlpha by animateFloatAsState(splashAlphaTarget, animationSpec = tween(600), label = "splash-logo")
            Box(
                Modifier.fillMaxSize().background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_app_logo),
                    contentDescription = "FocusShield Study Hub",
                    modifier = Modifier.size(180.dp).alpha(logoAlpha)
                )
            }
        }
        if (showMathUnlockDialog) {
            MathUnlockDialog(
                problem = mathProblems.getOrNull(mathProblemIndex),
                index = mathProblemIndex,
                answer = mathAnswer,
                error = mathError,
                onAnswer = { mathAnswer = it; mathError = "" },
                onSubmit = {
                    val problem = mathProblems.getOrNull(mathProblemIndex)
                    if (problem != null && MathChallenge.isCorrect(mathAnswer, problem.answer)) {
                        if (mathProblemIndex == 9) {
                            showMathUnlockDialog = false
                            unlockAction?.invoke()
                            unlockAction = null
                        } else {
                            mathProblemIndex++
                            mathAnswer = ""
                        }
                    } else mathError = "Incorrect answer. Try again."
                }
            )
        }
    }
}

private fun NavHostController.navigateRoot(route: String) {
    navigate(route) {
        popUpTo("home") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun routeTitle(route: String): String = when (route) {
    "home" -> "Study Hub"
    "subjects" -> "Subjects"
    "chapters" -> "Chapters"
    "chapter" -> "Chapter Resources"
    "pdf-viewer" -> "PDF Viewer"
    "tools" -> "Study Tools"
    "calculator" -> "Calculator"
    "music" -> "Study Music"
    "vault" -> "Mistake & Formula Vault"
    "focus" -> "FocusShield"
    "settings" -> "Settings"
    "admin-login", "admin" -> "Admin"
    "timer" -> "Study Timer"
    "analytics" -> "Analytics"
    "tasks" -> "Daily Tasks"
    "routine" -> "Routine"
    "alarm" -> "Morning Alarm"
    else -> "Study Hub"
}

@Composable
private fun ScrollablePage(notice: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)
    ) {
        if (notice.isNotBlank()) Text(notice, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
        content()
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Dashboard(content: JsonObject, accent: Color, active: Boolean, onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("focusshield", Context.MODE_PRIVATE) }
    val progressPrefs = remember { context.getSharedPreferences("chapter_progress", Context.MODE_PRIVATE) }
    var progressRevision by remember { mutableStateOf(0) }
    DisposableEffect(progressPrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key?.startsWith("studied_") == true) progressRevision++
        }
        progressPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { progressPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    var examName by remember { mutableStateOf(prefs.getString("exam_name", "") ?: "") }
    var examDate by remember { mutableStateOf(prefs.getString("exam_date", "") ?: "") }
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
            TextButton(onClick = { onNavigate("focus") }) { Text(if (active) "View" else "Start") }
        }
    }
    val now = System.currentTimeMillis()
    val revisionSnapshot = progressRevision
    val dueRevisions = remember(progressPrefs, revisionSnapshot, now) {
        progressPrefs.all.filter { (key, value) ->
            key.startsWith("studied_") && !key.endsWith(".timestamp") && value == true
        }.count { (key, _) ->
            val studiedAt = progressPrefs.getLong("$key.timestamp", 0L)
            studiedAt > 0L && listOf(1, 3, 7, 21).any { now >= studiedAt + it * 86_400_000L }
        }
    }
    if (dueRevisions > 0) {
        HubCard(Color(0xFFFFB300)) {
            Text("REVISION RADAR", color = Color(0xFFFFB300), fontWeight = FontWeight.Bold)
            Text("$dueRevisions chapter${if (dueRevisions == 1) "" else "s"} due for 1·3·7·21-day revision.")
        }
    }
    HubCard(accent) {
        Text("EXAM COUNTDOWN", color = accent, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            examName,
            { examName = it },
            label = { Text("Target exam") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
        )
        OutlinedTextField(
            examDate,
            { examDate = it },
            label = { Text("Target date · YYYY-MM-DD") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
        )
        TextButton(onClick = {
            prefs.edit().putString("exam_name", examName.trim()).putString("exam_date", examDate.trim()).apply()
        }) { Text("Save exam target") }
        val daysRemaining = runCatching { java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(examDate)).toInt() }.getOrNull()
        if (daysRemaining != null && examName.isNotBlank()) {
            Text("$examName · ${daysRemaining.coerceAtLeast(0)} days remaining", color = Color(0xFFFFB300))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        QuickCard("Study library", "Classes 6–12 + JEE", accent, Modifier.weight(1f)) { onNavigate("subjects") }
        QuickCard("Study tools", "Calculator & music", accent, Modifier.weight(1f)) { onNavigate("tools") }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        QuickCard("Daily tasks", "Plan today's work", accent, Modifier.weight(1f)) { onNavigate("tasks") }
        QuickCard("Routine", "Schedule study blocks", accent, Modifier.weight(1f)) { onNavigate("routine") }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        QuickCard("Analytics", "7-day & monthly trends", accent, Modifier.weight(1f)) { onNavigate("analytics") }
        QuickCard("Morning alarm", "Set repeating alarms", accent, Modifier.weight(1f)) { onNavigate("alarm") }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        QuickCard("Study timer", "Normal, cycle & exam", accent, Modifier.weight(1f)) { onNavigate("timer") }
        QuickCard("Mistake vault", "Save formulas & questions", accent, Modifier.weight(1f)) { onNavigate("vault") }
    }
    QuickCard("Settings & Admin", "Theme, sync, admin login", accent, Modifier.fillMaxWidth()) { onNavigate("settings") }
}

@Composable
private fun VaultScreen() {
    val context = LocalContext.current
    val entries = remember {
        mutableStateListOf<JsonObject>().also { list ->
            StudyPersistence.readArray(context, "mistake_formula_vault").forEach {
                list.add(it.asJsonObject.deepCopy())
            }
        }
    }
    var subject by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("Formula") }
    Text("Mistake & Formula Vault", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
    OutlinedTextField(subject, { subject = it }, label = { Text("Subject") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Formula", "Mistake", "Question").forEach { item ->
            FilterChip(selected = tag == item, onClick = { tag = item }, label = { Text(item) })
        }
    }
    OutlinedTextField(content, { content = it }, label = { Text("Formula or note") }, minLines = 3, modifier = Modifier.fillMaxWidth())
    Button(
        enabled = subject.isNotBlank() && content.isNotBlank(),
        onClick = {
            entries.add(JsonObject().apply {
                addProperty("subject", subject.trim())
                addProperty("tag", tag)
                addProperty("content", content.trim())
                addProperty("created", System.currentTimeMillis())
            })
            StudyPersistence.writeArray(context, "mistake_formula_vault", JsonArray().also { array -> entries.forEach(array::add) })
            content = ""
        },
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
    ) { Text("Save offline") }
    entries.forEachIndexed { index, entry ->
        HubCard(MaterialTheme.colorScheme.primary) {
            Text("${entry.string("subject")} · ${entry.string("tag")}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(entry.string("content"), modifier = Modifier.padding(top = 6.dp))
            TextButton(onClick = {
                entries.removeAt(index)
                StudyPersistence.writeArray(context, "mistake_formula_vault", JsonArray().also { array -> entries.forEach(array::add) })
            }) { Text("Delete") }
        }
    }
}

@Composable
private fun LibraryScreen(
    content: JsonObject,
    selectedClass: Int,
    onClass: (Int) -> Unit,
    onSubject: (Int) -> Unit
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
    Text("Choose a subject", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
    (currentClass?.array("subjects") ?: JsonArray()).forEachIndexed { index, item ->
        HubCard(MaterialTheme.colorScheme.primary) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.asJsonObject.string("name"), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Button(onClick = { onSubject(index) }) { Text("Chapters") }
            }
        }
    }
}

@Composable
private fun ChapterListScreen(
    content: JsonObject,
    selectedClass: Int,
    selectedSubject: Int,
    accent: Color,
    onChapter: (JsonObject) -> Unit
) {
    val context = LocalContext.current
    val klass = content.array("classes").getOrNull(selectedClass)?.asJsonObject
    val subject = klass?.array("subjects")?.getOrNull(selectedSubject)?.asJsonObject
    val chapters = subject?.array("chapters") ?: JsonArray()
    Text(subject?.string("name") ?: "Subject", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp))
    var query by remember(selectedClass, selectedSubject) { mutableStateOf("") }
    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("Search chapters") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    )
    val studied = remember(selectedClass, selectedSubject) {
        context.getSharedPreferences("chapter_progress", Context.MODE_PRIVATE)
    }
    var progressRevision by remember(selectedClass, selectedSubject) { mutableStateOf(0) }
    val visibleChapters = chapters.filter {
        it.asJsonObject.string("title").contains(query, ignoreCase = true)
    }
    val completed = remember(selectedClass, selectedSubject, chapters, progressRevision) {
        chapters.count {
            studied.getBoolean(chapterProgressKey(selectedClass, selectedSubject, it.asJsonObject.string("title")), false)
        }
    }
    Text(
        "Subject progress · ${if (chapters.size() == 0) 0 else completed * 100 / chapters.size()}%",
        color = Color(0xFF94A3B8),
        modifier = Modifier.padding(top = 12.dp)
    )
    LinearProgressIndicator(
        progress = { if (chapters.size() == 0) 0f else completed.toFloat() / chapters.size() },
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
    )
    subject?.string("ncert_book_url")?.takeIf(String::isNotBlank)?.let { url ->
        OutlinedButton(onClick = { openUrl(url) }, modifier = Modifier.fillMaxWidth()) { Text("Open subject NCERT book") }
    }
    visibleChapters.forEach { element ->
        val chapter = element.asJsonObject
        val title = chapter.string("title")
        val key = chapterProgressKey(selectedClass, selectedSubject, title)
        val isStudied = studied.getBoolean(key, false)
        HubCard(accent) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = isStudied,
                    onCheckedChange = { checked ->
                        studied.edit().putBoolean(key, checked)
                            .putLong("$key.timestamp", if (checked) System.currentTimeMillis() else 0L).apply()
                        progressRevision++
                    }
                )
                Text("Mark studied", modifier = Modifier.weight(1f), color = Color(0xFF94A3B8))
                TextButton(onClick = { onChapter(chapter) }) { Text("Resources") }
            }
        }
    }
}

@Composable
private fun ChapterScreen(chapter: JsonObject, accent: Color, onOpenPdf: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloadProgress by remember(chapter) { mutableStateOf<Float?>(null) }
    var downloadError by remember(chapter) { mutableStateOf("") }
    var fileRevision by remember(chapter) { mutableStateOf(0) }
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
            val isPdf = title.contains("PDF", ignoreCase = true) && isDirectPdfUrl(url)
            val localPdf = remember(url, fileRevision) {
                if (isPdf) OfflinePdfStore.fileFor(context, url).takeIf { it.exists() } else null
            }
            HubCard(accent) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (isPdf && localPdf?.exists() == true) {
                            Text("Offline Ready", color = Color(0xFF4ADE80), modifier = Modifier.padding(end = 8.dp))
                            Button(onClick = { onOpenPdf(localPdf.absolutePath) }) { Text("Open") }
                            TextButton(onClick = {
                                if (localPdf.delete()) fileRevision++
                                else downloadError = "Could not delete the offline PDF."
                            }) { Text("Delete") }
                        } else if (isPdf) {
                            Button(
                                enabled = downloadProgress == null,
                                onClick = {
                                    downloadError = ""
                                    downloadProgress = 0f
                                    scope.launch {
                                        val result = runCatching {
                                            withContext(Dispatchers.IO) {
                                                OfflinePdfStore.download(context, url) { value ->
                                                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                                                        downloadProgress = value
                                                    }
                                                }
                                            }
                                        }
                                        if (result.isSuccess) {
                                            fileRevision++
                                            downloadProgress = null
                                        }
                                        else {
                                            downloadError = result.exceptionOrNull()?.message ?: "PDF download failed."
                                            downloadProgress = null
                                        }
                                    }
                                }
                            ) { Text("Download PDF") }
                        } else {
                            Button(onClick = { openUrl(url) }) { Text("Open") }
                        }
                    }
                    downloadProgress?.let { progress ->
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                    }
                    if (downloadError.isNotBlank()) Text(downloadError, color = Color(0xFFFF6B6B))
                }
            }
        }
    }
}

private fun isDirectPdfUrl(url: String): Boolean =
    runCatching { Uri.parse(url).path.orEmpty().endsWith(".pdf", ignoreCase = true) }.getOrDefault(false)

private fun chapterProgressKey(classIndex: Int, subjectIndex: Int, title: String): String =
    "studied_${classIndex}_${subjectIndex}_${title.hashCode()}"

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
private fun TimerScreen(active: Boolean, onStartStudy: () -> Unit, onStopStudy: () -> Unit) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf("normal") }
    var selectedMinutes by remember { mutableStateOf(25) }
    var customMinutes by remember { mutableStateOf("45") }
    var running by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf("study") }
    var secondsRemaining by remember { mutableStateOf(25 * 60) }
    var timerSessionStarted by remember { mutableStateOf(active) }

    LaunchedEffect(running, secondsRemaining) {
        if (!running) return@LaunchedEffect
        delay(1_000)
        if (secondsRemaining > 1) {
            secondsRemaining--
        } else if (mode == "cycle") {
            if (phase == "study") {
                phase = "break"
                if (timerSessionStarted) onStopStudy()
                timerSessionStarted = false
                secondsRemaining = 5 * 60
                timerChime(context)
            } else {
                phase = "study"
                secondsRemaining = 60 * 60
                onStartStudy()
                timerSessionStarted = true
                timerChime(context)
            }
        } else {
            secondsRemaining = 0
            running = false
            if (timerSessionStarted) onStopStudy()
            timerSessionStarted = false
        }
    }

    Text("Study timer", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 12.dp)) {
        FilterChip(selected = mode == "normal", onClick = {
            if (!running) {
                mode = "normal"
                phase = "study"
                secondsRemaining = selectedMinutes * 60
            }
        }, label = { Text("Normal timer") })
        FilterChip(selected = mode == "cycle", onClick = {
            if (!running) {
                mode = "cycle"
                phase = "study"
                secondsRemaining = 3600
            }
        }, label = { Text("60 min + 5 min") })
        FilterChip(selected = mode == "exam", onClick = {
            if (!running) {
                mode = "exam"
                phase = "study"
                secondsRemaining = 180 * 60
            }
        }, label = { Text("3-hour exam") })
    }
    if (mode == "normal") {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(25, 45, 60).forEach { minutes ->
                FilterChip(
                    selected = selectedMinutes == minutes,
                    onClick = { if (!running) { selectedMinutes = minutes; secondsRemaining = minutes * 60 } },
                    label = { Text("${minutes}m") }
                )
            }
        }
        OutlinedTextField(
            value = customMinutes,
            onValueChange = { value -> customMinutes = value.filter(Char::isDigit) },
            label = { Text("Custom minutes") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(onClick = {
            val minutes = customMinutes.toIntOrNull()
            if (!running && minutes != null && minutes in 1..600) {
                selectedMinutes = minutes
                secondsRemaining = minutes * 60
            }
        }) { Text("Use custom duration") }
    }
    HubCard(MaterialTheme.colorScheme.primary) {
        Text(
            when (mode) {
                "cycle" -> if (phase == "study") "Study block" else "Break"
                "exam" -> "3-hour exam simulator"
                else -> "Focus countdown"
            },
            color = MaterialTheme.colorScheme.primary
        )
        Text("%02d:%02d".format(Locale.US, secondsRemaining / 60, secondsRemaining % 60), fontSize = 48.sp, fontWeight = FontWeight.Bold)
        Text(if (active) "FocusShield is active" else "Timer ready", color = Color.LightGray)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (running) {
                    running = false
                    if (timerSessionStarted) onStopStudy()
                    timerSessionStarted = false
                } else {
                    if (secondsRemaining <= 0) secondsRemaining = when (mode) {
                        "cycle" -> 3600
                        "exam" -> 180 * 60
                        else -> selectedMinutes * 60
                    }
                    if (phase == "study" && !timerSessionStarted) {
                        if (mode == "exam") StudyPersistence.setStrictMode(context, true)
                        onStartStudy()
                        timerSessionStarted = true
                    }
                    running = true
                }
            }) { Text(if (running) "Pause" else "Start") }
            OutlinedButton(onClick = {
                running = false
                if (timerSessionStarted) onStopStudy()
                timerSessionStarted = false
                phase = "study"
                secondsRemaining = when (mode) {
                    "cycle" -> 3600
                    "exam" -> 180 * 60
                    else -> selectedMinutes * 60
                }
            }) { Text("Reset") }
        }
    }
    Text("Cycle mode repeats 60 minutes of study followed by a gentle 5-minute break.", color = Color.LightGray)
}

private fun timerChime(context: Context) {
    val tone = android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 65)
    tone.startTone(android.media.ToneGenerator.TONE_PROP_ACK, 350)
    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ tone.release() }, 500)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = android.app.NotificationChannel("study_timer", "Study timer", NotificationManager.IMPORTANCE_DEFAULT)
        manager.createNotificationChannel(channel)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val notification = android.app.Notification.Builder(context, "study_timer")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Study timer")
            .setContentText("Study/break phase changed.")
            .build()
        manager.notify(6201, notification)
    }
}

@Composable
private fun TasksScreen(tasks: JsonArray, onTasksChanged: (JsonArray) -> Unit) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf("") }
    val currentTasks = remember(todayTasksKey()) { mutableStateListOf<JsonObject>().also { list ->
        tasks.forEach { list.add(it.asJsonObject.deepCopy()) }
    } }
    val sorted = currentTasks.sortedBy { it.get("done")?.asBoolean == true }
    Text("Today's tasks", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(draft, { draft = it }, label = { Text("Add a study task") }, modifier = Modifier.weight(1f))
        TextButton(onClick = {
            if (draft.isNotBlank()) {
                val added = JsonObject().apply {
                    addProperty("id", System.nanoTime())
                    addProperty("title", draft.trim())
                    addProperty("done", false)
                }
                currentTasks.add(added)
                onTasksChanged(JsonArray().also { array -> currentTasks.forEach(array::add) })
                draft = ""
            }
        }) { Text("Add") }
    }
    sorted.forEach { item ->
        val task = item.asJsonObject
        val done = task.get("done")?.asBoolean == true
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Checkbox(checked = done, onCheckedChange = { checked ->
                val current = currentTasks.firstOrNull { it.get("id")?.asLong == task.get("id")?.asLong }
                current?.addProperty("done", checked)
                if (checked && !done) StudyPersistence.incrementCompletedTasks(context)
                onTasksChanged(JsonArray().also { array -> currentTasks.forEach(array::add) })
            })
            Text(
                task.string("title"),
                color = if (done) Color.Gray else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = {
                val removeIndex = currentTasks.indexOfFirst { it.get("id")?.asLong == task.get("id")?.asLong }
                if (removeIndex >= 0) currentTasks.removeAt(removeIndex)
                onTasksChanged(JsonArray().also { array -> currentTasks.forEach(array::add) })
            }) { Text("Delete") }
        }
    }
    if (currentTasks.isEmpty()) Text("Add today's first task above.", color = Color.LightGray, modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun AnalyticsScreen(stats: Map<LocalDate, DayStats>) {
    val today = LocalDate.now()
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val values = days.map { stats[it]?.seconds ?: 0L }
    val totalSeconds = stats.values.sumOf { it.seconds }
    val distractions = stats.values.sumOf { it.distractions }
    val sessions = stats.values.sumOf { it.sessions }
    val streak = generateSequence(today) { it.minusDays(1) }.takeWhile { (stats[it]?.seconds ?: 0) > 0 }.count()
    val productivity = ((values.sum() / 3600.0 / 4.0) * 100).toInt().coerceIn(0, 100)
    val chartColor = MaterialTheme.colorScheme.primary
    Text("Analytics", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
    HubCard(MaterialTheme.colorScheme.primary) {
        Text("Last 7 days · study hours", fontWeight = FontWeight.Bold)
        Canvas(Modifier.fillMaxWidth().height(150.dp).padding(top = 12.dp)) {
            val max = (values.maxOrNull() ?: 0L).coerceAtLeast(3600L).toFloat()
            val gap = size.width / (days.size * 2f)
            days.forEachIndexed { index, date ->
                val barHeight = size.height * (values[index].toFloat() / max)
                val left = gap / 2 + index * gap * 2
                drawRect(
                    color = chartColor,
                    topLeft = androidx.compose.ui.geometry.Offset(left, size.height - barHeight),
                    size = androidx.compose.ui.geometry.Size(gap, barHeight)
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            days.forEach { Text(it.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()), fontSize = 10.sp) }
        }
    }
    Text("Key metrics", fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
    HubCard(MaterialTheme.colorScheme.primary) {
        Text("Total study · ${totalSeconds / 3600}h ${(totalSeconds % 3600) / 60}m")
        Text("Completed sessions · $sessions")
        Text("Distractions blocked · $distractions")
        Text("Current daily streak · $streak days")
        Text("Productivity score · $productivity%")
    }
    Text("Monthly study pattern", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
    val monthDays = (1..today.lengthOfMonth()).map { today.withDayOfMonth(it) }
    monthDays.chunked(7).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            row.forEach { date ->
                val hours = (stats[date]?.seconds ?: 0L) / 3600f
                val shade = when {
                    hours >= 4 -> Color(0xFF00E5A8)
                    hours >= 2 -> Color(0xFF00A47A)
                    hours > 0 -> Color(0xFF386B5D)
                    else -> Color(0xFF25272D)
                }
                Text(
                    date.dayOfMonth.toString(),
                    modifier = Modifier.weight(1f).background(shade, RoundedCornerShape(6.dp)).padding(8.dp),
                    fontSize = 11.sp
                )
            }
            repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun RoutineScreen() {
    val context = LocalContext.current
    val routines = remember { mutableStateListOf<JsonObject>().also { list -> StudyPersistence.readArray(context, StudySchedulers.ROUTINES_KEY).forEach { list.add(it.asJsonObject.deepCopy()) } } }
    var subject by remember { mutableStateOf("") }
    var startMinute by remember { mutableStateOf(9 * 60) }
    var endMinute by remember { mutableStateOf(10 * 60) }
    val selectedDays = remember { mutableStateListOf(2, 3, 4, 5, 6) }
    Text("Daily study routine", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
    if (!StudyPersistence.notificationPolicyGranted(context)) {
        OutlinedButton(onClick = { StudyPersistence.requestNotificationPolicy(context) }) {
            Text("Allow automatic Do Not Disturb")
        }
    }
    if (!StudyPersistence.canScheduleExact(context)) {
        Button(onClick = { StudyPersistence.requestExactAlarm(context) }) { Text("Allow exact alarms") }
    }
    OutlinedTextField(subject, { subject = it }, label = { Text("Subject or block label") }, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { pickTime(context, startMinute) { startMinute = it } }) { Text("Start ${formatMinute(startMinute)}") }
        OutlinedButton(onClick = { pickTime(context, endMinute) { endMinute = it } }) { Text("End ${formatMinute(endMinute)}") }
    }
    RepeatDayPicker(selectedDays)
    Button(onClick = {
        if (subject.isNotBlank() && endMinute > startMinute && selectedDays.isNotEmpty()) {
            val routine = JsonObject().apply {
                addProperty("id", System.nanoTime().toInt())
                addProperty("subject", subject.trim())
                addProperty("startMinute", startMinute)
                addProperty("endMinute", endMinute)
                addProperty("enabled", true)
                add("days", JsonArray().also { array -> selectedDays.forEach(array::add) })
            }
            routines.add(routine)
            saveSchedules(context, StudySchedulers.ROUTINES_KEY, routines)
            StudySchedulers.scheduleRoutine(context, routine)
            subject = ""
        }
    }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Text("Add routine") }
    routines.forEachIndexed { index, routine ->
        ScheduleCard(
            title = routine.string("subject"),
            subtitle = "${formatMinute(routine.get("startMinute").asInt)}–${formatMinute(routine.get("endMinute").asInt)} · ${daysLabel(routine)}",
            enabled = routine.get("enabled")?.asBoolean == true,
            onToggle = { enabled ->
                routine.addProperty("enabled", enabled)
                if (enabled) StudySchedulers.scheduleRoutine(context, routine)
                else {
                    val id = routine.get("id").asInt
                    StudySchedulers.cancel(context, id, StudySchedulers.TYPE_START, StudySchedulers.ACTION_ROUTINE)
                    StudySchedulers.cancel(context, id, StudySchedulers.TYPE_END, StudySchedulers.ACTION_ROUTINE)
                    StudySchedulers.deactivateRoutine(context, id)
                }
                routines[index] = routine.deepCopy()
                saveSchedules(context, StudySchedulers.ROUTINES_KEY, routines)
            },
            onDelete = {
                StudySchedulers.cancel(context, routine.get("id").asInt, StudySchedulers.TYPE_START, StudySchedulers.ACTION_ROUTINE)
                StudySchedulers.cancel(context, routine.get("id").asInt, StudySchedulers.TYPE_END, StudySchedulers.ACTION_ROUTINE)
                StudySchedulers.deactivateRoutine(context, routine.get("id").asInt)
                routines.remove(routine)
                saveSchedules(context, StudySchedulers.ROUTINES_KEY, routines)
            }
        )
    }
}

@Composable
private fun MorningAlarmScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val alarms = remember { mutableStateListOf<JsonObject>().also { list -> StudyPersistence.readArray(context, StudySchedulers.ALARMS_KEY).forEach { list.add(it.asJsonObject.deepCopy()) } } }
    var label by remember { mutableStateOf("Wake up") }
    var minute by remember { mutableStateOf(7 * 60) }
    var editingId by remember { mutableStateOf<Int?>(null) }
    var mathWakeUp by remember { mutableStateOf(false) }
    var ringtoneUri by remember {
        mutableStateOf(context.getSharedPreferences("focusshield", Context.MODE_PRIVATE).getString("alarm_ringtone_uri", null))
    }
    var ringtoneUrl by remember { mutableStateOf("") }
    var ringtoneMessage by remember { mutableStateOf("") }
    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        val directory = File(context.filesDir, "alarms").apply { mkdirs() }
                        val target = File(directory, "custom_alarm.${if (context.contentResolver.getType(uri) == "audio/ogg") "ogg" else "audio"}")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            target.outputStream().use(input::copyTo)
                        } ?: error("Could not read the selected audio file.")
                        Uri.fromFile(target).toString()
                    }
                }
                result.onSuccess {
                    ringtoneUri = it
                    context.getSharedPreferences("focusshield", Context.MODE_PRIVATE).edit()
                        .putString("alarm_ringtone_uri", it).apply()
                    ringtoneMessage = "Custom alarm sound selected."
                }.onFailure { ringtoneMessage = it.message ?: "Could not save the audio file." }
            }
        }
    }
    val selectedDays = remember { mutableStateListOf(2, 3, 4, 5, 6, 7, 1) }
    Text("Morning alarms", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
        Button(onClick = {
            (context as? Activity)?.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 502)
        }) { Text("Allow alarm notifications") }
    }
    if (Build.VERSION.SDK_INT >= 34 &&
        !(context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).canUseFullScreenIntent()
    ) {
        Button(onClick = {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                    .setData(Uri.parse("package:${context.packageName}"))
            )
        }) { Text("Allow full-screen alarm alerts") }
    }
    if (!StudyPersistence.canScheduleExact(context)) {
        Button(onClick = { StudyPersistence.requestExactAlarm(context) }) { Text("Allow exact alarms") }
    }
    OutlinedTextField(label, { label = it }, label = { Text("Alarm label") }, modifier = Modifier.fillMaxWidth())
    Text("Alarm sound", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { ringtonePicker.launch(arrayOf("audio/*")) }) { Text("Choose audio file") }
        TextButton(onClick = {
            ringtoneUri = null
            context.getSharedPreferences("focusshield", Context.MODE_PRIVATE).edit().remove("alarm_ringtone_uri").apply()
            ringtoneMessage = "Using system default alarm sound."
        }) { Text("System default") }
    }
    OutlinedTextField(
        ringtoneUrl,
        { ringtoneUrl = it },
        label = { Text("Download MP3 / OGG URL") },
        modifier = Modifier.fillMaxWidth()
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = {
            val url = ringtoneUrl.trim()
            if (!url.startsWith("https://")) {
                ringtoneMessage = "Enter a valid HTTPS audio URL."
            } else {
                scope.launch {
                    val result = runCatching {
                        withContext(Dispatchers.IO) {
                            val response = OkHttpClient().newCall(Request.Builder().url(url).build()).execute()
                            response.use {
                                check(it.isSuccessful) { "Audio download failed (HTTP ${it.code})." }
                                val body = it.body ?: error("The audio response was empty.")
                                val suffix = if (url.substringBefore('?').endsWith(".ogg", true)) "ogg" else "mp3"
                                val target = File(File(context.filesDir, "alarms").apply { mkdirs() }, "downloaded_alarm.$suffix")
                                body.byteStream().use { input -> target.outputStream().use(input::copyTo) }
                                Uri.fromFile(target).toString()
                            }
                        }
                    }
                    result.onSuccess {
                        ringtoneUri = it
                        context.getSharedPreferences("focusshield", Context.MODE_PRIVATE).edit()
                            .putString("alarm_ringtone_uri", it).apply()
                        ringtoneMessage = "Downloaded alarm sound selected."
                    }.onFailure { ringtoneMessage = it.message ?: "Audio download failed." }
                }
            }
        }) { Text("Download") }
        OutlinedButton(onClick = {
            val preview = Intent(context, AlarmForegroundService::class.java).apply {
                action = AlarmForegroundService.ACTION_START
                putExtra("label", "Test alarm sound")
                putExtra("ringtone_uri", ringtoneUri)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(preview)
            else context.startService(preview)
        }) { Text("Test Sound") }
    }
    if (ringtoneUri != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Custom sound selected", color = Color(0xFF4ADE80), modifier = Modifier.weight(1f))
            TextButton(onClick = {
                ringtoneUri = null
                context.getSharedPreferences("focusshield", Context.MODE_PRIVATE).edit().remove("alarm_ringtone_uri").apply()
                ringtoneMessage = "Custom alarm sound deleted."
            }) { Text("Delete") }
        }
    }
    if (ringtoneMessage.isNotBlank()) Text(ringtoneMessage, color = Color(0xFF94A3B8))
    OutlinedButton(onClick = { pickTime(context, minute) { minute = it } }) { Text("Choose time · ${formatMinute(minute)}") }
    RepeatDayPicker(selectedDays)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = mathWakeUp, onCheckedChange = { mathWakeUp = it })
        Text("Solve 3 math problems to dismiss")
    }
    Button(onClick = {
        if (label.isNotBlank() && selectedDays.isNotEmpty()) {
            val existing = editingId?.let { id -> alarms.firstOrNull { it.get("id")?.asInt == id } }
            val alarm = (existing ?: JsonObject()).apply {
                addProperty("id", editingId ?: System.nanoTime().toInt())
                addProperty("label", label.trim())
                addProperty("minute", minute)
                addProperty("enabled", true)
                addProperty("math_wake_up", mathWakeUp)
                if (ringtoneUri == null) remove("ringtone_uri") else addProperty("ringtone_uri", ringtoneUri)
                add("days", JsonArray().also { array -> selectedDays.forEach(array::add) })
            }
            if (existing == null) alarms.add(alarm)
            else StudySchedulers.cancel(context, alarm.get("id").asInt, StudySchedulers.TYPE_ALARM, StudySchedulers.ACTION_MORNING)
            editingId = null
            saveSchedules(context, StudySchedulers.ALARMS_KEY, alarms)
            StudySchedulers.scheduleMorningAlarm(context, alarm)
            label = "Wake up"
            mathWakeUp = false
        }
    }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Text(if (editingId == null) "Add alarm" else "Save alarm") }
    alarms.forEachIndexed { index, alarm ->
        ScheduleCard(
            title = alarm.string("label"),
            subtitle = "${formatMinute(alarm.get("minute").asInt)} · ${daysLabel(alarm)}",
            enabled = alarm.get("enabled")?.asBoolean == true,
            onEdit = {
                editingId = alarm.get("id").asInt
                label = alarm.string("label")
                minute = alarm.get("minute").asInt
                mathWakeUp = alarm.get("math_wake_up")?.asBoolean == true
                ringtoneUri = alarm.get("ringtone_uri")?.asString
                    ?: context.getSharedPreferences("focusshield", Context.MODE_PRIVATE)
                        .getString("alarm_ringtone_uri", null)
                selectedDays.clear()
                alarm.getAsJsonArray("days")?.forEach { selectedDays.add(it.asInt) }
            },
            onToggle = { enabled ->
                alarm.addProperty("enabled", enabled)
                if (enabled) StudySchedulers.scheduleMorningAlarm(context, alarm)
                else StudySchedulers.cancel(context, alarm.get("id").asInt, StudySchedulers.TYPE_ALARM, StudySchedulers.ACTION_MORNING)
                alarms[index] = alarm.deepCopy()
                saveSchedules(context, StudySchedulers.ALARMS_KEY, alarms)
            },
            onDelete = {
                StudySchedulers.cancel(context, alarm.get("id").asInt, StudySchedulers.TYPE_ALARM, StudySchedulers.ACTION_MORNING)
                alarms.remove(alarm)
                if (editingId == alarm.get("id").asInt) {
                    editingId = null
                    label = "Wake up"
                    mathWakeUp = false
                }
                saveSchedules(context, StudySchedulers.ALARMS_KEY, alarms)
            }
        )
    }
}

@Composable
private fun RepeatDayPicker(days: MutableList<Int>) {
    val entries = listOf(2 to "M", 3 to "T", 4 to "W", 5 to "T", 6 to "F", 7 to "S", 1 to "S")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        entries.forEach { (day, label) ->
            FilterChip(selected = day in days, onClick = {
                if (day in days) days.remove(day) else days.add(day)
            }, label = { Text(label) })
        }
    }
}

@Composable
private fun ScheduleCard(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onEdit: () -> Unit = {},
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    HubCard(MaterialTheme.colorScheme.primary) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(subtitle, color = Color.LightGray)
            }
            TextButton(onClick = onEdit) { Text("Edit") }
            Switch(checked = enabled, onCheckedChange = onToggle)
            TextButton(onClick = onDelete) { Text("Delete") }
        }
    }
}

private fun pickTime(context: Context, currentMinute: Int, onSelected: (Int) -> Unit) {
    TimePickerDialog(
        context,
        { _, hour, minute -> onSelected(hour * 60 + minute) },
        currentMinute / 60,
        currentMinute % 60,
        false
    ).show()
}

private fun formatMinute(value: Int): String = "%02d:%02d".format(Locale.US, value / 60, value % 60)

private fun saveSchedules(context: Context, key: String, entries: List<JsonObject>) {
    StudyPersistence.writeArray(context, key, JsonArray().also { array -> entries.forEach { array.add(it) } })
}

private fun daysLabel(entry: JsonObject): String =
    entry.getAsJsonArray("days")?.joinToString("") {
        when (it.asInt) {
            1 -> "S"
            2 -> "M"
            3 -> "T"
            4 -> "W"
            5 -> "T"
            6 -> "F"
            7 -> "S"
            else -> ""
        }
    } ?: ""

private fun todayTasksKey(): String = "tasks_${LocalDate.now()}"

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
    val result = remember(expression) {
        if (expression.isBlank()) "" else runCatching {
            val value = CalculatorEngine(expression).evaluate()
            if (value % 1.0 == 0.0) value.toLong().toString()
            else "%.8f".format(Locale.US, value).trimEnd('0').trimEnd('.')
        }.getOrElse { "Error" }
    }
    Text("Scientific calculator", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 12.dp))
    OutlinedTextField(expression, { expression = it }, label = { Text("Expression · trig uses degrees") }, modifier = Modifier.fillMaxWidth())
    Text(if (result.isBlank()) " " else "Preview: $result", color = MaterialTheme.colorScheme.primary, fontSize = 20.sp, modifier = Modifier.padding(vertical = 12.dp))
    val keys = listOf(
        "AC", "⌫", "(", ")", "%",
        "7", "8", "9", "/", "^",
        "4", "5", "6", "*", "sqrt(",
        "1", "2", "3", "-", "π",
        "0", ".", "+", "sin(", "cos(",
        "tan(", "log(", "ln(", "=", ""
    )
    keys.chunked(5).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { key ->
                OutlinedButton(
                    onClick = {
                        when (key) {
                            "=" -> if (result.isNotBlank() && result != "Error") expression = result
                            "⌫" -> expression = expression.dropLast(1)
                            "AC" -> expression = ""
                            "" -> Unit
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
    strictMode: Boolean,
    dndGranted: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onStrictModeChange: (Boolean) -> Unit,
    onDndPermission: () -> Unit,
    onAccessibility: () -> Unit
) {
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
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Strict Mode", fontWeight = FontWeight.Bold)
            Text("Stopping a session requires solving 10 math problems.", color = Color.LightGray, fontSize = 12.sp)
        }
        Switch(checked = strictMode, onCheckedChange = onStrictModeChange)
    }
    if (!dndGranted) {
        OutlinedButton(onClick = onDndPermission, modifier = Modifier.fillMaxWidth()) {
            Text("Grant access for automatic Do Not Disturb")
        }
    } else {
        Text("Automatic DND access granted", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
    }
    Text(
        "Enable FocusShield in Accessibility settings so Android can detect blocked apps.",
        color = Color.Gray,
        fontSize = 12.sp,
        modifier = Modifier.padding(top = 6.dp)
    )
    Text("Shorts, Reels and blocked-app protection automatically activate during study sessions and scheduled routines.", color = Color.LightGray, modifier = Modifier.padding(top = 10.dp))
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
private fun MathUnlockDialog(
    problem: MathProblem?,
    index: Int,
    answer: String,
    error: String,
    onAnswer: (String) -> Unit,
    onSubmit: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Column(
            Modifier.fillMaxSize().background(Color(0xFF050509)).padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text("Strict unlock", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("Problem ${index + 1} / 10", fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            Text("Every answer must be correct before this change can be unlocked.", color = Color.LightGray)
            LinearProgressIndicator(
                progress = ((index + 1) / 10f).coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)
            )
            Text(problem?.prompt.orEmpty(), fontWeight = FontWeight.Medium, fontSize = 18.sp)
            OutlinedTextField(
                value = answer,
                onValueChange = onAnswer,
                label = { Text("Answer") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            )
            if (error.isNotBlank()) Text(error, color = Color(0xFFFF6B6B))
            Button(onClick = onSubmit, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Text(if (index == 9) "Verify and unlock" else "Check answer")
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
        border = BorderStroke(1.dp, Color(0xFF1E2B3E))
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

internal fun syncFocusConfig(content: JsonObject, prefs: android.content.SharedPreferences) {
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
