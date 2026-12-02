package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.GymMember
import com.example.domain.model.MembershipStatus
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DeepGreenContainer
import com.example.ui.theme.DeepPurpleContainer
import com.example.ui.theme.ElectricGreen
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.ChartPoint
import com.example.util.KolkataTime
import com.example.util.QrGenerator
import java.io.File

@Composable
fun GymKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val cardMod = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else modifier

    Card(
        modifier = cardMod,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.12f),
                            CharcoalSurface
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun StatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun MembershipStatusBadge(statusRaw: String, expiryIso: String) {
    val status = MembershipStatus.fromRaw(statusRaw)
    val expiringSoon = status == MembershipStatus.ACTIVE && KolkataTime.isExpiringWithin7Days(expiryIso)
    val expired = status == MembershipStatus.EXPIRED || (status == MembershipStatus.ACTIVE && KolkataTime.isExpired(expiryIso))
    when {
        expired -> StatusBadge("EXPIRED", CrimsonContainer, CrimsonError)
        status == MembershipStatus.PENDING -> StatusBadge("PENDING", AmberContainer, AmberWarning)
        expiringSoon -> {
            val days = KolkataTime.daysUntilExpiry(expiryIso)
            val label = if (days == 0L) "EXPIRES TODAY" else "EXPIRING ${days}D"
            StatusBadge(label, AmberContainer, AmberWarning)
        }
        else -> StatusBadge("ACTIVE", DeepGreenContainer, ElectricGreen)
    }
}

@Composable
fun MemberAvatar(
    name: String,
    photoUri: String?,
    size: Dp = 48.dp,
    accentColor: Color = ElectricPurple
) {
    val initials = name.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "GM" }

    val model: Any? = remember(photoUri) {
        when {
            photoUri.isNullOrBlank() -> null
            photoUri.startsWith("/") -> File(photoUri).takeIf { it.exists() }
            else -> photoUri
        }
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(DeepPurpleContainer, CharcoalElevated)
                )
            )
            .border(1.5.dp, accentColor.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = "$name profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = NeonViolet
            )
        }
    }
}

@Composable
fun MembershipGrowthChart(
    points: List<ChartPoint>,
    modifier: Modifier = Modifier
) {
    var playAnim by remember { mutableStateOf(false) }
    LaunchedEffect(points) { playAnim = true }
    val progress by animateFloatAsState(
        targetValue = if (playAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 700),
        label = "growthChartAnim"
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(1.dp, CharcoalBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Membership Growth",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "New registrations (Last 6 months)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                StatusBadge(
                    text = "${points.sumOf { it.value.toInt() }} JOINED",
                    containerColor = DeepPurpleContainer,
                    contentColor = NeonViolet
                )
            }

            if (points.isEmpty()) {
                Text("No registration trend yet", color = TextMuted, style = MaterialTheme.typography.bodySmall)
            } else {
                val maxVal = (points.maxOfOrNull { it.value } ?: 1.0).coerceAtLeast(4.0)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val stepX = if (points.size > 1) w / (points.size - 1) else w
                    val path = Path()
                    val fillPath = Path()

                    val coords = points.mapIndexed { idx, pt ->
                        val x = if (points.size == 1) w / 2f else idx * stepX
                        val normY = ((pt.value / maxVal) * progress).toFloat().coerceIn(0f, 1f)
                        val y = h - 16f - normY * (h - 32f)
                        Offset(x, y)
                    }

                    // Horizontal subtle grid lines
                    for (i in 0..2) {
                        val gridY = 16f + i * ((h - 32f) / 2f)
                        drawLine(
                            color = CharcoalBorder.copy(alpha = 0.5f),
                            start = Offset(0f, gridY),
                            end = Offset(w, gridY),
                            strokeWidth = 1.5f
                        )
                    }

                    coords.forEachIndexed { idx, pt ->
                        if (idx == 0) {
                            path.moveTo(pt.x, pt.y)
                            fillPath.moveTo(pt.x, h - 16f)
                            fillPath.lineTo(pt.x, pt.y)
                        } else {
                            path.lineTo(pt.x, pt.y)
                            fillPath.lineTo(pt.x, pt.y)
                        }
                    }
                    if (coords.isNotEmpty()) {
                        fillPath.lineTo(coords.last().x, h - 16f)
                        fillPath.close()
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(ElectricPurple.copy(alpha = 0.35f), Color.Transparent)
                            )
                        )
                        drawPath(
                            path = path,
                            color = NeonViolet,
                            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        coords.forEach { pt ->
                            drawCircle(color = ObsidianBlack, radius = 9f, center = pt)
                            drawCircle(color = ElectricGreen, radius = 6f, center = pt)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    points.forEach { pt ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = pt.value.toInt().toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricGreen
                            )
                            Text(
                                text = pt.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RevenueAnalyticsChart(
    points: List<ChartPoint>,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    var playAnim by remember { mutableStateOf(false) }
    LaunchedEffect(points) { playAnim = true }
    val progress by animateFloatAsState(
        targetValue = if (playAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 700),
        label = "revenueChartAnim"
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(1.dp, CharcoalBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                StatusBadge(
                    text = KolkataTime.formatInr(points.sumOf { it.value }),
                    containerColor = DeepGreenContainer,
                    contentColor = ElectricGreen
                )
            }

            if (points.isNotEmpty()) {
                val maxVal = (points.maxOfOrNull { maxOf(it.value, it.secondaryValue) } ?: 1.0).coerceAtLeast(500.0)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val slotW = size.width / points.size
                    val barW = (slotW * 0.45f).coerceAtMost(36f)
                    val maxBarH = size.height - 16f

                    points.forEachIndexed { idx, pt ->
                        val centerX = idx * slotW + slotW / 2f
                        val barH = ((pt.value / maxVal) * maxBarH * progress).toFloat().coerceAtLeast(6f)
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(ElectricGreen, ElectricPurple)
                            ),
                            topLeft = Offset(centerX - barW / 2f, size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    points.forEach { pt ->
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(1.dp, CharcoalBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_members_1796242447664),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Text(title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun QrPassDialog(
    member: GymMember,
    gymName: String,
    onDismiss: () -> Unit
) {
    val qrBitmap = remember(member.memberCode) {
        QrGenerator.generateQrBitmap(member.memberCode, 520)
    }
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
            border = BorderStroke(1.5.dp, ElectricPurple.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.QrCode2, contentDescription = null, tint = ElectricGreen)
                        Text("Digital Member Pass", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close QR Pass", tint = TextSecondary)
                    }
                }
                Text(gymName.ifBlank { "GYM MANAGER" }, style = MaterialTheme.typography.labelLarge, color = NeonViolet)
                if (qrBitmap != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "Member QR code ${member.memberCode}",
                            modifier = Modifier
                                .size(210.dp)
                                .padding(12.dp)
                        )
                    }
                }
                Text(
                    text = member.memberCode,
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = ElectricGreen
                )
                Text(member.fullName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    text = "${member.planName} • Expires ${KolkataTime.formatDisplayDate(member.expiryDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                MembershipStatusBadge(member.membershipStatus, member.expiryDate)
            }
        }
    }
}
