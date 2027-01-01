package com.pes.feature.life

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pes.designsystem.theme.PESColors
import com.pes.feature.life.domain.LifeRepository
import com.pes.feature.life.domain.LifeArea
import com.pes.feature.life.domain.LifeAreaStatus
import com.pes.feature.life.domain.LifeTask
import com.pes.feature.life.domain.TaskPriority
import com.pes.feature.life.domain.TaskStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID

@Composable
fun LifeScreen(repository: LifeRepository?, signedIn: Boolean, onLogin: () -> Unit) {
    val scope = rememberCoroutineScope()
    var tasks by remember { mutableStateOf<List<LifeTask>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var draftTitle by remember { mutableStateOf("") }
    var draftNotes by remember { mutableStateOf("") }
    var editingTask by remember { mutableStateOf<LifeTask?>(null) }
    var deletingTask by remember { mutableStateOf<LifeTask?>(null) }
    var selectedTab by remember { mutableStateOf(0) }

    suspend fun reload() {
        val repo = repository ?: return
        tasks = repo.listTasks()
    }

    LaunchedEffect(repository, signedIn) {
        if (repository != null && signedIn) {
            loading = true
            error = null
            try { reload() }
            catch (failure: CancellationException) { throw failure }
            catch (failure: Exception) { error = failure.message ?: "بارگذاری وظایف ناموفق بود." }
            finally { loading = false }
        } else {
            tasks = emptyList()
            error = null
        }
    }

    fun runTaskAction(action: suspend () -> Unit) {
        scope.launch {
            busy = true
            error = null
            try { action(); reload() }
            catch (failure: CancellationException) { throw failure }
            catch (failure: Exception) { error = failure.message ?: "عملیات ذخیره نشد." }
            finally { busy = false }
        }
    }

    Column(
        Modifier.fillMaxSize().background(PESColors.MidnightNavy).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("حوزه‌های زندگی", color = PESColors.SoftWhite, style = MaterialTheme.typography.headlineMedium)
            Text("وظایف واقعی‌ات را ثبت کن، انجام بده و روندت را دنبال کن.", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }

        if (!signedIn) {
            LifeNotice("برای همگام‌سازی امن وارد حساب شو", "وظایف به حساب خودت متصل می‌شوند و از حساب‌های دیگر جدا می‌مانند.", "ورود", onLogin)
        } else if (repository == null) {
            LifeNotice("Backend تنظیم نشده است", "برای ثبت پایدار وظایف، آدرس امن Backend باید در پیکربندی برنامه تعیین شود.")
        } else {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("وظایف") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("حوزه‌ها") })
            }

            if (selectedTab == 0) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("وظایف", color = PESColors.SoftWhite, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.weight(1f))
                    Button(onClick = { draftTitle = ""; draftNotes = ""; showAdd = true }, enabled = !busy) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Text("وظیفه جدید", modifier = Modifier.padding(start = 6.dp))
                    }
                }

                error?.let { Text(it, color = PESColors.WarmSand, style = MaterialTheme.typography.bodySmall) }

                when {
                    loading -> Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = PESColors.SoftTeal)
                        Text("در حال دریافت اطلاعات…", color = PESColors.TextSecondary)
                    }
                    tasks.isEmpty() -> LifeNotice(
                        "هنوز وظیفه‌ای ثبت نکرده‌ای",
                        "با یک کار کوچک و مشخص شروع کن. هیچ پیشرفت یا امتیاز ساختگی نمایش داده نمی‌شود.",
                        "افزودن اولین وظیفه"
                    ) { draftTitle = ""; draftNotes = ""; showAdd = true }
                    else -> LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(tasks, key = { it.id }) { task ->
                            TaskRow(task, !busy, onToggle = {
                                val now = Instant.now()
                                val done = task.status != TaskStatus.DONE
                                runTaskAction {
                                    repository.saveTask(task.copy(
                                        status = if (done) TaskStatus.DONE else TaskStatus.TODO,
                                        completedAt = if (done) now else null,
                                        updatedAt = now
                                    ))
                                }
                            }, onEdit = { editingTask = task; draftTitle = task.title; draftNotes = task.notes }, onDelete = { deletingTask = task })
                        }
                    }
                }
            } else {
                LifeAreasPanel(repository = repository, modifier = Modifier.weight(1f))
            }
        }
    }

    if (showAdd && repository != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) showAdd = false },
            title = { Text("وظیفه جدید") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it.take(160) },
                        label = { Text("عنوان وظیفه") },
                        singleLine = true,
                        enabled = !busy
                    )
                    OutlinedTextField(
                        value = draftNotes,
                        onValueChange = { draftNotes = it.take(4_000) },
                        label = { Text("یادداشت (اختیاری)") },
                        minLines = 2,
                        enabled = !busy
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = draftTitle.isNotBlank() && !busy, onClick = {
                    val now = Instant.now()
                    val task = LifeTask(
                        id = UUID.randomUUID().toString(),
                        title = draftTitle.trim(),
                        notes = draftNotes.trim(),
                        status = TaskStatus.TODO,
                        priority = TaskPriority.NORMAL,
                        createdAt = now,
                        updatedAt = now
                    )
                    runTaskAction {
                        repository.saveTask(task)
                        showAdd = false
                    }
                }) { Text("ثبت") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }, enabled = !busy) { Text("انصراف") } }
        )
    }
    if (editingTask != null && repository != null) {
        val original = editingTask!!
        AlertDialog(
            onDismissRequest = { if (!busy) editingTask = null },
            title = { Text("ویرایش وظیفه") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it.take(160) },
                        label = { Text("عنوان وظیفه") },
                        singleLine = true,
                        enabled = !busy
                    )
                    OutlinedTextField(
                        value = draftNotes,
                        onValueChange = { draftNotes = it.take(4_000) },
                        label = { Text("یادداشت") },
                        minLines = 2,
                        enabled = !busy
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = draftTitle.isNotBlank() && !busy, onClick = {
                    runTaskAction {
                        repository.saveTask(original.copy(
                            title = draftTitle.trim(),
                            notes = draftNotes.trim(),
                            updatedAt = Instant.now()
                        ))
                        editingTask = null
                    }
                }) { Text("ذخیره تغییرات") }
            },
            dismissButton = {
                TextButton(onClick = { editingTask = null }, enabled = !busy) { Text("انصراف") }
            }
        )
    }

    if (deletingTask != null && repository != null) {
        val target = deletingTask!!
        AlertDialog(
            onDismissRequest = { if (!busy) deletingTask = null },
            title = { Text("حذف وظیفه؟") },
            text = { Text("وظیفه انتخاب‌شده برای همیشه حذف شود؟") },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    runTaskAction {
                        repository.deleteTask(target.id)
                        deletingTask = null
                    }
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { deletingTask = null }, enabled = !busy) { Text("انصراف") }
            }
        )
    }

}

@Composable
private fun LifeAreasPanel(repository: LifeRepository, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var areas by remember { mutableStateOf<List<LifeArea>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LifeArea?>(null) }
    var deleting by remember { mutableStateOf<LifeArea?>(null) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    suspend fun reload() { areas = repository.listAreas() }
    LaunchedEffect(repository) {
        loading = true
        error = null
        try { reload() }
        catch (failure: CancellationException) { throw failure }
        catch (failure: Exception) { error = failure.message ?: "بارگذاری حوزه‌ها ناموفق بود." }
        finally { loading = false }
    }
    fun runAction(action: suspend () -> Unit) {
        scope.launch {
            busy = true
            error = null
            try { action(); reload() }
            catch (failure: CancellationException) { throw failure }
            catch (failure: Exception) { error = failure.message ?: "عملیات حوزه زندگی ناموفق بود." }
            finally { busy = false }
        }
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("حوزه‌های من", color = PESColors.SoftWhite, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.weight(1f))
            Button(enabled = !busy, onClick = {
                editing = null
                title = ""
                description = ""
                showEditor = true
            }) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text("حوزه جدید", modifier = Modifier.padding(start = 6.dp))
            }
        }
        error?.let { Text(it, color = PESColors.WarmSand, style = MaterialTheme.typography.bodySmall) }
        when {
            loading -> CircularProgressIndicator(color = PESColors.SoftTeal)
            areas.isEmpty() -> LifeNotice(
                "هنوز حوزه‌ای نساخته‌ای",
                "حوزه‌ها بخش‌های مهم زندگی را از هم جدا می‌کنند؛ مثل یادگیری، کار، سلامت یا روابط.",
                "ساخت اولین حوزه"
            ) {
                editing = null
                title = ""
                description = ""
                showEditor = true
            }
            else -> LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(areas, key = { it.id }) { area ->
                    Card(
                        Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = PESColors.Surface),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(area.title, color = PESColors.SoftWhite, style = MaterialTheme.typography.titleMedium)
                                if (area.description.isNotBlank()) Text(area.description, color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    when (area.status) {
                                        LifeAreaStatus.ACTIVE -> "فعال"
                                        LifeAreaStatus.PAUSED -> "متوقف"
                                        LifeAreaStatus.ARCHIVED -> "بایگانی‌شده"
                                    },
                                    color = PESColors.TextMuted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            IconButton(enabled = !busy, onClick = {
                                editing = area
                                title = area.title
                                description = area.description
                                showEditor = true
                            }) { Icon(Icons.Filled.Edit, contentDescription = "ویرایش حوزه", tint = PESColors.TextSecondary) }
                            IconButton(enabled = !busy, onClick = { deleting = area }) {
                                Icon(Icons.Filled.Delete, contentDescription = "حذف حوزه", tint = PESColors.TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        AlertDialog(
            onDismissRequest = { if (!busy) showEditor = false },
            title = { Text(if (editing == null) "حوزه جدید" else "ویرایش حوزه") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(80) },
                        label = { Text("نام حوزه") },
                        singleLine = true,
                        enabled = !busy
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(1_000) },
                        label = { Text("توضیحات") },
                        minLines = 2,
                        enabled = !busy
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = title.isNotBlank() && !busy, onClick = {
                    val current = editing
                    val now = Instant.now()
                    runAction {
                        val area = if (current == null) {
                            LifeArea(
                                id = UUID.randomUUID().toString(),
                                title = title.trim(),
                                description = description.trim(),
                                status = LifeAreaStatus.ACTIVE,
                                createdAt = now,
                                updatedAt = now
                            )
                        } else current.copy(
                            title = title.trim(),
                            description = description.trim(),
                            updatedAt = now
                        )
                        repository.saveArea(area)
                        showEditor = false
                    }
                }) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { showEditor = false }) { Text("انصراف") }
            }
        )
    }

    deleting?.let { area ->
        AlertDialog(
            onDismissRequest = { if (!busy) deleting = null },
            title = { Text("حذف حوزه؟") },
            text = { Text("حوزه «${area.title}» حذف شود؟ اگر هدف یا وظیفه‌ای به آن وابسته باشد، سرور حذف را رد می‌کند.") },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    runAction {
                        repository.deleteArea(area.id)
                        deleting = null
                    }
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { deleting = null }) { Text("انصراف") }
            }
        )
    }
}

@Composable
fun ProgressScreen(repository: LifeRepository?, signedIn: Boolean) {
    var tasks by remember { mutableStateOf<List<LifeTask>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(repository, signedIn) {
        if (repository != null && signedIn) {
            loading = true
            error = null
            try { tasks = repository.listTasks() }
            catch (failure: CancellationException) { throw failure }
            catch (failure: Exception) { error = failure.message ?: "دریافت پیشرفت ناموفق بود." }
            finally { loading = false }
        } else {
            tasks = emptyList()
            error = null
        }
    }

    val completed = tasks.count { it.status == TaskStatus.DONE }
    Column(
        Modifier.fillMaxSize().background(PESColors.MidnightNavy).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("پیشرفت من", color = PESColors.SoftWhite, style = MaterialTheme.typography.headlineMedium)
        when {
            !signedIn -> LifeNotice("ورود لازم است", "پس از ورود، پیشرفت بر اساس وظایف واقعی حسابت نمایش داده می‌شود.")
            repository == null -> LifeNotice("Backend تنظیم نشده است", "برای محاسبه پیشرفت واقعی، Backend امن لازم است.")
            loading -> CircularProgressIndicator(color = PESColors.SoftTeal)
            error != null -> Text(error!!, color = PESColors.WarmSand)
            tasks.isEmpty() -> LifeNotice("هنوز داده‌ای برای تحلیل وجود ندارد", "وقتی وظایف واقعی ثبت شوند، روند انجام آن‌ها در اینجا نمایش داده می‌شود.")
            else -> Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = PESColors.Surface),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("وظایف تکمیل‌شده", color = PESColors.TextSecondary)
                    Text(completed.toString() + " از " + tasks.size, color = PESColors.SoftWhite, style = MaterialTheme.typography.headlineMedium)
                    Text("این عدد فقط از وضعیت ثبت‌شدهٔ وظایف محاسبه شده است.", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun TaskRow(
    task: LifeTask,
    enabled: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PESColors.Surface),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = task.status == TaskStatus.DONE, onCheckedChange = { onToggle() }, enabled = enabled)
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(task.title, color = if (task.status == TaskStatus.DONE) PESColors.TextMuted else PESColors.SoftWhite, style = MaterialTheme.typography.titleMedium)
                Text(if (task.status == TaskStatus.DONE) "انجام‌شده" else "در انتظار انجام", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onEdit, enabled = enabled) {
                Icon(Icons.Filled.Edit, contentDescription = "ویرایش وظیفه", tint = PESColors.TextSecondary)
            }
            IconButton(onClick = onDelete, enabled = enabled) {
                Icon(Icons.Filled.Delete, contentDescription = "حذف وظیفه", tint = PESColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun LifeNotice(title: String, message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PESColors.Surface),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = PESColors.SoftWhite, style = MaterialTheme.typography.titleMedium)
            Text(message, color = PESColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
            if (actionLabel != null && onAction != null) Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}
