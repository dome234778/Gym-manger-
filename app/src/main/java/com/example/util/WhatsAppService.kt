package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.DailyReport
import com.example.domain.model.GymMember
import com.example.domain.model.GymWorkspace
import com.example.domain.model.ReminderTriggerType
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

private val Context.gymPrefsDataStore by preferencesDataStore(name = "gym_manager_local_prefs")

@JsonClass(generateAdapter = true)
data class WhatsAppCloudText(val body: String)

@JsonClass(generateAdapter = true)
data class WhatsAppCloudRequest(
    val messaging_product: String = "whatsapp",
    val to: String,
    val type: String = "text",
    val text: WhatsAppCloudText
)

interface WhatsAppCloudApi {
    @POST("v21.0/{phoneNumberId}/messages")
    suspend fun sendTextMessage(
        @Path("phoneNumberId") phoneNumberId: String,
        @Header("Authorization") bearerToken: String,
        @Body payload: WhatsAppCloudRequest
    ): Response<Map<String, Any>>
}

object WhatsAppService {
    private val KEY_WA_ACCESS_TOKEN = stringPreferencesKey("whatsapp_cloud_access_token")

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val api: WhatsAppCloudApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://graph.facebook.com/")
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(WhatsAppCloudApi::class.java)
    }

    fun observeLocalAccessToken(context: Context): Flow<String> =
        context.gymPrefsDataStore.data.map { it[KEY_WA_ACCESS_TOKEN].orEmpty() }

    suspend fun saveLocalAccessToken(context: Context, token: String) {
        context.gymPrefsDataStore.edit { prefs ->
            if (token.isBlank()) prefs.remove(KEY_WA_ACCESS_TOKEN)
            else prefs[KEY_WA_ACCESS_TOKEN] = token.trim()
        }
    }

    suspend fun getLocalAccessToken(context: Context): String =
        context.gymPrefsDataStore.data.first()[KEY_WA_ACCESS_TOKEN].orEmpty()

    fun formatPhoneForWhatsApp(phone: String): String {
        val digits = phone.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            digits.startsWith("0") && digits.length == 11 -> "91${digits.drop(1)}"
            else -> digits
        }
    }

    fun renderTemplate(
        template: String,
        member: GymMember,
        gymName: String
    ): String {
        return template
            .replace("[Member Name]", member.fullName)
            .replace("[Expiry Date]", KolkataTime.formatDisplayDate(member.expiryDate))
            .replace("[Gym Name]", gymName.ifBlank { "Gym Manager" })
            .replace("[Plan Name]", member.planName)
            .replace("[Amount Due]", KolkataTime.formatInr(member.pendingBalanceInr))
            .replace("[Member ID]", member.memberCode)
    }

    fun resolveTemplateForTrigger(
        gym: GymWorkspace,
        trigger: ReminderTriggerType
    ): String = when (trigger) {
        ReminderTriggerType.EXPIRY_7_DAYS -> gym.whatsappTemplateExpiry7d
        ReminderTriggerType.EXPIRY_3_DAYS -> gym.whatsappTemplateExpiry3d
        ReminderTriggerType.EXPIRY_TODAY -> gym.whatsappTemplateExpiryToday
        ReminderTriggerType.PAYMENT_PENDING -> gym.whatsappTemplatePaymentPending
        ReminderTriggerType.MANUAL -> gym.whatsappTemplateExpiryToday
    }

    fun openWhatsAppIntent(context: Context, phone: String, message: String): Boolean {
        val e164 = formatPhoneForWhatsApp(phone)
        val url = "https://wa.me/$e164?text=${Uri.encode(message)}"
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun sendViaCloudApi(
        phoneNumberId: String,
        accessToken: String,
        toPhone: String,
        message: String
    ): Result<Unit> {
        if (phoneNumberId.isBlank() || accessToken.isBlank()) {
            return Result.failure(IllegalStateException("WhatsApp Cloud API Phone Number ID or Access Token is missing."))
        }
        return try {
            val resp = api.sendTextMessage(
                phoneNumberId = phoneNumberId.trim(),
                bearerToken = "Bearer ${accessToken.trim()}",
                payload = WhatsAppCloudRequest(
                    to = formatPhoneForWhatsApp(toPhone),
                    text = WhatsAppCloudText(body = message)
                )
            )
            if (resp.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("WhatsApp Cloud API HTTP ${resp.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildDailyReportSummaryText(gym: GymWorkspace, report: DailyReport): String {
        return buildString {
            appendLine("*${gym.gymName.ifBlank { "GYM MANAGER" }} - Daily Report*")
            appendLine("Date: ${KolkataTime.formatDisplayDate(report.reportDate)} (IST)")
            appendLine("-------------------------")
            appendLine("Active Members: ${report.totalActiveMembers}")
            appendLine("New Registrations Today: ${report.newRegistrationsToday}")
            appendLine("Collected Today: ${KolkataTime.formatInr(report.paymentsCollectedTodayInr)}")
            appendLine("Daily Revenue: ${KolkataTime.formatInr(report.totalDailyRevenueInr)}")
            appendLine("Daily Expenses: ${KolkataTime.formatInr(report.totalDailyExpensesInr)}")
            appendLine("Pending Payments: ${KolkataTime.formatInr(report.pendingPaymentsInr)}")
            appendLine("Expired Today: ${report.expiredTodayCount}")
            appendLine("Expiring in 7 Days: ${report.expiringSoonCount}")
        }
    }

    fun sendDailyReportEmail(context: Context, ownerEmail: String, gym: GymWorkspace, report: DailyReport): Boolean {
        val subject = "${gym.gymName.ifBlank { "Gym Manager" }} Daily Report - ${report.reportDate}"
        val body = buildDailyReportSummaryText(gym, report)
        return try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:")
                putExtra(Intent.EXTRA_EMAIL, arrayOf(ownerEmail))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
