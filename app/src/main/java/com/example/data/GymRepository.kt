package com.example.data

import android.content.Context
import com.example.R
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
import com.example.domain.model.StaffMember
import com.example.domain.model.Trainer
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.util.KolkataTime
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

class GymRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun requireUserEmail(): String {
        return auth.currentUser?.email?.trim()?.lowercase().orEmpty()
    }

    // --- Bootstrap User Profile & Default Gym Workspace ---
    suspend fun ensureUserAndGymInitialized(): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val email = auth.currentUser?.email?.trim()?.lowercase().orEmpty().ifBlank { "$uid@gymmanager.local" }
        val displayName = auth.currentUser?.displayName?.trim().orEmpty().ifBlank { "Gym Owner" }
        val photoUrl = auth.currentUser?.photoUrl?.toString()

        return try {
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            val profile = if (!userSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "email" to email.take(200),
                    "displayName" to displayName.take(120),
                    "photoUrl" to photoUrl?.take(500),
                    "activeGymId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                userRef.set(payload).await()
                UserProfile(
                    id = uid,
                    userId = uid,
                    email = email,
                    displayName = displayName,
                    photoUrl = photoUrl,
                    activeGymId = uid
                )
            } else {
                userSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid, email = email, displayName = displayName, activeGymId = uid)
            }

            // Ensure personal Gym Workspace exists
            val gymRef = db.collection("gyms").document(uid)
            val gymSnap = gymRef.get().await()
            if (!gymSnap.exists()) {
                val defaults = GymWorkspace()
                val gymPayload = mapOf(
                    "ownerId" to uid,
                    "ownerEmail" to email.take(200),
                    "gymName" to "${displayName.split(" ").firstOrNull().orEmpty().ifBlank { "IronPulse" }} Gym".take(100),
                    "gymPhone" to "",
                    "gymAddress" to "",
                    "whatsappMode" to "MANUAL",
                    "whatsappPhoneNumberId" to "",
                    "whatsappTemplateExpiry7d" to defaults.whatsappTemplateExpiry7d,
                    "whatsappTemplateExpiry3d" to defaults.whatsappTemplateExpiry3d,
                    "whatsappTemplateExpiryToday" to defaults.whatsappTemplateExpiryToday,
                    "whatsappTemplatePaymentPending" to defaults.whatsappTemplatePaymentPending,
                    "staffEmails" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                gymRef.set(gymPayload).await()
                seedDefaultPlansIfEmpty(uid, emptyList<String>())
            } else {
                seedDefaultPlansIfEmpty(uid, gymSnap.get("staffEmails") as? List<*> ?: emptyList<String>())
            }

            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    private suspend fun seedDefaultPlansIfEmpty(gymId: String, rawStaff: List<*>) {
        val existingPlans = db.collection("gyms").document(gymId).collection("plans").limit(1).get().await()
        if (!existingPlans.isEmpty) return
        val staffEmails = rawStaff.filterIsInstance<String>().map { it.lowercase() }.take(15)
        val defaults = listOf(
            Triple("Monthly Standard", PlanDurationType.MONTHLY, 1500.0),
            Triple("Quarterly Pro", PlanDurationType.QUARTERLY, 4000.0),
            Triple("Half-Yearly Transformation", PlanDurationType.HALF_YEARLY, 7500.0),
            Triple("Annual Elite", PlanDurationType.YEARLY, 13500.0)
        )
        val batch = db.batch()
        for ((name, type, price) in defaults) {
            val docRef = db.collection("gyms").document(gymId).collection("plans").document()
            batch.set(
                docRef,
                mapOf(
                    "ownerId" to gymId,
                    "staffEmails" to staffEmails,
                    "name" to name,
                    "durationDays" to type.defaultDays,
                    "durationType" to type.name,
                    "priceInr" to price,
                    "description" to "${type.label} full gym floor & cardio access",
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    // --- Real-time Observation Streams ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "User ID mismatch" }
        val docPath = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, docPath, uid)
                }
        )
    }

    fun observeOwnedOrInvitedGyms(): Flow<List<GymWorkspace>> = flow {
        val uid = requireUserId()
        val email = requireUserEmail()
        emitAll(
            if (email.isNotBlank()) {
                db.collection("gyms")
                    .whereArrayContains("staffEmails", email)
                    .snapshots()
                    .map { snap -> snap.toObjects(GymWorkspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .catch { error -> handleFlowError(error, OperationType.LIST, "gyms", uid) }
            } else {
                db.collection("gyms")
                    .whereEqualTo("ownerId", uid)
                    .snapshots()
                    .map { snap -> snap.toObjects(GymWorkspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .catch { error -> handleFlowError(error, OperationType.LIST, "gyms", uid) }
            }
        )
    }

    fun observeGymWorkspace(gymId: String): Flow<GymWorkspace?> = flow {
        val uid = requireUserId()
        val path = "gyms/$gymId"
        emitAll(
            db.collection("gyms").document(gymId)
                .snapshots()
                .map { it.toObject(GymWorkspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> handleFlowError(error, OperationType.GET, path, uid) }
        )
    }

    private inline fun <reified T> observeGymCollection(
        gymId: String,
        collectionName: String
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val email = requireUserEmail()
        val path = "gyms/$gymId/$collectionName"
        val baseRef = db.collection("gyms").document(gymId).collection(collectionName)
        val query: Query = if (uid == gymId) {
            baseRef
        } else {
            baseRef.whereArrayContains("staffEmails", email)
        }
        emitAll(
            query.snapshots()
                .map { it.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> handleFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observePlans(gymId: String): Flow<List<MembershipPlan>> = observeGymCollection(gymId, "plans")
    fun observeMembers(gymId: String): Flow<List<GymMember>> = observeGymCollection(gymId, "members")
    fun observePayments(gymId: String): Flow<List<MemberPayment>> = observeGymCollection(gymId, "payments")
    fun observeAttendance(gymId: String): Flow<List<AttendanceRecord>> = observeGymCollection(gymId, "attendance")
    fun observeTrainers(gymId: String): Flow<List<Trainer>> = observeGymCollection(gymId, "trainers")
    fun observeExpenses(gymId: String): Flow<List<GymExpense>> = observeGymCollection(gymId, "expenses")
    fun observeReminders(gymId: String): Flow<List<ReminderLog>> = observeGymCollection(gymId, "reminders")
    fun observeDailyReports(gymId: String): Flow<List<DailyReport>> = observeGymCollection(gymId, "daily_reports")
    fun observeStaff(gymId: String): Flow<List<StaffMember>> = observeGymCollection(gymId, "staff")

    private suspend fun handleFlowError(
        error: Throwable,
        opType: OperationType,
        path: String,
        expectedUid: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, opType, path)
        }
        throw error
    }

    // --- Workspace Switching & Settings ---
    suspend fun switchActiveGym(gymId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            require(gymId.isNotBlank()) { "Gym ID cannot be blank" }
            db.collection("users").document(uid).update(
                mapOf(
                    "activeGymId" to gymId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGymSettings(
        gymId: String,
        gymName: String,
        gymPhone: String,
        gymAddress: String,
        whatsappMode: String,
        whatsappPhoneNumberId: String,
        template7d: String,
        template3d: String,
        templateToday: String,
        templatePending: String
    ): Result<Unit> {
        val path = "gyms/$gymId"
        return try {
            requireUserId()
            require(gymName.trim().length in 2..100) { "Gym name must be 2 to 100 characters" }
            val mode = if (whatsappMode == "CLOUD_API") "CLOUD_API" else "MANUAL"
            db.collection("gyms").document(gymId).update(
                mapOf(
                    "gymName" to gymName.trim().take(100),
                    "gymPhone" to gymPhone.trim().take(20),
                    "gymAddress" to gymAddress.trim().take(300),
                    "whatsappMode" to mode,
                    "whatsappPhoneNumberId" to whatsappPhoneNumberId.trim().take(80),
                    "whatsappTemplateExpiry7d" to template7d.trim().take(600),
                    "whatsappTemplateExpiry3d" to template3d.trim().take(600),
                    "whatsappTemplateExpiryToday" to templateToday.trim().take(600),
                    "whatsappTemplatePaymentPending" to templatePending.trim().take(600),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Member CRUD & Automatic Status Sync ---
    suspend fun saveMember(
        gymId: String,
        staffEmails: List<String>,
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
        assignedTrainerId: String?,
        assignedTrainerName: String?,
        currentMembers: List<GymMember>
    ): Result<String> {
        val cleanName = fullName.trim()
        val cleanPhone = phone.filter { it.isDigit() }
        val cleanCode = memberCode.trim().uppercase()
        val path = "gyms/$gymId/members"
        return try {
            val uid = requireUserId()
            require(cleanName.length in 2..100) { "Full name must be 2 to 100 characters" }
            require(cleanPhone.length in 8..15) { "Enter a valid mobile number (8-15 digits)" }
            require(age in 10..110) { "Age must be between 10 and 110" }
            require(cleanCode.length in 3..30) { "Member ID must be 3 to 30 characters" }

            // Prevent duplicate phone or memberCode across other members
            val duplicatePhone = currentMembers.any {
                it.id != existingMember?.id && it.phone.filter { c -> c.isDigit() } == cleanPhone
            }
            require(!duplicatePhone) { "A member with mobile number $cleanPhone already exists." }

            val duplicateCode = currentMembers.any {
                it.id != existingMember?.id && it.memberCode.equals(cleanCode, ignoreCase = true)
            }
            require(!duplicateCode) { "Member ID $cleanCode is already assigned." }

            val sanitizedStaff = staffEmails.map { it.lowercase() }.distinct().take(15)

            if (existingMember == null) {
                val docRef = db.collection("gyms").document(gymId).collection("members").document()
                val payload = mapOf(
                    "ownerId" to gymId,
                    "staffEmails" to sanitizedStaff,
                    "memberCode" to cleanCode,
                    "fullName" to cleanName,
                    "phone" to cleanPhone,
                    "age" to age,
                    "gender" to gender.name,
                    "address" to address.trim().take(300),
                    "emergencyContactName" to emergencyContactName.trim().take(100),
                    "emergencyContactPhone" to emergencyContactPhone.trim().take(20),
                    "photoUri" to photoUri?.take(500),
                    "planId" to plan.id,
                    "planName" to plan.name.take(80),
                    "planPriceInr" to plan.priceInr,
                    "joiningDate" to joiningDate,
                    "startDate" to startDate,
                    "expiryDate" to expiryDate,
                    "membershipStatus" to membershipStatus.name,
                    "pendingBalanceInr" to pendingBalanceInr.coerceAtLeast(0.0),
                    "whatsappConsent" to whatsappConsent,
                    "assignedTrainerId" to assignedTrainerId?.takeIf { it.isNotBlank() },
                    "assignedTrainerName" to assignedTrainerName?.takeIf { it.isNotBlank() },
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = db.collection("gyms").document(gymId).collection("members").document(existingMember.id)
                val updates = mutableMapOf<String, Any>(
                    "fullName" to cleanName,
                    "phone" to cleanPhone,
                    "age" to age,
                    "gender" to gender.name,
                    "address" to address.trim().take(300),
                    "emergencyContactName" to emergencyContactName.trim().take(100),
                    "emergencyContactPhone" to emergencyContactPhone.trim().take(20),
                    "planId" to plan.id,
                    "planName" to plan.name.take(80),
                    "planPriceInr" to plan.priceInr,
                    "startDate" to startDate,
                    "expiryDate" to expiryDate,
                    "membershipStatus" to membershipStatus.name,
                    "pendingBalanceInr" to pendingBalanceInr.coerceAtLeast(0.0),
                    "whatsappConsent" to whatsappConsent,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (photoUri != null) updates["photoUri"] = photoUri.take(500)
                if (uid == gymId) {
                    updates["memberCode"] = cleanCode
                    updates["joiningDate"] = joiningDate
                    if (assignedTrainerId != null) updates["assignedTrainerId"] = assignedTrainerId
                    if (assignedTrainerName != null) updates["assignedTrainerName"] = assignedTrainerName
                }
                docRef.update(updates).await()
                Result.success(existingMember.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMember(gymId: String, memberId: String): Result<Unit> {
        val path = "gyms/$gymId/members/$memberId"
        return try {
            requireUserId()
            require(memberId.isNotBlank())
            db.collection("gyms").document(gymId).collection("members").document(memberId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun syncExpiredMemberships(gymId: String, members: List<GymMember>) {
        val today = KolkataTime.todayIso()
        val stale = members.filter {
            it.membershipStatus == MembershipStatus.ACTIVE.name &&
                KolkataTime.parseIso(it.expiryDate) != null &&
                it.expiryDate < today
        }
        if (stale.isEmpty()) return
        try {
            val batch = db.batch()
            stale.take(50).forEach { member ->
                val ref = db.collection("gyms").document(gymId).collection("members").document(member.id)
                batch.update(
                    ref,
                    mapOf(
                        "membershipStatus" to MembershipStatus.EXPIRED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "gyms/$gymId/members")
        }
    }

    // --- Payments (Strict Verification + Duplicate Txn Guard) ---
    suspend fun recordPayment(
        gymId: String,
        staffEmails: List<String>,
        member: GymMember,
        planId: String,
        planName: String,
        planTotalInr: Double,
        amountPaidInr: Double,
        paymentMode: PaymentMode,
        transactionId: String,
        paymentDate: String,
        verifiedByStaffOrOwner: Boolean,
        notes: String,
        existingPayments: List<MemberPayment>,
        renewMembershipToNewExpiry: String? = null,
        renewStartDate: String? = null
    ): Result<MemberPayment> {
        val path = "gyms/$gymId/payments"
        return try {
            val uid = requireUserId()
            require(amountPaidInr >= 0.0) { "Amount cannot be negative" }
            require(planTotalInr >= 0.0) { "Plan total cannot be negative" }

            val cleanTxn = transactionId.trim().ifBlank {
                if (paymentMode == PaymentMode.CASH) "CASH-${KolkataTime.receiptTimestampSuffix()}" else ""
            }
            require(cleanTxn.isNotBlank()) { "Transaction / UPI Reference ID is required for ${paymentMode.label} payments." }

            if (paymentMode != PaymentMode.CASH) {
                val duplicateTxn = existingPayments.any {
                    it.transactionId.equals(cleanTxn, ignoreCase = true)
                }
                require(!duplicateTxn) { "Duplicate Transaction ID $cleanTxn detected. Payment rejected." }
            }

            // Never mark a payment as PAID/successful unless actually verified
            val pending = (planTotalInr - amountPaidInr).coerceAtLeast(0.0)
            val status = when {
                !verifiedByStaffOrOwner || amountPaidInr <= 0.0 -> PaymentStatus.UNPAID
                pending <= 0.0 -> PaymentStatus.PAID
                else -> PaymentStatus.PARTIAL
            }
            val actualVerified = verifiedByStaffOrOwner && status != PaymentStatus.UNPAID

            val receiptNumber = "RCP-${KolkataTime.receiptTimestampSuffix()}-${(100..999).random()}"
            val sanitizedStaff = staffEmails.map { it.lowercase() }.distinct().take(15)
            val payRef = db.collection("gyms").document(gymId).collection("payments").document()

            val payPayload = mapOf(
                "ownerId" to gymId,
                "staffEmails" to sanitizedStaff,
                "memberId" to member.id,
                "memberCode" to member.memberCode,
                "memberName" to member.fullName,
                "planId" to planId,
                "planName" to planName.take(80),
                "amountPaidInr" to amountPaidInr,
                "planTotalInr" to planTotalInr,
                "pendingBalanceInr" to pending,
                "paymentMode" to paymentMode.name,
                "transactionId" to cleanTxn.take(120),
                "paymentDate" to paymentDate,
                "receiptNumber" to receiptNumber,
                "paymentStatus" to status.name,
                "verified" to actualVerified,
                "notes" to notes.trim().take(300),
                "recordedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(payRef, payPayload)

            val memberRef = db.collection("gyms").document(gymId).collection("members").document(member.id)
            val newMemberStatus = when {
                !actualVerified && pending > 0.0 -> MembershipStatus.PENDING.name
                renewMembershipToNewExpiry != null -> MembershipStatus.ACTIVE.name
                KolkataTime.isExpired(member.expiryDate) -> MembershipStatus.EXPIRED.name
                pending > 0.0 && member.membershipStatus == MembershipStatus.PENDING.name -> MembershipStatus.ACTIVE.name
                else -> MembershipStatus.ACTIVE.name
            }

            val memberUpdates = mutableMapOf<String, Any>(
                "pendingBalanceInr" to pending,
                "membershipStatus" to newMemberStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (renewMembershipToNewExpiry != null && renewStartDate != null) {
                memberUpdates["planId"] = planId
                memberUpdates["planName"] = planName.take(80)
                memberUpdates["planPriceInr"] = planTotalInr
                memberUpdates["startDate"] = renewStartDate
                memberUpdates["expiryDate"] = renewMembershipToNewExpiry
            }
            batch.update(memberRef, memberUpdates)
            batch.commit().await()

            Result.success(
                MemberPayment(
                    id = payRef.id,
                    ownerId = gymId,
                    staffEmails = sanitizedStaff,
                    memberId = member.id,
                    memberCode = member.memberCode,
                    memberName = member.fullName,
                    planId = planId,
                    planName = planName,
                    amountPaidInr = amountPaidInr,
                    planTotalInr = planTotalInr,
                    pendingBalanceInr = pending,
                    paymentMode = paymentMode.name,
                    transactionId = cleanTxn,
                    paymentDate = paymentDate,
                    receiptNumber = receiptNumber,
                    paymentStatus = status.name,
                    verified = actualVerified,
                    notes = notes.trim(),
                    recordedByUid = uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun verifyAndMarkPaymentPaid(
        gymId: String,
        payment: MemberPayment,
        member: GymMember?
    ): Result<Unit> {
        val path = "gyms/$gymId/payments/${payment.id}"
        return try {
            requireUserId()
            val batch = db.batch()
            val payRef = db.collection("gyms").document(gymId).collection("payments").document(payment.id)
            batch.update(
                payRef,
                mapOf(
                    "amountPaidInr" to payment.planTotalInr,
                    "pendingBalanceInr" to 0.0,
                    "paymentStatus" to PaymentStatus.PAID.name,
                    "verified" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (member != null) {
                val memberRef = db.collection("gyms").document(gymId).collection("members").document(member.id)
                val newStatus = if (KolkataTime.isExpired(member.expiryDate)) {
                    MembershipStatus.EXPIRED.name
                } else {
                    MembershipStatus.ACTIVE.name
                }
                batch.update(
                    memberRef,
                    mapOf(
                        "pendingBalanceInr" to 0.0,
                        "membershipStatus" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Attendance Check-In ---
    suspend fun recordCheckIn(
        gymId: String,
        staffEmails: List<String>,
        member: GymMember,
        method: CheckInMethod,
        existingTodayAttendance: List<AttendanceRecord>
    ): Result<AttendanceRecord> {
        val path = "gyms/$gymId/attendance"
        return try {
            val uid = requireUserId()
            val today = KolkataTime.todayIso()
            val alreadyCheckedIn = existingTodayAttendance.any {
                it.memberId == member.id && it.checkInDate == today
            }
            require(!alreadyCheckedIn) { "${member.fullName} (${member.memberCode}) already checked in today." }

            val nowTime = KolkataTime.currentTimeIso()
            val sanitizedStaff = staffEmails.map { it.lowercase() }.distinct().take(15)
            val docRef = db.collection("gyms").document(gymId).collection("attendance").document()
            val payload = mapOf(
                "ownerId" to gymId,
                "staffEmails" to sanitizedStaff,
                "memberId" to member.id,
                "memberCode" to member.memberCode,
                "memberName" to member.fullName,
                "checkInDate" to today,
                "checkInTime" to nowTime,
                "method" to method.name,
                "membershipStatusAtCheckIn" to member.membershipStatus,
                "recordedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                AttendanceRecord(
                    id = docRef.id,
                    ownerId = gymId,
                    staffEmails = sanitizedStaff,
                    memberId = member.id,
                    memberCode = member.memberCode,
                    memberName = member.fullName,
                    checkInDate = today,
                    checkInTime = nowTime,
                    method = method.name,
                    membershipStatusAtCheckIn = member.membershipStatus,
                    recordedByUid = uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Membership Plans ---
    suspend fun savePlan(
        gymId: String,
        staffEmails: List<String>,
        existingPlan: MembershipPlan?,
        name: String,
        durationDays: Int,
        durationType: PlanDurationType,
        priceInr: Double,
        description: String,
        active: Boolean
    ): Result<Unit> {
        val path = "gyms/$gymId/plans"
        return try {
            requireUserId()
            require(name.trim().length in 2..80) { "Plan name must be 2 to 80 characters" }
            require(durationDays in 1..1825) { "Duration must be 1 to 1825 days" }
            require(priceInr >= 0.0) { "Price cannot be negative" }
            val sanitizedStaff = staffEmails.map { it.lowercase() }.distinct().take(15)

            if (existingPlan == null) {
                val ref = db.collection("gyms").document(gymId).collection("plans").document()
                ref.set(
                    mapOf(
                        "ownerId" to gymId,
                        "staffEmails" to sanitizedStaff,
                        "name" to name.trim().take(80),
                        "durationDays" to durationDays,
                        "durationType" to durationType.name,
                        "priceInr" to priceInr,
                        "description" to description.trim().take(300),
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                db.collection("gyms").document(gymId).collection("plans").document(existingPlan.id).update(
                    mapOf(
                        "name" to name.trim().take(80),
                        "durationDays" to durationDays,
                        "durationType" to durationType.name,
                        "priceInr" to priceInr,
                        "description" to description.trim().take(300),
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePlan(gymId: String, planId: String): Result<Unit> {
        val path = "gyms/$gymId/plans/$planId"
        return try {
            requireUserId()
            db.collection("gyms").document(gymId).collection("plans").document(planId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Trainers ---
    suspend fun saveTrainer(
        gymId: String,
        staffEmails: List<String>,
        existing: Trainer?,
        fullName: String,
        phone: String,
        specialization: String,
        monthlySalaryInr: Double,
        active: Boolean
    ): Result<Unit> {
        val path = "gyms/$gymId/trainers"
        return try {
            requireUserId()
            require(fullName.trim().length in 2..100) { "Trainer name must be 2 to 100 characters" }
            require(phone.filter { it.isDigit() }.length in 8..15) { "Valid phone required" }
            require(specialization.trim().length in 2..120) { "Specialization required" }
            val sanitizedStaff = staffEmails.map { it.lowercase() }.distinct().take(15)

            if (existing == null) {
                val ref = db.collection("gyms").document(gymId).collection("trainers").document()
                ref.set(
                    mapOf(
                        "ownerId" to gymId,
                        "staffEmails" to sanitizedStaff,
                        "fullName" to fullName.trim().take(100),
                        "phone" to phone.filter { it.isDigit() }.take(20),
                        "specialization" to specialization.trim().take(120),
                        "monthlySalaryInr" to monthlySalaryInr.coerceAtLeast(0.0),
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                db.collection("gyms").document(gymId).collection("trainers").document(existing.id).update(
                    mapOf(
                        "fullName" to fullName.trim().take(100),
                        "phone" to phone.filter { it.isDigit() }.take(20),
                        "specialization" to specialization.trim().take(120),
                        "monthlySalaryInr" to monthlySalaryInr.coerceAtLeast(0.0),
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTrainer(gymId: String, trainerId: String): Result<Unit> {
        val path = "gyms/$gymId/trainers/$trainerId"
        return try {
            requireUserId()
            db.collection("gyms").document(gymId).collection("trainers").document(trainerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Expenses ---
    suspend fun addExpense(
        gymId: String,
        staffEmails: List<String>,
        title: String,
        category: ExpenseCategory,
        amountInr: Double,
        expenseDate: String,
        notes: String
    ): Result<Unit> {
        val path = "gyms/$gymId/expenses"
        return try {
            val uid = requireUserId()
            require(title.trim().length in 2..120) { "Expense title must be 2 to 120 characters" }
            require(amountInr > 0.0) { "Expense amount must be greater than ₹0" }
            val sanitizedStaff = staffEmails.map { it.lowercase() }.distinct().take(15)
            val ref = db.collection("gyms").document(gymId).collection("expenses").document()
            ref.set(
                mapOf(
                    "ownerId" to gymId,
                    "staffEmails" to sanitizedStaff,
                    "title" to title.trim().take(120),
                    "category" to category.name,
                    "amountInr" to amountInr,
                    "expenseDate" to expenseDate,
                    "notes" to notes.trim().take(300),
                    "recordedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(gymId: String, expenseId: String): Result<Unit> {
        val path = "gyms/$gymId/expenses/$expenseId"
        return try {
            requireUserId()
            db.collection("gyms").document(gymId).collection("expenses").document(expenseId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- WhatsApp Reminder Logging ---
    suspend fun logReminder(
        gymId: String,
        staffEmails: List<String>,
        member: GymMember,
        triggerType: ReminderTriggerType,
        channel: String,
        messageBody: String,
        deliveryStatus: String
    ): Result<Unit> {
        val path = "gyms/$gymId/reminders"
        return try {
            requireUserId()
            val sanitizedStaff = staffEmails.map { it.lowercase() }.distinct().take(15)
            val ref = db.collection("gyms").document(gymId).collection("reminders").document()
            ref.set(
                mapOf(
                    "ownerId" to gymId,
                    "staffEmails" to sanitizedStaff,
                    "memberId" to member.id,
                    "memberName" to member.fullName,
                    "memberPhone" to member.phone,
                    "triggerType" to triggerType.name,
                    "channel" to channel,
                    "messageBody" to messageBody.take(1000),
                    "deliveryStatus" to deliveryStatus,
                    "sentDate" to KolkataTime.todayIso(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Auto Daily Report Persistence ---
    suspend fun saveDailyReportSnapshot(
        gymId: String,
        staffEmails: List<String>,
        report: DailyReport
    ): Result<Unit> {
        val path = "gyms/$gymId/daily_reports/${report.reportDate}"
        return try {
            requireUserId()
            val sanitizedStaff = staffEmails.map { it.lowercase() }.distinct().take(15)
            val ref = db.collection("gyms").document(gymId).collection("daily_reports").document(report.reportDate)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "ownerId" to gymId,
                        "staffEmails" to sanitizedStaff,
                        "reportDate" to report.reportDate,
                        "totalActiveMembers" to report.totalActiveMembers,
                        "newRegistrationsToday" to report.newRegistrationsToday,
                        "paymentsCollectedTodayInr" to report.paymentsCollectedTodayInr,
                        "pendingPaymentsInr" to report.pendingPaymentsInr,
                        "expiredTodayCount" to report.expiredTodayCount,
                        "expiringSoonCount" to report.expiringSoonCount,
                        "totalDailyRevenueInr" to report.totalDailyRevenueInr,
                        "totalDailyExpensesInr" to report.totalDailyExpensesInr,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "staffEmails" to sanitizedStaff,
                        "totalActiveMembers" to report.totalActiveMembers,
                        "newRegistrationsToday" to report.newRegistrationsToday,
                        "paymentsCollectedTodayInr" to report.paymentsCollectedTodayInr,
                        "pendingPaymentsInr" to report.pendingPaymentsInr,
                        "expiredTodayCount" to report.expiredTodayCount,
                        "expiringSoonCount" to report.expiringSoonCount,
                        "totalDailyRevenueInr" to report.totalDailyRevenueInr,
                        "totalDailyExpensesInr" to report.totalDailyExpensesInr,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Staff Role Management (Owner Only) ---
    suspend fun saveStaffMember(
        gymId: String,
        currentStaff: List<StaffMember>,
        fullName: String,
        email: String,
        phone: String,
        role: UserRole,
        canRegisterMembers: Boolean,
        canMarkAttendance: Boolean,
        canRecordPayments: Boolean
    ): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        val path = "gyms/$gymId/staff"
        return try {
            val uid = requireUserId()
            require(uid == gymId) { "Only the Gym Owner can manage staff roles." }
            require(fullName.trim().length in 2..100) { "Staff name must be 2 to 100 characters" }
            require(cleanEmail.contains("@") && cleanEmail.length <= 200) { "Valid Google email required" }

            val updatedEmails = (currentStaff.filter { it.active }.map { it.email.lowercase() } + cleanEmail)
                .distinct()
                .take(15)

            val existingStaff = currentStaff.firstOrNull { it.email.equals(cleanEmail, ignoreCase = true) }
            val staffRef = if (existingStaff != null) {
                db.collection("gyms").document(gymId).collection("staff").document(existingStaff.id)
            } else {
                db.collection("gyms").document(gymId).collection("staff").document()
            }

            if (existingStaff == null) {
                staffRef.set(
                    mapOf(
                        "ownerId" to gymId,
                        "staffEmails" to updatedEmails,
                        "fullName" to fullName.trim().take(100),
                        "email" to cleanEmail,
                        "phone" to phone.filter { it.isDigit() }.take(20),
                        "role" to role.name,
                        "canRegisterMembers" to canRegisterMembers,
                        "canMarkAttendance" to canMarkAttendance,
                        "canRecordPayments" to canRecordPayments,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                staffRef.update(
                    mapOf(
                        "staffEmails" to updatedEmails,
                        "fullName" to fullName.trim().take(100),
                        "phone" to phone.filter { it.isDigit() }.take(20),
                        "role" to role.name,
                        "canRegisterMembers" to canRegisterMembers,
                        "canMarkAttendance" to canMarkAttendance,
                        "canRecordPayments" to canRecordPayments,
                        "active" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            syncStaffEmailsAcrossGym(gymId, updatedEmails)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeStaffMember(gymId: String, staff: StaffMember, currentStaff: List<StaffMember>): Result<Unit> {
        val path = "gyms/$gymId/staff/${staff.id}"
        return try {
            val uid = requireUserId()
            require(uid == gymId) { "Only the Gym Owner can remove staff." }
            db.collection("gyms").document(gymId).collection("staff").document(staff.id).delete().await()
            val remainingEmails = currentStaff
                .filter { it.id != staff.id && it.active }
                .map { it.email.lowercase() }
                .distinct()
                .take(15)
            syncStaffEmailsAcrossGym(gymId, remainingEmails)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncStaffEmailsAcrossGym(gymId: String, staffEmails: List<String>) {
        db.collection("gyms").document(gymId).update(
            mapOf(
                "staffEmails" to staffEmails,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val collections = listOf("plans", "members", "payments", "attendance", "trainers", "reminders", "daily_reports", "staff")
        for (col in collections) {
            val docs = db.collection("gyms").document(gymId).collection(col).get().await().documents
            if (docs.isEmpty()) continue
            docs.chunked(300).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "staffEmails" to staffEmails,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
        }
    }

    // --- Backup Restore from JSON ---
    suspend fun restoreFromBackupJson(
        gymId: String,
        staffEmails: List<String>,
        jsonText: String
    ): Result<Int> {
        return try {
            val uid = requireUserId()
            require(uid == gymId) { "Only the Gym Owner can restore a full database backup." }
            val root = JSONObject(jsonText)
            val sanitizedStaff = staffEmails.map { it.lowercase() }.distinct().take(15)
            var restoredCount = 0

            val plansArr = root.optJSONArray("plans")
            if (plansArr != null) {
                for (i in 0 until plansArr.length()) {
                    val obj = plansArr.getJSONObject(i)
                    val docId = obj.optString("id").takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }
                        ?: db.collection("gyms").document(gymId).collection("plans").document().id
                    db.collection("gyms").document(gymId).collection("plans").document(docId).set(
                        mapOf(
                            "ownerId" to gymId,
                            "staffEmails" to sanitizedStaff,
                            "name" to obj.optString("name", "Restored Plan").take(80),
                            "durationDays" to obj.optInt("durationDays", 30).coerceIn(1, 1825),
                            "durationType" to PlanDurationType.fromRaw(obj.optString("durationType")).name,
                            "priceInr" to obj.optDouble("priceInr", 0.0).coerceAtLeast(0.0),
                            "description" to obj.optString("description", "").take(300),
                            "active" to obj.optBoolean("active", true),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    restoredCount++
                }
            }

            val trainersArr = root.optJSONArray("trainers")
            if (trainersArr != null) {
                for (i in 0 until trainersArr.length()) {
                    val obj = trainersArr.getJSONObject(i)
                    val docId = obj.optString("id").takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }
                        ?: db.collection("gyms").document(gymId).collection("trainers").document().id
                    db.collection("gyms").document(gymId).collection("trainers").document(docId).set(
                        mapOf(
                            "ownerId" to gymId,
                            "staffEmails" to sanitizedStaff,
                            "fullName" to obj.optString("fullName", "Trainer").take(100),
                            "phone" to obj.optString("phone", "9999999999").take(20),
                            "specialization" to obj.optString("specialization", "Strength").take(120),
                            "monthlySalaryInr" to obj.optDouble("monthlySalaryInr", 0.0).coerceAtLeast(0.0),
                            "active" to obj.optBoolean("active", true),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    restoredCount++
                }
            }

            val membersArr = root.optJSONArray("members")
            if (membersArr != null) {
                for (i in 0 until membersArr.length()) {
                    val obj = membersArr.getJSONObject(i)
                    val docId = obj.optString("id").takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }
                        ?: db.collection("gyms").document(gymId).collection("members").document().id
                    db.collection("gyms").document(gymId).collection("members").document(docId).set(
                        mapOf(
                            "ownerId" to gymId,
                            "staffEmails" to sanitizedStaff,
                            "memberCode" to obj.optString("memberCode", "GM-${1000 + i}").take(30),
                            "fullName" to obj.optString("fullName", "Member").take(100),
                            "phone" to obj.optString("phone", "9999999999").take(20),
                            "age" to obj.optInt("age", 25).coerceIn(10, 110),
                            "gender" to Gender.fromRaw(obj.optString("gender")).name,
                            "address" to obj.optString("address", "").take(300),
                            "emergencyContactName" to obj.optString("emergencyContactName", "").take(100),
                            "emergencyContactPhone" to obj.optString("emergencyContactPhone", "").take(20),
                            "planId" to obj.optString("planId", "restored_plan").ifBlank { "restored_plan" },
                            "planName" to obj.optString("planName", "Monthly").ifBlank { "Monthly" }.take(80),
                            "planPriceInr" to obj.optDouble("planPriceInr", 0.0).coerceAtLeast(0.0),
                            "joiningDate" to obj.optString("joiningDate", KolkataTime.todayIso()),
                            "startDate" to obj.optString("startDate", KolkataTime.todayIso()),
                            "expiryDate" to obj.optString("expiryDate", KolkataTime.todayIso()),
                            "membershipStatus" to MembershipStatus.fromRaw(obj.optString("membershipStatus")).name,
                            "pendingBalanceInr" to obj.optDouble("pendingBalanceInr", 0.0).coerceAtLeast(0.0),
                            "whatsappConsent" to obj.optBoolean("whatsappConsent", true),
                            "createdByUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    restoredCount++
                }
            }

            val paymentsArr = root.optJSONArray("payments")
            if (paymentsArr != null) {
                for (i in 0 until paymentsArr.length()) {
                    val obj = paymentsArr.getJSONObject(i)
                    val docId = obj.optString("id").takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }
                        ?: db.collection("gyms").document(gymId).collection("payments").document().id
                    val rawStatus = PaymentStatus.fromRaw(obj.optString("paymentStatus"))
                    val rawVerified = obj.optBoolean("verified", false) && rawStatus != PaymentStatus.UNPAID
                    db.collection("gyms").document(gymId).collection("payments").document(docId).set(
                        mapOf(
                            "ownerId" to gymId,
                            "staffEmails" to sanitizedStaff,
                            "memberId" to obj.optString("memberId", "unknown").ifBlank { "unknown" },
                            "memberCode" to obj.optString("memberCode", "GM-0000").ifBlank { "GM-0000" },
                            "memberName" to obj.optString("memberName", "Member").ifBlank { "Member" }.take(100),
                            "planId" to obj.optString("planId", "plan").ifBlank { "plan" },
                            "planName" to obj.optString("planName", "Plan").ifBlank { "Plan" }.take(80),
                            "amountPaidInr" to obj.optDouble("amountPaidInr", 0.0).coerceAtLeast(0.0),
                            "planTotalInr" to obj.optDouble("planTotalInr", 0.0).coerceAtLeast(0.0),
                            "pendingBalanceInr" to obj.optDouble("pendingBalanceInr", 0.0).coerceAtLeast(0.0),
                            "paymentMode" to PaymentMode.fromRaw(obj.optString("paymentMode")).name,
                            "transactionId" to obj.optString("transactionId", "RESTORE-$i").ifBlank { "RESTORE-$i" }.take(120),
                            "paymentDate" to obj.optString("paymentDate", KolkataTime.todayIso()),
                            "receiptNumber" to obj.optString("receiptNumber", "RCP-RESTORE-$i").ifBlank { "RCP-RESTORE-$i" },
                            "paymentStatus" to rawStatus.name,
                            "verified" to rawVerified,
                            "notes" to obj.optString("notes", "").take(300),
                            "recordedByUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    restoredCount++
                }
            }

            val expensesArr = root.optJSONArray("expenses")
            if (expensesArr != null) {
                for (i in 0 until expensesArr.length()) {
                    val obj = expensesArr.getJSONObject(i)
                    val amt = obj.optDouble("amountInr", 0.0)
                    if (amt <= 0.0) continue
                    val docId = obj.optString("id").takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }
                        ?: db.collection("gyms").document(gymId).collection("expenses").document().id
                    db.collection("gyms").document(gymId).collection("expenses").document(docId).set(
                        mapOf(
                            "ownerId" to gymId,
                            "staffEmails" to sanitizedStaff,
                            "title" to obj.optString("title", "Expense").take(120),
                            "category" to ExpenseCategory.fromRaw(obj.optString("category")).name,
                            "amountInr" to amt,
                            "expenseDate" to obj.optString("expenseDate", KolkataTime.todayIso()),
                            "notes" to obj.optString("notes", "").take(300),
                            "recordedByUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    restoredCount++
                }
            }

            Result.success(restoredCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "gyms/$gymId")
            Result.failure(e)
        }
    }
}
