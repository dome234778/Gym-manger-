package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.DailyReport
import com.example.domain.model.GymMember
import com.example.domain.model.GymWorkspace
import com.example.domain.model.MemberPayment
import com.example.domain.model.MembershipPlan
import com.example.domain.model.MembershipStatus
import com.example.domain.model.PaymentMode
import com.example.domain.model.PaymentStatus
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.PaymentsScreen
import com.example.ui.theme.GymManagerTheme
import com.example.ui.viewmodel.DashboardMetrics
import com.example.ui.viewmodel.GymDashboardData
import com.example.ui.viewmodel.MemberFilter
import com.example.util.KolkataTime
import com.example.util.PdfExporter
import com.example.util.QrGenerator
import com.google.firebase.FirebaseApp
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun initFirebaseIfNeeded() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
    }

    @Test
    fun `app name matches Gym Manager`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Gym Manager", appName)
    }

    @Test
    fun `qr generator and csv json exporters generate valid outputs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val qr = QrGenerator.generateQrBitmap("GM-1001", 256)
        assertNotNull(qr)

        val gym = GymWorkspace(ownerId = "owner1", gymName = "Titan Gym", gymPhone = "9876543210")
        val member = GymMember(
            id = "m1",
            memberCode = "GM-1001",
            fullName = "Rohan Verma",
            phone = "9876500001",
            planId = "p1",
            planName = "Monthly Standard",
            planPriceInr = 1500.0,
            joiningDate = "2026-01-01",
            startDate = "2026-01-01",
            expiryDate = KolkataTime.addDays(KolkataTime.todayIso(), 5),
            membershipStatus = MembershipStatus.ACTIVE.name
        )
        val payment = MemberPayment(
            id = "pay1",
            memberId = "m1",
            memberCode = "GM-1001",
            memberName = "Rohan Verma",
            planId = "p1",
            planName = "Monthly Standard",
            amountPaidInr = 1500.0,
            planTotalInr = 1500.0,
            pendingBalanceInr = 0.0,
            paymentMode = PaymentMode.UPI.name,
            transactionId = "UPI-99887766",
            paymentDate = KolkataTime.todayIso(),
            receiptNumber = "RCP-TEST-101",
            paymentStatus = PaymentStatus.PAID.name,
            verified = true
        )
        val report = DailyReport(
            id = KolkataTime.todayIso(),
            reportDate = KolkataTime.todayIso(),
            totalActiveMembers = 42,
            newRegistrationsToday = 3,
            paymentsCollectedTodayInr = 4500.0,
            pendingPaymentsInr = 1500.0,
            expiredTodayCount = 1,
            expiringSoonCount = 4,
            totalDailyRevenueInr = 4500.0,
            totalDailyExpensesInr = 500.0
        )

        val csv = PdfExporter.buildMembersCsv(listOf(member))
        val csvFile = PdfExporter.writeCsvFile(context, "test_members.csv", csv)
        assertTrue(csvFile.exists() && csvFile.readText().contains("GM-1001"))

        val reportCsv = PdfExporter.buildDailyReportCsv(report)
        assertTrue(reportCsv.contains("4500.0"))

        val backupJson = PdfExporter.buildFullBackupJson(
            gym = gym,
            plans = listOf(MembershipPlan(id = "p1", name = "Monthly Standard", durationDays = 30, priceInr = 1500.0)),
            members = listOf(member),
            payments = listOf(payment),
            trainers = emptyList(),
            expenses = emptyList()
        )
        val parsed = JSONObject(backupJson)
        assertEquals(1, parsed.getInt("version"))
        assertEquals(1, parsed.getJSONArray("members").length())
        assertEquals(1, parsed.getJSONArray("payments").length())
    }

    @Test
    fun `auth screen renders Google Sign-In CTA and role highlights`() {
        composeTestRule.setContent {
            GymManagerTheme {
                AuthScreen(onAuthSuccess = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("GYM MANAGER").assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `dashboard screen renders real-time KPIs and urgent renewal banner`() {
        val sampleData = buildSampleDashboardData()
        composeTestRule.setContent {
            GymManagerTheme {
                DashboardScreen(
                    data = sampleData,
                    isWideScreen = false,
                    onRegisterMember = {},
                    onOpenCheckIn = {},
                    onOpenPayments = {},
                    onOpenExpiries = {},
                    onOpenDailyReport = {},
                    onOpenMemberDetail = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("IronPulse Gym").assertIsDisplayed()
        composeTestRule.onNodeWithTag("urgent_renewals_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dash_register_member_btn").assertIsDisplayed()
    }

    @Test
    fun `members screen filters directory and shows FAB`() {
        val sampleData = buildSampleDashboardData()
        composeTestRule.setContent {
            GymManagerTheme {
                MembersScreen(
                    data = sampleData,
                    searchQuery = "Aarav",
                    selectedFilter = MemberFilter.ALL,
                    onSearchChange = {},
                    onFilterChange = {},
                    onRegisterNew = {},
                    onMemberClick = {},
                    onQuickCheckIn = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("member_card_GM-1001").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_register_member").assertIsDisplayed()
    }

    @Test
    fun `payments screen renders unverified and verified receipts properly`() {
        val sampleData = buildSampleDashboardData()
        composeTestRule.setContent {
            GymManagerTheme {
                PaymentsScreen(
                    data = sampleData,
                    preselectedMember = null,
                    isBusy = false,
                    onClearPreselected = {},
                    onRecordPayment = { _, _, _, _, _, _, _, _, _, _ -> },
                    onVerifyPending = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Payments & INR Revenue").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payments_list").performScrollToNode(hasText("Verify & Mark Paid"))
        composeTestRule.onNodeWithText("Verify & Mark Paid").assertIsDisplayed()
    }

    private fun buildSampleDashboardData(): GymDashboardData {
        val today = KolkataTime.todayIso()
        val expiringSoon = GymMember(
            id = "m1",
            memberCode = "GM-1001",
            fullName = "Aarav Patel",
            phone = "9876543210",
            planId = "p1",
            planName = "Quarterly Pro",
            planPriceInr = 4000.0,
            joiningDate = today,
            startDate = today,
            expiryDate = KolkataTime.addDays(today, 3),
            membershipStatus = MembershipStatus.ACTIVE.name,
            pendingBalanceInr = 500.0
        )
        val unpaid = MemberPayment(
            id = "pay1",
            memberId = "m1",
            memberCode = "GM-1001",
            memberName = "Aarav Patel",
            planId = "p1",
            planName = "Quarterly Pro",
            amountPaidInr = 0.0,
            planTotalInr = 4000.0,
            pendingBalanceInr = 4000.0,
            paymentMode = PaymentMode.UPI.name,
            transactionId = "UPI-PENDING-01",
            paymentDate = today,
            receiptNumber = "RCP-001",
            paymentStatus = PaymentStatus.UNPAID.name,
            verified = false
        )
        return GymDashboardData(
            activeGym = GymWorkspace(ownerId = "u1", gymName = "IronPulse Gym"),
            members = listOf(expiringSoon),
            payments = listOf(unpaid),
            metrics = DashboardMetrics(
                totalMembers = 1,
                activeMembers = 1,
                upcomingRenewalsCount = 1,
                pendingPaymentsInr = 500.0
            ),
            todayReport = DailyReport(id = today, reportDate = today, totalActiveMembers = 1)
        )
    }
}
