package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ExpenseCategory
import com.example.domain.model.MembershipPlan
import com.example.domain.model.PlanDurationType
import com.example.domain.model.StaffMember
import com.example.domain.model.Trainer
import com.example.domain.model.UserRole
import com.example.ui.components.GymKpiCard
import com.example.ui.components.RevenueAnalyticsChart
import com.example.ui.components.StatusBadge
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
import com.example.util.WhatsAppService

@Composable
fun PlansAndTrainersScreen(
    data: GymDashboardData,
    onBack: () -> Unit,
    onSavePlan: (MembershipPlan?, String, Int, PlanDurationType, Double, String, Boolean) -> Unit,
    onDeletePlan: (String) -> Unit,
    onSaveTrainer: (Trainer?, String, String, String, Double, Boolean) -> Unit,
    onDeleteTrainer: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    var showAddPlan by remember { mutableStateOf(false) }
    var planName by remember { mutableStateOf("") }
    var planType by remember { mutableStateOf(PlanDurationType.MONTHLY) }
    var planDays by remember { mutableStateOf("30") }
    var planPrice by remember { mutableStateOf("") }
    var planDesc by remember { mutableStateOf("") }

    var showAddTrainer by remember { mutableStateOf(false) }
    var trainerName by remember { mutableStateOf("") }
    var trainerPhone by remember { mutableStateOf("") }
    var trainerSpec by remember { mutableStateOf("Strength & Conditioning") }
    var trainerSalary by remember { mutableStateOf("18000") }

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
                Text("Plans & Trainers", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }
        }

        // Membership Plans Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Membership Plans (${data.plans.size})", style = MaterialTheme.typography.titleMedium, color = NeonViolet)
                if (data.permissions.canManagePlansAndTrainers) {
                    OutlinedButton(onClick = { showAddPlan = !showAddPlan }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Plan")
                    }
                }
            }
        }

        if (showAddPlan && data.permissions.canManagePlansAndTrainers) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, ElectricPurple)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = planName, onValueChange = { planName = it }, label = { Text("Plan Name *") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PlanDurationType.entries.take(4).forEach { dt ->
                                FilterChip(
                                    selected = planType == dt,
                                    onClick = {
                                        planType = dt
                                        planDays = dt.defaultDays.toString()
                                    },
                                    label = { Text(dt.label) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = planDays,
                                onValueChange = { planDays = it.filter { c -> c.isDigit() } },
                                label = { Text("Days") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = planPrice,
                                onValueChange = { planPrice = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("Price (₹) *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(value = planDesc, onValueChange = { planDesc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                val days = planDays.toIntOrNull() ?: 30
                                val price = planPrice.toDoubleOrNull() ?: 0.0
                                if (planName.trim().length >= 2) {
                                    onSavePlan(null, planName, days, planType, price, planDesc, true)
                                    planName = ""
                                    planPrice = ""
                                    planDesc = ""
                                    showAddPlan = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricGreen, contentColor = ObsidianBlack)
                        ) { Text("Save Membership Plan") }
                    }
                }
            }
        }

        items(data.plans, key = { it.id }) { plan ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, CharcoalBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(plan.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            text = "${KolkataTime.formatInr(plan.priceInr)} • ${plan.durationDays} days (${plan.durationType})",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = ElectricGreen
                        )
                    }
                    if (data.permissions.canManagePlansAndTrainers) {
                        IconButton(onClick = { onDeletePlan(plan.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete Plan", tint = CrimsonError)
                        }
                    }
                }
            }
        }

        // Trainers Section
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Trainers (${data.trainers.size})", style = MaterialTheme.typography.titleMedium, color = ElectricGreen)
                if (data.permissions.canManagePlansAndTrainers) {
                    OutlinedButton(onClick = { showAddTrainer = !showAddTrainer }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Trainer")
                    }
                }
            }
        }

        if (showAddTrainer && data.permissions.canManagePlansAndTrainers) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, ElectricGreen)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = trainerName, onValueChange = { trainerName = it }, label = { Text("Trainer Name *") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            value = trainerPhone,
                            onValueChange = { trainerPhone = it.filter { c -> c.isDigit() }.take(12) },
                            label = { Text("Mobile Number *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(value = trainerSpec, onValueChange = { trainerSpec = it }, label = { Text("Specialization") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            value = trainerSalary,
                            onValueChange = { trainerSalary = it.filter { c -> c.isDigit() } },
                            label = { Text("Monthly Salary (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val sal = trainerSalary.toDoubleOrNull() ?: 0.0
                                if (trainerName.trim().length >= 2 && trainerPhone.length >= 8) {
                                    onSaveTrainer(null, trainerName, trainerPhone, trainerSpec, sal, true)
                                    trainerName = ""
                                    trainerPhone = ""
                                    showAddTrainer = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricGreen, contentColor = ObsidianBlack)
                        ) { Text("Save Trainer") }
                    }
                }
            }
        }

        items(data.trainers, key = { it.id }) { trainer ->
            val assignedCount = data.members.count { it.assignedTrainerId == trainer.id }
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, CharcoalBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(trainer.fullName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text("${trainer.specialization} • $assignedCount members", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text(
                            text = "+91 ${trainer.phone} • Salary ${KolkataTime.formatInr(trainer.monthlySalaryInr)}/mo",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonViolet
                        )
                    }
                    if (data.permissions.canManagePlansAndTrainers) {
                        IconButton(onClick = { onDeleteTrainer(trainer.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete Trainer", tint = CrimsonError)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExpensesAndPnLScreen(
    data: GymDashboardData,
    onBack: () -> Unit,
    onAddExpense: (String, ExpenseCategory, Double, String, String) -> Unit,
    onDeleteExpense: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ExpenseCategory.RENT) }
    var amountText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf(KolkataTime.todayIso()) }
    var notes by remember { mutableStateOf("") }

    val net = data.metrics.monthlyProfitLossInr
    val isProfit = net >= 0.0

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
                Text("Expenses & Monthly P&L", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GymKpiCard(
                    title = "Monthly Revenue",
                    value = KolkataTime.formatInr(data.metrics.monthlyRevenueInr),
                    subtitle = "Verified Collections",
                    icon = Icons.Filled.Add,
                    accentColor = ElectricGreen,
                    modifier = Modifier.weight(1f)
                )
                GymKpiCard(
                    title = "Monthly Expenses",
                    value = KolkataTime.formatInr(data.metrics.monthlyExpensesInr),
                    subtitle = "Rent, Salary & Bills",
                    icon = Icons.Filled.Delete,
                    accentColor = AmberWarning,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = if (isProfit) DeepGreenContainer else CrimsonContainer),
                border = BorderStroke(1.dp, if (isProfit) ElectricGreen else CrimsonError)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(if (isProfit) "Monthly Net Profit" else "Monthly Net Loss", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("IST ${KolkataTime.currentMonthPrefix()}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Text(
                        text = KolkataTime.formatInr(net),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = if (isProfit) ElectricGreen else CrimsonError
                    )
                }
            }
        }

        item {
            RevenueAnalyticsChart(
                points = data.metrics.monthlyRevenueVsExpenseSeries,
                title = "6-Month Revenue Trend",
                subtitle = "Monthly INR inflows"
            )
        }

        // Log Expense Form
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, CharcoalBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Log Gym Expense", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Expense Title *") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Amount (₹) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dateText,
                            onValueChange = { dateText = it },
                            label = { Text("Date (yyyy-MM-dd)") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExpenseCategory.entries.take(4).forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            if (title.trim().length >= 2 && amt > 0.0 && KolkataTime.parseIso(dateText) != null) {
                                onAddExpense(title, category, amt, dateText, notes)
                                title = ""
                                amountText = ""
                                notes = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple)
                    ) { Text("Record Expense") }
                }
            }
        }

        items(data.expenses, key = { it.id }) { exp ->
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
                        Text("${exp.title} (${exp.category})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(KolkataTime.formatDisplayDate(exp.expenseDate), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Text(
                        text = KolkataTime.formatInr(exp.amountInr),
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = AmberWarning
                    )
                    IconButton(onClick = { onDeleteExpense(exp.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete Expense", tint = CrimsonError)
                    }
                }
            }
        }
    }
}

@Composable
fun StaffAndSettingsScreen(
    data: GymDashboardData,
    onBack: () -> Unit,
    onSaveStaff: (String, String, String, UserRole, Boolean, Boolean, Boolean) -> Unit,
    onRemoveStaff: (StaffMember) -> Unit,
    onSwitchWorkspace: (String) -> Unit,
    onSaveSettings: (String, String, String, String, String, String, String, String, String, String) -> Unit,
    onBuildBackupJson: () -> String?,
    onRestoreBackupJson: (String) -> Unit,
    onSignOut: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val existingToken by WhatsAppService.observeLocalAccessToken(context).collectAsStateWithLifecycle(initialValue = "")

    var gymName by remember(data.activeGym) { mutableStateOf(data.activeGym.gymName) }
    var gymPhone by remember(data.activeGym) { mutableStateOf(data.activeGym.gymPhone) }
    var gymAddress by remember(data.activeGym) { mutableStateOf(data.activeGym.gymAddress) }
    var waCloudEnabled by remember(data.activeGym) { mutableStateOf(data.activeGym.whatsappMode == "CLOUD_API") }
    var waPhoneNumberId by remember(data.activeGym) { mutableStateOf(data.activeGym.whatsappPhoneNumberId) }
    var waAccessToken by remember(existingToken) { mutableStateOf(existingToken) }

    var staffName by remember { mutableStateOf("") }
    var staffEmail by remember { mutableStateOf("") }
    var staffPhone by remember { mutableStateOf("") }
    var staffCanReg by remember { mutableStateOf(true) }
    var staffCanAttend by remember { mutableStateOf(true) }
    var staffCanPay by remember { mutableStateOf(true) }

    val backupCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val json = onBuildBackupJson() ?: return@rememberLauncherForActivityResult
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            }
        }
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!json.isNullOrBlank()) {
                onRestoreBackupJson(json)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text("Staff, Backup & Settings", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }
        }

        // Account & Workspace Switcher
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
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
                            Text(data.userProfile.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(data.userProfile.email, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        StatusBadge(data.permissions.roleLabel, DeepPurpleContainer, NeonViolet)
                    }

                    if (data.invitedGyms.isNotEmpty() || !data.permissions.isOwner) {
                        Text("Switch Workspace", style = MaterialTheme.typography.labelLarge, color = ElectricGreen)
                        OutlinedButton(
                            onClick = { onSwitchWorkspace(data.userProfile.userId) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("My Own Gym (Owner)")
                        }
                        data.invitedGyms.filter { it.ownerId != data.userProfile.userId }.forEach { invited ->
                            OutlinedButton(
                                onClick = { onSwitchWorkspace(invited.ownerId) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Staff Access: ${invited.gymName}")
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://myaccount.google.com/security"))
                                context.startActivity(intent)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.LockReset, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Password Reset")
                        }
                        Button(
                            onClick = onSignOut,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sign_out_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonContainer, contentColor = CrimsonError)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }
        }

        // Owner-Only Sections
        if (data.permissions.canManageStaffAndSettings) {
            // Backup & Restore Database
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, ElectricGreen.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Database Backup & Restore", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = "Export a complete JSON snapshot of members, plans, payments, trainers, and expenses or restore from a previous backup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { backupCreateLauncher.launch("GymManager_Backup_${KolkataTime.todayIso()}.json") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("backup_export_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricGreen, contentColor = ObsidianBlack)
                            ) {
                                Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Backup JSON")
                            }
                            OutlinedButton(
                                onClick = { backupRestoreLauncher.launch(arrayOf("application/json")) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("backup_restore_btn")
                            ) {
                                Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Restore JSON")
                            }
                        }
                    }
                }
            }

            // Gym Profile & WhatsApp Cloud API Setup
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, CharcoalBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Gym Profile & WhatsApp API", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        OutlinedTextField(value = gymName, onValueChange = { gymName = it }, label = { Text("Gym Name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = gymPhone, onValueChange = { gymPhone = it }, label = { Text("Owner WhatsApp Phone") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = gymAddress, onValueChange = { gymAddress = it }, label = { Text("Gym Address") }, modifier = Modifier.fillMaxWidth())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Enable Meta WhatsApp Cloud API", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Switch(checked = waCloudEnabled, onCheckedChange = { waCloudEnabled = it })
                        }
                        if (waCloudEnabled) {
                            OutlinedTextField(
                                value = waPhoneNumberId,
                                onValueChange = { waPhoneNumberId = it },
                                label = { Text("WhatsApp Phone Number ID") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = waAccessToken,
                                onValueChange = { waAccessToken = it },
                                label = { Text("Cloud API Bearer Token (Stored locally)") },
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Button(
                            onClick = {
                                onSaveSettings(
                                    gymName,
                                    gymPhone,
                                    gymAddress,
                                    if (waCloudEnabled) "CLOUD_API" else "MANUAL",
                                    waPhoneNumberId,
                                    waAccessToken,
                                    data.activeGym.whatsappTemplateExpiry7d,
                                    data.activeGym.whatsappTemplateExpiry3d,
                                    data.activeGym.whatsappTemplateExpiryToday,
                                    data.activeGym.whatsappTemplatePaymentPending
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple)
                        ) { Text("Save Gym & WhatsApp Settings") }
                    }
                }
            }

            // Staff Role Manager
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, CharcoalBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = NeonViolet)
                            Text("Authorize Staff Account", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Text(
                            text = "Staff sign in with their invited Google email and access only permitted modules.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        OutlinedTextField(value = staffName, onValueChange = { staffName = it }, label = { Text("Staff Full Name *") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = staffEmail, onValueChange = { staffEmail = it }, label = { Text("Staff Google Email *") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = staffPhone, onValueChange = { staffPhone = it }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = staffCanReg, onCheckedChange = { staffCanReg = it })
                            Text("Member Registration", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = staffCanAttend, onCheckedChange = { staffCanAttend = it })
                            Text("Attendance Check-In", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = staffCanPay, onCheckedChange = { staffCanPay = it })
                            Text("Permitted Payment Updates", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                        Button(
                            onClick = {
                                if (staffName.trim().length >= 2 && staffEmail.contains("@")) {
                                    onSaveStaff(staffName, staffEmail, staffPhone, UserRole.STAFF, staffCanReg, staffCanAttend, staffCanPay)
                                    staffName = ""
                                    staffEmail = ""
                                    staffPhone = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricGreen, contentColor = ObsidianBlack)
                        ) { Text("Grant Staff Access") }
                    }
                }
            }

            items(data.staff, key = { it.id }) { st ->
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
                            Text("${st.fullName} (${st.role})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(st.email, style = MaterialTheme.typography.bodySmall, color = NeonViolet)
                            Text(
                                text = listOfNotNull(
                                    if (st.canRegisterMembers) "Members" else null,
                                    if (st.canMarkAttendance) "Check-In" else null,
                                    if (st.canRecordPayments) "Payments" else null
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricGreen
                            )
                        }
                        IconButton(onClick = { onRemoveStaff(st) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Revoke Staff", tint = CrimsonError)
                        }
                    }
                }
            }
        }
    }
}
