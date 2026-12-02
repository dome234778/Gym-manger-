package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GymRepository
import com.example.domain.model.AttendanceRecord
import com.example.domain.model.CheckInMethod
import com.example.domain.model.DailyReport
import com.example.domain.model.ExpenseCategory
import com.example.domain.model.Gender
import com.example.domain.model.GymExpense
import com.example.domain.model.GymMember
import com.example.domain.model.GymWorkspace
import com.example.domain.model.MemberPayment
import com.example.domain.model.MembershipPlan
import com.example.domain.model.MembershipStatus
import com.example.domain.model.PaymentMode
import com.example.domain.model.PaymentStatus
import com.example.domain.model.PlanDurationType
import com.example.domain.model.ReminderLog
import com.example.domain.model.ReminderTriggerType
import com.example.domain.model.RolePermissions
import com.example.domain.model.StaffMember
import com.example.domain.model.Trainer
import com.example.domain.model.UiState
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.util.KolkataTime
import com.example.util.PdfExporter
import com.example.util.WhatsAppService
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MemberFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    EXPIRING_7D("Expiring 7d"),
    EXPIRED("Expired"),
    PENDING("Pending")
}

data class ChartPoint(
    val label: String,
    val value: Double,
    val secondaryValue: Double = 0.0
)

data class ReminderCandidate(
    val member: GymMember,
    val trigger: ReminderTriggerType,
    val daysRemaining: Long,
    val renderedMessage: String
)

data class DashboardMetrics(
    val totalMembers: Int = 0,
    val activeMembers: Int = 0,
    val expiredMembers: Int = 0,
    val pendingMembers: Int = 0,
    val newRegistrationsThisMonth: Int = 0,
    val newRegistrationsToday: Int = 0,
    val todaysCollectionsInr: Double = 0.0,
    val weeklyRevenueInr: Double = 0.0,
    val monthlyRevenueInr: Double = 0.0,
    val monthlyExpensesInr: Double = 0.0,
    val monthlyProfitLossInr: Double = 0.0,
    val pendingPaymentsInr: Double = 0.0,
    val upcomingRenewalsCount: Int = 0,
    val expiredTodayCount: Int = 0,
    val todaysCheckInsCount: Int = 0,
    val membershipGrowthSeries: List<ChartPoint> = emptyList(),
    val revenueSeries7d: List<ChartPoint> = emptyList(),
    val monthlyRevenueVsExpenseSeries: List<ChartPoint> = emptyList()
)

data class GymDashboardData(
    val userProfile: UserProfile = UserProfile(),
    val activeGym: GymWorkspace = GymWorkspace(),
    val invitedGyms: List<GymWorkspace> = emptyList(),
    val plans: List<MembershipPlan> = emptyList(),
    val members: List<GymMember> = emptyList(),
    val payments: List<MemberPayment> = emptyList(),
    val attendance: List<AttendanceRecord> = emptyList(),
    val trainers: List<Trainer> = emptyList(),
    val expenses: List<GymExpense> = emptyList(),
    val reminders: List<ReminderLog> = emptyList(),
    val dailyReports: List<DailyReport> = emptyList(),
    val staff: List<StaffMember> = emptyList(),
    val permissions: RolePermissions = RolePermissions(
        isOwner = true,
        roleLabel = "Admin / Owner",
        canRegisterMembers = true,
        canEditMembers = true,
        canDeleteRecords = true,
        canMarkAttendance = true,
        canRecordPayments = true,
        canManagePlansAndTrainers = true,
        canManageExpensesAndPnL = true,
        canManageStaffAndSettings = true
    ),
    val metrics: DashboardMetrics = DashboardMetrics(),
    val todayReport: DailyReport = DailyReport(),
    val reminderCandidates: List<ReminderCandidate> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class GymViewModel(
    private val repository: GymRepository,
    private val currentUserId: String,
    private val currentUserEmail: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy = _isBusy.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _memberFilter = MutableStateFlow(MemberFilter.ALL)
    val memberFilter = _memberFilter.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            repository.ensureUserAndGymInitialized().onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to initialize workspace")
            }
        }
    }

    private fun <T> Flow<T>.unwrapFirestoreError(tag: String): Flow<Result<T>> =
        this.map<T, Result<T>> { Result.success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(tag, "Firestore stream error", rootError)
                emit(Result.failure(rootError))
            }

    private val activeGymIdFlow: Flow<Result<String>> =
        repository.observeUserProfile(currentUserId)
            .map { profile -> profile?.activeGymId?.takeIf { it.isNotBlank() } ?: currentUserId }
            .unwrapFirestoreError("GymVMProfile")

    val uiState: StateFlow<UiState<GymDashboardData>> =
        activeGymIdFlow.flatMapLatest { gymIdResult ->
            val gymId = gymIdResult.getOrNull()
            if (gymId == null) {
                flowOf(
                    UiState.Error(
                        gymIdResult.exceptionOrNull()?.localizedMessage ?: "Failed to load user workspace"
                    )
                )
            } else {
                val isOwner = gymId == currentUserId
                val expensesFlow = if (isOwner) {
                    repository.observeExpenses(gymId)
                } else {
                    flowOf(emptyList())
                }

                val coreStreams = combine(
                    repository.observeUserProfile(currentUserId),
                    repository.observeGymWorkspace(gymId),
                    repository.observeOwnedOrInvitedGyms(),
                    repository.observePlans(gymId),
                    repository.observeMembers(gymId)
                ) { profile, workspace, invited, plans, members ->
                    CoreBundle(
                        profile = profile ?: UserProfile(userId = currentUserId, email = currentUserEmail, activeGymId = gymId),
                        workspace = workspace ?: GymWorkspace(id = gymId, ownerId = gymId),
                        invited = invited,
                        plans = plans.sortedBy { it.durationDays },
                        members = members.sortedByDescending { it.joiningDate }
                    )
                }

                val opsStreams = combine(
                    repository.observePayments(gymId),
                    repository.observeAttendance(gymId),
                    repository.observeTrainers(gymId),
                    expensesFlow,
                    repository.observeReminders(gymId)
                ) { payments, attendance, trainers, expenses, reminders ->
                    OpsBundle(
                        payments = payments.sortedByDescending { it.paymentDate },
                        attendance = attendance.sortedWith(compareByDescending<AttendanceRecord> { it.checkInDate }.thenByDescending { it.checkInTime }),
                        trainers = trainers.sortedBy { it.fullName },
                        expenses = expenses.sortedByDescending { it.expenseDate },
                        reminders = reminders.sortedByDescending { it.sentDate }
                    )
                }

                val adminStreams = combine(
                    repository.observeDailyReports(gymId),
                    repository.observeStaff(gymId)
                ) { reports, staff ->
                    reports.sortedByDescending { it.reportDate } to staff.sortedBy { it.fullName }
                }

                combine(coreStreams, opsStreams, adminStreams) { core, ops, (reports, staff) ->
                    val staffRecord = staff.firstOrNull {
                        it.email.equals(currentUserEmail, ignoreCase = true) && it.active
                    }
                    val permissions = if (isOwner || staffRecord?.role == UserRole.ADMIN.name) {
                        RolePermissions(
                            isOwner = isOwner,
                            roleLabel = if (isOwner) "Admin / Owner" else "Admin Staff",
                            canRegisterMembers = true,
                            canEditMembers = true,
                            canDeleteRecords = isOwner,
                            canMarkAttendance = true,
                            canRecordPayments = true,
                            canManagePlansAndTrainers = isOwner,
                            canManageExpensesAndPnL = isOwner,
                            canManageStaffAndSettings = isOwner
                        )
                    } else {
                        RolePermissions(
                            isOwner = false,
                            roleLabel = "Staff",
                            canRegisterMembers = staffRecord?.canRegisterMembers ?: true,
                            canEditMembers = staffRecord?.canRegisterMembers ?: true,
                            canDeleteRecords = false,
                            canMarkAttendance = staffRecord?.canMarkAttendance ?: true,
                            canRecordPayments = staffRecord?.canRecordPayments ?: true,
                            canManagePlansAndTrainers = false,
                            canManageExpensesAndPnL = false,
                            canManageStaffAndSettings = false
                        )
                    }

                    // Auto-sync expired memberships in background if owner/staff
                    viewModelScope.launch {
                        repository.syncExpiredMemberships(gymId, core.members)
                    }

                    val metrics = computeMetrics(core.members, ops.payments, ops.attendance, ops.expenses)
                    val todayReport = compileDailyReport(
                        gymId = gymId,
                        staffEmails = core.workspace.staffEmails,
                        metrics = metrics
                    )
                    val reminderCandidates = buildReminderCandidates(core.workspace, core.members)

                    val ui: UiState<GymDashboardData> = UiState.Success(
                        GymDashboardData(
                            userProfile = core.profile,
                            activeGym = core.workspace,
                            invitedGyms = core.invited,
                            plans = core.plans,
                            members = core.members,
                            payments = ops.payments,
                            attendance = ops.attendance,
                            trainers = ops.trainers,
                            expenses = ops.expenses,
                            reminders = ops.reminders,
                            dailyReports = reports,
                            staff = staff,
                            permissions = permissions,
                            metrics = metrics,
                            todayReport = todayReport,
                            reminderCandidates = reminderCandidates
                        )
                    )
                    ui
                }.catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w("GymVM", "Dashboard stream failure", rootError)
                    emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync gym data"))
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private fun computeMetrics(
        members: List<GymMember>,
        payments: List<MemberPayment>,
        attendance: List<AttendanceRecord>,
        expenses: List<GymExpense>
    ): DashboardMetrics {
        val today = KolkataTime.todayIso()
        val monthPrefix = KolkataTime.currentMonthPrefix()

        val activeCount = members.count {
            it.membershipStatus == MembershipStatus.ACTIVE.name && !KolkataTime.isExpired(it.expiryDate)
        }
        val expiredCount = members.count {
            it.membershipStatus == MembershipStatus.EXPIRED.name ||
                (it.membershipStatus == MembershipStatus.ACTIVE.name && KolkataTime.isExpired(it.expiryDate))
        }
        val pendingCount = members.count { it.membershipStatus == MembershipStatus.PENDING.name }
        val newToday = members.count { it.joiningDate == today }
        val newThisMonth = members.count { it.joiningDate.startsWith(monthPrefix) }
        val upcomingRenewals = members.count {
            it.membershipStatus != MembershipStatus.EXPIRED.name && KolkataTime.isExpiringWithin7Days(it.expiryDate)
        }
        val expiredToday = members.count { it.expiryDate == today }

        val verifiedPayments = payments.filter { it.verified && it.paymentStatus != PaymentStatus.UNPAID.name }
        val todaysCollections = verifiedPayments.filter { it.paymentDate == today }.sumOf { it.amountPaidInr }
        val weeklyRevenue = verifiedPayments.filter { KolkataTime.isWithinLast7Days(it.paymentDate) }.sumOf { it.amountPaidInr }
        val monthlyRevenue = verifiedPayments.filter { it.paymentDate.startsWith(monthPrefix) }.sumOf { it.amountPaidInr }
        val monthlyExpenses = expenses.filter { it.expenseDate.startsWith(monthPrefix) }.sumOf { it.amountInr }
        val pendingBalanceTotal = members.sumOf { it.pendingBalanceInr.coerceAtLeast(0.0) }
        val todaysCheckIns = attendance.count { it.checkInDate == today }

        val months = KolkataTime.lastNMonthsPrefixes(6)
        val growthSeries = months.map { (prefix, label) ->
            ChartPoint(
                label = label,
                value = members.count { it.joiningDate.startsWith(prefix) }.toDouble()
            )
        }

        val last7Days = KolkataTime.lastNDaysIso(7)
        val rev7dSeries = last7Days.map { (iso, label) ->
            ChartPoint(
                label = label,
                value = verifiedPayments.filter { it.paymentDate == iso }.sumOf { it.amountPaidInr }
            )
        }

        val revVsExpSeries = months.map { (prefix, label) ->
            val rev = verifiedPayments.filter { it.paymentDate.startsWith(prefix) }.sumOf { it.amountPaidInr }
            val exp = expenses.filter { it.expenseDate.startsWith(prefix) }.sumOf { it.amountInr }
            ChartPoint(label = label, value = rev, secondaryValue = exp)
        }

        return DashboardMetrics(
            totalMembers = members.size,
            activeMembers = activeCount,
            expiredMembers = expiredCount,
            pendingMembers = pendingCount,
            newRegistrationsThisMonth = newThisMonth,
            newRegistrationsToday = newToday,
            todaysCollectionsInr = todaysCollections,
            weeklyRevenueInr = weeklyRevenue,
            monthlyRevenueInr = monthlyRevenue,
            monthlyExpensesInr = monthlyExpenses,
            monthlyProfitLossInr = monthlyRevenue - monthlyExpenses,
            pendingPaymentsInr = pendingBalanceTotal,
            upcomingRenewalsCount = upcomingRenewals,
            expiredTodayCount = expiredToday,
            todaysCheckInsCount = todaysCheckIns,
            membershipGrowthSeries = growthSeries,
            revenueSeries7d = rev7dSeries,
            monthlyRevenueVsExpenseSeries = revVsExpSeries
        )
    }

    private fun compileDailyReport(
        gymId: String,
        staffEmails: List<String>,
        metrics: DashboardMetrics
    ): DailyReport {
        val today = KolkataTime.todayIso()
        return DailyReport(
            id = today,
            ownerId = gymId,
            staffEmails = staffEmails,
            reportDate = today,
            totalActiveMembers = metrics.activeMembers.toLong(),
            newRegistrationsToday = metrics.newRegistrationsToday.toLong(),
            paymentsCollectedTodayInr = metrics.todaysCollectionsInr,
            pendingPaymentsInr = metrics.pendingPaymentsInr,
            expiredTodayCount = metrics.expiredTodayCount.toLong(),
            expiringSoonCount = metrics.upcomingRenewalsCount.toLong(),
            totalDailyRevenueInr = metrics.todaysCollectionsInr,
            totalDailyExpensesInr = 0.0
        )
    }

    private fun buildReminderCandidates(
        gym: GymWorkspace,
        members: List<GymMember>
    ): List<ReminderCandidate> {
        val candidates = mutableListOf<ReminderCandidate>()
        for (member in members) {
            val days = KolkataTime.daysUntilExpiry(member.expiryDate)
            val trigger = when {
                days == 0L -> ReminderTriggerType.EXPIRY_TODAY
                days in 1L..3L -> ReminderTriggerType.EXPIRY_3_DAYS
                days in 4L..7L -> ReminderTriggerType.EXPIRY_7_DAYS
                member.pendingBalanceInr > 0.0 -> ReminderTriggerType.PAYMENT_PENDING
                else -> null
            }
            if (trigger != null) {
                val template = WhatsAppService.resolveTemplateForTrigger(gym, trigger)
                candidates += ReminderCandidate(
                    member = member,
                    trigger = trigger,
                    daysRemaining = days,
                    renderedMessage = WhatsAppService.renderTemplate(template, member, gym.gymName)
                )
            }
        }
        return candidates.sortedBy { it.daysRemaining }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateMemberFilter(filter: MemberFilter) {
        _memberFilter.value = filter
    }

    fun nextAutoMemberCode(members: List<GymMember>): String {
        val maxNum = members.mapNotNull { m ->
            m.memberCode.removePrefix("GM-").toIntOrNull()
        }.maxOrNull() ?: 1000
        return "GM-${maxNum + 1}"
    }

    private fun currentData(): GymDashboardData? = (uiState.value as? UiState.Success)?.data

    // --- Actions ---
    fun saveMember(
        existingMember: GymMember?,
        memberCode: String,
        fullName: String,
        phone: String,
        age: Int,
        gender: Gender,
        address: String,
        emergencyContactName: String,
        emergencyContactPhone: String,
        photoUri: String?,
        plan: MembershipPlan,
        joiningDate: String,
        startDate: String,
        expiryDate: String,
        membershipStatus: MembershipStatus,
        pendingBalanceInr: Double,
        whatsappConsent: Boolean,
        assignedTrainer: Trainer?,
        onSaved: (String) -> Unit
    ) {
        val data = currentData() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveMember(
                gymId = data.activeGym.ownerId,
                staffEmails = data.activeGym.staffEmails,
                existingMember = existingMember,
                memberCode = memberCode,
                fullName = fullName,
                phone = phone,
                age = age,
                gender = gender,
                address = address,
                emergencyContactName = emergencyContactName,
                emergencyContactPhone = emergencyContactPhone,
                photoUri = photoUri,
                plan = plan,
                joiningDate = joiningDate,
                startDate = startDate,
                expiryDate = expiryDate,
                membershipStatus = membershipStatus,
                pendingBalanceInr = pendingBalanceInr,
                whatsappConsent = whatsappConsent,
                assignedTrainerId = assignedTrainer?.id,
                assignedTrainerName = assignedTrainer?.fullName,
                currentMembers = data.members
            )
            _isBusy.value = false
            result.onSuccess { memberId ->
                _events.tryEmit(if (existingMember == null) "Member registered ($memberCode)" else "Member profile updated")
                onSaved(memberId)
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Unable to save member")
            }
        }
    }

    fun deleteMember(member: GymMember, onDeleted: () -> Unit) {
        val data = currentData() ?: return
        if (!data.permissions.canDeleteRecords) {
            _events.tryEmit("Only Admin / Gym Owner can delete members.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteMember(data.activeGym.ownerId, member.id)
                .onSuccess {
                    _events.tryEmit("Removed ${member.fullName}")
                    onDeleted()
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Delete failed") }
            _isBusy.value = false
        }
    }

    fun recordPayment(
        member: GymMember,
        plan: MembershipPlan?,
        amountPaidInr: Double,
        planTotalInr: Double,
        paymentMode: PaymentMode,
        transactionId: String,
        paymentDate: String,
        verified: Boolean,
        notes: String,
        renewMembership: Boolean,
        onRecorded: (MemberPayment) -> Unit
    ) {
        val data = currentData() ?: return
        val usedPlanId = plan?.id ?: member.planId
        val usedPlanName = plan?.name ?: member.planName
        val newStart = if (renewMembership) {
            if (KolkataTime.isExpired(member.expiryDate)) KolkataTime.todayIso() else member.expiryDate
        } else null
        val newExpiry = if (renewMembership && plan != null && newStart != null) {
            KolkataTime.addDays(newStart, plan.durationDays.toInt())
        } else null

        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.recordPayment(
                gymId = data.activeGym.ownerId,
                staffEmails = data.activeGym.staffEmails,
                member = member,
                planId = usedPlanId,
                planName = usedPlanName,
                planTotalInr = planTotalInr,
                amountPaidInr = amountPaidInr,
                paymentMode = paymentMode,
                transactionId = transactionId,
                paymentDate = paymentDate,
                verifiedByStaffOrOwner = verified,
                notes = notes,
                existingPayments = data.payments,
                renewMembershipToNewExpiry = newExpiry,
                renewStartDate = newStart
            )
            _isBusy.value = false
            res.onSuccess { payment ->
                val msg = if (payment.verified) {
                    "Payment verified (${KolkataTime.formatInr(payment.amountPaidInr)}) - ${payment.receiptNumber}"
                } else {
                    "Payment saved as UNPAID (awaiting verification)"
                }
                _events.tryEmit(msg)
                onRecorded(payment)
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Payment failed")
            }
        }
    }

    fun verifyPendingPayment(payment: MemberPayment) {
        val data = currentData() ?: return
        val member = data.members.firstOrNull { it.id == payment.memberId }
        viewModelScope.launch {
            _isBusy.value = true
            repository.verifyAndMarkPaymentPaid(data.activeGym.ownerId, payment, member)
                .onSuccess { _events.tryEmit("Payment ${payment.receiptNumber} marked Paid & Verified") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Verification failed") }
            _isBusy.value = false
        }
    }

    fun checkInByQuery(rawQuery: String, method: CheckInMethod) {
        val data = currentData() ?: return
        val clean = rawQuery.trim()
        if (clean.isBlank()) {
            _events.tryEmit("Enter a Member ID or phone number")
            return
        }
        val matched = data.members.firstOrNull {
            it.memberCode.equals(clean, ignoreCase = true) ||
                it.id.equals(clean, ignoreCase = true) ||
                it.phone.filter { c -> c.isDigit() } == clean.filter { c -> c.isDigit() }
        }
        if (matched == null) {
            _events.tryEmit("No member found matching \"$clean\"")
            return
        }
        checkInMember(matched, method)
    }

    fun checkInMember(member: GymMember, method: CheckInMethod) {
        val data = currentData() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.recordCheckIn(
                gymId = data.activeGym.ownerId,
                staffEmails = data.activeGym.staffEmails,
                member = member,
                method = method,
                existingTodayAttendance = data.attendance
            ).onSuccess {
                val warn = if (member.membershipStatus != MembershipStatus.ACTIVE.name) {
                    " (Notice: Membership ${member.membershipStatus})"
                } else ""
                _events.tryEmit("Checked in ${member.fullName}$warn")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Check-in failed")
            }
            _isBusy.value = false
        }
    }

    fun sendWhatsAppReminder(
        context: Context,
        member: GymMember,
        trigger: ReminderTriggerType,
        message: String,
        useCloudApi: Boolean
    ) {
        val data = currentData() ?: return
        if (!member.whatsappConsent) {
            _events.tryEmit("${member.fullName} has not opted in to WhatsApp reminders.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            if (useCloudApi) {
                val token = WhatsAppService.getLocalAccessToken(context)
                val res = WhatsAppService.sendViaCloudApi(
                    phoneNumberId = data.activeGym.whatsappPhoneNumberId,
                    accessToken = token,
                    toPhone = member.phone,
                    message = message
                )
                val status = if (res.isSuccess) "DELIVERED" else "FAILED"
                repository.logReminder(
                    gymId = data.activeGym.ownerId,
                    staffEmails = data.activeGym.staffEmails,
                    member = member,
                    triggerType = trigger,
                    channel = "WHATSAPP_CLOUD_API",
                    messageBody = message,
                    deliveryStatus = status
                )
                if (res.isSuccess) {
                    _events.tryEmit("WhatsApp Cloud API message sent to ${member.fullName}")
                } else {
                    _events.tryEmit("Cloud API failed: ${res.exceptionOrNull()?.message}. Try Direct WhatsApp.")
                }
            } else {
                val opened = WhatsAppService.openWhatsAppIntent(context, member.phone, message)
                repository.logReminder(
                    gymId = data.activeGym.ownerId,
                    staffEmails = data.activeGym.staffEmails,
                    member = member,
                    triggerType = trigger,
                    channel = "WHATSAPP_APP",
                    messageBody = message,
                    deliveryStatus = if (opened) "SENT" else "FAILED"
                )
                _events.tryEmit(if (opened) "Opened WhatsApp for ${member.fullName}" else "WhatsApp is not installed on this device")
            }
            _isBusy.value = false
        }
    }

    fun saveTodayDailyReport() {
        val data = currentData() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val todayExpenses = data.expenses.filter { it.expenseDate == KolkataTime.todayIso() }.sumOf { it.amountInr }
            val report = data.todayReport.copy(totalDailyExpensesInr = todayExpenses)
            repository.saveDailyReportSnapshot(data.activeGym.ownerId, data.activeGym.staffEmails, report)
                .onSuccess { _events.tryEmit("Daily report saved for ${report.reportDate}") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save daily report") }
            _isBusy.value = false
        }
    }

    fun savePlan(
        existing: MembershipPlan?,
        name: String,
        durationDays: Int,
        durationType: PlanDurationType,
        priceInr: Double,
        description: String,
        active: Boolean
    ) {
        val data = currentData() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.savePlan(
                gymId = data.activeGym.ownerId,
                staffEmails = data.activeGym.staffEmails,
                existingPlan = existing,
                name = name,
                durationDays = durationDays,
                durationType = durationType,
                priceInr = priceInr,
                description = description,
                active = active
            ).onSuccess { _events.tryEmit("Membership plan saved") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save plan") }
            _isBusy.value = false
        }
    }

    fun deletePlan(planId: String) {
        val data = currentData() ?: return
        viewModelScope.launch {
            repository.deletePlan(data.activeGym.ownerId, planId)
                .onSuccess { _events.tryEmit("Plan deleted") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun saveTrainer(
        existing: Trainer?,
        fullName: String,
        phone: String,
        specialization: String,
        monthlySalaryInr: Double,
        active: Boolean
    ) {
        val data = currentData() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveTrainer(
                gymId = data.activeGym.ownerId,
                staffEmails = data.activeGym.staffEmails,
                existing = existing,
                fullName = fullName,
                phone = phone,
                specialization = specialization,
                monthlySalaryInr = monthlySalaryInr,
                active = active
            ).onSuccess { _events.tryEmit("Trainer saved") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save trainer") }
            _isBusy.value = false
        }
    }

    fun deleteTrainer(trainerId: String) {
        val data = currentData() ?: return
        viewModelScope.launch {
            repository.deleteTrainer(data.activeGym.ownerId, trainerId)
                .onSuccess { _events.tryEmit("Trainer removed") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun addExpense(title: String, category: ExpenseCategory, amountInr: Double, date: String, notes: String) {
        val data = currentData() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.addExpense(
                gymId = data.activeGym.ownerId,
                staffEmails = data.activeGym.staffEmails,
                title = title,
                category = category,
                amountInr = amountInr,
                expenseDate = date,
                notes = notes
            ).onSuccess { _events.tryEmit("Expense logged") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to add expense") }
            _isBusy.value = false
        }
    }

    fun deleteExpense(expenseId: String) {
        val data = currentData() ?: return
        viewModelScope.launch {
            repository.deleteExpense(data.activeGym.ownerId, expenseId)
                .onSuccess { _events.tryEmit("Expense deleted") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun saveStaffMember(
        fullName: String,
        email: String,
        phone: String,
        role: UserRole,
        canRegisterMembers: Boolean,
        canMarkAttendance: Boolean,
        canRecordPayments: Boolean
    ) {
        val data = currentData() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveStaffMember(
                gymId = data.activeGym.ownerId,
                currentStaff = data.staff,
                fullName = fullName,
                email = email,
                phone = phone,
                role = role,
                canRegisterMembers = canRegisterMembers,
                canMarkAttendance = canMarkAttendance,
                canRecordPayments = canRecordPayments
            ).onSuccess { _events.tryEmit("Staff access saved for $email") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update staff") }
            _isBusy.value = false
        }
    }

    fun removeStaffMember(staff: StaffMember) {
        val data = currentData() ?: return
        viewModelScope.launch {
            repository.removeStaffMember(data.activeGym.ownerId, staff, data.staff)
                .onSuccess { _events.tryEmit("Revoked access for ${staff.email}") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to remove staff") }
        }
    }

    fun switchWorkspace(gymId: String) {
        viewModelScope.launch {
            repository.switchActiveGym(gymId)
                .onSuccess { _events.tryEmit("Switched gym workspace") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Switch failed") }
        }
    }

    fun saveGymAndWhatsAppSettings(
        context: Context,
        gymName: String,
        gymPhone: String,
        gymAddress: String,
        whatsappMode: String,
        whatsappPhoneNumberId: String,
        whatsappAccessToken: String,
        template7d: String,
        template3d: String,
        templateToday: String,
        templatePending: String
    ) {
        val data = currentData() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            WhatsAppService.saveLocalAccessToken(context, whatsappAccessToken)
            repository.updateGymSettings(
                gymId = data.activeGym.ownerId,
                gymName = gymName,
                gymPhone = gymPhone,
                gymAddress = gymAddress,
                whatsappMode = whatsappMode,
                whatsappPhoneNumberId = whatsappPhoneNumberId,
                template7d = template7d,
                template3d = template3d,
                templateToday = templateToday,
                templatePending = templatePending
            ).onSuccess { _events.tryEmit("Gym & WhatsApp settings saved") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save settings") }
            _isBusy.value = false
        }
    }

    fun saveWhatsAppTemplates(
        template7d: String,
        template3d: String,
        templateToday: String,
        templatePending: String
    ) {
        val data = currentData() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateGymSettings(
                gymId = data.activeGym.ownerId,
                gymName = data.activeGym.gymName,
                gymPhone = data.activeGym.gymPhone,
                gymAddress = data.activeGym.gymAddress,
                whatsappMode = data.activeGym.whatsappMode,
                whatsappPhoneNumberId = data.activeGym.whatsappPhoneNumberId,
                template7d = template7d,
                template3d = template3d,
                templateToday = templateToday,
                templatePending = templatePending
            ).onSuccess { _events.tryEmit("WhatsApp reminder templates saved") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save templates") }
            _isBusy.value = false
        }
    }

    fun buildBackupJsonString(): String? {
        val data = currentData() ?: return null
        return PdfExporter.buildFullBackupJson(
            gym = data.activeGym,
            plans = data.plans,
            members = data.members,
            payments = data.payments,
            trainers = data.trainers,
            expenses = data.expenses
        )
    }

    fun restoreFromBackupJson(jsonText: String) {
        val data = currentData() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.restoreFromBackupJson(data.activeGym.ownerId, data.activeGym.staffEmails, jsonText)
                .onSuccess { count -> _events.tryEmit("Restored $count records from backup") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Backup restore failed") }
            _isBusy.value = false
        }
    }
}

private data class CoreBundle(
    val profile: UserProfile,
    val workspace: GymWorkspace,
    val invited: List<GymWorkspace>,
    val plans: List<MembershipPlan>,
    val members: List<GymMember>
)

private data class OpsBundle(
    val payments: List<MemberPayment>,
    val attendance: List<AttendanceRecord>,
    val trainers: List<Trainer>,
    val expenses: List<GymExpense>,
    val reminders: List<ReminderLog>
)
