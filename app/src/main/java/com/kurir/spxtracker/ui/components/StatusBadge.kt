package com.kurir.spxtracker.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kurir.spxtracker.data.local.StatusKlaim

/**
 * Badge status klaim paket dengan kontras tinggi agar mudah dibaca di lapangan.
 */
@Composable
fun StatusBadge(
    status: StatusKlaim,
    modifier: Modifier = Modifier
) {
    val (label, containerColor, contentColor) = when (status) {
        StatusKlaim.TERKIRIM -> Triple(
            "Terkirim",
            Color(0xFFDDF5E4),
            Color(0xFF0E6027)
        )

        StatusKlaim.DIKLAIM -> Triple(
            "Diklaim",
            Color(0xFFFDE2DF),
            Color(0xFFA61B1B)
        )

        StatusKlaim.BANDING_SELESAI -> Triple(
            "Banding Selesai",
            Color(0xFFDCEBFE),
            Color(0xFF0F4C81)
        )
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Text(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
