package com.vera.open.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.vera.open.data.business.GeneratedPoster
import com.vera.open.data.model.AutomationScene
import com.vera.open.data.model.BusinessProfile
import com.vera.open.data.model.CustomerInquiry
import com.vera.open.data.model.CustomerReview
import com.vera.open.data.model.DeviceType
import com.vera.open.data.model.ReviewStatus
import com.vera.open.data.model.SmartDevice

/**
 * Full hidden drawer uniting ALL earlier features (while keeping the main screen a pure
 * zero-text ChatGPT Sky Voice Orb):
 * - Tab 0 (Studio): Auto 1080x1350 PNG Poster Generator + Share + Pending Review Approvals
 * - Tab 1 (Home): Smart Home Devices (Lights/Locks/AC/Cams/Plugs) + Quick Scenes
 * - Tab 2 (Growth): Customer Chats + AI Search Readiness Score Checklist
 */
@Composable
fun BusinessAutoPanel(
    profile: BusinessProfile,
    devices: List<SmartDevice>,
    scenes: List<AutomationScene>,
    reviews: List<CustomerReview>,
    inquiries: List<CustomerInquiry>,
    latestPoster: GeneratedPoster?,
    isGeneratingPoster: Boolean,
    onGeneratePoster: (title: String, badge: String, caption: String) -> Unit,
    onSharePoster: (GeneratedPoster) -> Unit,
    onApproveAndSendReview: (CustomerReview) -> Unit,
    onToggleDevice: (String) -> Unit,
    onRunScene: (String) -> Unit,
    onResolveInquiry: (CustomerInquiry) -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("Weekend Mega Sale") }
    var badge by remember { mutableStateOf("20% OFF") }
    var caption by remember { mutableStateOf("Limited-time store offer! Message on WhatsApp for fast pickup.") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Storefront, null, tint = Color(0xFFFFB733))
            Spacer(Modifier.width(8.dp))
            Column {
                Text("Vera Command Studio", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text("${profile.name} · SEO ${profile.aiSearchScore}%", style = MaterialTheme.typography.labelMedium, color = Color(0xFF9FB4BC))
            }
        }

        TabRow(selectedTabIndex = activeTab, containerColor = Color.Transparent) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Posters", maxLines = 1) })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Smart Home", maxLines = 1) })
            Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Chats & SEO", maxLines = 1) })
        }

        when (activeTab) {
            0 -> {
                Surface(
                    color = Color(0xFF0E1D24),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFFFFB733).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Poster Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = badge, onValueChange = { badge = it }, label = { Text("Offer Badge") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = caption, onValueChange = { caption = it }, label = { Text("Caption") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(onClick = { onGeneratePoster(title, badge, caption) }, enabled = !isGeneratingPoster, modifier = Modifier.weight(1f)) {
                                if (isGeneratingPoster) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                else Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Create Poster")
                            }
                            if (latestPoster != null) {
                                OutlinedButton(onClick = { onSharePoster(latestPoster) }) {
                                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share")
                                }
                            }
                        }
                        if (latestPoster != null) {
                            val bmp = remember(latestPoster.localPath) { runCatching { BitmapFactory.decodeFile(latestPoster.localPath) }.getOrNull() }
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = latestPoster.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(12.dp))
                                )
                            }
                        }
                    }
                }
                val pending = reviews.filter { it.status == ReviewStatus.PENDING }
                Text("Review Approvals (${pending.size})", style = MaterialTheme.typography.labelLarge, color = Color.White)
                LazyColumn(modifier = Modifier.height(140.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(pending, key = { it.id }) { rev ->
                        Surface(color = Color(0xFF0E1D24), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${rev.author} · ${rev.rating}★", style = MaterialTheme.typography.labelLarge, color = Color(0xFFFFB733))
                                Text(rev.aiDraftReply, style = MaterialTheme.typography.bodySmall, color = Color(0xFFDAE6EA), maxLines = 2)
                                Button(onClick = { onApproveAndSendReview(rev) }, modifier = Modifier.align(Alignment.End)) {
                                    Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Approve & Send")
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                Text("Quick Scenes", style = MaterialTheme.typography.labelLarge, color = Color.White)
                LazyColumn(modifier = Modifier.height(140.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(scenes, key = { it.id }) { sc ->
                        Surface(color = Color(0xFF0E1D24), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sc.name, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                    Text(sc.triggerSummary, style = MaterialTheme.typography.labelMedium, color = Color(0xFF9FB4BC))
                                }
                                Button(onClick = { onRunScene(sc.id) }) {
                                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                                    Text("Run")
                                }
                            }
                        }
                    }
                }
                Text("Smart Home Devices (${devices.size})", style = MaterialTheme.typography.labelLarge, color = Color.White)
                LazyColumn(modifier = Modifier.height(210.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(devices, key = { it.id }) { dev ->
                        Surface(color = Color(0xFF0E1D24), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.name, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                    Text("${dev.room} · ${dev.type.name}", style = MaterialTheme.typography.labelMedium, color = Color(0xFF9FB4BC))
                                }
                                Switch(
                                    checked = if (dev.type == DeviceType.LOCK) dev.isLocked else dev.isOn,
                                    onCheckedChange = { onToggleDevice(dev.id) }
                                )
                            }
                        }
                    }
                }
            }

            2 -> {
                Surface(color = Color(0xFF0E1D24), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("AI Search / Maps Readiness", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            Text("${profile.aiSearchScore}%", style = MaterialTheme.typography.labelLarge, color = Color(0xFF42F5D7))
                        }
                        LinearProgressIndicator(
                            progress = { profile.aiSearchScore / 100f },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp))
                        )
                    }
                }
                Text("Customer Inquiries (${inquiries.count { !it.resolved }} open)", style = MaterialTheme.typography.labelLarge, color = Color.White)
                LazyColumn(modifier = Modifier.height(250.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(inquiries, key = { it.id }) { inq ->
                        Surface(color = Color(0xFF0E1D24), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${inq.customerName} · ${inq.intent.name}", style = MaterialTheme.typography.labelLarge, color = Color(0xFF38BDF8))
                                Text(inq.message, style = MaterialTheme.typography.bodySmall, color = Color(0xFFDAE6EA), maxLines = 2)
                                if (!inq.resolved) {
                                    Button(onClick = { onResolveInquiry(inq) }, modifier = Modifier.align(Alignment.End)) {
                                        Text("Approve & Send")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}
