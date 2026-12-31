package com.takiyudeen.smartpresenceassistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PremiumNavy = Color(0xFF101A2C)
private val PremiumPanel = Color(0xFF1B2940)
private val PremiumMint = Color(0xFF55D6B0)
private val PremiumMuted = Color(0xFF9BAAC0)

@Composable
fun PremiumMembershipScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    var selectedPlan by remember { mutableStateOf("YEARLY") }
    var checkoutNotice by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = PremiumMint)
            }
            Column {
                Text("Premium membership", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("Simple plans. More control.", color = PremiumMuted, fontSize = 13.sp)
            }
        }

        Surface(
            color = PremiumPanel,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, PremiumMint.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("CURRENT MEMBERSHIP", color = PremiumMint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("Free plan", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Premium is not active on this account.", color = PremiumMuted, fontSize = 13.sp)
                HorizontalDivider(color = PremiumMuted.copy(alpha = 0.25f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Free trial status", color = PremiumMuted, modifier = Modifier.weight(1f), fontSize = 13.sp)
                    Text("Not started", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }

        Surface(
            color = PremiumPanel,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, PremiumMint.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("3 DAYS FREE", color = PremiumMint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Try Premium free", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Eligible new accounts can receive a 3-day trial before the selected paid plan begins.",
                    color = PremiumMuted,
                    fontSize = 13.sp
                )
            }
        }

        Text("Choose your plan", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)

        Text("What Premium is planned to include", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(
            "Your everyday presence tools stay available on the Free plan. These optional enhancements are planned for Premium.",
            color = PremiumMuted,
            fontSize = 12.sp
        )
        PremiumFeatureCatalogue.plannedFeatures.forEach { feature ->
            PremiumFeatureRow(feature)
        }


        PlanOption(
            title = "Monthly",
            price = "$1.50",
            period = "per month",
            selected = selectedPlan == "MONTHLY",
            onClick = { selectedPlan = "MONTHLY"; checkoutNotice = false }
        )
        PlanOption(
            title = "Yearly",
            price = "$18",
            period = "per year",
            supporting = "Billed once a year",
            selected = selectedPlan == "YEARLY",
            onClick = { selectedPlan = "YEARLY"; checkoutNotice = false }
        )

        Surface(color = PremiumPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PremiumMint)
                Text(
                    if (selectedPlan == "YEARLY") "Selected: $18 per year." else "Selected: $1.50 per month.",
                    color = Color.White,
                    fontSize = 13.sp
                )
            }
        }

        Button(
            onClick = { checkoutNotice = true },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PremiumMint, contentColor = PremiumNavy)
        ) {
            Text("Continue", fontWeight = FontWeight.Bold)
        }

        if (checkoutNotice) {
            Text(
                "Secure checkout is not connected yet. No payment will be taken and no trial will start. Your selection has not activated Premium.",
                color = PremiumMuted,
                fontSize = 12.sp
            )
        }

        Surface(color = PremiumPanel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Subscription management", color = Color.White, fontWeight = FontWeight.Bold)
                Text("No active subscription", color = PremiumMint, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(
                    "When subscriptions are connected, this section will show your plan, renewal date and cancellation options.",
                    color = PremiumMuted,
                    fontSize = 12.sp
                )
            }
        }

        Text(
            "Plan selection is for preview only. Trial eligibility, payments, renewals and subscription changes will be handled securely after backend integration.",
            color = PremiumMuted,
            fontSize = 11.sp
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PlanOption(
    title: String,
    price: String,
    period: String,
    supporting: String = "",
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) PremiumMint.copy(alpha = 0.12f) else PremiumPanel,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) PremiumMint else PremiumMuted.copy(alpha = 0.25f)
        ),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(period, color = PremiumMuted, fontSize = 12.sp)
                if (supporting.isNotBlank()) Text(supporting, color = PremiumMint, fontSize = 11.sp)
            }
            Text(price, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(selectedColor = PremiumMint, unselectedColor = PremiumMuted)
            )
        }
    }
}

@Composable
private fun PremiumFeatureRow(feature: PremiumFeatureInfo) {
    Surface(
        color = PremiumPanel,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, PremiumMuted.copy(alpha = 0.2f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Icon(Icons.Default.Lock, contentDescription = "Premium feature", tint = PremiumMint)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(feature.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(feature.description, color = PremiumMuted, fontSize = 12.sp)
            }
            Text("Premium", color = PremiumMint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

