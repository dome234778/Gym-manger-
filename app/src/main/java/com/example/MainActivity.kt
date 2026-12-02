package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.GymRepository
import com.example.data.authStateFlow
import com.example.data.signOut
import com.example.domain.model.GymMember
import com.example.domain.model.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CheckInScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesAndPnLScreen
import com.example.ui.screens.MemberDetailScreen
import com.example.ui.screens.MemberFormDialog
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.OperationsHubScreen
import com.example.ui.screens.OpsSubRoute
import com.example.ui.screens.PaymentsScreen
import com.example.ui.screens.PlansAndTrainersScreen
import com.example.ui.screens.StaffAndSettingsScreen
import com.example.ui.screens.WhatsAppRemindersScreen
import com.example.ui.theme.CharcoalBase
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DeepPurpleContainer
import com.example.ui.theme.ElectricGreen
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.GymManagerTheme
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.GymDashboardData
import com.example.ui.viewmodel.GymViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.collectLatest

enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD("Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "tab_dashboard"),
    MEMBERS("Members", Icons.Filled.Groups, Icons.Outlined.Groups, "tab_members"),
    CHECK_IN("Check-In", Icons.Filled.QrCodeScanner, Icons.Outlined.QrCodeScanner, "tab_checkin"),
    PAYMENTS("Payments", Icons.Filled.Payments, Icons.Outlined.Payments, "tab_payments"),
    OPERATIONS("More", Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz, "tab_more")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GymManagerTheme {
                GymManagerRoot()
            }
        }
    }
}

@Composable
fun GymManagerRoot() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            val context = LocalContext.current
            val vm: GymViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val dbId = context.applicationContext.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        GymViewModel(
                            repository = GymRepository(db, auth),
                            currentUserId = user.uid,
                            currentUserEmail = user.email.orEmpty()
                        )
                    }
                }
            )
            AuthenticatedGymApp(viewModel = vm)
        }
    }
}

@Composable
private fun AuthenticatedGymApp(viewModel: GymViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val memberFilter by viewModel.memberFilter.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
    var opsSubRoute by rememberSaveable { mutableStateOf(OpsSubRoute.HUB) }
    var selectedMemberId by rememberSaveable { mutableStateOf<String?>(null) }
    var showMemberForm by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<GymMember?>(null) }
    var paymentPreselectedMemberId by rememberSaveable { mutableStateOf<String?>(null) }

    when (val state = uiState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = ElectricGreen)
                    Text("Syncing Gym Manager Workspace...", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.widthIn(max = 420.dp)
                ) {
                    Text("Unable to Load Gym Workspace", style = MaterialTheme.typography.titleLarge, color = CrimsonError)
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { viewModel.switchWorkspace(Firebase.auth.currentUser?.uid.orEmpty()) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple)
                    ) {
                        Text("Open My Gym Workspace")
                    }
                    OutlinedButton(
                        onClick = { signOut(credentialManager, scope) }
                    ) {
                        Text("Sign Out")
                    }
                }
            }
        }

        is UiState.Success -> {
            val data: GymDashboardData = state.data
            val selectedMember = remember(data.members, selectedMemberId) {
                selectedMemberId?.let { id -> data.members.firstOrNull { it.id == id } }
            }
            val preselectedPaymentMember = remember(data.members, paymentPreselectedMemberId) {
                paymentPreselectedMemberId?.let { id -> data.members.firstOrNull { it.id == id } }
            }

            if (selectedMember != null) {
                BackHandler { selectedMemberId = null }
            } else if (currentTab == AppTab.OPERATIONS && opsSubRoute != OpsSubRoute.HUB) {
                BackHandler { opsSubRoute = OpsSubRoute.HUB }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack)
            ) {
                val isWideScreen = maxWidth >= 840.dp

                Scaffold(
                    containerColor = ObsidianBlack,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    contentWindowInsets = WindowInsets.navigationBars,
                    bottomBar = {
                        if (!isWideScreen && selectedMember == null) {
                            NavigationBar(
                                containerColor = CharcoalBase,
                                contentColor = TextPrimary
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            currentTab = tab
                                            if (tab != AppTab.OPERATIONS) opsSubRoute = OpsSubRoute.HUB
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag(tab.testTag),
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = ElectricGreen,
                                            selectedTextColor = ElectricGreen,
                                            indicatorColor = DeepPurpleContainer,
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .statusBarsPadding()
                    ) {
                        if (isWideScreen && selectedMember == null) {
                            NavigationRail(
                                containerColor = CharcoalBase,
                                contentColor = TextPrimary,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                Spacer(Modifier.height(12.dp))
                                AppTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            currentTab = tab
                                            if (tab != AppTab.OPERATIONS) opsSubRoute = OpsSubRoute.HUB
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag(tab.testTag),
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = ElectricGreen,
                                            selectedTextColor = ElectricGreen,
                                            indicatorColor = DeepPurpleContainer,
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary
                                        )
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                            if (isBusy) {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().height(2.dp),
                                    color = ElectricGreen,
                                    trackColor = CharcoalSurface
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 1100.dp)
                                    .align(Alignment.CenterHorizontally)
                            ) {
                                if (selectedMember != null) {
                                    MemberDetailScreen(
                                        member = selectedMember,
                                        data = data,
                                        onBack = { selectedMemberId = null },
                                        onEdit = {
                                            editingMember = selectedMember
                                            showMemberForm = true
                                        },
                                        onDelete = {
                                            viewModel.deleteMember(selectedMember) {
                                                selectedMemberId = null
                                            }
                                        },
                                        onRecordPayment = { m ->
                                            selectedMemberId = null
                                            paymentPreselectedMemberId = m.id
                                            currentTab = AppTab.PAYMENTS
                                        },
                                        onSendWhatsApp = { m, trigger, msg ->
                                            viewModel.sendWhatsAppReminder(
                                                context = context,
                                                member = m,
                                                trigger = trigger,
                                                message = msg,
                                                useCloudApi = data.activeGym.whatsappMode == "CLOUD_API"
                                            )
                                        }
                                    )
                                } else {
                                    Crossfade(targetState = currentTab, label = "TabCrossfade") { tab ->
                                        when (tab) {
                                            AppTab.DASHBOARD -> DashboardScreen(
                                                data = data,
                                                isWideScreen = isWideScreen,
                                                onRegisterMember = {
                                                    editingMember = null
                                                    showMemberForm = true
                                                },
                                                onOpenCheckIn = { currentTab = AppTab.CHECK_IN },
                                                onOpenPayments = { currentTab = AppTab.PAYMENTS },
                                                onOpenExpiries = {
                                                    currentTab = AppTab.OPERATIONS
                                                    opsSubRoute = OpsSubRoute.EXPIRIES
                                                },
                                                onOpenDailyReport = {
                                                    currentTab = AppTab.OPERATIONS
                                                    opsSubRoute = OpsSubRoute.DAILY_REPORTS
                                                },
                                                onOpenMemberDetail = { m -> selectedMemberId = m.id }
                                            )

                                            AppTab.MEMBERS -> MembersScreen(
                                                data = data,
                                                searchQuery = searchQuery,
                                                selectedFilter = memberFilter,
                                                onSearchChange = viewModel::updateSearchQuery,
                                                onFilterChange = viewModel::updateMemberFilter,
                                                onRegisterNew = {
                                                    editingMember = null
                                                    showMemberForm = true
                                                },
                                                onMemberClick = { m -> selectedMemberId = m.id },
                                                onQuickCheckIn = { m ->
                                                    viewModel.checkInMember(m, com.example.domain.model.CheckInMethod.MANUAL)
                                                }
                                            )

                                            AppTab.CHECK_IN -> CheckInScreen(
                                                data = data,
                                                isBusy = isBusy,
                                                onCheckInByQuery = viewModel::checkInByQuery
                                            )

                                            AppTab.PAYMENTS -> PaymentsScreen(
                                                data = data,
                                                preselectedMember = preselectedPaymentMember,
                                                isBusy = isBusy,
                                                onClearPreselected = { paymentPreselectedMemberId = null },
                                                onRecordPayment = { member, plan, paid, total, mode, txnId, date, verified, notes, renew ->
                                                    viewModel.recordPayment(
                                                        member = member,
                                                        plan = plan,
                                                        amountPaidInr = paid,
                                                        planTotalInr = total,
                                                        paymentMode = mode,
                                                        transactionId = txnId,
                                                        paymentDate = date,
                                                        verified = verified,
                                                        notes = notes,
                                                        renewMembership = renew,
                                                        onRecorded = {}
                                                    )
                                                },
                                                onVerifyPending = viewModel::verifyPendingPayment
                                            )

                                            AppTab.OPERATIONS -> {
                                                when (opsSubRoute) {
                                                    OpsSubRoute.WHATSAPP -> WhatsAppRemindersScreen(
                                                        data = data,
                                                        onBack = { opsSubRoute = OpsSubRoute.HUB },
                                                        onSendReminder = { member, trigger, msg, useCloud ->
                                                            viewModel.sendWhatsAppReminder(
                                                                context = context,
                                                                member = member,
                                                                trigger = trigger,
                                                                message = msg,
                                                                useCloudApi = useCloud
                                                            )
                                                        },
                                                        onSaveTemplates = viewModel::saveWhatsAppTemplates
                                                    )

                                                    OpsSubRoute.PLANS_TRAINERS -> PlansAndTrainersScreen(
                                                        data = data,
                                                        onBack = { opsSubRoute = OpsSubRoute.HUB },
                                                        onSavePlan = viewModel::savePlan,
                                                        onDeletePlan = viewModel::deletePlan,
                                                        onSaveTrainer = viewModel::saveTrainer,
                                                        onDeleteTrainer = viewModel::deleteTrainer
                                                    )

                                                    OpsSubRoute.EXPENSES_PNL -> ExpensesAndPnLScreen(
                                                        data = data,
                                                        onBack = { opsSubRoute = OpsSubRoute.HUB },
                                                        onAddExpense = viewModel::addExpense,
                                                        onDeleteExpense = viewModel::deleteExpense
                                                    )

                                                    OpsSubRoute.STAFF_SETTINGS -> StaffAndSettingsScreen(
                                                        data = data,
                                                        onBack = { opsSubRoute = OpsSubRoute.HUB },
                                                        onSaveStaff = viewModel::saveStaffMember,
                                                        onRemoveStaff = viewModel::removeStaffMember,
                                                        onSwitchWorkspace = viewModel::switchWorkspace,
                                                        onSaveSettings = { gymName, gymPhone, gymAddress, waMode, waPhoneId, waToken, t7, t3, tToday, tPending ->
                                                            viewModel.saveGymAndWhatsAppSettings(
                                                                context = context,
                                                                gymName = gymName,
                                                                gymPhone = gymPhone,
                                                                gymAddress = gymAddress,
                                                                whatsappMode = waMode,
                                                                whatsappPhoneNumberId = waPhoneId,
                                                                whatsappAccessToken = waToken,
                                                                template7d = t7,
                                                                template3d = t3,
                                                                templateToday = tToday,
                                                                templatePending = tPending
                                                            )
                                                        },
                                                        onBuildBackupJson = viewModel::buildBackupJsonString,
                                                        onRestoreBackupJson = viewModel::restoreFromBackupJson,
                                                        onSignOut = { signOut(credentialManager, scope) }
                                                    )

                                                    else -> OperationsHubScreen(
                                                        data = data,
                                                        activeSubRoute = opsSubRoute,
                                                        onSelectSubRoute = { opsSubRoute = it },
                                                        onRenewMember = { member ->
                                                            paymentPreselectedMemberId = member.id
                                                            currentTab = AppTab.PAYMENTS
                                                        },
                                                        onSendWhatsApp = { member, trigger, msg ->
                                                            viewModel.sendWhatsAppReminder(
                                                                context = context,
                                                                member = member,
                                                                trigger = trigger,
                                                                message = msg,
                                                                useCloudApi = data.activeGym.whatsappMode == "CLOUD_API"
                                                            )
                                                        },
                                                        onSaveDailyReport = viewModel::saveTodayDailyReport
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showMemberForm) {
                MemberFormDialog(
                    existingMember = editingMember,
                    suggestedCode = viewModel.nextAutoMemberCode(data.members),
                    plans = data.plans,
                    trainers = data.trainers,
                    isBusy = isBusy,
                    onDismiss = {
                        showMemberForm = false
                        editingMember = null
                    },
                    onSave = { code, name, phone, age, gender, address, emName, emPhone, photo, plan, join, start, expiry, status, pending, consent, trainer ->
                        viewModel.saveMember(
                            existingMember = editingMember,
                            memberCode = code,
                            fullName = name,
                            phone = phone,
                            age = age,
                            gender = gender,
                            address = address,
                            emergencyContactName = emName,
                            emergencyContactPhone = emPhone,
                            photoUri = photo,
                            plan = plan,
                            joiningDate = join,
                            startDate = start,
                            expiryDate = expiry,
                            membershipStatus = status,
                            pendingBalanceInr = pending,
                            whatsappConsent = consent,
                            assignedTrainer = trainer,
                            onSaved = {
                                showMemberForm = false
                                editingMember = null
                            }
                        )
                    }
                )
            }
        }
    }
}
