package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.GymMember
import com.example.domain.model.MembershipStatus
import com.example.domain.model.ReminderTriggerType
import com.example.ui.components.MembershipStatusBadge
import com.example.ui.components.StatusBadge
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
import com.example.util.PdfExporter
import com.example.util.WhatsAppService

enum class OpsSubRoute {
    HUB,
    EXPIRIES,
    WHATSAPP,
    DAILY_REPORTS,
    PLANS_TRAINERS,
    EXPENSES_PNL,
    STAFF_SETTINGS
}

@Composable
fun OperationsHubScreen(
    data: GymDashboardData,
    activeSubRoute: OpsSubRoute,
    onSelectSubRoute: (OpsSubRoute) -> Unit,
    onRenewMember: (GymMember) -> Unit,
    onSendWhatsApp: (GymMember, ReminderTriggerType, String) -> Unit,
    onSaveDailyReport: () -> Unit
) {
    if (activeSubRoute == OpsSubRoute.EXPIRIES) {
        ExpiryTrackerScreen(
            data = data,
            onBack = { onSelectSubRoute(OpsSubRoute.HUB) },
            onRenew = onRenewMember,
            onRemind = onSendWhatsApp
        )
        return
    }
    if (activeSubRoute == OpsSubRoute.DAILY_REPORTS) {
        DailyReportsScreen(
            data = data,
            onBack = { onSelectSubRoute(OpsSubRoute.HUB) },
            onSaveSnapshot = onSaveDailyReport
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("Gym Operations", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                Text(
                    text = "${data.activeGym.gymName} • ${data.permissions.roleLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonViolet
                )
            }
        }

        item {
            OpsMenuCard(
                title = "Membership Expiry & Renewals",
                subtitle = "${data.metrics.upcomingRenewalsCount} expiring in 7d • ${data.metrics.expiredMembers} expired",
                icon = Icons.Filled.EventBusy,
                accent = AmberWarning,
                testTag = "ops_expiries_card",
                onClick = { onSelectSubRoute(OpsSubRoute.EXPIRIES) }
            )
        }

        item {
            OpsMenuCard(
                title = "WhatsApp Renewal Reminders",
                subtitle = "${data.reminderCandidates.size} queued • ${data.reminders.size} sent logs",
                icon = Icons.Filled.NotificationsActive,
                accent = ElectricGreen,
                testTag = "ops_whatsapp_card",
                onClick = { onSelectSubRoute(OpsSubRoute.WHATSAPP) }
            )
        }

        item {
            OpsMenuCard(
                title = "Automatic Daily Reports",
                subtitle = "PDF, Excel/CSV, Email & WhatsApp owner dispatch",
                icon = Icons.Filled.Assessment,
                accent = CyanInfo,
                testTag = "ops_daily_reports_card",
                onClick = { onSelectSubRoute(OpsSubRoute.DAILY_REPORTS) }
            )
        }

        item {
            OpsMenuCard(
                title = "Plans & Trainers",
                subtitle = "${data.plans.size} membership plans • ${data.trainers.size} trainers",
                icon = Icons.Filled.CardMembership,
                accent = NeonViolet,
                testTag = "ops_plans_trainers_card",
                onClick = { onSelectSubRoute(OpsSubRoute.PLANS_TRAINERS) }
            )
        }

        if (data.permissions.canManageExpensesAndPnL) {
            item {
                OpsMenuCard(
                    title = "Expenses & Monthly P&L",
                    subtitle = "Net Monthly P&L: ${KolkataTime.formatInr(data.metrics.monthlyProfitLossInr)}",
                    icon = Icons.Filled.AccountBalance,
                    accent = if (data.metrics.monthlyProfitLossInr >= 0) ElectricGreen else CrimsonError,
                    testTag = "ops_expenses_card",
                    onClick = { onSelectSubRoute(OpsSubRoute.EXPENSES_PNL) }
                )
            }
        }

        item {
            OpsMenuCard(
                title = "Staff Roles, Backup & Settings",
                subtitle = "Staff access, JSON backup/restore, WhatsApp API & Sign Out",
                icon = Icons.Filled.Settings,
                accent = ElectricPurple,
                testTag = "ops_staff_settings_card",
                onClick = { onSelectSubRoute(OpsSubRoute.STAFF_SETTINGS) }
            )
        }
    }
}

@Composable
private fun OpsMenuCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(1.dp, CharcoalBorder)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.14f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TextSecondary)
        }
    }
}

@Composable
fun ExpiryTrackerScreen(
    data: GymDashboardData,
    onBack: () -> Unit,
    onRenew: (GymMember) -> Unit,
    onRemind: (GymMember, ReminderTriggerType, String) -> Unit
) {
    BackHandler(onBack = onBack)
    val expiring7d = remember(data.members) {
        data.members.filter {
            it.membershipStatus != MembershipStatus.EXPIRED.name && KolkataTime.isExpiringWithin7Days(it.expiryDate)
        }.sortedBy { it.expiryDate }
    }
    val expired = remember(data.members) {
        data.members.filter {
            it.membershipStatus == MembershipStatus.EXPIRED.name || KolkataTime.isExpired(it.expiryDate)
        }.sortedByDescending { it.expiryDate }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text("Expiry & Renewals", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }
        }

        item {
            Text("Expiring in Next 7 Days (${expiring7d.size})", style = MaterialTheme.typography.titleMedium, color = AmberWarning)
        }
        if (expiring7d.isEmpty()) {
            item { Text("No memberships expiring in the next 7 days.", color = TextSecondary, style = MaterialTheme.typography.bodySmall) }
        } else {
            items(expiring7d, key = { "exp7_${it.id}" }) { member ->
                ExpiryMemberCard(member, data, onRenew, onRemind)
            }
        }

        item {
            Text("Already Expired (${expired.size})", style = MaterialTheme.typography.titleMedium, color = CrimsonError)
        }
        if (expired.isEmpty()) {
            item { Text("No expired memberships.", color = TextSecondary, style = MaterialTheme.typography.bodySmall) }
        } else {
            items(expired, key = { "expd_${it.id}" }) { member ->
                ExpiryMemberCard(member, data, onRenew, onRemind)
            }
        }
    }
}

@Composable
private fun ExpiryMemberCard(
    member: GymMember,
    data: GymDashboardData,
    onRenew: (GymMember) -> Unit,
    onRemind: (GymMember, ReminderTriggerType, String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(1.dp, CharcoalBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${member.fullName} (${member.memberCode})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("${member.planName} • Exp: ${KolkataTime.formatDisplayDate(member.expiryDate)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                MembershipStatusBadge(member.membershipStatus, member.expiryDate)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val days = KolkataTime.daysUntilExpiry(member.expiryDate)
                        val trigger = when {
                            days == 0L -> ReminderTriggerType.EXPIRY_TODAY
                            days in 1L..3L -> ReminderTriggerType.EXPIRY_3_DAYS
                            else -> ReminderTriggerType.EXPIRY_7_DAYS
                        }
                        val template = WhatsAppService.resolveTemplateForTrigger(data.activeGym, trigger)
                        val msg = WhatsAppService.renderTemplate(template, member, data.activeGym.gymName)
                        onRemind(member, trigger, msg)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElectricGreen)
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp", color = ElectricGreen)
                }
                if (data.permissions.canRecordPayments) {
                    Button(
                        onClick = { onRenew(member) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple)
                    ) {
                        Icon(Icons.Filled.Autorenew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Renew Plan")
                    }
                }
            }
        }
    }
}

@Composable
fun DailyReportsScreen(
    data: GymDashboardData,
    onBack: () -> Unit,
    onSaveSnapshot: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val todayExpenses = remember(data.expenses) {
        data.expenses.filter { it.expenseDate == KolkataTime.todayIso() }.sumOf { it.amountInr }
    }
    val report = remember(data.todayReport, todayExpenses) {
        data.todayReport.copy(totalDailyExpensesInr = todayExpenses)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Text("Daily Reports (IST)", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                }
                if (data.permissions.isOwner) {
                    IconButton(onClick = onSaveSnapshot) {
                        Icon(Icons.Filled.Save, contentDescription = "Save Report Snapshot", tint = ElectricGreen)
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, ElectricGreen.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto-Compiled Daily Summary", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        StatusBadge(report.reportDate, DeepGreenContainer, ElectricGreen)
                    }
                    ReportRow("Total Active Members", report.totalActiveMembers.toString())
                    ReportRow("New Members Registered Today", report.newRegistrationsToday.toString())
                    ReportRow("Payments Collected Today", KolkataTime.formatInr(report.paymentsCollectedTodayInr))
                    ReportRow("Total Daily Revenue", KolkataTime.formatInr(report.totalDailyRevenueInr))
                    ReportRow("Total Daily Expenses", KolkataTime.formatInr(report.totalDailyExpensesInr))
                    ReportRow("Pending Payments", KolkataTime.formatInr(report.pendingPaymentsInr))
                    ReportRow("Memberships Expired Today", report.expiredTodayCount.toString())
                    ReportRow("Expiring Within 7 Days", report.expiringSoonCount.toString())

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val pdf = PdfExporter.generateDailyReportPdf(context, data.activeGym, report)
                                PdfExporter.shareFile(context, pdf, "application/pdf", "Export Daily Report PDF")
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple)
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                val csv = PdfExporter.buildDailyReportCsv(report)
                                val file = PdfExporter.writeCsvFile(context, "DailyReport_${report.reportDate}.csv", csv)
                                PdfExporter.shareFile(context, file, "text/csv", "Export Daily Report Excel/CSV")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Excel / CSV")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                WhatsAppService.sendDailyReportEmail(
                                    context,
                                    data.activeGym.ownerEmail,
                                    data.activeGym,
                                    report
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp), tint = CyanInfo)
                            Spacer(Modifier.width(6.dp))
                            Text("Email Owner", color = CyanInfo)
                        }
                        OutlinedButton(
                            onClick = {
                                val ownerPhone = data.activeGym.gymPhone.ifBlank { "" }
                                val msg = WhatsAppService.buildDailyReportSummaryText(data.activeGym, report)
                                WhatsAppService.openWhatsAppIntent(context, ownerPhone, msg)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp), tint = ElectricGreen)
                            Spacer(Modifier.width(6.dp))
                            Text("WhatsApp", color = ElectricGreen)
                        }
                    }
                }
            }
        }

        if (data.dailyReports.isNotEmpty()) {
            item {
                Text("Saved Report Archive (${data.dailyReports.size})", style = MaterialTheme.typography.titleMedium, color = NeonViolet)
            }
            items(data.dailyReports, key = { it.id }) { past ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, CharcoalBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(KolkataTime.formatDisplayDate(past.reportDate), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("Active: ${past.totalActiveMembers} • New: ${past.newRegistrationsToday}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Text(
                            text = KolkataTime.formatInr(past.totalDailyRevenueInr),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = ElectricGreen
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
            color = TextPrimary
        )
    }
}
