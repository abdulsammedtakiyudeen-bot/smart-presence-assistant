package com.takiyudeen.smartpresenceassistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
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
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = PremiumMint)
            }
            Column {
                Text("Premium membership", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("A little more from Smart Presence", color = PremiumMuted, fontSize = 13.sp)
            }
        }

        Surface(
            color = PremiumPanel,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, PremiumMint.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("3 DAYS FREE", color = PremiumMint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Start your free trial",
                    color = Color.White,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Explore Premium before your paid plan begins.",
                    color = PremiumMuted,
                    fontSize = 14.sp
                )
                Text(
                    "The 3-day trial is available to eligible new accounts. Eligibility will be checked when secure checkout is connected.",
                    color = PremiumMuted,
                    fontSize = 12.sp
                )
            }
        }

        Text("Choose your plan", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)

        PlanOption(
            title = "Monthly",
            price = "$1.50",
            period = "per month",
            selected = selectedPlan == "MONTHLY",
            onClick = { selectedPlan = "MONTHLY" }
        )
        PlanOption(
            title = "Yearly",
            price = "$18",
            period = "per year",
            supporting = "Billed yearly",
            selected = selectedPlan == "YEARLY",
            onClick = { selectedPlan = "YEARLY" }
        )

        Surface(color = PremiumPanel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PremiumMint)
                Text(
                    if (selectedPlan == "YEARLY") "Selected plan: $18 billed yearly." else "Selected plan: $1.50 billed monthly.",
                    color = Color.White,
                    fontSize = 13.sp
                )
            }
        }

        Button(
            onClick = { checkoutNotice = true },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PremiumMint, contentColor = PremiumNavy)
        ) {
            Text("Continue", fontWeight = FontWeight.Bold)
        }

        if (checkoutNotice) {
            Text(
                "Secure checkout is not connected yet. No payment or trial has started. Membership activation will be added during the backend phase.",
                color = PremiumMuted,
                fontSize = 12.sp
            )
        }

        Spacer(Modifier.weight(1f))
        Text(
            "You can review your selected plan here. Payments, renewals and trial activation are not active yet.",
            color = PremiumMuted,
            fontSize = 11.sp
        )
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
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(period, color = PremiumMuted, fontSize = 12.sp)
                if (supporting.isNotBlank()) Text(supporting, color = PremiumMint, fontSize = 11.sp)
            }
            Text(price, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(10.dp))
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(selectedColor = PremiumMint, unselectedColor = PremiumMuted)
            )
        }
    }
}
