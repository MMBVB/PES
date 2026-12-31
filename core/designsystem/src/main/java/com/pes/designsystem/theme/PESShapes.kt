package com.pes.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object PESShapes {
    val small = RoundedCornerShape(12.dp)
    val medium = RoundedCornerShape(18.dp)
    val large = RoundedCornerShape(26.dp)
    val extraLarge = RoundedCornerShape(32.dp)
}

val PESMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = PESShapes.small,
    medium = PESShapes.medium,
    large = PESShapes.large,
    extraLarge = PESShapes.extraLarge
)
