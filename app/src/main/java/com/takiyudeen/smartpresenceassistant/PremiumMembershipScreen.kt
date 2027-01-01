package com.takiyudeen.smartpresenceassistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PremiumNavy = Color(0xFF05070B)
private val PremiumPanel = Color(0xFF151A23)
private val PremiumMint = Color(0xFF3988FF)
private val PremiumMuted = Color(0xFFA5AFBF)

@Composable
fun PremiumMembershipScreen(modifier: Modifier = Modifier, onBack: () -> Unit) {
    var selectedPlan by remember { mutableStateOf("YEARLY") }
    var notice by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize().background(PremiumNavy).verticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(onClick = onBack, shape = RoundedCornerShape(14.dp), color = PremiumPanel) {
                Text("‹", Modifier.padding(horizontal = 15.dp, vertical = 5.dp), color = Color.White, fontSize = 30.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column { Text("Smart Presence Premium", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("More control. Fewer interruptions.", color = PremiumMuted, fontSize = 12.sp) }
        }
        Surface(color = Color(0xFF10284B), shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, PremiumMint.copy(alpha = .55f)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, null, tint = PremiumMint, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp)); Text("PREMIUM", color = PremiumMint, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                }
                Text("Your calls. Your time. Your rules.", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Unlock the advanced Smart Presence caller experience.", color = PremiumMuted, fontSize = 14.sp)
                Surface(color = PremiumMint, shape = RoundedCornerShape(12.dp)) {
                    Text("3-DAY FREE TRIAL*", Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                        color = Color(0xFF06152B), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
        Surface(color = PremiumPanel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("MEMBERSHIP STATUS", color = PremiumMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("Billing not connected", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("Your current subscription will appear here when secure billing is integrated.", color = PremiumMuted, fontSize = 13.sp)
            }
        }
        Text("Planned Premium benefits", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        listOf("Ad-free experience", "Advanced Caller Assistant", "Smart availability automation",
            "Custom call and message rules", "Advanced spam protection", "Detailed activity reports",
            "Premium themes and personalisation").forEach { feature ->
            Surface(color = PremiumPanel, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, null, tint = PremiumMint, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(12.dp)); Text(feature, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Text("Choose your plan", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        listOf(Triple("MONTHLY", "$1.50", "per month"), Triple("YEARLY", "$18", "per year · billed annually")).forEach { plan ->
            val selected = selectedPlan == plan.first
            Surface(color = if (selected) Color(0xFF10284B) else PremiumPanel,
                border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) PremiumMint else PremiumMuted.copy(alpha = .2f)),
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().clickable { selectedPlan = plan.first; notice = false }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(plan.first.lowercase().replaceFirstChar { it.uppercase() }, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(plan.third, color = PremiumMuted, fontSize = 12.sp) }
                    Text(plan.second, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp)); RadioButton(selected, { selectedPlan = plan.first; notice = false })
                }
            }
        }
        Button(onClick = { notice = true }, modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = PremiumMint, contentColor = Color(0xFF06152B))) {
            Text("Continue", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        if (notice) Text("Subscriptions are not connected yet. No payment or trial has started. Your selection is only a preview.",
            color = PremiumMuted, fontSize = 12.sp)
        Text("*The 3-day trial is subject to eligibility and will only begin after secure subscription billing is connected.",
            color = PremiumMuted, fontSize = 11.sp)
        Text("Basic calling, messaging and call history will remain available without a Premium subscription.",
            color = PremiumMuted, fontSize = 12.sp)
    }
}
