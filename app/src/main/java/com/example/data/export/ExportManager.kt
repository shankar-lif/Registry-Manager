package com.example.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.R
import com.example.core.branding.BrandingConfig
import com.example.core.security.PiiMasking
import com.example.data.model.AuditLogModel
import com.example.data.model.RegistryApplication
import com.example.data.model.RegistryDocument
import com.example.data.model.RegistryStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ExportManager(private val context: Context) {
    private val appContext = context.applicationContext

    private fun exportsDir(): File = File(appContext.filesDir, "exports").apply {
        if (!exists()) mkdirs()
    }

    private fun formatCurrency(amount: Double): String =
        NumberFormat.getCurrencyInstance(Locale("en", "IN")).format(amount)

    private fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return "-"
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(millis))
    }

    private fun loadBrandLogoBitmap(branding: BrandingConfig): Bitmap? {
        return try {
            if (branding.customLogoPath.isNotBlank() && File(branding.customLogoPath).exists()) {
                decodeScaledBitmap(File(branding.customLogoPath), 80, 80)
            } else {
                BitmapFactory.decodeResource(appContext.resources, R.drawable.ic_registry_emblem_1797147244893)
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Generates a Sashi & Company branded A4 legal dossier PDF for a single registry application.
     */
    suspend fun generateApplicationPdf(
        application: RegistryApplication,
        documents: List<RegistryDocument>,
        branding: BrandingConfig
    ): Result<File> = withContext(Dispatchers.IO) {
        val pdfDocument = PdfDocument()
        try {
            val pageWidth = 595
            val pageHeight = 842
            val margin = 36f
            val contentWidth = pageWidth - margin * 2

            var pageNumber = 1
            var currentPage = pdfDocument.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            )
            var canvas: Canvas = currentPage.canvas
            var y = 0f

            val royalBlue = Color.parseColor("#0A3C6F")
            val lightBlueBg = Color.parseColor("#EEF4FC")
            val borderGray = Color.parseColor("#CBD5E1")
            val inkDark = Color.parseColor("#0F172A")
            val inkMuted = Color.parseColor("#475569")

            val headerFill = Paint().apply { color = royalBlue; style = Paint.Style.FILL }
            val sectionBg = Paint().apply { color = lightBlueBg; style = Paint.Style.FILL }
            val linePaint = Paint().apply { color = borderGray; strokeWidth = 1f }
            val titleWhite = Paint().apply {
                color = Color.WHITE; textSize = 15.5f; isAntiAlias = true
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subWhite = Paint().apply {
                color = Color.parseColor("#DBEAFE"); textSize = 9.2f; isAntiAlias = true
            }
            val sectionPaint = Paint().apply {
                color = royalBlue; textSize = 10.5f; isAntiAlias = true
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val labelPaint = Paint().apply {
                color = inkMuted; textSize = 8.8f; isAntiAlias = true
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val valuePaint = Paint().apply { color = inkDark; textSize = 9.2f; isAntiAlias = true }
            val footerPaint = Paint().apply { color = inkMuted; textSize = 8f; isAntiAlias = true }

            fun drawFooter(c: Canvas, pNum: Int) {
                c.drawLine(margin, pageHeight - 30f, pageWidth - margin, pageHeight - 30f, linePaint)
                c.drawText(
                    "${branding.companyName} • ${branding.appName} • ${application.applicationNumber} • ${formatTimestamp(System.currentTimeMillis())}",
                    margin,
                    pageHeight - 16f,
                    footerPaint
                )
                c.drawText("Page $pNum", pageWidth - margin - 38f, pageHeight - 16f, footerPaint)
            }

            fun ensureSpace(needed: Float) {
                if (y + needed > pageHeight - 44f) {
                    drawFooter(canvas, pageNumber)
                    pdfDocument.finishPage(currentPage)
                    pageNumber += 1
                    currentPage = pdfDocument.startPage(
                        PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    )
                    canvas = currentPage.canvas
                    y = margin
                }
            }

            fun drawSectionHeader(title: String) {
                ensureSpace(28f)
                canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 20f), 4f, 4f, sectionBg)
                canvas.drawText(title.uppercase(Locale.US), margin + 8f, y + 14f, sectionPaint)
                y += 28f
            }

            fun drawWrappedLine(label: String, value: String) {
                val safeVal = value.ifBlank { "-" }
                val text = if (label.isNotBlank()) "$label: $safeVal" else safeVal
                val lines = text.chunked(84)
                ensureSpace(lines.size * 13f + 4f)
                lines.forEachIndexed { index, line ->
                    if (index == 0 && label.isNotBlank()) {
                        canvas.drawText("$label:", margin + 4f, y, labelPaint)
                        val labelWidth = labelPaint.measureText("$label: ")
                        canvas.drawText(line.removePrefix("$label: "), margin + 4f + labelWidth, y, valuePaint)
                    } else {
                        canvas.drawText(line, margin + 12f, y, valuePaint)
                    }
                    y += 13f
                }
                y += 2f
            }

            fun drawTwoCol(l1: String, v1: String, l2: String, v2: String) {
                ensureSpace(16f)
                val midX = margin + contentWidth / 2f + 6f
                canvas.drawText("$l1: ", margin + 4f, y, labelPaint)
                canvas.drawText(v1.ifBlank { "-" }.take(34), margin + 4f + labelPaint.measureText("$l1: "), y, valuePaint)
                canvas.drawText("$l2: ", midX, y, labelPaint)
                canvas.drawText(v2.ifBlank { "-" }.take(34), midX + labelPaint.measureText("$l2: "), y, valuePaint)
                y += 15f
            }

            // Branded Sashi & Company Letterhead Banner + Logo Emblem
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, headerFill)
            val logoBmp = loadBrandLogoBitmap(branding)
            val textStartX = if (logoBmp != null) {
                canvas.drawBitmap(logoBmp, null, RectF(margin, 18f, margin + 56f, 74f), null)
                logoBmp.recycle()
                margin + 68f
            } else margin

            canvas.drawText(branding.companyName.uppercase(Locale.US).take(44), textStartX, 30f, titleWhite)
            canvas.drawText("${branding.appName} — ${branding.letterheadSubtitle}".take(76), textStartX, 46f, subWhite)
            val contactLine = listOfNotNull(
                branding.officeAddress.takeIf { it.isNotBlank() },
                branding.contactPhone.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
                branding.licenseNumber.takeIf { it.isNotBlank() }?.let { "Lic: $it" }
            ).joinToString("  |  ")
            if (contactLine.isNotBlank()) {
                canvas.drawText(contactLine.take(82), textStartX, 62f, subWhite)
            }
            canvas.drawText(
                "APPLICATION ID: ${application.applicationNumber}   |   STATUS: ${application.statusEnum.labelEn}",
                textStartX,
                80f,
                subWhite
            )
            y = 112f

            // 1. Applicant
            drawSectionHeader("1. Application & Applicant Details")
            drawTwoCol("Application ID", application.applicationNumber, "Deed Type", application.deedType)
            drawTwoCol("Status", application.statusEnum.labelEn, "Applicant Name", application.applicantName)
            drawTwoCol("Father/Husband", application.applicantGuardianName, "Phone", application.applicantPhone)
            drawTwoCol("Email", application.applicantEmail, "PAN / Aadhaar(4)", "${PiiMasking.maskPan(application.applicantPan)} / ${application.applicantAadhaarLast4}")
            drawWrappedLine("Applicant Address", application.applicantAddress)

            // 2. Buyers
            drawSectionHeader("2. Buyer / Purchaser Details (${application.buyerList.size})")
            if (application.buyerList.isEmpty()) drawWrappedLine("", "No buyers recorded.")
            else application.buyerList.forEachIndexed { idx, b ->
                val ocrTag = buildString {
                    if (b.aadhaarFrontConfirmed) append(" [Aadhaar OCR Confirmed]")
                    if (b.panConfirmed) append(" [PAN OCR Confirmed]")
                }
                drawWrappedLine(
                    "Buyer ${idx + 1}",
                    "${b.name} (S/o / W/o: ${b.guardianName}) | DOB: ${b.dob.ifBlank { "-" }} | Gender: ${b.gender.ifBlank { "-" }} | Ph: ${b.phone} | Aadhaar: ${b.idNumber.ifBlank { "-" }} | PAN: ${b.panNumber.ifBlank { "-" }} | Share: ${b.sharePercent} | Addr: ${b.address}$ocrTag"
                )
            }

            // 3. Sellers
            drawSectionHeader("3. Seller / Vendor Details (${application.sellerList.size})")
            if (application.sellerList.isEmpty()) drawWrappedLine("", "No sellers recorded.")
            else application.sellerList.forEachIndexed { idx, s ->
                val ocrTag = buildString {
                    if (s.aadhaarFrontConfirmed) append(" [Aadhaar OCR Confirmed]")
                    if (s.panConfirmed) append(" [PAN OCR Confirmed]")
                }
                drawWrappedLine(
                    "Seller ${idx + 1}",
                    "${s.name} (S/o / W/o: ${s.guardianName}) | DOB: ${s.dob.ifBlank { "-" }} | Gender: ${s.gender.ifBlank { "-" }} | Ph: ${s.phone} | Aadhaar: ${s.idNumber.ifBlank { "-" }} | PAN: ${s.panNumber.ifBlank { "-" }} | Share: ${s.sharePercent} | Addr: ${s.address}$ocrTag"
                )
            }

            // 4. Bihar Land Details
            drawSectionHeader("4. Bihar Land & Property Details")
            drawTwoCol("District", application.district, "Subdivision", application.subdivision)
            drawTwoCol("Anchal (Circle)", application.anchal, "Mauza", application.mauza)
            drawTwoCol("Thana Name", application.thanaName, "Thana No.", application.thanaNumber)
            drawTwoCol("Khata No.", application.khataNumber, "Khesra (Plot) No.", application.khesraNumber)
            drawTwoCol("Jamabandi No.", application.jamabandiNumber, "Rakba (Area)", "${application.rakbaArea} ${application.rakbaUnit}")
            drawTwoCol("Land Category", application.landCategory, "SRO Office", application.registryOfficeName)
            drawWrappedLine("Property Address", application.propertyAddress)
            drawTwoCol("North Boundary", application.boundaryNorth, "South Boundary", application.boundarySouth)
            drawTwoCol("East Boundary", application.boundaryEast, "West Boundary", application.boundaryWest)

            // 5. Valuation & PAN Threshold Status
            drawSectionHeader("5. Property Valuation & Transaction Details")
            drawTwoCol("Circle Rate Value", formatCurrency(application.circleRateValue), "Transaction Amt", formatCurrency(application.considerationAmount))
            drawTwoCol("Stamp Duty", formatCurrency(application.stampDutyAmount), "Registration Fee", formatCurrency(application.registrationFeeAmount))
            drawTwoCol("Payment Mode", application.paymentMode, "PAN Requirement", if (application.isPanMandatory) "Mandatory (>= ₹10,00,000)" else "Optional (< ₹10,00,000)")
            drawWrappedLine("Payment Reference / Date", "${application.paymentReference} (${application.paymentDate})")

            // 6. Registry Office & Appointment
            drawSectionHeader("6. Registry Office & Appointment Details")
            drawTwoCol("Registry Office", application.registryOfficeName, "Office District", application.registryOfficeDistrict)
            drawTwoCol("Token Number", application.tokenNumber, "Deed Writer", application.deedWriterName)
            drawTwoCol("Appointment Date", application.appointmentDate, "Appointment Time", application.appointmentTime)
            drawWrappedLine("Appointment Notes", application.appointmentNotes)

            // 7. Witnesses
            drawSectionHeader("7. Witness Details (${application.witnessList.size})")
            if (application.witnessList.isEmpty()) drawWrappedLine("", "No witnesses recorded.")
            else application.witnessList.forEachIndexed { idx, w ->
                drawWrappedLine("Witness ${idx + 1}", "${w.name} (S/o: ${w.guardianName}) | Ph: ${w.phone} | ID: ${w.idNumber} | Addr: ${w.address}")
            }

            // 8. Document Checklist
            drawSectionHeader("8. Document Verification Checklist")
            application.checklistItems.forEach { item ->
                val stateStr = buildString {
                    append(if (item.uploaded) "[UPLOADED (${item.fileCount})]" else "[PENDING]")
                    if (item.verified) append(" [VERIFIED]")
                    if (item.required) append(" *Required")
                }
                drawWrappedLine(item.label, stateStr)
            }

            // 9. Attached Documents & GPS Property Photos
            drawSectionHeader("9. Documents & Property Photos (${documents.size})")
            if (documents.isEmpty()) drawWrappedLine("", "No documents attached.")
            else documents.forEachIndexed { idx, doc ->
                val gpsLine = if (doc.hasGps) {
                    "GPS: ${String.format(Locale.US, "%.6f, %.6f", doc.latitude, doc.longitude)} (±${String.format(Locale.US, "%.1fm", doc.accuracyMeters)})"
                } else "Standard Document"
                drawWrappedLine(
                    "${idx + 1}. [${doc.sectionEnum.labelEn}] ${doc.categoryDisplayLabel("en")}",
                    "${doc.fileName} | Status: ${doc.statusEnum.labelEn} | $gpsLine"
                )
                if (!doc.isPdf && doc.localFilePath.isNotBlank() && doc.hasGps) {
                    val photoFile = File(doc.localFilePath)
                    if (photoFile.exists()) {
                        decodeScaledBitmap(photoFile, 220, 140)?.let { bmp ->
                            ensureSpace(110f)
                            val dest = RectF(margin + 12f, y, margin + 172f, y + 100f)
                            canvas.drawBitmap(bmp, null, dest, null)
                            canvas.drawRect(dest, Paint().apply { style = Paint.Style.STROKE; color = borderGray; strokeWidth = 1f })
                            bmp.recycle()
                            y += 108f
                        }
                    }
                }
            }

            // 10. Status History & Remarks
            drawSectionHeader("10. Status Change History & Remarks")
            drawWrappedLine("Additional Remarks", application.remarks)
            application.historyEntries.forEach { entry ->
                drawWrappedLine(
                    formatTimestamp(entry.changedAtMillis),
                    "${RegistryStatus.fromCode(entry.status).labelEn} — ${entry.remarks.ifBlank { "Updated" }} (${entry.changedBy})"
                )
            }

            drawFooter(canvas, pageNumber)
            pdfDocument.finishPage(currentPage)

            val outFile = File(
                exportsDir(),
                "SashiCo_${application.applicationNumber.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")}_Application.pdf"
            )
            FileOutputStream(outFile).use { pdfDocument.writeTo(it) }
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Generates a Sashi & Company branded Report PDF for Daily/Weekly/Monthly/Yearly/Appointment/Status/User Activity reports.
     */
    suspend fun generateReportPdf(
        reportTitle: String,
        filterSummary: String,
        applications: List<RegistryApplication>,
        auditLogs: List<AuditLogModel>,
        branding: BrandingConfig
    ): Result<File> = withContext(Dispatchers.IO) {
        val pdfDocument = PdfDocument()
        try {
            val pageWidth = 595
            val pageHeight = 842
            val margin = 36f

            var pageNumber = 1
            var currentPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas = currentPage.canvas
            var y = 0f

            val royalBlue = Color.parseColor("#0A3C6F")
            val lightBlue = Color.parseColor("#EEF4FC")
            val headerFill = Paint().apply { color = royalBlue; style = Paint.Style.FILL }
            val sectionBg = Paint().apply { color = lightBlue; style = Paint.Style.FILL }
            val titleWhite = Paint().apply { color = Color.WHITE; textSize = 15f; isAntiAlias = true; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            val subWhite = Paint().apply { color = Color.parseColor("#DBEAFE"); textSize = 9f; isAntiAlias = true }
            val secPaint = Paint().apply { color = royalBlue; textSize = 10.5f; isAntiAlias = true; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            val rowPaint = Paint().apply { color = Color.parseColor("#0F172A"); textSize = 9f; isAntiAlias = true }
            val mutedPaint = Paint().apply { color = Color.parseColor("#475569"); textSize = 8f; isAntiAlias = true }

            fun drawFooter(c: Canvas, pNum: Int) {
                c.drawText("${branding.companyName} • ${branding.appName} • $reportTitle", margin, pageHeight - 16f, mutedPaint)
                c.drawText("Page $pNum", pageWidth - margin - 38f, pageHeight - 16f, mutedPaint)
            }

            fun ensureSpace(needed: Float) {
                if (y + needed > pageHeight - 40f) {
                    drawFooter(canvas, pageNumber)
                    pdfDocument.finishPage(currentPage)
                    pageNumber++
                    currentPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = currentPage.canvas
                    y = margin
                }
            }

            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 90f, headerFill)
            val logoBmp = loadBrandLogoBitmap(branding)
            val tx = if (logoBmp != null) {
                canvas.drawBitmap(logoBmp, null, RectF(margin, 16f, margin + 54f, 70f), null)
                logoBmp.recycle()
                margin + 64f
            } else margin
            canvas.drawText(branding.companyName.uppercase(Locale.US), tx, 30f, titleWhite)
            canvas.drawText("${branding.appName} — $reportTitle", tx, 48f, subWhite)
            canvas.drawText("Filters: $filterSummary  |  Generated: ${formatTimestamp(System.currentTimeMillis())}".take(86), tx, 66f, subWhite)
            y = 108f

            if (applications.isNotEmpty()) {
                val totalVal = applications.sumOf { it.considerationAmount }
                canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 20f), 4f, 4f, sectionBg)
                canvas.drawText("REGISTRY APPLICATIONS SUMMARY (${applications.size} records • Total Value: ${formatCurrency(totalVal)})", margin + 8f, y + 14f, secPaint)
                y += 28f

                applications.forEachIndexed { idx, app ->
                    ensureSpace(28f)
                    canvas.drawText(
                        "${idx + 1}. ${app.applicationNumber} | ${app.applicantName} | ${app.district} (${app.mauza}) | ${app.statusEnum.labelEn}",
                        margin + 4f,
                        y,
                        rowPaint
                    )
                    y += 12f
                    canvas.drawText(
                        "    Office: ${app.registryOfficeName.ifBlank { "-" }} | Appt: ${app.appointmentDate.ifBlank { "-" }} | Value: ${formatCurrency(app.considerationAmount)} | By: ${app.createdByName.ifBlank { app.userId }}",
                        margin + 4f,
                        y,
                        mutedPaint
                    )
                    y += 15f
                }
            }

            if (auditLogs.isNotEmpty()) {
                ensureSpace(32f)
                canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 20f), 4f, 4f, sectionBg)
                canvas.drawText("USER ACTIVITY & AUDIT LOGS (${auditLogs.size} events)", margin + 8f, y + 14f, secPaint)
                y += 28f

                auditLogs.take(80).forEach { log ->
                    ensureSpace(24f)
                    canvas.drawText(
                        "${formatTimestamp(log.timestamp)} | ${log.userId} | ${log.activityType.labelEn}",
                        margin + 4f,
                        y,
                        rowPaint
                    )
                    y += 11f
                    canvas.drawText("    ${log.description.take(92)}", margin + 4f, y, mutedPaint)
                    y += 13f
                }
            }

            drawFooter(canvas, pageNumber)
            pdfDocument.finishPage(currentPage)

            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val safeTitle = reportTitle.replace(Regex("[^a-zA-Z0-9_]"), "_")
            val outFile = File(exportsDir(), "SashiCo_${safeTitle}_$stamp.pdf")
            FileOutputStream(outFile).use { pdfDocument.writeTo(it) }
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            pdfDocument.close()
        }
    }

    private fun decodeScaledBitmap(file: File, reqWidth: Int, reqHeight: Int): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var sampleSize = 1
            while (opts.outHeight / sampleSize > reqHeight * 2 || opts.outWidth / sampleSize > reqWidth * 2) {
                sampleSize *= 2
            }
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sampleSize })
        } catch (_: Exception) {
            null
        }
    }

    suspend fun generateApplicationsCsv(
        applications: List<RegistryApplication>,
        branding: BrandingConfig = BrandingConfig(),
        reportPrefix: String = "Bihar_Registry_Applications"
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val sb = StringBuilder()
            sb.append('\uFEFF')
            sb.appendLine(csvEscape("${branding.companyName} — ${branding.appName}"))
            sb.appendLine(
                listOf(
                    "Application ID", "Status", "Archived", "Deed Type",
                    "Applicant Name", "Applicant Phone",
                    "Buyers", "Sellers",
                    "District", "Subdivision", "Anchal", "Mauza",
                    "Thana", "Thana No", "Khata", "Khesra", "Jamabandi",
                    "Rakba", "Land Category", "Property Address",
                    "Circle Rate (INR)", "Transaction Amount (INR)", "PAN Mandatory",
                    "Stamp Duty (INR)", "Registration Fee (INR)",
                    "Payment Mode", "Payment Ref",
                    "Registry Office", "Token No", "Appointment Date", "Appointment Time",
                    "Created By", "Pending Docs", "Remarks"
                ).joinToString(",") { csvEscape(it) }
            )

            applications.forEach { app ->
                sb.appendLine(
                    listOf(
                        app.applicationNumber,
                        app.statusEnum.labelEn,
                        if (app.archived) "Yes" else "No",
                        app.deedType,
                        app.applicantName,
                        app.applicantPhone,
                        app.buyerList.joinToString("; ") { it.name },
                        app.sellerList.joinToString("; ") { it.name },
                        app.district,
                        app.subdivision,
                        app.anchal,
                        app.mauza,
                        app.thanaName,
                        app.thanaNumber,
                        app.khataNumber,
                        app.khesraNumber,
                        app.jamabandiNumber,
                        "${app.rakbaArea} ${app.rakbaUnit}".trim(),
                        app.landCategory,
                        app.propertyAddress,
                        app.circleRateValue.toLong().toString(),
                        app.considerationAmount.toLong().toString(),
                        if (app.isPanMandatory) "Yes (>=10L)" else "Optional",
                        app.stampDutyAmount.toLong().toString(),
                        app.registrationFeeAmount.toLong().toString(),
                        app.paymentMode,
                        app.paymentReference,
                        app.registryOfficeName,
                        app.tokenNumber,
                        app.appointmentDate,
                        app.appointmentTime,
                        app.createdByName.ifBlank { app.userId },
                        app.pendingDocsCount.toString(),
                        app.remarks
                    ).joinToString(",") { csvEscape(it) }
                )
            }

            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val outFile = File(exportsDir(), "SashiCo_${reportPrefix}_$stamp.csv")
            outFile.writeText(sb.toString(), Charsets.UTF_8)
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"").replace("\r", " ").replace("\n", " ")
        return "\"$escaped\""
    }

    fun buildBackupJson(
        branding: BrandingConfig,
        applications: List<RegistryApplication>,
        documents: List<RegistryDocument>
    ): String {
        val root = JSONObject()
        root.put("backupVersion", 2)
        root.put("exportedAtMillis", System.currentTimeMillis())
        root.put("app", branding.appName)
        root.put("company", branding.companyName)

        root.put("branding", JSONObject().apply {
            put("appName", branding.appName)
            put("companyName", branding.companyName)
            put("proprietorName", branding.proprietorName)
            put("officeAddress", branding.officeAddress)
            put("contactPhone", branding.contactPhone)
            put("contactEmail", branding.contactEmail)
            put("licenseNumber", branding.licenseNumber)
            put("letterheadTitle", branding.letterheadTitle)
            put("letterheadSubtitle", branding.letterheadSubtitle)
        })

        val appsArr = JSONArray()
        applications.forEach { app ->
            appsArr.put(JSONObject().apply {
                put("applicationNumber", app.applicationNumber)
                put("status", app.status)
                put("archived", app.archived)
                put("deedType", app.deedType)
                put("applicantName", app.applicantName)
                put("applicantPhone", app.applicantPhone)
                put("district", app.district)
                put("mauza", app.mauza)
                put("appointmentDate", app.appointmentDate)
                put("appointmentTime", app.appointmentTime)
                put("registryOfficeName", app.registryOfficeName)
                put("applicantDetails", JSONObject(app.applicantDetails))
                put("landDetails", JSONObject(app.landDetails))
                put("valuationDetails", JSONObject(app.valuationDetails))
                put("buyers", JSONArray(app.buyers.map { JSONObject(it) }))
                put("sellers", JSONArray(app.sellers.map { JSONObject(it) }))
                put("witnesses", JSONArray(app.witnesses.map { JSONObject(it) }))
                put("documentChecklist", JSONArray(app.documentChecklist.map { JSONObject(it) }))
                put("statusHistory", JSONArray(app.statusHistory.map { JSONObject(it) }))
                put("remarks", app.remarks)
            })
        }
        root.put("applications", appsArr)
        root.put("documentCount", documents.size)
        return root.toString(2)
    }

    fun parseBackupApplications(jsonText: String): Result<List<RegistryApplication>> {
        return try {
            val root = JSONObject(jsonText)
            val appsArr = root.optJSONArray("applications") ?: JSONArray()
            val list = mutableListOf<RegistryApplication>()
            for (i in 0 until appsArr.length()) {
                val obj = appsArr.getJSONObject(i)
                list.add(
                    RegistryApplication(
                        applicationNumber = obj.optString("applicationNumber", ""),
                        status = RegistryStatus.fromCode(obj.optString("status", "DRAFT")).code,
                        archived = obj.optBoolean("archived", false),
                        deedType = obj.optString("deedType", "Sale Deed (Kewala)"),
                        applicantName = obj.optString("applicantName", "Restored Applicant"),
                        applicantPhone = obj.optString("applicantPhone", ""),
                        district = obj.optString("district", "Patna"),
                        mauza = obj.optString("mauza", ""),
                        appointmentDate = obj.optString("appointmentDate", ""),
                        appointmentTime = obj.optString("appointmentTime", ""),
                        registryOfficeName = obj.optString("registryOfficeName", ""),
                        applicantDetails = jsonObjectToMap(obj.optJSONObject("applicantDetails")),
                        landDetails = jsonObjectToMap(obj.optJSONObject("landDetails")),
                        valuationDetails = jsonObjectToMap(obj.optJSONObject("valuationDetails")),
                        buyers = jsonArrayToMapList(obj.optJSONArray("buyers")),
                        sellers = jsonArrayToMapList(obj.optJSONArray("sellers")),
                        witnesses = jsonArrayToMapList(obj.optJSONArray("witnesses")),
                        documentChecklist = jsonArrayToMapList(obj.optJSONArray("documentChecklist")),
                        statusHistory = jsonArrayToMapList(obj.optJSONArray("statusHistory")),
                        remarks = obj.optString("remarks", "")
                    )
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun jsonObjectToMap(obj: JSONObject?): Map<String, Any?> {
        if (obj == null) return emptyMap()
        val result = mutableMapOf<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = obj.opt(key)
            if (value != null && value != JSONObject.NULL) result[key] = value
        }
        return result
    }

    private fun jsonArrayToMapList(arr: JSONArray?): List<Map<String, Any?>> {
        if (arr == null) return emptyList()
        val result = mutableListOf<Map<String, Any?>>()
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { result.add(jsonObjectToMap(it)) }
        }
        return result
    }

    suspend fun copyFileToUri(sourceFile: File, targetUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            appContext.contentResolver.openOutputStream(targetUri)?.use { out ->
                FileInputStream(sourceFile).use { input -> input.copyTo(out) }
            } ?: return@withContext Result.failure(IllegalStateException("Could not open destination file"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareFile(activityContext: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        activityContext.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun printPdf(activityContext: Context, pdfFile: File, jobName: String) {
        val printManager = activityContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output -> input.copyTo(output) }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.localizedMessage)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }
}
