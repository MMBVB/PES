package com.pes.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pes.designsystem.components.PESCard
import com.pes.designsystem.components.PESSectionTitle
import com.pes.designsystem.theme.PESColors
import com.pes.designsystem.theme.PESSpacing
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HomeScreen(
    state: HomeUiState,
    usePersianDigits: Boolean,
    onOpenSettings: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenLife: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val persianLocale = Locale.forLanguageTag("fa-IR")
    val dayName = state.dayOfWeek.getDisplayName(TextStyle.FULL, persianLocale)
    val time = state.localTime.toString().take(5).let { if (usePersianDigits) it.toPersianDigits() else it }
    val dateLabel = "${state.persianDate.day} ${persianMonthName(state.persianDate.month)} ${state.persianDate.year}"
        .let { if (usePersianDigits) it.toPersianDigits() else it }

    Box(Modifier.fillMaxSize().background(PESColors.MidnightNavy)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 14.dp)
                .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 28.dp),
            verticalArrangement = Arrangement.spacedBy(PESSpacing.section)
        ) {
            HomeHeader(onOpenSettings, onOpenProfile)
            WelcomeBlock(dayName = dayName, dateLabel = dateLabel, time = time, hour = state.localTime.hour)
            QuickActions(onOpenChat = onOpenChat, onOpenLife = onOpenLife)
            TodayFocusCard()
            ProgressCard()
            FutureSpaces()
            CompanionCard()
            FooterMark()
        }
    }
}

@Composable
private fun HomeHeader(onOpenSettings: () -> Unit, onOpenProfile: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                    .background(PESColors.SurfaceElevated)
                    .border(1.dp, PESColors.Divider, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("P", color = PESColors.SoftTeal, style = MaterialTheme.typography.titleLarge)
            }
            Column {
                Text("PES", color = PESColors.SoftWhite, style = MaterialTheme.typography.titleLarge)
                Text("PERSONAL EVOLUTION SYSTEM", color = PESColors.TextMuted, style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Ltr))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onOpenProfile) { Icon(Icons.Filled.Info, contentDescription = "پروفایل", tint = PESColors.TextSecondary) }
            IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, contentDescription = "تنظیمات", tint = PESColors.TextSecondary) }
        }
    }
}

@Composable
private fun WelcomeBlock(dayName: String, dateLabel: String, time: String, hour: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(when (hour) { in 5..11 -> "صبح بخیر"; in 12..16 -> "ظهر بخیر"; in 17..20 -> "عصر بخیر"; else -> "شب بخیر" }, color = PESColors.TextSecondary, style = MaterialTheme.typography.titleMedium)
        Text(
            "امروز را آگاهانه بساز.",
            color = PESColors.SoftWhite,
            style = MaterialTheme.typography.headlineLarge
        )
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.CalendarToday, null, tint = PESColors.SoftTeal, modifier = Modifier.size(16.dp))
                Text("$dayName، $dateLabel", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.AccessTime, null, tint = PESColors.WarmSand, modifier = Modifier.size(16.dp))
                Text(time, color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun QuickActions(onOpenChat: () -> Unit, onOpenLife: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PESCard(Modifier.weight(1f)) {
            TextButton(onClick = onOpenChat) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("گفت‌وگو با PES", color = PESColors.SoftTeal, style = MaterialTheme.typography.titleSmall)
                    Text("درگاه AI · نیازمند ورود امن", color = PESColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        PESCard(Modifier.weight(1f)) {
            TextButton(onClick = onOpenLife) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("حوزه‌های زندگی", color = PESColors.WarmSand, style = MaterialTheme.typography.titleSmall)
                    Text("نمای کلی بخش‌ها", color = PESColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

private fun persianMonthName(month: Int): String = listOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند").getOrElse(month - 1) { "" }

@Composable
private fun TodayFocusCard() {
    PESCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.CheckCircle, null, tint = PESColors.SoftTeal, modifier = Modifier.size(18.dp))
            Text("اولویت امروز", color = PESColors.SoftTeal, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.weight(1f))
            SampleTag()
        }
        Spacer(Modifier.height(18.dp))
        Text("یک قدم کوچک، اما واقعی.", color = PESColors.SoftWhite, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "نمونه: ۲۵ دقیقه تمرکز روی مهم‌ترین کار امروز؛ بدون چندوظیفگی.",
            color = PESColors.TextSecondary,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(PESColors.Divider))
        Spacer(Modifier.height(14.dp))
        Text("این پیشنهاد صرفاً نمونه است و از اطلاعات شخصی تو استخراج نشده.", color = PESColors.TextMuted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SampleTag() {
    Box(
        modifier = Modifier.clip(CircleShape).background(PESColors.WarmSand.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text("نمونه", color = PESColors.WarmSand, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ProgressCard() {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PESSectionTitle("مسیر پیشرفت", "با شروع فعالیت‌ها، تصویر واقعی مسیرت اینجا شکل می‌گیرد.")
        PESCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    modifier = Modifier.size(48.dp).clip(CircleShape)
                        .background(PESColors.SoftTeal.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.CheckCircle, null, tint = PESColors.SoftTeal, modifier = Modifier.size(22.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                    Text("هنوز داده‌ای ثبت نشده", color = PESColors.SoftWhite, style = MaterialTheme.typography.titleMedium)
                    Text("هیچ امتیاز یا درصد ساختگی نمایش داده نمی‌شود.", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun FutureSpaces() {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PESSectionTitle("فضاهای زندگی", "بخش‌های اصلی PES در مراحل بعدی فعال می‌شوند.")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FutureTile("برنامه‌ریزی", "در آینده", Modifier.weight(1f))
            FutureTile("یادگیری", "در آینده", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FutureTile("سلامت", "در آینده", Modifier.weight(1f))
            FutureTile("مدیریت مالی", "در آینده", Modifier.weight(1f))
        }
    }
}

@Composable
private fun FutureTile(title: String, status: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(20.dp)).background(PESColors.Surface.copy(alpha = 0.72f))
            .border(1.dp, PESColors.Divider.copy(alpha = 0.65f), RoundedCornerShape(20.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(PESColors.WarmSand.copy(alpha = 0.85f)))
        Text(title, color = PESColors.TextSecondary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(status, color = PESColors.TextMuted, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun CompanionCard() {
    Box(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(PESColors.SurfaceElevated, PESColors.Surface)))
            .border(1.dp, PESColors.TealMuted.copy(alpha = 0.35f), RoundedCornerShape(26.dp))
            .padding(22.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("همراه PES", color = PESColors.SoftTeal, style = MaterialTheme.typography.labelLarge)
            Text("فناوری در خدمت رشد واقعی.", color = PESColors.SoftWhite, style = MaterialTheme.typography.headlineSmall)
            Text(
                "گفت‌وگوی هوشمند پایه با نشست امن در بخش گفت‌وگو در دسترس است؛ همراهی پیشرفته در مراحل بعدی توسعه می‌یابد.",
                color = PESColors.TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun FooterMark() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Text("BUILD WITH PURPOSE  ·  EVOLVE WITH EVIDENCE", color = PESColors.TextMuted, style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Ltr))
    }
}

private fun String.toPersianDigits(): String = map { char ->
    if (char in '0'..'9') ('۰'.code + (char.code - '0'.code)).toChar() else char
}.joinToString("")
