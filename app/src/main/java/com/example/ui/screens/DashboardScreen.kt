package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.GymMember
import com.example.domain.model.MembershipStatus
import com.example.ui.components.GymKpiCard
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MembershipGrowthChart
import com.example.ui.components.MembershipStatusBadge
import com.example.ui.components.RevenueAnalyticsChart
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanInfo
import com.example.ui.theme.DeepGreenContainer
import com.example.ui.theme.DeepPurpleContainer
import com.example.ui.theme.ElectricGreen
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.GymDashboardData
import com.example.util.KolkataTime

@Composable
fun DashboardScreen(
    data: GymDashboardData,
    isWideScreen: Boolean,
    onRegisterMember: () -> Unit,
    onOpenCheckIn: () -> Unit,
    onOpenPayments: () -> Unit,
    onOpenExpiries: () -> Unit,
    onOpenDailyReport: () -> Unit,
    onOpenMemberDetail: (GymMember) -> Unit
) {
    val metrics = data.metrics
    val urgentRenewals = data.members.filter {
        it.membershipStatus == MembershipStatus.EXPIRED.name || KolkataTime.isExpiringWithin7Days(it.expiryDate)
    }.sortedBy { it.expiryDate }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Header Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_gym_hero_1796242448066),
                    contentDescription = "Gym Dashboard Header",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    ObsidianBlack.copy(alpha = 0.94f),
                                    ObsidianBlack.copy(alpha = 0.65f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = data.activeGym.gymName.ifBlank { "GYM MANAGER" },
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "IST: ${KolkataTime.formatDisplayDate(KolkataTime.todayIso())}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricGreen
                            )
                        }
                        StatusBadge(
                            text = data.permissions.roleLabel.uppercase(),
                            containerColor = DeepPurpleContainer,
                            contentColor = NeonViolet
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "${metrics.todaysCheckInsCount} Checked-in Today",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricGreen
                        )
                        Text("•", color = TextSecondary)
                        Text(
                            text = "${metrics.upcomingRenewalsCount} Expiring (7d)",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberWarning
                        )
                    }
                }
            }
        }

        // Quick Actions Row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (data.permissions.canRegisterMembers) {
                    item {
                        QuickActionButton(
                            label = "Register Member",
                            icon = Icons.Filled.PersonAdd,
                            containerColor = ElectricPurple,
                            contentColor = Color.White,
                            testTag = "dash_register_member_btn",
                            onClick = onRegisterMember
                        )
                    }
                }
                if (data.permissions.canMarkAttendance) {
                    item {
                        QuickActionButton(
                            label = "QR / ID Check-In",
                            icon = Icons.Filled.QrCodeScanner,
                            containerColor = ElectricGreen,
                            contentColor = ObsidianBlack,
                            testTag = "dash_checkin_btn",
                            onClick = onOpenCheckIn
                        )
                    }
                }
                if (data.permissions.canRecordPayments) {
                    item {
                        QuickActionButton(
                            label = "Record Payment",
                            icon = Icons.Filled.Payments,
                            containerColor = CharcoalSurface,
                            contentColor = NeonViolet,
                            testTag = "dash_payment_btn",
                            onClick = onOpenPayments
                        )
                    }
                }
                item {
                    QuickActionButton(
                        label = "Daily Report",
                        icon = Icons.Filled.Assessment,
                        containerColor = CharcoalSurface,
                        contentColor = ElectricGreen,
                        testTag = "dash_daily_report_btn",
                        onClick = onOpenDailyReport
                    )
                }
            }
        }

        // Urgent Renewals Banner
        if (urgentRenewals.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenExpiries)
                        .testTag("urgent_renewals_banner"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = AmberContainer),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = "Urgent Renewals",
                            tint = AmberWarning,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${urgentRenewals.size} Urgent Renewals & Expiries",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "${metrics.upcomingRenewalsCount} expiring within 7 days • ${metrics.expiredMembers} expired",
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberWarning
                            )
                        }
                        Text("Review", style = MaterialTheme.typography.labelLarge, color = AmberWarning)
                    }
                }
            }
        }

        // 8 Real-Time KPI Cards Grid
        item {
            val kpis = listOf(
                KpiItem("Total Members", metrics.totalMembers.toString(), "${metrics.newRegistrationsThisMonth} joined this month", Icons.Filled.Groups, NeonViolet),
                KpiItem("Active Members", metrics.activeMembers.toString(), "${metrics.todaysCheckInsCount} checked in today", Icons.Filled.Verified, ElectricGreen),
                KpiItem("Expired Members", metrics.expiredMembers.toString(), "${metrics.expiredTodayCount} expired today", Icons.Filled.EventBusy, CrimsonError),
                KpiItem("New Registrations", metrics.newRegistrationsToday.toString(), "Today (${metrics.newRegistrationsThisMonth} this mo.)", Icons.Filled.HowToReg, CyanInfo),
                KpiItem("Today's Collection", KolkataTime.formatInr(metrics.todaysCollectionsInr), "Verified IST receipts", Icons.Filled.CurrencyRupee, ElectricGreen),
                KpiItem("Monthly Revenue", KolkataTime.formatInr(metrics.monthlyRevenueInr), "7d: ${KolkataTime.formatInr(metrics.weeklyRevenueInr)}", Icons.AutoMirrored.Filled.TrendingUp, ElectricPurple),
                KpiItem("Pending Payments", KolkataTime.formatInr(metrics.pendingPaymentsInr), "${metrics.pendingMembers} pending accounts", Icons.Filled.AccountBalanceWallet, AmberWarning),
                KpiItem("Upcoming Renewals", metrics.upcomingRenewalsCount.toString(), "Expiring in next 7 days", Icons.Filled.NotificationsActive, AmberWarning)
            )
            val cols = if (isWideScreen) 4 else 2
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                kpis.chunked(cols).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { item ->
                            GymKpiCard(
                                title = item.title,
                                value = item.value,
                                subtitle = item.subtitle,
                                icon = item.icon,
                                accentColor = item.accent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Charts: Adaptive side-by-side on tablets, stacked on phones
        item {
            if (isWideScreen) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    MembershipGrowthChart(
                        points = metrics.membershipGrowthSeries,
                        modifier = Modifier.weight(1f)
                    )
                    RevenueAnalyticsChart(
                        points = metrics.revenueSeries7d,
                        title = "7-Day Collections",
                        subtitle = "Verified daily INR revenue",
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    MembershipGrowthChart(points = metrics.membershipGrowthSeries)
                    RevenueAnalyticsChart(
                        points = metrics.revenueSeries7d,
                        title = "7-Day Collections",
                        subtitle = "Verified daily INR revenue"
                    )
                }
            }
        }

        // Auto Daily Report Quick Summary Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, ElectricGreen.copy(alpha = 0.3f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Today's Auto Report", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Live snapshot • ${KolkataTime.formatDisplayDate(data.todayReport.reportDate)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        OutlinedButton(onClick = onOpenDailyReport) {
                            Text("Export PDF / Share")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ReportMiniStat("Active", data.todayReport.totalActiveMembers.toString(), ElectricGreen)
                        ReportMiniStat("New Today", data.todayReport.newRegistrationsToday.toString(), NeonViolet)
                        ReportMiniStat("Collected", KolkataTime.formatInr(data.todayReport.paymentsCollectedTodayInr), ElectricGreen)
                        ReportMiniStat("Due", KolkataTime.formatInr(data.todayReport.pendingPaymentsInr), AmberWarning)
                    }
                }
            }
        }

        // Urgent Renewals List Preview
        if (urgentRenewals.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Expiring Soon & Expired", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        text = "View All",
                        style = MaterialTheme.typography.labelLarge,
                        color = NeonViolet,
                        modifier = Modifier.clickable(onClick = onOpenExpiries)
                    )
                }
            }
            items(urgentRenewals.take(5), key = { it.id }) { member ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenMemberDetail(member) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, CharcoalBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MemberAvatar(member.fullName, member.photoUri, size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(member.fullName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                text = "${member.memberCode} • ${member.planName} • Exp ${KolkataTime.formatDisplayDate(member.expiryDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        MembershipStatusBadge(member.membershipStatus, member.expiryDate)
                    }
                }
            }
        }
    }
}

private data class KpiItem(
    val title: String,
    val value: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor),
        border = if (containerColor == CharcoalSurface) BorderStroke(1.dp, CharcoalBorder) else null,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ReportMiniStat(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold
            ),
            color = color
        )
    }
}
