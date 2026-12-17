package com.tasktracker.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage

private val BgDark = Color(0xFF020617)
private val CardDark = Color(0xFF0F172A)
private val BorderDark = Color(0xFF1E293B)
private val TrackDark = Color(0xFF1E293B)
private val IndigoPrimary = Color(0xFF6366F1)
private val SkyAccent = Color(0xFF0EA5E9)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = IndigoPrimary,
                    background = BgDark,
                    surface = CardDark,
                    surfaceVariant = BorderDark
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = BgDark) {
                    TaskTrackerApp()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskTrackerApp(vm: TaskViewModel = viewModel()) {
    val tasks by vm.tasks.collectAsState()
    val syncing by vm.syncing.collectAsState()
    val message by vm.message.collectAsState()

    var filter by remember { mutableStateOf("Активні") }
    var search by remember { mutableStateOf("") }
    var selectedTaskId by remember { mutableStateOf<String?>(null) }
    var showNewDialog by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearMessage()
        }
    }

    val filteredTasks = remember(tasks, filter, search) {
        tasks.filter { t ->
            val matchSearch = search.isBlank() || t.title.contains(search, true) || t.description.contains(search, true)
            val matchFilter = when (filter) {
                "Активні" -> t.status != "Готово" && t.status != "Архів"
                "Готово" -> t.status == "Готово"
                "Архів" -> t.status == "Архів"
                else -> true
            }
            matchSearch && matchFilter
        }
    }

    val allSubs = tasks.flatMap { it.subtasks }
    val doneSubs = allSubs.count { it.done }
    val totalPct = if (allSubs.isNotEmpty()) ((doneSubs.toFloat() / allSubs.size) * 100).toInt() else 0
    val activeCount = tasks.count { it.status != "Готово" && it.status != "Архів" }

    Scaffold(
        containerColor = BgDark,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BgDark, titleContentColor = Color.White),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Brush.linearGradient(listOf(IndigoPrimary, SkyAccent))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Text("Focus List", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                },
                actions = {
                    IconButton(onClick = { vm.sync() }) {
                        if (syncing) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = IndigoPrimary)
                        else Icon(Icons.Default.Refresh, contentDescription = "Оновити", tint = Color(0xFFCBD5E1))
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Налаштування", tint = Color(0xFFCBD5E1))
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewDialog = true },
                containerColor = IndigoPrimary,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Нова задача")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            // Hero Progress Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF0284C7))))
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("ЗАГАЛЬНИЙ ПРОГРЕС", color = Color(0xFFE0E7FF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                        Text("$doneSubs з ${allSubs.size} підзадач", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("$activeCount активних задач", color = Color(0xFFE0E7FF), fontSize = 12.sp)
                    }
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("$totalPct%", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Пошук задачі...", color = Color(0xFF64748B), fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = Color(0xFF64748B)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardDark,
                    unfocusedContainerColor = CardDark,
                    focusedBorderColor = IndigoPrimary,
                    unfocusedBorderColor = BorderDark,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                shape = RoundedCornerShape(14.dp)
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                items(listOf("Активні", "Всі", "Готово", "Архів")) { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IndigoPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = CardDark,
                            labelColor = Color(0xFF94A3B8)
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = filter == f,
                            borderColor = BorderDark,
                            selectedBorderColor = IndigoPrimary
                        )
                    )
                }
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                items(filteredTasks, key = { it.id }) { task ->
                    FocusTaskCard(
                        task = task,
                        onOpen = { selectedTaskId = task.id },
                        onToggleSubtask = { subId -> vm.toggleSubtask(task.id, subId) }
                    )
                }
                item { Spacer(Modifier.height(84.dp)) }
            }
        }
    }

    selectedTaskId?.let { id ->
        val task = tasks.find { it.id == id }
        if (task != null) {
            TaskDetailDialog(
                task = task,
                vm = vm,
                onDismiss = { selectedTaskId = null }
            )
        }
    }

    if (showNewDialog) {
        NewTaskDialog(
            onDismiss = { showNewDialog = false },
            onCreate = { title, proj, prio, due, desc ->
                vm.createTask(title, proj, prio, due, desc)
                showNewDialog = false
            }
        )
    }

    if (showSettings) {
        SettingsDialog(
            initialUrl = vm.apiUrl,
            initialToken = vm.token,
            initialAuto = vm.autoComplete,
            onDismiss = { showSettings = false },
            onSave = { url, tok, auto ->
                vm.saveSettings(url, tok, auto)
                showSettings = false
            }
        )
    }
}

@Composable
fun FocusTaskCard(task: TaskItem, onOpen: () -> Unit, onToggleSubtask: (String) -> Unit) {
    val pct = task.progressPercent()
    val prioBg = when (task.priority) {
        "Високий" -> Color(0xFFF43F5E).copy(alpha = 0.15f)
        "Середній" -> Color(0xFFF59E0B).copy(alpha = 0.15f)
        else -> Color(0xFF10B981).copy(alpha = 0.15f)
    }
    val prioFg = when (task.priority) {
        "Високий" -> Color(0xFFFB7185)
        "Середній" -> Color(0xFFFBBF24)
        else -> Color(0xFF34D399)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardDark),
        border = BorderStroke(1.dp, BorderDark),
        modifier = Modifier.fillMaxWidth().clickable { onOpen() }
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(task.project, fontSize = 12.sp, color = Color(0xFF818CF8), fontWeight = FontWeight.SemiBold)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(prioBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(task.priority, fontSize = 10.sp, color = prioFg, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(
                    "$pct%",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (pct == 100) Color(0xFF34D399) else Color(0xFF818CF8)
                )
            }

            Text(task.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)

            LinearProgressIndicator(
                progress = { pct / 100f },
                color = if (pct == 100) Color(0xFF10B981) else IndigoPrimary,
                trackColor = TrackDark,
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
            )

            if (task.subtasks.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    task.subtasks.forEach { sub ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onToggleSubtask(sub.id) }
                                .padding(vertical = 2.dp)
                        ) {
                            Checkbox(
                                checked = sub.done,
                                onCheckedChange = { onToggleSubtask(sub.id) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = IndigoPrimary,
                                    uncheckedColor = Color(0xFF475569)
                                )
                            )
                            Text(
                                sub.text,
                                fontSize = 13.sp,
                                textDecoration = if (sub.done) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (sub.done) Color(0xFF64748B) else Color(0xFFE2E8F0)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TaskDetailDialog(task: TaskItem, vm: TaskViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var title by remember(task.id) { mutableStateOf(task.title) }
    var desc by remember(task.id) { mutableStateOf(task.description) }
    var status by remember(task.id) { mutableStateOf(task.status) }
    var newSub by remember { mutableStateOf("") }
    var newLog by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) vm.uploadImage(task.id, uri)
    }

    AlertDialog(
        containerColor = CardDark,
        onDismissRequest = onDismiss,
        title = { Text("Деталі задачі", fontWeight = FontWeight.Bold, color = Color.White) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Назва") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Опис") }, modifier = Modifier.fillMaxWidth(), minLines = 2)

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("До виконання", "В роботі", "На перевірці", "Готово", "Архів")) { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st, fontSize = 11.sp) })
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newSub, onValueChange = { newSub = it }, placeholder = { Text("Нова підзадача") }, modifier = Modifier.weight(1f))
                    Button(onClick = {
                        if (newSub.isNotBlank()) { vm.addSubtask(task.id, newSub.trim()); newSub = "" }
                    }) { Text("+") }
                }

                if (task.links.isNotEmpty()) {
                    Text("Посилання:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Color(0xFF94A3B8))
                    task.links.forEach { l ->
                        Text(
                            "🔗 ${l.label}",
                            color = Color(0xFF818CF8),
                            fontSize = 13.sp,
                            modifier = Modifier.clickable {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(l.url)))
                            }
                        )
                    }
                }

                Button(onClick = { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Image, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Додати фото з галереї")
                }

                task.images.forEach { img ->
                    AsyncImage(
                        model = img.url,
                        contentDescription = img.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(12.dp))
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newLog, onValueChange = { newLog = it }, placeholder = { Text("Нотатка в історію") }, modifier = Modifier.weight(1f))
                    Button(onClick = {
                        if (newLog.isNotBlank()) { vm.addLog(task.id, newLog.trim()); newLog = "" }
                    }) { Text("OK") }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                vm.updateTask(task.copy(title = title, description = desc, status = status))
                onDismiss()
            }) { Text("Зберегти") }
        },
        dismissButton = {
            TextButton(onClick = { vm.deleteTask(task.id); onDismiss() }) {
                Text("Видалити", color = Color(0xFFF43F5E))
            }
        }
    )
}

@Composable
fun NewTaskDialog(onDismiss: () -> Unit, onCreate: (String, String, String, String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var project by remember { mutableStateOf("Робота") }
    var due by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        containerColor = CardDark,
        onDismissRequest = onDismiss,
        title = { Text("Нова задача", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Назва") })
                OutlinedTextField(value = project, onValueChange = { project = it }, label = { Text("Проєкт") })
                OutlinedTextField(value = due, onValueChange = { due = it }, label = { Text("Дедлайн (YYYY-MM-DD)") })
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Опис") })
            }
        },
        confirmButton = {
            Button(onClick = { if (title.isNotBlank()) onCreate(title, project, "Середній", due, desc) }) {
                Text("Створити")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Скасувати") } }
    )
}

@Composable
fun SettingsDialog(initialUrl: String, initialToken: String, initialAuto: Boolean, onDismiss: () -> Unit, onSave: (String, String, Boolean) -> Unit) {
    var url by remember { mutableStateOf(initialUrl) }
    var tok by remember { mutableStateOf(initialToken) }
    var auto by remember { mutableStateOf(initialAuto) }

    AlertDialog(
        containerColor = CardDark,
        onDismissRequest = onDismiss,
        title = { Text("Налаштування API", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Apps Script URL") })
                OutlinedTextField(value = tok, onValueChange = { tok = it }, label = { Text("SECRET_TOKEN") })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = auto, onCheckedChange = { auto = it })
                    Text("Автостатус «Готово» при 100%", fontSize = 12.sp, color = Color(0xFFCBD5E1))
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(url, tok, auto) }) { Text("Зберегти") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрити") } }
    )
}
