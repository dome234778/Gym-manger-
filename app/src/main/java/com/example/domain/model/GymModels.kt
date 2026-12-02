package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class Gender(val label: String) {
    MALE("Male"),
    FEMALE("Female"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): Gender =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MALE
    }
}

enum class MembershipStatus(val label: String) {
    ACTIVE("Active"),
    EXPIRED("Expired"),
    PENDING("Pending");

    companion object {
        fun fromRaw(raw: String?): MembershipStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class PlanDurationType(val label: String, val defaultDays: Int) {
    MONTHLY("Monthly", 30),
    QUARTERLY("Quarterly", 90),
    HALF_YEARLY("Half-Yearly", 180),
    YEARLY("Yearly", 365),
    CUSTOM("Custom", 30);

    companion object {
        fun fromRaw(raw: String?): PlanDurationType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MONTHLY
    }
}

enum class PaymentMode(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    ONLINE("Online");

    companion object {
        fun fromRaw(raw: String?): PaymentMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CASH
    }
}

enum class PaymentStatus(val label: String) {
    PAID("Paid"),
    PARTIAL("Partial"),
    UNPAID("Unpaid");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UNPAID
    }
}

enum class CheckInMethod(val label: String) {
    QR_SCAN("QR Scan"),
    MEMBER_ID("Member ID"),
    MANUAL("Manual");

    companion object {
        fun fromRaw(raw: String?): CheckInMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MANUAL
    }
}

enum class ExpenseCategory(val label: String) {
    RENT("Rent"),
    UTILITIES("Utilities"),
    EQUIPMENT("Equipment"),
    SALARY("Trainer Salary"),
    MAINTENANCE("Maintenance"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

enum class ReminderTriggerType(val label: String) {
    EXPIRY_7_DAYS("7 Days Before Expiry"),
    EXPIRY_3_DAYS("3 Days Before Expiry"),
    EXPIRY_TODAY("Expiring Today"),
    PAYMENT_PENDING("Payment Pending"),
    MANUAL("Manual Reminder");

    companion object {
        fun fromRaw(raw: String?): ReminderTriggerType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MANUAL
    }
}

enum class UserRole(val label: String) {
    ADMIN("Admin / Owner"),
    STAFF("Staff");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: STAFF
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val activeGymId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GymWorkspace(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerEmail: String = "",
    val gymName: String = "IronPulse Gym",
    val gymPhone: String = "",
    val gymAddress: String = "",
    val whatsappMode: String = "MANUAL",
    val whatsappPhoneNumberId: String = "",
    val whatsappTemplateExpiry7d: String =
        "Hello [Member Name], your gym membership expires in 7 days on [Expiry Date]. Please renew to continue your fitness journey. Thank you - [Gym Name].",
    val whatsappTemplateExpiry3d: String =
        "Hello [Member Name], reminder: your gym membership expires in 3 days on [Expiry Date]. Renew now at [Gym Name]!",
    val whatsappTemplateExpiryToday: String =
        "Hello [Member Name], your gym membership is expiring today ([Expiry Date]). Please renew your membership today. Thank you - [Gym Name].",
    val whatsappTemplatePaymentPending: String =
        "Hello [Member Name], a balance of [Amount Due] is pending for your [Plan Name] membership at [Gym Name]. Please clear at your earliest convenience.",
    val staffEmails: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MembershipPlan(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val staffEmails: List<String> = emptyList(),
    val name: String = "",
    val durationDays: Long = 30L,
    val durationType: String = PlanDurationType.MONTHLY.name,
    val priceInr: Double = 0.0,
    val description: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GymMember(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val staffEmails: List<String> = emptyList(),
    val memberCode: String = "",
    val fullName: String = "",
    val phone: String = "",
    val age: Long = 25L,
    val gender: String = Gender.MALE.name,
    val address: String = "",
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val photoUri: String? = null,
    val planId: String = "",
    val planName: String = "",
    val planPriceInr: Double = 0.0,
    val joiningDate: String = "",
    val startDate: String = "",
    val expiryDate: String = "",
    val membershipStatus: String = MembershipStatus.ACTIVE.name,
    val pendingBalanceInr: Double = 0.0,
    val whatsappConsent: Boolean = true,
    val assignedTrainerId: String? = null,
    val assignedTrainerName: String? = null,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemberPayment(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val staffEmails: List<String> = emptyList(),
    val memberId: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val planId: String = "",
    val planName: String = "",
    val amountPaidInr: Double = 0.0,
    val planTotalInr: Double = 0.0,
    val pendingBalanceInr: Double = 0.0,
    val paymentMode: String = PaymentMode.CASH.name,
    val transactionId: String = "",
    val paymentDate: String = "",
    val receiptNumber: String = "",
    val paymentStatus: String = PaymentStatus.UNPAID.name,
    val verified: Boolean = false,
    val notes: String = "",
    val recordedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val staffEmails: List<String> = emptyList(),
    val memberId: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val checkInDate: String = "",
    val checkInTime: String = "",
    val method: String = CheckInMethod.MANUAL.name,
    val membershipStatusAtCheckIn: String = MembershipStatus.ACTIVE.name,
    val recordedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Trainer(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val staffEmails: List<String> = emptyList(),
    val fullName: String = "",
    val phone: String = "",
    val specialization: String = "",
    val monthlySalaryInr: Double = 0.0,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GymExpense(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val staffEmails: List<String> = emptyList(),
    val title: String = "",
    val category: String = ExpenseCategory.OTHER.name,
    val amountInr: Double = 0.0,
    val expenseDate: String = "",
    val notes: String = "",
    val recordedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReminderLog(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val staffEmails: List<String> = emptyList(),
    val memberId: String = "",
    val memberName: String = "",
    val memberPhone: String = "",
    val triggerType: String = ReminderTriggerType.MANUAL.name,
    val channel: String = "WHATSAPP_APP",
    val messageBody: String = "",
    val deliveryStatus: String = "SENT",
    val sentDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyReport(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val staffEmails: List<String> = emptyList(),
    val reportDate: String = "",
    val totalActiveMembers: Long = 0L,
    val newRegistrationsToday: Long = 0L,
    val paymentsCollectedTodayInr: Double = 0.0,
    val pendingPaymentsInr: Double = 0.0,
    val expiredTodayCount: Long = 0L,
    val expiringSoonCount: Long = 0L,
    val totalDailyRevenueInr: Double = 0.0,
    val totalDailyExpensesInr: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val staffEmails: List<String> = emptyList(),
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = UserRole.STAFF.name,
    val canRegisterMembers: Boolean = true,
    val canMarkAttendance: Boolean = true,
    val canRecordPayments: Boolean = true,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class RolePermissions(
    val isOwner: Boolean,
    val roleLabel: String,
    val canRegisterMembers: Boolean,
    val canEditMembers: Boolean,
    val canDeleteRecords: Boolean,
    val canMarkAttendance: Boolean,
    val canRecordPayments: Boolean,
    val canManagePlansAndTrainers: Boolean,
    val canManageExpensesAndPnL: Boolean,
    val canManageStaffAndSettings: Boolean
)
