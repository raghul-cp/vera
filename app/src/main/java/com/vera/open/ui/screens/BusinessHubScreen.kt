package com.vera.open.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vera.open.data.model.CampaignPost
import com.vera.open.data.model.PostStatus
import com.vera.open.data.model.ReviewStatus
import com.vera.open.ui.VeraUiState
import com.vera.open.ui.components.SectionHeader
import com.vera.open.ui.components.StatusPill
import com.vera.open.ui.components.TrendSparkline
import com.vera.open.ui.components.VeraCard
import com.vera.open.ui.theme.VeraAmber
import com.vera.open.ui.theme.VeraCoral
import com.vera.open.ui.theme.VeraEmerald
import com.vera.open.ui.theme.VeraSky

@Composable
fun BusinessHubScreen(
    uiState: VeraUiState,
    onRegenerateReviewDraft: (String) -> Unit,
    onUpdateReviewDraft: (String, String) -> Unit,
    onApproveAndPostReview: (String) -> Unit,
    onResolveInquiry: (String) -> Unit,
    onToggleEscalateInquiry: (String) -> Unit,
    onCreatePost: (String, String, String) -> Unit,
    onUpdatePostAdjustments: (String, Float, Float, Float) -> Unit,
    onUpdatePostPhoto: (String, String) -> Unit,
    onPublishPost: (String) -> Unit,
    onToggleCheck: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Reviews", "Chats", "Studio", "Insights")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Business Growth Hub", style = MaterialTheme.typography.titleLarge)
                        Text(
                            uiState.snapshot.profile.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        label = "SEO ${uiState.snapshot.profile.aiSearchScore}%",
                        color = VeraAmber
                    )
                }
                TabRow(selectedTabIndex = selectedTab) {
                    tabs.forEachIndexed { idx, title ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(title, maxLines = 1) }
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> ReviewsTab(uiState, onRegenerateReviewDraft, onUpdateReviewDraft, onApproveAndPostReview)
            1 -> ChatsTab(uiState, onResolveInquiry, onToggleEscalateInquiry)
            2 -> StudioTab(uiState, onCreatePost, onUpdatePostAdjustments, onUpdatePostPhoto, onPublishPost)
            3 -> InsightsTab(uiState, onToggleCheck)
        }
    }
}

@Composable
private fun ReviewsTab(
    uiState: VeraUiState,
    onRegenerate: (String) -> Unit,
    onUpdateDraft: (String, String) -> Unit,
    onApprovePost: (String) -> Unit
) {
    val reviews = uiState.snapshot.reviews
    val avgRating = if (reviews.isEmpty()) 0f else reviews.map { it.rating }.average().toFloat()
    val pendingCount = reviews.count { it.status == ReviewStatus.PENDING }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            VeraCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Customer Reputation", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("%.1f".format(avgRating), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Rounded.Star, null, tint = VeraAmber)
                        }
                        Text("Replies require your approval before posting.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(
                        label = if (pendingCount > 0) "$pendingCount Pending" else "All Caught Up",
                        color = if (pendingCount > 0) VeraAmber else VeraEmerald
                    )
                }
            }
        }

        items(reviews, key = { it.id }) { rev ->
            VeraCard(highlightBorder = rev.status == ReviewStatus.PENDING && rev.rating <= 3) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(rev.author, style = MaterialTheme.typography.titleMedium)
                            Text("${rev.platform} · ${rev.timestampLabel}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            label = "${rev.rating} ★ · ${rev.status.name}",
                            color = when {
                                rev.status == ReviewStatus.POSTED -> VeraEmerald
                                rev.rating <= 2 -> VeraCoral
                                else -> VeraAmber
                            }
                        )
                    }
                    Text("\"${rev.comment}\"", style = MaterialTheme.typography.bodyLarge)

                    if (rev.status == ReviewStatus.POSTED) {
                        Surface(
                            color = VeraEmerald.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Published Reply", style = MaterialTheme.typography.labelMedium, color = VeraEmerald)
                                Spacer(Modifier.height(4.dp))
                                Text(rev.postedReply, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = rev.aiDraftReply,
                            onValueChange = { onUpdateDraft(rev.id, it) },
                            label = { Text("AI Draft Reply (Editable)") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            OutlinedButton(onClick = { onRegenerate(rev.id) }) {
                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Redraft")
                            }
                            Button(onClick = { onApprovePost(rev.id) }) {
                                Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Approve & Post")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatsTab(
    uiState: VeraUiState,
    onResolve: (String) -> Unit,
    onEscalate: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Customer Inquiries",
                subtitle = "Instant AI drafts with smart manager escalation"
            )
        }
        items(uiState.snapshot.inquiries, key = { it.id }) { inq ->
            VeraCard(highlightBorder = inq.needsEscalation) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(inq.customerName, style = MaterialTheme.typography.titleMedium)
                            Text("${inq.channel} · ${inq.timestampLabel}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            label = when {
                                inq.resolved -> "Resolved"
                                inq.needsEscalation -> "Escalated"
                                else -> inq.intent.name
                            },
                            color = when {
                                inq.resolved -> VeraEmerald
                                inq.needsEscalation -> VeraCoral
                                else -> VeraSky
                            }
                        )
                    }
                    Text(inq.message, style = MaterialTheme.typography.bodyLarge)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Suggested Reply", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(inq.aiDraftReply, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (!inq.resolved) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            OutlinedButton(onClick = { onEscalate(inq.id) }) {
                                Icon(Icons.Rounded.Flag, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (inq.needsEscalation) "Unflag" else "Escalate")
                            }
                            Button(onClick = { onResolve(inq.id) }) {
                                Text("Approve & Send")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioTab(
    uiState: VeraUiState,
    onCreatePost: (String, String, String) -> Unit,
    onAdjust: (String, Float, Float, Float) -> Unit,
    onPhotoSelected: (String, String) -> Unit,
    onPublish: (String) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Offers & Photo Studio",
                subtitle = "Enhance lighting/contrast & optimize AI-search captions",
                trailing = {
                    Button(onClick = { showCreate = true }) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            )
        }
        items(uiState.snapshot.posts, key = { it.id }) { post ->
            CampaignPostCard(
                post = post,
                onAdjust = { b, c, s -> onAdjust(post.id, b, c, s) },
                onPhotoSelected = { uri -> onPhotoSelected(post.id, uri) },
                onPublish = { onPublish(post.id) }
            )
        }
    }

    if (showCreate) {
        var title by remember { mutableStateOf("") }
        var offerTag by remember { mutableStateOf("20% OFF") }
        var caption by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create Offer Post") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Post Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = offerTag,
                        onValueChange = { offerTag = it },
                        label = { Text("Offer Badge") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        label = { Text("Caption (leave blank for AI draft)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreatePost(title, caption, offerTag)
                        showCreate = false
                    },
                    enabled = title.isNotBlank()
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun CampaignPostCard(
    post: CampaignPost,
    onAdjust: (Float, Float, Float) -> Unit,
    onPhotoSelected: (String) -> Unit,
    onPublish: () -> Unit
) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onPhotoSelected(uri.toString())
    }
    val matrix = remember(post.brightnessAdjust, post.contrastAdjust, post.saturationAdjust) {
        val sat = ColorMatrix().apply { setToSaturation(post.saturationAdjust) }
        val c = post.contrastAdjust
        val b = post.brightnessAdjust * 255f
        val t = (-0.5f * c + 0.5f) * 255f + b
        val bc = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        bc.timesAssign(sat)
        bc
    }

    val bitmap = remember(post.photoUri) {
        post.photoUri?.let { uriStr ->
            runCatching {
                val uri = android.net.Uri.parse(uriStr)
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
    }

    VeraCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(post.title, style = MaterialTheme.typography.titleMedium)
                    Text(post.scheduledFor, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusPill(
                    label = post.offerTag,
                    color = if (post.status == PostStatus.PUBLISHED) VeraEmerald else VeraAmber
                )
            }

            // Live Photo Enhancement Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF14524A),
                                Color(0xFF287D70),
                                Color(0xFFD8962C)
                            )
                        )
                    )
                    .clickable { picker.launch("image/*") },
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = post.title,
                        contentScale = ContentScale.Crop,
                        colorFilter = ColorFilter.colorMatrix(matrix),
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.PhotoLibrary, null, tint = Color.White, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.height(4.dp))
                        Text("Tap to pick photo (live enhance preview)", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        Text(
                            "Lighting ${"%+.0f".format(post.brightnessAdjust * 100)} · Contrast ${"%.2f".format(post.contrastAdjust)}x",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // Photo sliders
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Light", modifier = Modifier.width(56.dp), style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = post.brightnessAdjust,
                    onValueChange = { onAdjust(it, post.contrastAdjust, post.saturationAdjust) },
                    valueRange = -0.25f..0.25f,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Contrast", modifier = Modifier.width(56.dp), style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = post.contrastAdjust,
                    onValueChange = { onAdjust(post.brightnessAdjust, it, post.saturationAdjust) },
                    valueRange = 0.8f..1.5f,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(post.caption, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (post.status == PostStatus.PUBLISHED) {
                    StatusPill(label = "Published", color = VeraEmerald)
                } else {
                    Button(onClick = onPublish) {
                        Icon(Icons.Rounded.Publish, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Publish Update")
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightsTab(
    uiState: VeraUiState,
    onToggleCheck: (String) -> Unit
) {
    val profile = uiState.snapshot.profile
    val insights = uiState.snapshot.insights

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            VeraCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("AI Search & Maps Readiness", style = MaterialTheme.typography.titleMedium)
                            Text("Optimize profile visibility on Google & AI search", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${profile.aiSearchScore}%", style = MaterialTheme.typography.headlineMedium, color = VeraEmerald, fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(
                        progress = { profile.aiSearchScore / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp))
                    )
                    TrendSparkline(
                        values = listOf(4.1f, 4.3f, 4.2f, 4.5f, 4.6f, 4.7f, 4.8f),
                        lineColor = VeraEmerald,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    )
                }
            }
        }

        items(insights, key = { it.id }) { ins ->
            VeraCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ins.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(ins.metricValue, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(ins.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(label = ins.deltaLabel, color = VeraSky)
                }
            }
        }

        item {
            SectionHeader(
                title = "Optimization Checklist",
                subtitle = "Tap items to update profile readiness score"
            )
        }

        items(profile.checks, key = { it.id }) { chk ->
            VeraCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleCheck(chk.id) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = chk.completed, onCheckedChange = { onToggleCheck(chk.id) })
                    Column(modifier = Modifier.weight(1f)) {
                        Text(chk.title, style = MaterialTheme.typography.titleMedium)
                        Text(chk.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("+${chk.points}", style = MaterialTheme.typography.labelLarge, color = VeraAmber)
                }
            }
        }
    }
}
