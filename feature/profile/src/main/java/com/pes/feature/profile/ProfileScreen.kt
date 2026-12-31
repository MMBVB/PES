package com.pes.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.pes.designsystem.components.PESCard
import com.pes.core.time.PersianDate
import com.pes.core.time.TEHRAN_ZONE
import com.pes.designsystem.theme.PESColors

@Composable
fun ProfileScreen(state: ProfileUiState, onNameChange: (String) -> Unit, onAboutChange: (String) -> Unit, onSave: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(PESColors.MidnightNavy).verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp).padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 10.dp)
        .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowForward, "بازگشت", tint = PESColors.SoftWhite) }
            Column {
                Text("پروفایل من", color = PESColors.SoftWhite, style = MaterialTheme.typography.headlineMedium)
                Text("اطلاعاتی که خودت انتخاب می‌کنی", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        PESCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.Info, null, tint = PESColors.SoftTeal)
                Column(Modifier.weight(1f)) {
                    Text(if (state.profile.isComplete) "پروفایل شخصی" else "پروفایل هنوز تکمیل نشده", color = PESColors.SoftWhite, style = MaterialTheme.typography.titleMedium)
                    Text(if (state.profile.isComplete) "اطلاعات محلی ذخیره شده است." else "برای شروع، یک نام نمایشی انتخاب کن.", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    state.profile.createdAt?.let { created ->
                        val date = PersianDate.fromGregorian(created.atZone(TEHRAN_ZONE).toLocalDate())
                        Text("ایجاد پروفایل: ${"${date.year}/${date.month.toString().padStart(2, '0')}/${date.day.toString().padStart(2, '0')}".toPersianDigits()}", color = PESColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            OutlinedTextField(value = state.nameDraft, onValueChange = onNameChange, modifier = Modifier.fillMaxWidth().padding(top = 18.dp), label = { Text("نام نمایشی") }, singleLine = true, textStyle = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.ContentOrRtl))
            OutlinedTextField(value = state.aboutDraft, onValueChange = onAboutChange, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), label = { Text("درباره من (اختیاری)") }, minLines = 3, maxLines = 5, textStyle = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.ContentOrRtl))
            Button(onClick = onSave, enabled = !state.isSaving && state.nameDraft.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
                if (state.isSaving) CircularProgressIndicator() else Text("ذخیره اطلاعات")
            }
            if (state.saved) Text("تغییرات ذخیره شد.", Modifier.padding(top = 8.dp), color = PESColors.SoftTeal, style = MaterialTheme.typography.bodySmall)
            state.error?.let { Text(it, Modifier.padding(top = 8.dp), color = PESColors.WarmSand, style = MaterialTheme.typography.bodySmall) }
        }
        Text("اطلاعات پروفایل فقط روی همین دستگاه ذخیره می‌شود. در این نسخه تصویر پروفایل و همگام‌سازی ابری فعال نیست.", color = PESColors.TextMuted, style = MaterialTheme.typography.bodySmall)
    }
}

private fun String.toPersianDigits(): String = map { char ->
    if (char in '0'..'9') ('۰'.code + (char.code - '0'.code)).toChar() else char
}.joinToString("")
