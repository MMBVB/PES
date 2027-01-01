package com.pes.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextDirection
import com.pes.feature.chat.ChatMessagePart
import androidx.compose.ui.unit.dp
import com.pes.designsystem.components.PESCard
import com.pes.designsystem.theme.PESColors

@Composable
fun ChatScreen(
    state: ChatUiState,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onClear: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    signedIn: Boolean,
    authError: String?,
    onLogin: () -> Unit,
    onRegister: () -> Unit,
    onLogout: () -> Unit,
    selectedMode: String,
    onModeChange: (String) -> Unit,
    onOpenMemory: () -> Unit
) {
    val listState = rememberLazyListState()
    // A pending assistant placeholder can be the last list item while still having
    // no visible body. Keep the latest meaningful message (usually the user's
    // just-sent message) in view until the assistant emits its first content delta.
    val lastVisibleMessageIndex = state.messages.indexOfLast { message ->
        message.text.isNotBlank() || message.parts.any { part ->
            when (part) {
                is ChatMessagePart.Text -> part.value.isNotBlank()
                is ChatMessagePart.Notice -> part.value.isNotBlank()
                is ChatMessagePart.Code -> part.value.isNotBlank()
            }
        }
    }
    val lastVisibleMessageText = state.messages.getOrNull(lastVisibleMessageIndex)?.text
    LaunchedEffect(state.messages.size, lastVisibleMessageIndex, lastVisibleMessageText) {
        if (lastVisibleMessageIndex >= 0) listState.animateScrollToItem(lastVisibleMessageIndex)
    }
    Column(
        Modifier.fillMaxSize().background(PESColors.MidnightNavy)
            .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
            .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
            .imePadding()
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowForward, "بازگشت", tint = PESColors.SoftWhite) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("گفت‌وگو با PES", color = PESColors.SoftWhite, style = MaterialTheme.typography.titleLarge)
                Text(state.connectionLabel, color = PESColors.WarmSand, style = MaterialTheme.typography.labelSmall)
            }
            TextButton(onClick = onOpenMemory) { Text("حافظه", color = PESColors.SoftTeal) }
            IconButton(onClick = onClear, enabled = state.messages.isNotEmpty()) {
                Icon(Icons.Filled.DeleteOutline, "پاک‌کردن گفت‌وگو", tint = PESColors.TextSecondary)
            }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            PESCard(Modifier.fillMaxWidth()) {
                Text("فضای گفت‌وگوی PES", color = PESColors.SoftTeal, style = MaterialTheme.typography.labelLarge)
                Text("گفت‌وگو از طریق درگاه امن PES انجام می‌شود. برای پاسخ واقعی، سرور و نشست ورود معتبر باید پیکربندی شده باشند.", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (signedIn) {
                Text("نشست امن فعال است", Modifier.weight(1f), color = PESColors.SoftTeal, style = MaterialTheme.typography.labelSmall)
                TextButton(onClick = onLogout) { Text("خروج", color = PESColors.WarmSand) }
            } else {
                TextButton(onClick = onLogin) { Text("ورود", color = PESColors.SoftTeal) }
                TextButton(onClick = onRegister) { Text("ثبت‌نام", color = PESColors.SoftTeal) }
            }
        }
        val modes = listOf(
            "companion" to "همراه", "analyst" to "تحلیلگر", "coach" to "مربی",
            "researcher" to "پژوهشگر", "executor" to "اجرا"
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            modes.forEach { (key, label) ->
                FilterChip(selected = selectedMode == key, onClick = { onModeChange(key) }, label = { Text(label) }, enabled = !state.isSending)
            }
        }
        if (authError != null) Text(authError, Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 3.dp), color = PESColors.WarmSand, style = MaterialTheme.typography.bodySmall)
        if (state.messages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(58.dp).clip(CircleShape).background(PESColors.SurfaceElevated), contentAlignment = Alignment.Center) {
                        Text("P", color = PESColors.SoftTeal, style = MaterialTheme.typography.headlineMedium)
                    }
                    Text("از همین‌جا شروع کن", color = PESColors.SoftWhite, style = MaterialTheme.typography.titleMedium)
                    Text("پیامت را بنویس تا از طریق سرور PES برای هوش مصنوعی ارسال شود.", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.messages, key = { it.id }) { message ->
                    val isUser = message.role == ChatRole.USER
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.Start else Arrangement.End) {
                        Column(
                            Modifier.fillMaxWidth(0.88f).clip(RoundedCornerShape(18.dp))
                                .background(if (isUser) PESColors.SurfaceElevated else PESColors.Surface)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(if (isUser) "تو" else "PES · ${message.status.name}", color = if (isUser) PESColors.SoftTeal else PESColors.WarmSand, style = MaterialTheme.typography.labelSmall)
                            // User messages are stored as plain text before the backend responds.
                            // Render that text even when the rich-part list is still empty.
                            if (message.parts.isEmpty() && message.text.isNotBlank()) {
                                Text(message.text, color = PESColors.SoftWhite, style = MaterialTheme.typography.bodyMedium)
                            } else {
                                message.parts.forEach { part ->
                                    when (part) {
                                        is ChatMessagePart.Text -> Text(part.value, color = PESColors.SoftWhite, style = MaterialTheme.typography.bodyMedium)
                                        is ChatMessagePart.Notice -> Text(part.value, color = PESColors.WarmSand, style = MaterialTheme.typography.bodySmall)
                                        is ChatMessagePart.Code -> Text(part.value, color = PESColors.SoftTeal, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr))
                                    }
                                }
                            }
                            if (!isUser && (message.inputTokens != null || message.outputTokens != null)) {
                                val usageText = buildString {
                                    message.model?.let { append(it) }
                                    if (message.inputTokens != null || message.outputTokens != null) {
                                        if (isNotEmpty()) append(" · ")
                                        append("ورودی ${message.inputTokens ?: "—"} / خروجی ${message.outputTokens ?: "—"} توکن")
                                    }
                                    message.costUsdEstimate?.let { append(" · ≈$").append(String.format(java.util.Locale.US, "%.6f", it)) }
                                }
                                Text(usageText, color = PESColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
        if (state.errorMessage != null) {
            Text(state.errorMessage, Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp), color = PESColors.WarmSand, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onRetry, enabled = !state.isSending) { Text("تلاش دوباره", color = PESColors.SoftTeal) }
        }
        if (state.isSending) TextButton(onClick = onCancel, modifier = Modifier.padding(start = 12.dp)) { Text("لغو دریافت پاسخ", color = PESColors.WarmSand) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.draft,
                onValueChange = onDraftChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("پیامت را بنویس…") },
                shape = RoundedCornerShape(22.dp),
                maxLines = 4,
                textStyle = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.ContentOrRtl)
            )
            IconButton(onClick = onSend, enabled = state.draft.isNotBlank() && !state.isSending) {
                Icon(Icons.Filled.Send, "ارسال پیام", tint = if (state.draft.isNotBlank()) PESColors.SoftTeal else PESColors.TextMuted)
            }
        }
    }
}
