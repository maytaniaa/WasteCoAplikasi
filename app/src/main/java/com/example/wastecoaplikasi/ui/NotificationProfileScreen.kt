package com.example.wastecoaplikasi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.wastecoaplikasi.data.ExpiryStatus
import com.example.wastecoaplikasi.data.FoodItemEntity
import com.example.wastecoaplikasi.worker.ExpirationCheckWorker

@Composable
fun NotificationScreen(
    foodList: List<FoodItemEntity>,
    onBack: () -> Unit,
    onSeeItems: () -> Unit
) {
    val context = LocalContext.current
    val urgentItems = foodList.filter { it.getStatus() != ExpiryStatus.GOOD }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBg)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text("Notification", fontSize = 20.sp, fontWeight = FontWeight.Bold) //[cite: 5]
            }
            OutlinedButton(
                onClick = {
                    val names = urgentItems.take(2).joinToString(", ") { it.name }.ifBlank { "Tomatoes" }
                    ExpirationCheckWorker.triggerLocalNotification(
                        context,
                        "Don't Let Food Go to Waste!", //[cite: 5]
                        "Some of your food items ($names) are nearing their expiration date." //[cite: 5]
                    )
                },
                shape = RoundedCornerShape(50)
            ) {
                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Test Push H-3", fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("Today", fontWeight = FontWeight.Bold, fontSize = 18.sp) //[cite: 5]
        Spacer(modifier = Modifier.height(10.dp))

        // Kartu Notifikasi sesuai Figma[cite: 5]
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSeeItems() },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(2.dp)
        ) {
            Row(modifier = Modifier.padding(16.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(AmberGold),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, tint = Color.Black)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Don't Let Food Go to Waste!", fontWeight = FontWeight.Bold, fontSize = 15.sp) //[cite: 5]
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Some of your food items (${urgentItems.size} items) are nearing their expiration date. Check your fridge and use them before they go to waste!", //[cite: 5]
                        fontSize = 12.sp,
                        color = Color.DarkGray
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("See items ->", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ForestGreen) //[cite: 5]
                        Text("10.30", fontSize = 11.sp, color = Color.Gray) //[cite: 5]
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    userName: String,
    ecoPoints: Int,
    savedItemsCount: Int
) {
    val cermatPillars = listOf(
        "C – Cek Notifikasi" to "Sistem peringatan otomatis H-3 kedaluwarsa", //[cite: 1]
        "E – Evaluasi Insight" to "$savedItemsCount bahan terselamatkan dari pemborosan", //[cite: 1]
        "R – Rekomendasi Resep" to "Generasi resep AI dari bahan mendekati expired", //[cite: 1]
        "M – Manajemen Stok" to "Tracking inventaris & indikator visual masa simpan", //[cite: 1]
        "A – Achievement Gamifikasi" to "Terkumpul $ecoPoints Eco-Points & Zero-Waste Streak", //[cite: 1]
        "T – Target Perencanaan Belanja" to "Deteksi duplikasi stok & peringatan Overbuying" //[cite: 1]
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Profile & Gamification", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DarkText)
        Spacer(modifier = Modifier.height(14.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = ForestGreen)
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(userName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text("SDGs 12: Responsible Consumption", color = SoftSageCard, fontSize = 12.sp) //[cite: 1]
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("$ecoPoints Eco-Points", color = AmberGold, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                }
                Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = AmberGold, modifier = Modifier.size(48.dp))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("Framework C.E.R.M.A.T", fontWeight = FontWeight.Bold, fontSize = 16.sp) //[cite: 1]
        Spacer(modifier = Modifier.height(8.dp))

        cermatPillars.forEach { (title, desc) ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ForestGreen)
                    Text(desc, fontSize = 12.sp, color = Color.DarkGray)
                }
            }
        }
    }
}