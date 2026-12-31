package com.takiyudeen.smartpresenceassistant

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Reusable presentation gate for optional Premium enhancements.
 * Pass only an entitlement snapshot verified by the trusted backend.
 * This UI gate is not a security boundary; backend operations must also
 * enforce entitlement checks when protected data or actions are involved.
 */
@Composable
fun PremiumFeatureGate(
    feature: PremiumFeature,
    access: PremiumAccessSnapshot,
    onUpgrade: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (access.canAccess(feature)) {
        content()
        return
    }

    val info = PremiumFeatureCatalogue.plannedFeatures.first { it.feature == feature }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color(0xFF1B2940),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF55D6B0).copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFF55D6B0))
                Text(info.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Text(info.description, color = Color(0xFF9BAAC0), fontSize = 13.sp)
            Text("Included with Premium", color = Color(0xFF55D6B0), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Button(
                onClick = onUpgrade,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF55D6B0), contentColor = Color(0xFF101A2C)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("View Premium plans", fontWeight = FontWeight.Bold)
            }
        }
    }
}
