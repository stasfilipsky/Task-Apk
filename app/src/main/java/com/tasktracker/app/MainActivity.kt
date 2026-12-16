package com.tasktracker.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF6366F1))) {
                TaskTrackerApp()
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
    val totalPct = if (allSubs.isNotEmpty()) ((allSubs.count { it.done }.toFloat() / allSubs.size) * 100).toInt() else 0

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Focus List", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { vm.sync() }) {
                        if (syncing) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Default.Refresh, contentDescription = "Оновити")
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Налаштування")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showNewDialog = true }) {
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
            // Progress Card
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF4F46E5)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ЗАГАЛЬНИЙ ПРОГРЕС", color = Color(0xFFE0E7FF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text("\${allSubs.count { it.done }} з \${allSubs.size} підзадач", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("\$totalPct%", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Пошук...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                shape = RoundedCornerShape(14.dp)
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                items(listOf("Активні", "Всі", "Готово", "Архів")) { f ->
                    FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f) })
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
                item { Spacer(Modifier.height(80.dp)) }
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
    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().clickable { onOpen() }
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("\${task.project} • \${task.priority}", fontSize = 11.sp, color = Color(0xFF818CF8), fontWeight = FontWeight.SemiBold)
                Text("\$pct%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (pct == 100) Color(0xFF10B981) else Color(0xFF818CF8))
            }
            Text(task.title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            LinearProgressIndicator(
                progress = { pct / 100f },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
            )
            task.subtasks.forEach { sub ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { onToggleSubtask(sub.id) }
                ) {
                    Checkbox(checked = sub.done, onCheckedChange = { onToggleSubtask(sub.id) })
                    Text(
                        sub.text,
                        fontSize = 13.sp,
                        textDecoration = if (sub.done) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (sub.done) Color.Gray else Color.Unspecified
                    )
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
        onDismissRequest = onDismiss,
        title = { Text("Деталі задачі", fontWeight = FontWeight.Bold) },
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
                    Text("Посилання:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    task.links.forEach { l ->
                        Text(
                            "🔗 \${l.label}",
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
        onDismissRequest = onDismiss,
        title = { Text("Нова задача") },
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
        onDismissRequest = onDismiss,
        title = { Text("Налаштування API") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Apps Script URL") })
                OutlinedTextField(value = tok, onValueChange = { tok = it }, label = { Text("SECRET_TOKEN") })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = auto, onCheckedChange = { auto = it })
                    Text("Автостатус «Готово» при 100%", fontSize = 12.sp)
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(url, tok, auto) }) { Text("Зберегти") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрити") } }
    )
}
