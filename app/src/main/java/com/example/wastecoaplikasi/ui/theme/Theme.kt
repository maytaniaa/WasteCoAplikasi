package com.example.wastecoaplikasi.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.wastecoaplikasi.ui.AlertRed
import com.example.wastecoaplikasi.ui.AmberGold
import com.example.wastecoaplikasi.ui.CreamBg
import com.example.wastecoaplikasi.ui.DarkText
import com.example.wastecoaplikasi.ui.ForestGreen
import com.example.wastecoaplikasi.ui.SageGreen
import com.example.wastecoaplikasi.ui.WasteCoLogoBadge

// Palet Warna Sesuai Figma WasteCo
val CreamBg = Color(0xFFF9F8F3)
val ForestGreen = Color(0xFF3E5A3C)
val SageGreen = Color(0xFFA3B89E)
val SoftSageCard = Color(0xFFD5E0D0)
val AmberGold = Color(0xFFD89B48)
val AlertRed = Color(0xFFEB5E62)
val SoftPinkModal = Color(0xFFF6A6A9)
val DarkText = Color(0xFF1F241F)

@Composable
fun WasteCoLogoBadge(size: Dp = 40.dp) {
    Box(modifier = Modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(SageGreen)
                .border(2.dp, ForestGreen, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Eco,
                contentDescription = "WasteCo Sprout",
                tint = Color.Black,
                modifier = Modifier.size(size * 0.55f)
            )
        }
        Box(
            modifier = Modifier
                .size(size * 0.36f)
                .align(Alignment.TopEnd)
                .clip(CircleShape)
                .background(AmberGold),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Sync,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(size * 0.24f)
            )
        }
    }
}

@Composable
fun WasteCoTopBar(
    onNotificationClick: () -> Unit,
    onProfileClick: () -> Unit
) {
    Surface(
        color = CreamBg,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WasteCoLogoBadge(size = 36.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = ForestGreen, fontWeight = FontWeight.Bold)) { append("Waste") }
                        withStyle(SpanStyle(color = SageGreen, fontWeight = FontWeight.Bold)) { append("Co") }
                    },
                    fontSize = 20.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onNotificationClick) {
                    Icon(Icons.Outlined.NotificationsNone, contentDescription = "Notifications", tint = Color.Black)
                }
                IconButton(onClick = onProfileClick) {
                    Icon(Icons.Outlined.PersonOutline, contentDescription = "Profile", tint = Color.Black)
                }
            }
        }
    }
}

// 4 Kartu Ringkasan Stok Sesuai Figma (Total, Expired Soon, Use Immediately, Good)
@Composable
fun StockSummaryRow(
    total: Int,
    expiredSoon: Int,
    useImmediately: Int,
    good: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SummaryStatBox(Modifier.weight(1f), total.toString(), "Total Stock", Color.White,
            DarkText, true)
        SummaryStatBox(Modifier.weight(1f), expiredSoon.toString(), "Expired Soon",
            AmberGold,
            DarkText, false)
        SummaryStatBox(Modifier.weight(1f), useImmediately.toString(), "Use Immediately",
            AlertRed,
            DarkText, false)
        SummaryStatBox(Modifier.weight(1f), good.toString(), "Good", SageGreen, DarkText, false)
    }
}

@Composable
private fun SummaryStatBox(
    modifier: Modifier,
    count: String,
    label: String,
    bgColor: Color,
    textColor: Color,
    hasBorder: Boolean
) {
    Card(
        modifier = modifier.height(86.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = if (hasBorder) BorderStroke(1.dp, Color.LightGray) else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = count, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = textColor)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = label, fontSize = 10.sp, lineHeight = 12.sp, color = textColor)
        }
    }
}