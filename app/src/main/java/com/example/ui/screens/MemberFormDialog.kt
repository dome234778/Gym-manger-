package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.domain.model.Gender
import com.example.domain.model.GymMember
import com.example.domain.model.MembershipPlan
import com.example.domain.model.MembershipStatus
import com.example.domain.model.Trainer
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.DeepPurpleContainer
import com.example.ui.theme.ElectricGreen
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.KolkataTime
import com.example.util.PdfExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberFormDialog(
    existingMember: GymMember?,
    suggestedCode: String,
    plans: List<MembershipPlan>,
    trainers: List<Trainer>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        memberCode: String,
        fullName: String,
        phone: String,
        age: Int,
        gender: Gender,
        address: String,
        emergencyName: String,
        emergencyPhone: String,
        photoUri: String?,
        plan: MembershipPlan,
        joiningDate: String,
        startDate: String,
        expiryDate: String,
        status: MembershipStatus,
        pendingBalanceInr: Double,
        whatsappConsent: Boolean,
        trainer: Trainer?
    ) -> Unit
) {
    val context = LocalContext.current
    val activePlans = remember(plans) { plans.filter { it.active }.ifEmpty { plans } }
    val defaultPlan = remember(existingMember, activePlans) {
        activePlans.firstOrNull { it.id == existingMember?.planId }
            ?: activePlans.firstOrNull()
            ?: MembershipPlan(id = "default_monthly", name = "Monthly Standard", durationDays = 30L, priceInr = 1500.0)
    }

    var memberCode by remember { mutableStateOf(existingMember?.memberCode ?: suggestedCode) }
    var fullName by remember { mutableStateOf(existingMember?.fullName.orEmpty()) }
    var phone by remember { mutableStateOf(existingMember?.phone.orEmpty()) }
    var ageText by remember { mutableStateOf((existingMember?.age ?: 24L).toString()) }
    var gender by remember { mutableStateOf(Gender.fromRaw(existingMember?.gender)) }
    var address by remember { mutableStateOf(existingMember?.address.orEmpty()) }
    var emergencyName by remember { mutableStateOf(existingMember?.emergencyContactName.orEmpty()) }
    var emergencyPhone by remember { mutableStateOf(existingMember?.emergencyContactPhone.orEmpty()) }
    var photoUri by remember { mutableStateOf(existingMember?.photoUri) }
    var selectedPlan by remember { mutableStateOf(defaultPlan) }
    var joiningDate by remember { mutableStateOf(existingMember?.joiningDate ?: KolkataTime.todayIso()) }
    var startDate by remember { mutableStateOf(existingMember?.startDate ?: KolkataTime.todayIso()) }
    var expiryDate by remember {
        mutableStateOf(
            existingMember?.expiryDate ?: KolkataTime.addDays(KolkataTime.todayIso(), defaultPlan.durationDays.toInt())
        )
    }
    var status by remember { mutableStateOf(MembershipStatus.fromRaw(existingMember?.membershipStatus)) }
    var pendingBalanceText by remember {
        mutableStateOf(
            if (existingMember != null) existingMember.pendingBalanceInr.toInt().toString()
            else defaultPlan.priceInr.toInt().toString()
        )
    }
    var whatsappConsent by remember { mutableStateOf(existingMember?.whatsappConsent ?: true) }
    var selectedTrainer by remember {
        mutableStateOf(trainers.firstOrNull { it.id == existingMember?.assignedTrainerId })
    }
    var planMenuExpanded by remember { mutableStateOf(false) }
    var trainerMenuExpanded by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val savedPath = PdfExporter.persistAvatarToInternalStorage(context, uri, memberCode)
            photoUri = savedPath ?: uri.toString()
        }
    }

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
                    Text(
                        text = if (existingMember == null) "Register New Member" else "Edit Member Profile",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }

                // Photo & Auto-Generated ID Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    MemberAvatar(name = fullName.ifBlank { "GM" }, photoUri = photoUri, size = 68.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (photoUri == null) "Select Photo" else "Change Photo")
                        }
                        Text("Member ID: $memberCode", style = MaterialTheme.typography.labelSmall, color = ElectricGreen)
                    }
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_name_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.filter { c -> c.isDigit() }.take(12) },
                        label = { Text("Mobile Number *") },
                        prefix = { Text("+91 ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("member_phone_input")
                    )
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { ageText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Age *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.7f)
                            .testTag("member_age_input")
                    )
                }

                // Gender Chips
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Gender.entries.forEach { g ->
                        FilterChip(
                            selected = gender == g,
                            onClick = { gender = g },
                            label = { Text(g.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepPurpleContainer,
                                selectedLabelColor = NeonViolet
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Residential Address") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = emergencyName,
                        onValueChange = { emergencyName = it },
                        label = { Text("Emergency Contact") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = emergencyPhone,
                        onValueChange = { emergencyPhone = it.filter { c -> c.isDigit() }.take(12) },
                        label = { Text("Emergency Phone") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Membership Plan Dropdown
                ExposedDropdownMenuBox(
                    expanded = planMenuExpanded,
                    onExpandedChange = { planMenuExpanded = it }
                ) {
                    OutlinedTextField(
                        value = "${selectedPlan.name} (${KolkataTime.formatInr(selectedPlan.priceInr)} / ${selectedPlan.durationDays}d)",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Membership Plan *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = planMenuExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = planMenuExpanded,
                        onDismissRequest = { planMenuExpanded = false }
                    ) {
                        activePlans.forEach { plan ->
                            DropdownMenuItem(
                                text = {
                                    Text("${plan.name} • ${KolkataTime.formatInr(plan.priceInr)} (${plan.durationDays} days)")
                                },
                                onClick = {
                                    selectedPlan = plan
                                    expiryDate = KolkataTime.addDays(startDate, plan.durationDays.toInt())
                                    if (existingMember == null) {
                                        pendingBalanceText = plan.priceInr.toInt().toString()
                                    }
                                    planMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                // Dates Row (IST yyyy-MM-dd)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = joiningDate,
                        onValueChange = { joiningDate = it },
                        label = { Text("Joining (yyyy-MM-dd)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = {
                            startDate = it
                            if (KolkataTime.parseIso(it) != null) {
                                expiryDate = KolkataTime.addDays(it, selectedPlan.durationDays.toInt())
                            }
                        },
                        label = { Text("Start Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = expiryDate,
                        onValueChange = { expiryDate = it },
                        label = { Text("Expiry Date (Auto)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pendingBalanceText,
                        onValueChange = { pendingBalanceText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Pending Balance (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Status Chips
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MembershipStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepPurpleContainer,
                                selectedLabelColor = ElectricGreen
                            )
                        )
                    }
                }

                // Trainer Dropdown
                if (trainers.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = trainerMenuExpanded,
                        onExpandedChange = { trainerMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedTrainer?.fullName ?: "No Trainer Assigned",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Assigned Trainer (Optional)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = trainerMenuExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = trainerMenuExpanded,
                            onDismissRequest = { trainerMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("No Trainer Assigned") },
                                onClick = {
                                    selectedTrainer = null
                                    trainerMenuExpanded = false
                                }
                            )
                            trainers.filter { it.active }.forEach { trainer ->
                                DropdownMenuItem(
                                    text = { Text("${trainer.fullName} (${trainer.specialization})") },
                                    onClick = {
                                        selectedTrainer = trainer
                                        trainerMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { whatsappConsent = !whatsappConsent },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.whatsapp_consent_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = whatsappConsent, onCheckedChange = { whatsappConsent = it })
                }

                if (!localError.isNullOrBlank()) {
                    Text(localError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                Button(
                    onClick = {
                        val age = ageText.toIntOrNull()
                        val pending = pendingBalanceText.toDoubleOrNull() ?: 0.0
                        when {
                            fullName.trim().length < 2 -> localError = "Enter member's full name."
                            phone.length < 10 -> localError = "Enter a valid 10-digit mobile number."
                            age == null || age !in 10..110 -> localError = "Enter a valid age (10 - 110)."
                            KolkataTime.parseIso(startDate) == null || KolkataTime.parseIso(expiryDate) == null ->
                                localError = "Dates must use YYYY-MM-DD format."
                            else -> {
                                localError = null
                                onSave(
                                    memberCode,
                                    fullName,
                                    phone,
                                    age,
                                    gender,
                                    address,
                                    emergencyName,
                                    emergencyPhone,
                                    photoUri,
                                    selectedPlan,
                                    joiningDate,
                                    startDate,
                                    expiryDate,
                                    status,
                                    pending,
                                    whatsappConsent,
                                    selectedTrainer
                                )
                            }
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_member_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricGreen,
                        contentColor = ObsidianBlack
                    )
                ) {
                    Text(if (existingMember == null) "Save & Generate QR Pass" else "Save Changes")
                }
            }
        }
    }
}
