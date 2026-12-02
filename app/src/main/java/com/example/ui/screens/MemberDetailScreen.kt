package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.GymMember
import com.example.domain.model.MemberPayment
import com.example.domain.model.ReminderTriggerType
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MembershipStatusBadge
import com.example.ui.components.QrPassDialog
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DeepGreenContainer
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

@Composable
fun MemberDetailScreen(
    member: GymMember,
    data: GymDashboardData,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRecordPayment: (GymMember) -> Unit,
    onSendWhatsApp: (GymMember, ReminderTriggerType, String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var showQr by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val memberPayments = remember(data.payments, member.id) {
        data.payments.filter { it.memberId == member.id }
    }
    val memberAttendance = remember(data.attendance, member.id) {
        data.attendance.filter { it.memberId == member.id }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("member_detail_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Text("Member Profile", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                }
                Row {
                    if (data.permissions.canEditMembers) {
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_member_btn")) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit Member", tint = NeonViolet)
                        }
                    }
                    if (data.permissions.canDeleteRecords) {
                        IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.testTag("delete_member_btn")) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete Member", tint = CrimsonError)
                        }
                    }
                }
            }
        }

        // Identity Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, CharcoalBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        MemberAvatar(member.fullName, member.photoUri, size = 68.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(member.fullName, style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                            Text(
                                text = "${member.memberCode} • +91 ${member.phone}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = NeonViolet
                            )
                            MembershipStatusBadge(member.membershipStatus, member.expiryDate)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showQr = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("QR Pass")
                        }
                        if (data.permissions.canRecordPayments) {
                            Button(
                                onClick = { onRecordPayment(member) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricGreen, contentColor = ObsidianBlack)
                            ) {
                                Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pay / Renew")
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val trigger = if (member.pendingBalanceInr > 0) {
                                ReminderTriggerType.PAYMENT_PENDING
                            } else {
                                ReminderTriggerType.EXPIRY_TODAY
                            }
                            val template = WhatsAppService.resolveTemplateForTrigger(data.activeGym, trigger)
                            val msg = WhatsAppService.renderTemplate(template, member, data.activeGym.gymName)
                            onSendWhatsApp(member, trigger, msg)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = ElectricGreen, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Send WhatsApp Renewal Reminder", color = ElectricGreen)
                    }
                }
            }
        }

        // Membership & Contact Details
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, CharcoalBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Membership & Details", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    DetailLine("Plan", "${member.planName} (${KolkataTime.formatInr(member.planPriceInr)})")
                    DetailLine("Joining Date", KolkataTime.formatDisplayDate(member.joiningDate))
                    DetailLine("Period", "${KolkataTime.formatDisplayDate(member.startDate)} → ${KolkataTime.formatDisplayDate(member.expiryDate)}")
                    DetailLine("Pending Balance", KolkataTime.formatInr(member.pendingBalanceInr))
                    DetailLine("Age / Gender", "${member.age} yrs • ${member.gender}")
                    if (!member.assignedTrainerName.isNullOrBlank()) {
                        DetailLine("Trainer", member.assignedTrainerName)
                    }
                    if (member.address.isNotBlank()) {
                        DetailLine("Address", member.address)
                    }
                    if (member.emergencyContactName.isNotBlank() || member.emergencyContactPhone.isNotBlank()) {
                        DetailLine("Emergency", "${member.emergencyContactName} (${member.emergencyContactPhone})")
                    }
                    DetailLine("WhatsApp Consent", if (member.whatsappConsent) "Opted In" else "Opted Out")
                }
            }
        }

        // Payment History
        item {
            Text("Payment History (${memberPayments.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        if (memberPayments.isEmpty()) {
            item {
                Text("No payment records yet.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        } else {
            items(memberPayments, key = { it.id }) { pay ->
                PaymentReceiptRow(
                    payment = pay,
                    onPrint = {
                        val file = PdfExporter.generatePaymentReceiptPdf(context, data.activeGym, pay)
                        PdfExporter.printPdfFile(context, file, "Receipt_${pay.receiptNumber}")
                    },
                    onShare = {
                        val file = PdfExporter.generatePaymentReceiptPdf(context, data.activeGym, pay)
                        PdfExporter.shareFile(context, file, "application/pdf", "Share Payment Receipt")
                    }
                )
            }
        }

        // Attendance History
        item {
            Text("Recent Check-Ins (${memberAttendance.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        if (memberAttendance.isEmpty()) {
            item {
                Text("No attendance check-ins recorded yet.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        } else {
            items(memberAttendance.take(10), key = { it.id }) { rec ->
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
                            Text(KolkataTime.formatDisplayDate(rec.checkInDate), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("IST ${rec.checkInTime} • ${rec.method}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        StatusBadge(
                            text = rec.membershipStatusAtCheckIn,
                            containerColor = DeepGreenContainer,
                            contentColor = ElectricGreen
                        )
                    }
                }
            }
        }
    }

    if (showQr) {
        QrPassDialog(member = member, gymName = data.activeGym.gymName, onDismiss = { showQr = false })
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Member?") },
            text = { Text("Permanently remove ${member.fullName} (${member.memberCode})? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonError)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
    }
}

@Composable
private fun PaymentReceiptRow(
    payment: MemberPayment,
    onPrint: () -> Unit,
    onShare: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(1.dp, CharcoalBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${KolkataTime.formatInr(payment.amountPaidInr)} • ${payment.paymentMode}",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = if (payment.verified) ElectricGreen else AmberWarning
                )
                Text(
                    text = "${payment.receiptNumber} • ${KolkataTime.formatDisplayDate(payment.paymentDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Text(
                    text = "Txn: ${payment.transactionId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusBadge(
                    text = payment.paymentStatus,
                    containerColor = if (payment.verified) DeepGreenContainer else AmberContainer,
                    contentColor = if (payment.verified) ElectricGreen else AmberWarning
                )
                IconButton(onClick = onPrint) {
                    Icon(Icons.Filled.Print, contentDescription = "Print Receipt", tint = NeonViolet)
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Share PDF Receipt", tint = ElectricPurple)
                }
            }
        }
    }
}
