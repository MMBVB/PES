package com.pes.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.pes.designsystem.components.PESCard
import com.pes.designsystem.theme.PESColors
import com.pes.designsystem.theme.PESSpacing

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onPersianDigitsChanged: (Boolean) -> Unit,
    onNavigateBack: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().background(PESColors.MidnightNavy)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
            .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp)
            .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(PESSpacing.xl)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.Filled.ArrowForward, contentDescription = "بازگشت", tint = PESColors.SoftWhite)
            }
            Column {
                Text("تنظیمات", color = PESColors.SoftWhite, style = MaterialTheme.typography.headlineMedium)
                Text("تجربه استفاده از PES", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("تنظیمات پایه", color = PESColors.SoftTeal, style = MaterialTheme.typography.titleMedium)
            PESCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.AccessTime, null, tint = PESColors.WarmSand)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("نمایش اعداد فارسی", color = PESColors.SoftWhite, style = MaterialTheme.typography.titleMedium)
                        Text("قالب ساعت در صفحه اصلی", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = state.usePersianDigits,
                        onCheckedChange = onPersianDigitsChanged,
                        enabled = !state.isLoading && state.canEdit
                    )
                }
                if (state.errorMessage != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(state.errorMessage, color = PESColors.WarmSand, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = PESColors.Divider)
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.Info, null, tint = PESColors.SoftTeal)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("زبان رابط", color = PESColors.SoftWhite, style = MaterialTheme.typography.titleSmall)
                        Text("فارسی · راست‌به‌چپ", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = PESColors.Divider)
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.Info, null, tint = PESColors.SoftTeal)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("ظاهر برنامه", color = PESColors.SoftWhite, style = MaterialTheme.typography.titleSmall)
                        Text("PES Dark · تنها پوسته فعال این نسخه", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("درباره محصول", color = PESColors.SoftTeal, style = MaterialTheme.typography.titleMedium)
            PESCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.Info, null, tint = PESColors.WarmSand)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("PES · نسخه ۱.۰.۰", color = PESColors.SoftWhite, style = MaterialTheme.typography.titleMedium)
                        Text("Personal Evolution System", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    "گفت‌وگوی هوشمند از طریق درگاه Backend و با نشست امن قابل استفاده است؛ قابلیت‌های دیگر به‌صورت مرحله‌ای و با حفظ کنترل کاربر توسعه می‌یابند.",
                    color = PESColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(12.dp))
                Text("com.pes.evolution", color = PESColors.TextMuted, style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Ltr))
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("حریم خصوصی", color = PESColors.SoftTeal, style = MaterialTheme.typography.titleMedium)
            PESCard(modifier = Modifier.fillMaxWidth()) {
                Text("ذخیره‌سازی محلی", color = PESColors.SoftWhite, style = MaterialTheme.typography.titleSmall)
                Text("تنظیمات و پروفایل روی همین دستگاه می‌مانند. پیام‌های گفت‌وگو برای پاسخ هوشمند به Backend ارسال و در تاریخچه حساب ذخیره می‌شوند. همگام‌سازی ابری پروفایل و تنظیمات فعال نیست؛ ذخیره‌سازی سرور فعلی هنوز تضمین رمزنگاری در حالت سکون و سیاست نگهداری نهایی ندارد.", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = PESColors.Divider)
                Spacer(Modifier.height(10.dp))
                Text("اعلان‌ها", color = PESColors.SoftWhite, style = MaterialTheme.typography.titleSmall)
                Text("در نسخه فعلی هیچ اعلان یا زمان‌بندی پس‌زمینه‌ای فعال نیست؛ بنابراین مجوز اعلان درخواست نمی‌شود.", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("ساخته‌شده برای رشد مستقل و آگاهانه", modifier = Modifier.fillMaxWidth(), color = PESColors.TextMuted, style = MaterialTheme.typography.bodySmall)
    }
}
