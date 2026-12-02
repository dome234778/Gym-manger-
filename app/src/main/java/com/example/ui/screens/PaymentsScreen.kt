package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.GymMember
import com.example.domain.model.MemberPayment
import com.example.domain.model.MembershipPlan
import com.example.domain.model.PaymentMode
import com.example.domain.model.PaymentStatus
import com.example.ui.components.GymKpiCard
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
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.GymDashboardData
import com.example.util.KolkataTime
import com.example.util.PdfExporter

@Composable
fun PaymentsScreen(
    data: GymDashboardData,
    preselectedMember: GymMember?,
    isBusy: Boolean,
    onClearPreselected: () -> Unit,
    onRecordPayment: (
        member: GymMember,
        plan: MembershipPlan?,
        amountPaidInr: Double,
        planTotalInr: Double,
        mode: PaymentMode,
        transactionId: String,
        paymentDate: String,
        verified: Boolean,
        notes: String,
        renewMembership: Boolean
    ) -> Unit,
    onVerifyPending: (MemberPayment) -> Unit
) {
    val context = LocalContext.current
    var showForm by remember(preselectedMember) { mutableStateOf(preselectedMember != null) }
    var filterStatus by remember { mutableStateOf<PaymentStatus?>(null) }

    val filteredPayments = remember(data.payments, filterStatus) {
        if (filterStatus == null) data.payments
        else data.payments.filter { it.paymentStatus == filterStatus?.name }
    }

    Scaffold(
        containerColor = ObsidianBlack,
        floatingActionButton = {
            if (data.permissions.canRecordPayments && data.members.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { showForm = true },
                    containerColor = ElectricGreen,
                    contentColor = ObsidianBlack,
                    modifier = Modifier.testTag("fab_record_payment")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Record Payment")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("payments_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Payments & INR Revenue", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
            }

            // Daily / Weekly / Monthly Summary Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GymKpiCard(
                        title = "Today (IST)",
                        value = KolkataTime.formatInr(data.metrics.todaysCollectionsInr),
                        subtitle = "Verified",
                        icon = Icons.Filled.Verified,
                        accentColor = ElectricGreen,
                        modifier = Modifier.weight(1f)
                    )
                    GymKpiCard(
                        title = "7-Day",
                        value = KolkataTime.formatInr(data.metrics.weeklyRevenueInr),
                        subtitle = "This Week",
                        icon = Icons.Filled.CheckCircle,
                        accentColor = NeonViolet,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GymKpiCard(
                        title = "This Month",
                        value = KolkataTime.formatInr(data.metrics.monthlyRevenueInr),
                        subtitle = "Verified Monthly",
                        icon = Icons.Filled.CheckCircle,
                        accentColor = ElectricPurple,
                        modifier = Modifier.weight(1f)
                    )
                    GymKpiCard(
                        title = "Pending Due",
                        value = KolkataTime.formatInr(data.metrics.pendingPaymentsInr),
                        subtitle = "Receivable",
                        icon = Icons.Filled.CheckCircle,
                        accentColor = AmberWarning,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filterStatus == null,
                            onClick = { filterStatus = null },
                            label = { Text("All (${data.payments.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepPurpleContainer,
                                selectedLabelColor = NeonViolet
                            )
                        )
                    }
                    items(PaymentStatus.entries) { status ->
                        FilterChip(
                            selected = filterStatus == status,
                            onClick = { filterStatus = status },
                            label = { Text(status.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepPurpleContainer,
                                selectedLabelColor = NeonViolet
                            )
                        )
                    }
                }
            }

            if (filteredPayments.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                        border = BorderStroke(1.dp, CharcoalBorder)
                    ) {
                        Text(
                            text = "No payment transactions match this filter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(filteredPayments, key = { it.id }) { pay ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                        border = BorderStroke(1.dp, CharcoalBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${pay.memberName} (${pay.memberCode})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text("${pay.planName} • ${pay.paymentMode}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                StatusBadge(
                                    text = if (pay.verified) "${pay.paymentStatus} • VERIFIED" else "UNVERIFIED",
                                    containerColor = when {
                                        pay.verified && pay.paymentStatus == PaymentStatus.PAID.name -> DeepGreenContainer
                                        pay.verified -> AmberContainer
                                        else -> CrimsonContainer
                                    },
                                    contentColor = when {
                                        pay.verified && pay.paymentStatus == PaymentStatus.PAID.name -> ElectricGreen
                                        pay.verified -> AmberWarning
                                        else -> CrimsonError
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Paid: ${KolkataTime.formatInr(pay.amountPaidInr)} / ${KolkataTime.formatInr(pay.planTotalInr)}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = ElectricGreen
                                    )
                                    if (pay.pendingBalanceInr > 0.0) {
                                        Text(
                                            text = "Balance Due: ${KolkataTime.formatInr(pay.pendingBalanceInr)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberWarning
                                        )
                                    }
                                    Text(
                                        text = "${pay.receiptNumber} • Txn: ${pay.transactionId} • ${KolkataTime.formatDisplayDate(pay.paymentDate)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!pay.verified || pay.paymentStatus != PaymentStatus.PAID.name) {
                                    Button(
                                        onClick = { onVerifyPending(pay) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ElectricGreen, contentColor = ObsidianBlack),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("Verify & Mark Paid", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                }
                                IconButton(onClick = {
                                    val file = PdfExporter.generatePaymentReceiptPdf(context, data.activeGym, pay)
                                    PdfExporter.printPdfFile(context, file, "Receipt_${pay.receiptNumber}")
                                }) {
                                    Icon(Icons.Filled.Print, contentDescription = "Print Receipt", tint = NeonViolet)
                                }
                                IconButton(onClick = {
                                    val file = PdfExporter.generatePaymentReceiptPdf(context, data.activeGym, pay)
                                    PdfExporter.shareFile(context, file, "application/pdf", "Share Payment Receipt PDF")
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Share PDF Receipt", tint = ElectricPurple)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm && data.members.isNotEmpty()) {
        RecordPaymentDialog(
            members = data.members,
            plans = data.plans,
            initialMember = preselectedMember ?: data.members.first(),
            isBusy = isBusy,
            onDismiss = {
                showForm = false
                onClearPreselected()
            },
            onSave = { member, plan, paid, total, mode, txnId, date, verified, notes, renew ->
                onRecordPayment(member, plan, paid, total, mode, txnId, date, verified, notes, renew)
                showForm = false
                onClearPreselected()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordPaymentDialog(
    members: List<GymMember>,
    plans: List<MembershipPlan>,
    initialMember: GymMember,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        member: GymMember,
        plan: MembershipPlan?,
        amountPaidInr: Double,
        planTotalInr: Double,
        mode: PaymentMode,
        transactionId: String,
        paymentDate: String,
        verified: Boolean,
        notes: String,
        renewMembership: Boolean
    ) -> Unit
) {
    var selectedMember by remember { mutableStateOf(initialMember) }
    var selectedPlan by remember {
        mutableStateOf(plans.firstOrNull { it.id == initialMember.planId } ?: plans.firstOrNull())
    }
    var memberDropdown by remember { mutableStateOf(false) }
    var planDropdown by remember { mutableStateOf(false) }

    val initialDue = if (initialMember.pendingBalanceInr > 0.0) initialMember.pendingBalanceInr else initialMember.planPriceInr
    var planTotalText by remember { mutableStateOf(initialDue.toInt().toString()) }
    var amountPaidText by remember { mutableStateOf(initialDue.toInt().toString()) }
    var paymentMode by remember { mutableStateOf(PaymentMode.UPI) }
    var transactionId by remember { mutableStateOf("") }
    var paymentDate by remember { mutableStateOf(KolkataTime.todayIso()) }
    var verified by remember { mutableStateOf(false) }
    var renewMembership by remember { mutableStateOf(KolkataTime.isExpired(initialMember.expiryDate) || KolkataTime.isExpiringWithin7Days(initialMember.expiryDate)) }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
            border = BorderStroke(1.dp, CharcoalBorder)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Record Verified Payment", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }

                ExposedDropdownMenuBox(expanded = memberDropdown, onExpandedChange = { memberDropdown = it }) {
                    OutlinedTextField(
                        value = "${selectedMember.fullName} (${selectedMember.memberCode})",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Member *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = memberDropdown) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = memberDropdown, onDismissRequest = { memberDropdown = false }) {
                        members.forEach { m ->
                            DropdownMenuItem(
                                text = { Text("${m.fullName} (${m.memberCode}) • Due ${KolkataTime.formatInr(m.pendingBalanceInr)}") },
                                onClick = {
                                    selectedMember = m
                                    val p = plans.firstOrNull { it.id == m.planId } ?: plans.firstOrNull()
                                    selectedPlan = p
                                    val amt = if (m.pendingBalanceInr > 0) m.pendingBalanceInr else (p?.priceInr ?: m.planPriceInr)
                                    planTotalText = amt.toInt().toString()
                                    amountPaidText = amt.toInt().toString()
                                    memberDropdown = false
                                }
                            )
                        }
                    }
                }

                if (plans.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = planDropdown, onExpandedChange = { planDropdown = it }) {
                        OutlinedTextField(
                            value = selectedPlan?.let { "${it.name} (${KolkataTime.formatInr(it.priceInr)})" } ?: selectedMember.planName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Plan") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = planDropdown) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = planDropdown, onDismissRequest = { planDropdown = false }) {
                            plans.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text("${p.name} • ${KolkataTime.formatInr(p.priceInr)} (${p.durationDays}d)") },
                                    onClick = {
                                        selectedPlan = p
                                        planTotalText = p.priceInr.toInt().toString()
                                        amountPaidText = p.priceInr.toInt().toString()
                                        planDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = planTotalText,
                        onValueChange = { planTotalText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Total Payable (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = amountPaidText,
                        onValueChange = { amountPaidText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Amount Paid (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("payment_amount_input")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentMode.entries.forEach { mode ->
                        FilterChip(
                            selected = paymentMode == mode,
                            onClick = { paymentMode = mode },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepPurpleContainer,
                                selectedLabelColor = NeonViolet
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = transactionId,
                    onValueChange = { transactionId = it },
                    label = {
                        Text(if (paymentMode == PaymentMode.CASH) "Receipt / Cash Ref (Auto if blank)" else "UPI / Online Transaction ID *")
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_txn_input")
                )

                OutlinedTextField(
                    value = paymentDate,
                    onValueChange = { paymentDate = it },
                    label = { Text("Payment Date (IST yyyy-MM-dd)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { renewMembership = !renewMembership },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Extend / Renew Membership Expiry Date", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Switch(checked = renewMembership, onCheckedChange = { renewMembership = it })
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { verified = !verified }
                        .testTag("payment_verified_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = verified, onCheckedChange = { verified = it })
                    Text(
                        text = "I have verified funds received (never mark successful unless verified)",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (verified) ElectricGreen else AmberWarning
                    )
                }

                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = CrimsonError)
                }

                Button(
                    onClick = {
                        val total = planTotalText.toDoubleOrNull() ?: -1.0
                        val paid = amountPaidText.toDoubleOrNull() ?: -1.0
                        when {
                            total < 0 || paid < 0 -> errorMsg = "Enter valid INR amounts."
                            paymentMode != PaymentMode.CASH && transactionId.trim().length < 4 ->
                                errorMsg = "Enter a valid UPI / Online Transaction ID."
                            KolkataTime.parseIso(paymentDate) == null ->
                                errorMsg = "Payment date must be YYYY-MM-DD."
                            else -> {
                                errorMsg = null
                                onSave(
                                    selectedMember,
                                    selectedPlan,
                                    paid,
                                    total,
                                    paymentMode,
                                    transactionId,
                                    paymentDate,
                                    verified,
                                    notes,
                                    renewMembership
                                )
                            }
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("submit_payment_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (verified) ElectricGreen else ElectricPurple,
                        contentColor = if (verified) ObsidianBlack else TextPrimary
                    )
                ) {
                    Text(if (verified) "Verify & Generate Receipt" else "Save as Unpaid / Pending")
                }
            }
        }
    }
}
