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
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.GymMember
import com.example.domain.model.ReminderTriggerType
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DeepGreenContainer
import com.example.ui.theme.DeepPurpleContainer
import com.example.ui.theme.ElectricGreen
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.GymDashboardData
import com.example.util.KolkataTime
import com.example.util.WhatsAppService

@Composable
fun WhatsAppRemindersScreen(
    data: GymDashboardData,
    onBack: () -> Unit,
    onSendReminder: (GymMember, ReminderTriggerType, String, Boolean) -> Unit,
    onSaveTemplates: (
        template7d: String,
        template3d: String,
        templateToday: String,
        templatePending: String
    ) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val localToken by WhatsAppService.observeLocalAccessToken(context).collectAsStateWithLifecycle(initialValue = "")
    val cloudConfigured = data.activeGym.whatsappMode == "CLOUD_API" &&
        data.activeGym.whatsappPhoneNumberId.isNotBlank() &&
        localToken.isNotBlank()

    var editingTemplates by remember { mutableStateOf(false) }
    var t7d by remember(data.activeGym) { mutableStateOf(data.activeGym.whatsappTemplateExpiry7d) }
    var t3d by remember(data.activeGym) { mutableStateOf(data.activeGym.whatsappTemplateExpiry3d) }
    var tToday by remember(data.activeGym) { mutableStateOf(data.activeGym.whatsappTemplateExpiryToday) }
    var tPending by remember(data.activeGym) { mutableStateOf(data.activeGym.whatsappTemplatePaymentPending) }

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
                    Text("WhatsApp Reminders", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                }
                if (data.permissions.canManageStaffAndSettings) {
                    IconButton(onClick = { editingTemplates = !editingTemplates }) {
                        Icon(Icons.Filled.EditNote, contentDescription = "Edit Templates", tint = NeonViolet)
                    }
                }
            }
        }

        // Integration Status Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, if (cloudConfigured) ElectricGreen.copy(0.5f) else ElectricPurple.copy(0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.CloudDone, contentDescription = null, tint = if (cloudConfigured) ElectricGreen else NeonViolet)
                        Text(
                            text = if (cloudConfigured) "WhatsApp Business Cloud API Connected" else "Zero-Cost Direct WhatsApp Mode Active",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = if (cloudConfigured) {
                            "Automated Meta Cloud API dispatch is ready. Direct WhatsApp app launch is also available."
                        } else {
                            "Meta Cloud API credentials are optional. Tap 'Send via WhatsApp' below to launch WhatsApp / WhatsApp Business pre-filled at ₹0 cost. Configure Cloud API in Staff & Settings."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Editable Templates Drawer
        if (editingTemplates) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, ElectricPurple)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Message Templates", style = MaterialTheme.typography.titleMedium, color = NeonViolet)
                        Text(
                            text = "Placeholders: [Member Name], [Expiry Date], [Gym Name], [Plan Name], [Amount Due]",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        OutlinedTextField(value = t7d, onValueChange = { t7d = it }, label = { Text("7 Days Before Expiry") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = t3d, onValueChange = { t3d = it }, label = { Text("3 Days Before Expiry") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = tToday, onValueChange = { tToday = it }, label = { Text("On Expiry Date") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = tPending, onValueChange = { tPending = it }, label = { Text("Payment Pending") }, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                onSaveTemplates(t7d, t3d, tToday, tPending)
                                editingTemplates = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricGreen, contentColor = ObsidianBlack)
                        ) {
                            Text("Save Templates")
                        }
                    }
                }
            }
        }

        // Automated Queue
        item {
            Text("Scheduled Reminder Queue (${data.reminderCandidates.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        if (data.reminderCandidates.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, CharcoalBorder)
                ) {
                    Text(
                        text = "No members currently fall into the 7-day, 3-day, expiry-day, or payment-pending windows.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(data.reminderCandidates, key = { "${it.member.id}_${it.trigger.name}" }) { item ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, CharcoalBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.member.fullName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text("+91 ${item.member.phone} • ${item.trigger.label}", style = MaterialTheme.typography.bodySmall, color = AmberWarning)
                            }
                            StatusBadge(
                                text = if (item.member.whatsappConsent) "CONSENTED" else "NO CONSENT",
                                containerColor = if (item.member.whatsappConsent) DeepGreenContainer else CrimsonContainer,
                                contentColor = if (item.member.whatsappConsent) ElectricGreen else CrimsonError
                            )
                        }
                        Text(item.renderedMessage, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onSendReminder(item.member, item.trigger, item.renderedMessage, false)
                                },
                                enabled = item.member.whatsappConsent,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("send_whatsapp_${item.member.memberCode}"),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricGreen, contentColor = ObsidianBlack)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Send via WhatsApp")
                            }
                            if (cloudConfigured) {
                                OutlinedButton(
                                    onClick = {
                                        onSendReminder(item.member, item.trigger, item.renderedMessage, true)
                                    },
                                    enabled = item.member.whatsappConsent,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cloud API")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Delivery History
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.History, contentDescription = null, tint = NeonViolet, modifier = Modifier.size(20.dp))
                Text("Reminder Delivery History (${data.reminders.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
        }
        items(data.reminders.take(25), key = { it.id }) { log ->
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${log.memberName} (${log.triggerType})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text("${log.channel} • ${KolkataTime.formatDisplayDate(log.sentDate)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    StatusBadge(
                        text = log.deliveryStatus,
                        containerColor = if (log.deliveryStatus == "FAILED") CrimsonContainer else DeepPurpleContainer,
                        contentColor = if (log.deliveryStatus == "FAILED") CrimsonError else NeonViolet
                    )
                }
            }
        }
    }
}
