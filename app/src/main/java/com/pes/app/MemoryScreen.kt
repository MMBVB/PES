package com.pes.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pes.core.memory.EncryptedMemoryStore
import com.pes.core.memory.MemoryItem
import com.pes.core.memory.MemoryStatus
import com.pes.feature.chat.MemoryCandidateExtractor
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.Intent

@Composable
fun MemoryScreen(
    store: EncryptedMemoryStore,
    extractor: MemoryCandidateExtractor,
    conversationId: String?,
    sourceMessageIds: List<String>,
    memoryContextEnabled: Boolean,
    onMemoryContextEnabledChange: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var memoryItems by remember { mutableStateOf(emptyList<MemoryItem>()) }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null)}
    var editingId by remember { mutableStateOf<String?>(null) }
    var editText by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<MemoryItem?>(null) }
    suspend fun refresh() {
        memoryItems = withContext(Dispatchers.IO) { store.list() }
        error = null
    }
    LaunchedEffect(store) {
        loading = true
        try { refresh() } catch (failure: CancellationException) { throw failure } catch (failure: Exception) {
            error = failure.message ?: "خواندن حافظه ناموفق بود."
        } finally { loading = false }
    }

    Column(Modifier.fillMaxSize().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("حافظه شخصی PES")
            TextButton(onClick = onBack) { Text("بازگشت") }
        }
        Text("هیچ پیشنهادی بدون تأیید تو به حافظه قطعی تبدیل نمی‌شود. اطلاعات حساس به‌صورت پیش‌فرض رد می‌شوند.")
        Text("با انتخاب استخراج، حداکثر ۴۰ پیام اخیر این گفت‌وگو برای ساخت پیشنهادها به Backend و ارائه‌دهنده هوش مصنوعی تنظیم‌شده ارسال می‌شود. هیچ موردی بدون تأیید تو ذخیره نمی‌شود.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("استفاده از حافظه در گفت‌وگو")
                Text("در حالت روشن، فقط موارد تأییدشده و مرتبط ممکن است همراه پیام به Backend ارسال شوند. پیش‌فرض خاموش است.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            }
            Switch(checked = memoryContextEnabled, onCheckedChange = onMemoryContextEnabledChange)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = {
                scope.launch {
                    busy = true
                    try {
                        val export = withContext(Dispatchers.IO) { store.exportConfirmedJson() }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_SUBJECT, "PES memory export")
                            putExtra(Intent.EXTRA_TEXT, export)
                        }
                        context.startActivity(Intent.createChooser(intent, "خروجی حافظه PES"))
                    } catch (failure: CancellationException) { throw failure }
                    catch (failure: Exception) {
                        error = failure.message ?: "خروجی گرفتن ناموفق بود."
                    } finally { busy = false }
                }
            }, enabled = !busy && memoryItems.any { it.status == MemoryStatus.CONFIRMED }) {
                Text("خروجی JSON (فقط موارد تأییدشده)")
            }
        }
        Button(
            enabled = !busy && !conversationId.isNullOrBlank(),
            onClick = {
                scope.launch {
                    busy = true
                    error = null
                    try {
                        val result = extractor.extract(conversationId!!, sourceMessageIds)
                        result.fold(
                            onSuccess = { candidates ->
                                val (added, refreshed) = withContext(Dispatchers.IO) {
                                    var count = 0
                                    candidates.forEach { candidate ->
                                        if (store.addCandidate(candidate)) count++
                                    }
                                    count to store.list()
                                }
                                memoryItems = refreshed
                                if (candidates.isNotEmpty() && added == 0) error = "پیشنهاد تازه‌ای وجود نداشت؛ موارد تکراری ذخیره نشدند."
                            },
                            onFailure = { error = it.message ?: "استخراج پیشنهادها ناموفق بود." }
                        )
                    } catch (failure: CancellationException) { throw failure }
                    catch (failure: Exception) {
                        error = failure.message ?: "استخراج پیشنهادها ناموفق بود."
                    } finally { busy = false }
                }
            }
        ) { Text(if (busy) "در حال بررسی گفت‌وگو…" else "پیشنهاد حافظه از گفت‌وگوی فعلی") }
        if (conversationId.isNullOrBlank()) Text("برای استخراج، ابتدا یک گفت‌وگوی ثبت‌شده با PES انجام بده.")
        Text("با اشتراک‌گذاری خروجی، محتوای حافظه در اختیار برنامه مقصد قرار می‌گیرد؛ رمزنگاری و نگهداری در آن برنامه تحت کنترل PES نیست.")
        error?.let { Text("خطا: $it") }
        if (loading) Text("در حال بارگذاری حافظه…")
        if (!loading && error == null && memoryItems.isEmpty()) Text("هنوز حافظه‌ای ثبت نشده است.")
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Text("پیشنهادهای در انتظار تأیید") }
            items(memoryItems.filter { it.status == MemoryStatus.CANDIDATE }, key = { it.id }) { item ->
                MemoryCard(item = item, editing = false, editText = "", onEditText = {},
                    onSave = { _ -> }, onApprove = {
                        scope.launch {
                            busy = true
                            try {
                                withContext(Dispatchers.IO) { store.approve(item.id) }
                                refresh()
                            } catch (failure: CancellationException) { throw failure }
                            catch (failure: Exception) {
                                error = failure.message ?: "تأیید حافظه ناموفق بود."
                            } finally { busy = false }
                        }
                    }, onDelete = { pendingDelete = item },
                    onStartEdit = {})
            }
            item { Text("حافظه‌های تأییدشده") }
            items(memoryItems.filter { it.status == MemoryStatus.CONFIRMED }, key = { it.id }) { item ->
                val isEditing = editingId == item.id
                MemoryCard(item = item, editing = isEditing, editText = if (isEditing) editText else item.content,
                    onEditText = { editText = it },
                    onSave = { submittedContent ->
                        scope.launch {
                            busy = true
                            try {
                                val revisedContent = submittedContent.trim()
                                val revised = withContext(Dispatchers.IO) { store.edit(item.id, revisedContent) }
                                memoryItems = memoryItems.map { current ->
                                    if (current.id == revised.id) revised else current
                                }
                                editingId = null
                                editText = ""
                                refresh()
                            } catch (failure: CancellationException) { throw failure }
                            catch (failure: Exception) { error = failure.message ?: "ویرایش حافظه ناموفق بود." }
                            finally { busy = false }
                        }
                    },
                    onApprove = {},
                    onDelete = { pendingDelete = item },
                    onStartEdit = { editingId = item.id; editText = item.content },
                    onDispute = {
                        scope.launch {
                            busy = true
                            try {
                                withContext(Dispatchers.IO) { store.markDisputed(item.id) }
                                refresh()
                            } catch (failure: CancellationException) { throw failure }
                            catch (failure: Exception) { error = failure.message ?: "ثبت اختلاف ناموفق بود." }
                            finally { busy = false }
                        }
                    })
            }
            item { Text("حافظه‌های مورد اختلاف") }
            items(memoryItems.filter { it.status == MemoryStatus.DISPUTED }, key = { it.id }) { item ->
                MemoryCard(item = item, editing = false, editText = item.content, onEditText = {},
                    onSave = { _ -> }, onApprove = {}, onDelete = { pendingDelete = item }, onStartEdit = {},
                    onResolve = {
                        scope.launch {
                            busy = true
                            try {
                                withContext(Dispatchers.IO) { store.resolveDispute(item.id, confirmed = true) }
                                refresh()
                            } catch (failure: CancellationException) { throw failure }
                            catch (failure: Exception) { error = failure.message ?: "حل اختلاف ناموفق بود." }
                            finally { busy = false }
                        }
                    })
            }
            item { Text("حافظه‌های منقضی‌شده") }
            items(memoryItems.filter { it.status == MemoryStatus.EXPIRED }, key = { it.id }) { item ->
                MemoryCard(item = item, editing = false, editText = item.content, onEditText = {},
                    onSave = { _ -> }, onApprove = {}, onDelete = { pendingDelete = item }, onStartEdit = {})
            }
        }
    }
    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(if (item.status == MemoryStatus.CANDIDATE) "رد پیشنهاد؟" else "حذف حافظه؟") },
            text = { Text("این عملیات قابل بازگشت نیست. محتوای انتخاب‌شده از حافظه محلی PES حذف می‌شود.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        busy = true
                        try {
                            withContext(Dispatchers.IO) {
                                if (item.status == MemoryStatus.CANDIDATE) store.reject(item.id) else store.delete(item.id)
                            }
                            pendingDelete = null
                            refresh()
                        } catch (failure: CancellationException) { throw failure }
                        catch (failure: Exception) { error = failure.message ?: "حذف حافظه ناموفق بود." }
                        finally { busy = false }
                    }
                }, enabled = !busy) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun MemoryCard(
    item: MemoryItem,
    editing: Boolean,
    editText: String,
    onEditText: (String) -> Unit,
    onSave: (String) -> Unit,
    onApprove: () -> Unit,
    onDelete: () -> Unit,
    onStartEdit: () -> Unit,
    onDispute: () -> Unit = {},
    onResolve: () -> Unit = {}
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(item.category.name)
            if (editing) OutlinedTextField(value = editText, onValueChange = onEditText, modifier = Modifier.fillMaxWidth())
            else Text(item.content)
            Text("منبع: گفت‌وگو " + item.sourceConversationId.take(12) + " · اطمینان " + (item.confidence * 100).toInt() + "٪")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.status == MemoryStatus.CANDIDATE) Button(onClick = onApprove) { Text("تأیید") }
                if (item.status == MemoryStatus.CONFIRMED && !editing) TextButton(onClick = onStartEdit) { Text("ویرایش") }
                if (item.status == MemoryStatus.CONFIRMED && !editing) TextButton(onClick = onDispute) { Text("مورد اختلاف") }
                if (item.status == MemoryStatus.DISPUTED) Button(onClick = onResolve) { Text("تأیید مجدد") }
                if (editing) Button(onClick = { onSave(editText) }, enabled = editText.isNotBlank()) { Text("ذخیره") }
                TextButton(onClick = onDelete) { Text(if (item.status == MemoryStatus.CANDIDATE) "رد" else "حذف") }
            }
        }
    }
}
