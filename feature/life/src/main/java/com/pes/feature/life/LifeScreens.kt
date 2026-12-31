package com.pes.feature.life

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.pes.designsystem.components.PESCard
import com.pes.designsystem.components.PESSectionTitle
import com.pes.designsystem.theme.PESColors

@Composable
fun LifeScreen() {
    Column(Modifier.fillMaxSize().background(PESColors.MidnightNavy).padding(horizontal = 20.dp).padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 20.dp, bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("حوزه‌های زندگی", color = PESColors.SoftWhite, style = MaterialTheme.typography.headlineMedium)
            Text("نقشه‌ای برای بخش‌های مختلف زندگی؛ هنوز هیچ ابزار مدیریتی در این حوزه‌ها فعال نشده است.", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
        PESSectionTitle("فضاهای PES", "این بخش‌ها در مراحل بعدی و به‌صورت واقعی توسعه پیدا می‌کنند.")
        LifeTile("برنامه‌ریزی و زمان", "ابزارهای برنامه‌ریزی هنوز فعال نیستند.", Icons.Filled.AccessTime)
        LifeTile("یادگیری و تحصیل", "فضای یادگیری در نقشه راه محصول قرار دارد.", Icons.Filled.Info)
        LifeTile("سلامت و تناسب اندام", "هیچ داده سلامت یا اتصال پزشکی ثبت نشده است.", Icons.Filled.CheckCircle)
        LifeTile("مالی و شغلی", "ابزار مالی یا شغلی در این نسخه وجود ندارد.", Icons.Filled.Settings)
    }
}

@Composable
fun ProgressScreen() {
    Column(Modifier.fillMaxSize().background(PESColors.MidnightNavy).padding(horizontal = 20.dp).padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 20.dp, bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("پیشرفت من", color = PESColors.SoftWhite, style = MaterialTheme.typography.headlineMedium)
        PESCard(Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.CheckCircle, null, tint = PESColors.SoftTeal)
            Text("هنوز داده‌ای برای تحلیل وجود ندارد", color = PESColors.SoftWhite, style = MaterialTheme.typography.titleMedium)
            Text("وقتی اهداف و فعالیت‌های واقعی ثبت شوند، این بخش می‌تواند روند پیشرفت را نمایش دهد. در حال حاضر هیچ امتیاز، درصد یا نمودار ساختگی نمایش داده نمی‌شود.", color = PESColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun LifeTile(title: String, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(PESColors.Surface).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(icon, null, tint = PESColors.SoftTeal)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = PESColors.SoftWhite, style = MaterialTheme.typography.titleMedium)
            Text(description, color = PESColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            Text("در حال توسعه", color = PESColors.WarmSand, style = MaterialTheme.typography.labelSmall)
        }
    }
}
