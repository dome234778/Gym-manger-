package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.domain.model.DailyReport
import com.example.domain.model.GymExpense
import com.example.domain.model.GymMember
import com.example.domain.model.GymWorkspace
import com.example.domain.model.MemberPayment
import com.example.domain.model.MembershipPlan
import com.example.domain.model.Trainer
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfExporter {

    fun persistAvatarToInternalStorage(context: Context, sourceUri: Uri, memberCode: String): String? {
        return try {
            val avatarsDir = File(context.filesDir, "avatars").apply { mkdirs() }
            val safeName = memberCode.replace(Regex("[^a-zA-Z0-9_-]"), "_") + "_" + System.currentTimeMillis() + ".jpg"
            val destFile = File(avatarsDir, safeName)
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                val decoded = BitmapFactory.decodeStream(input) ?: return null
                val maxDim = 360
                val scale = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height, 1f)
                val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
                FileOutputStream(destFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                if (scaled != decoded) scaled.recycle()
                decoded.recycle()
            }
            destFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun generatePaymentReceiptPdf(
        context: Context,
        gym: GymWorkspace,
        payment: MemberPayment
    ): File {
        val dir = File(context.filesDir, "receipts").apply { mkdirs() }
        val file = File(dir, "Receipt_${payment.receiptNumber}.pdf")

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#12141C") }
        val purplePaint = Paint().apply { color = Color.parseColor("#9D4EDD") }
        val greenPaint = Paint().apply { color = Color.parseColor("#00B85C") }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 12f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val labelPaint = Paint().apply {
            color = Color.parseColor("#475569")
            textSize = 13f
            isAntiAlias = true
        }
        val valuePaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 1.5f
        }

        // Top Header Band
        canvas.drawRect(0f, 0f, 595f, 130f, headerBg)
        canvas.drawRect(0f, 126f, 595f, 132f, purplePaint)
        canvas.drawText(gym.gymName.ifBlank { "GYM MANAGER" }, 40f, 52f, titlePaint)
        canvas.drawText(
            listOf(gym.gymPhone, gym.gymAddress).filter { it.isNotBlank() }.joinToString("  |  ")
                .ifBlank { "Official Membership Payment Receipt" },
            40f,
            78f,
            subtitlePaint
        )
        canvas.drawText("Receipt #: ${payment.receiptNumber}", 40f, 106f, subtitlePaint)

        var y = 175f
        canvas.drawText("PAYMENT RECEIPT", 40f, y, sectionPaint)
        val badgeText = if (payment.verified) "VERIFIED (${payment.paymentStatus})" else payment.paymentStatus
        val badgePaint = Paint(valuePaint).apply {
            color = if (payment.verified) Color.parseColor("#00994D") else Color.parseColor("#D97706")
        }
        canvas.drawText(badgeText, 410f, y, badgePaint)
        y += 18f
        canvas.drawLine(40f, y, 555f, y, linePaint)
        y += 30f

        fun drawRow(label: String, value: String) {
            canvas.drawText(label, 40f, y, labelPaint)
            canvas.drawText(value, 260f, y, valuePaint)
            y += 28f
        }

        drawRow("Member Name", payment.memberName)
        drawRow("Member ID", payment.memberCode)
        drawRow("Membership Plan", payment.planName)
        drawRow("Payment Date (IST)", KolkataTime.formatDisplayDate(payment.paymentDate))
        drawRow("Payment Mode", payment.paymentMode)
        drawRow("Transaction / Ref ID", payment.transactionId)

        y += 10f
        canvas.drawLine(40f, y, 555f, y, linePaint)
        y += 32f

        drawRow("Plan Total", KolkataTime.formatInr(payment.planTotalInr))
        drawRow("Amount Paid", KolkataTime.formatInr(payment.amountPaidInr))
        drawRow("Pending Balance", KolkataTime.formatInr(payment.pendingBalanceInr))

        if (payment.notes.isNotBlank()) {
            y += 10f
            drawRow("Notes", payment.notes.take(55))
        }

        y += 30f
        canvas.drawRect(40f, y, 555f, y + 4f, greenPaint)
        y += 32f
        canvas.drawText("Thank you for training with ${gym.gymName.ifBlank { "us" }}!", 40f, y, labelPaint)
        canvas.drawText("Generated in Asia/Kolkata timezone via Gym Manager", 40f, y + 20f, labelPaint)

        doc.finishPage(page)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateDailyReportPdf(
        context: Context,
        gym: GymWorkspace,
        report: DailyReport
    ): File {
        val dir = File(context.filesDir, "reports").apply { mkdirs() }
        val file = File(dir, "DailyReport_${report.reportDate}.pdf")

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#12141C") }
        val accentPaint = Paint().apply { color = Color.parseColor("#00E676") }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 12f
            isAntiAlias = true
        }
        val labelPaint = Paint().apply {
            color = Color.parseColor("#475569")
            textSize = 14f
            isAntiAlias = true
        }
        val valuePaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 1f
        }

        canvas.drawRect(0f, 0f, 595f, 120f, headerBg)
        canvas.drawRect(0f, 116f, 595f, 122f, accentPaint)
        canvas.drawText("${gym.gymName.ifBlank { "GYM MANAGER" }} - Daily Report", 40f, 52f, titlePaint)
        canvas.drawText("Report Date (IST): ${KolkataTime.formatDisplayDate(report.reportDate)}", 40f, 84f, subPaint)

        var y = 175f
        fun drawMetric(label: String, value: String) {
            canvas.drawText(label, 40f, y, labelPaint)
            canvas.drawText(value, 380f, y, valuePaint)
            y += 14f
            canvas.drawLine(40f, y, 555f, y, linePaint)
            y += 28f
        }

        drawMetric("Total Active Members", report.totalActiveMembers.toString())
        drawMetric("New Registrations Today", report.newRegistrationsToday.toString())
        drawMetric("Payments Collected Today", KolkataTime.formatInr(report.paymentsCollectedTodayInr))
        drawMetric("Total Daily Revenue", KolkataTime.formatInr(report.totalDailyRevenueInr))
        drawMetric("Total Daily Expenses", KolkataTime.formatInr(report.totalDailyExpensesInr))
        drawMetric("Net Daily Surplus", KolkataTime.formatInr(report.totalDailyRevenueInr - report.totalDailyExpensesInr))
        drawMetric("Total Pending Receivables", KolkataTime.formatInr(report.pendingPaymentsInr))
        drawMetric("Memberships Expired Today", report.expiredTodayCount.toString())
        drawMetric("Memberships Expiring (Next 7 Days)", report.expiringSoonCount.toString())

        doc.finishPage(page)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination?.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun buildMembersCsv(members: List<GymMember>): String {
        val sb = StringBuilder()
        // UTF-8 BOM so Microsoft Excel opens Rupee symbol cleanly
        sb.append('\uFEFF')
        sb.append("Member ID,Full Name,Phone,Age,Gender,Plan,Plan Price (INR),Joining Date,Start Date,Expiry Date,Status,Pending Balance (INR),WhatsApp Consent,Trainer,Address,Emergency Contact\n")
        for (m in members) {
            sb.append(
                listOf(
                    m.memberCode,
                    m.fullName,
                    m.phone,
                    m.age.toString(),
                    m.gender,
                    m.planName,
                    m.planPriceInr.toString(),
                    m.joiningDate,
                    m.startDate,
                    m.expiryDate,
                    m.membershipStatus,
                    m.pendingBalanceInr.toString(),
                    if (m.whatsappConsent) "Yes" else "No",
                    m.assignedTrainerName.orEmpty(),
                    m.address,
                    "${m.emergencyContactName} (${m.emergencyContactPhone})"
                ).joinToString(",") { csvCell(it) }
            ).append('\n')
        }
        return sb.toString()
    }

    fun buildDailyReportCsv(report: DailyReport): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.append("Metric,Value\n")
        sb.append("Report Date (IST),${csvCell(report.reportDate)}\n")
        sb.append("Total Active Members,${report.totalActiveMembers}\n")
        sb.append("New Registrations Today,${report.newRegistrationsToday}\n")
        sb.append("Payments Collected Today (INR),${report.paymentsCollectedTodayInr}\n")
        sb.append("Total Daily Revenue (INR),${report.totalDailyRevenueInr}\n")
        sb.append("Total Daily Expenses (INR),${report.totalDailyExpensesInr}\n")
        sb.append("Pending Payments (INR),${report.pendingPaymentsInr}\n")
        sb.append("Expired Today,${report.expiredTodayCount}\n")
        sb.append("Expiring Within 7 Days,${report.expiringSoonCount}\n")
        return sb.toString()
    }

    fun writeCsvFile(context: Context, fileName: String, csvContent: String): File {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(csvContent, Charsets.UTF_8)
        return file
    }

    fun buildFullBackupJson(
        gym: GymWorkspace,
        plans: List<MembershipPlan>,
        members: List<GymMember>,
        payments: List<MemberPayment>,
        trainers: List<Trainer>,
        expenses: List<GymExpense>
    ): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAtIst", "${KolkataTime.todayIso()} ${KolkataTime.currentTimeIso()}")
        root.put("gym", JSONObject().apply {
            put("gymName", gym.gymName)
            put("gymPhone", gym.gymPhone)
            put("gymAddress", gym.gymAddress)
            put("whatsappMode", gym.whatsappMode)
            put("whatsappPhoneNumberId", gym.whatsappPhoneNumberId)
            put("whatsappTemplateExpiry7d", gym.whatsappTemplateExpiry7d)
            put("whatsappTemplateExpiry3d", gym.whatsappTemplateExpiry3d)
            put("whatsappTemplateExpiryToday", gym.whatsappTemplateExpiryToday)
            put("whatsappTemplatePaymentPending", gym.whatsappTemplatePaymentPending)
        })
        root.put("plans", JSONArray().apply {
            plans.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("durationDays", p.durationDays)
                    put("durationType", p.durationType)
                    put("priceInr", p.priceInr)
                    put("description", p.description)
                    put("active", p.active)
                })
            }
        })
        root.put("trainers", JSONArray().apply {
            trainers.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("fullName", t.fullName)
                    put("phone", t.phone)
                    put("specialization", t.specialization)
                    put("monthlySalaryInr", t.monthlySalaryInr)
                    put("active", t.active)
                })
            }
        })
        root.put("members", JSONArray().apply {
            members.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("memberCode", m.memberCode)
                    put("fullName", m.fullName)
                    put("phone", m.phone)
                    put("age", m.age)
                    put("gender", m.gender)
                    put("address", m.address)
                    put("emergencyContactName", m.emergencyContactName)
                    put("emergencyContactPhone", m.emergencyContactPhone)
                    put("planId", m.planId)
                    put("planName", m.planName)
                    put("planPriceInr", m.planPriceInr)
                    put("joiningDate", m.joiningDate)
                    put("startDate", m.startDate)
                    put("expiryDate", m.expiryDate)
                    put("membershipStatus", m.membershipStatus)
                    put("pendingBalanceInr", m.pendingBalanceInr)
                    put("whatsappConsent", m.whatsappConsent)
                    put("assignedTrainerId", m.assignedTrainerId ?: "")
                    put("assignedTrainerName", m.assignedTrainerName ?: "")
                })
            }
        })
        root.put("payments", JSONArray().apply {
            payments.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("memberId", p.memberId)
                    put("memberCode", p.memberCode)
                    put("memberName", p.memberName)
                    put("planId", p.planId)
                    put("planName", p.planName)
                    put("amountPaidInr", p.amountPaidInr)
                    put("planTotalInr", p.planTotalInr)
                    put("pendingBalanceInr", p.pendingBalanceInr)
                    put("paymentMode", p.paymentMode)
                    put("transactionId", p.transactionId)
                    put("paymentDate", p.paymentDate)
                    put("receiptNumber", p.receiptNumber)
                    put("paymentStatus", p.paymentStatus)
                    put("verified", p.verified)
                    put("notes", p.notes)
                })
            }
        })
        root.put("expenses", JSONArray().apply {
            expenses.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("category", e.category)
                    put("amountInr", e.amountInr)
                    put("expenseDate", e.expenseDate)
                    put("notes", e.notes)
                })
            }
        })
        return root.toString(2)
    }

    private fun csvCell(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
