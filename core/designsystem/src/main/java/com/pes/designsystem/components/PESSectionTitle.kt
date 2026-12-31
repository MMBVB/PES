package com.pes.designsystem.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pes.designsystem.theme.PESColors

@Composable
fun PESSectionTitle(title: String, subtitle: String? = null) {
    Column {
        Text(text = title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = PESColors.SoftWhite)
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            Text(text = subtitle, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = PESColors.TextSecondary)
        }
    }
}
