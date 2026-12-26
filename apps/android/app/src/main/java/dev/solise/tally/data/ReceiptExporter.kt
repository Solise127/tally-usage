package dev.solise.tally.data

import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import dev.solise.tally.ui.components.BrandIconRegistry
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** High-resolution (3x) PNG renderer, gallery saver, and system share helper for Tally receipts. */
object ReceiptExporter {
    private val FILE_TS_FMT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

    fun renderReceiptBitmap(
        context: Context,
        snapshot: UsageSnapshot,
        deviceLabel: String,
        currency: CurrencyMode,
        cnyPerUsd: Double,
        theme: ReceiptTheme,
    ): Bitmap {
        val scale = 3f
        val logicalW = 380f
        val tools = snapshot.bySource.take(10)
        val logicalH = 408f + maxOf(1, tools.size) * 26f
        val width = (logicalW * scale).toInt()
        val height = (logicalH * scale).toInt()

        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)

        val bgOuter = when (theme) {
            ReceiptTheme.CLASSIC -> Color.parseColor("#ECEAE4")
            ReceiptTheme.DARK -> Color.parseColor("#0A0D12")
            ReceiptTheme.AURORA -> Color.parseColor("#DCEBFF")
        }
        val paper = when (theme) {
            ReceiptTheme.CLASSIC -> Color.parseColor("#FAF9F6")
            ReceiptTheme.DARK -> Color.parseColor("#161A23")
            ReceiptTheme.AURORA -> Color.parseColor("#F5F9FF")
        }
        val ink = when (theme) {
            ReceiptTheme.CLASSIC -> Color.parseColor("#14171F")
            ReceiptTheme.DARK -> Color.parseColor("#F2F4F7")
            ReceiptTheme.AURORA -> Color.parseColor("#0E2954")
        }
        val muted = when (theme) {
            ReceiptTheme.CLASSIC -> Color.parseColor("#6B7280")
            ReceiptTheme.DARK -> Color.parseColor("#9CA3AF")
            ReceiptTheme.AURORA -> Color.parseColor("#5D7CA8")
        }
        val accent = when (theme) {
            ReceiptTheme.CLASSIC -> Color.parseColor("#14171F")
            ReceiptTheme.DARK -> Color.parseColor("#48A7FF")
            ReceiptTheme.AURORA -> Color.parseColor("#007FFF")
        }
        val dividerColor = when (theme) {
            ReceiptTheme.CLASSIC -> Color.parseColor("#D6D3CD")
            ReceiptTheme.DARK -> Color.parseColor("#2A3142")
            ReceiptTheme.AURORA -> Color.parseColor("#C2DAFC")
        }

        canvas.drawColor(bgOuter)

        val padX = 20f
        val padY = 18f
        val paperLeft = padX
        val paperRight = logicalW - padX
        val paperTop = padY
        val paperBottom = logicalH - padY

        // Draw scalloped paper body
        val toothCount = 24
        val toothW = (paperRight - paperLeft) / toothCount
        val toothH = 6f
        val paperPath = Path().apply {
            moveTo(paperLeft, paperTop + toothH)
            for (i in 0 until toothCount) {
                lineTo(paperLeft + i * toothW + toothW * 0.5f, paperTop)
                lineTo(paperLeft + (i + 1) * toothW, paperTop + toothH)
            }
            lineTo(paperRight, paperBottom - toothH)
            for (i in toothCount - 1 downTo 0) {
                lineTo(paperLeft + i * toothW + toothW * 0.5f, paperBottom)
                lineTo(paperLeft + i * toothW, paperBottom - toothH)
            }
            close()
        }
        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paper }
        canvas.drawPath(paperPath, paperPaint)

        val left = paperLeft + 22f
        val right = paperRight - 22f
        var y = paperTop + 36f

        // Header stepped-T icon + Tally italic serif
        val iconSize = 24f
        val iconLeft = logicalW / 2f - 48f
        val iconTop = y - 19f
        val bgRect = RectF(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize)
        canvas.drawRoundRect(
            bgRect,
            6f,
            6f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    iconLeft,
                    iconTop,
                    iconLeft + iconSize,
                    iconTop + iconSize,
                    Color.parseColor("#0B1020"),
                    Color.parseColor("#17203A"),
                    Shader.TileMode.CLAMP,
                )
            },
        )
        val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                iconLeft,
                iconTop,
                iconLeft + iconSize,
                iconTop + iconSize,
                Color.parseColor("#38BDF8"),
                Color.parseColor("#818CF8"),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(
            RectF(iconLeft + 4.5f, iconTop + 6.5f, iconLeft + 18.5f, iconTop + 11.5f),
            2.2f,
            2.2f,
            tPaint,
        )
        canvas.drawRoundRect(
            RectF(iconLeft + 10f, iconTop + 12.5f, iconLeft + 14f, iconTop + 19.5f),
            2f,
            2f,
            tPaint,
        )

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 23f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        }
        canvas.drawText("Tally", iconLeft + 32f, y, titlePaint)

        y += 16f
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 9.5f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        val periodLabel = snapshot.selectedDate?.toString() ?: snapshot.range.label
        canvas.drawText("TOKEN USAGE RECEIPT · $periodLabel · $deviceLabel", logicalW / 2f, y, subPaint)

        y += 18f
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 11f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }
        val printedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        canvas.drawText("出单时间", left, y, labelPaint)
        canvas.drawText(printedAt, right, y, Paint(valuePaint).apply { color = muted })

        y += 12f
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dividerColor
            strokeWidth = 1f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f)
        }
        canvas.drawLine(left, y, right, y, dashPaint)

        y += 18f
        val colPaint = Paint(labelPaint).apply { textSize = 10.5f }
        canvas.drawText("工具", left, y, colPaint)
        canvas.drawText("Token", right - 74f, y, Paint(colPaint).apply { textAlign = Paint.Align.RIGHT; typeface = Typeface.MONOSPACE })
        val receiptColCurrency = if (currency == CurrencyMode.CNY) "CNY" else "USD"
        canvas.drawText(receiptColCurrency, right, y, Paint(colPaint).apply { textAlign = Paint.Align.RIGHT; typeface = Typeface.MONOSPACE })

        val rowTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowTokPaint = Paint(valuePaint).apply {
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val rowCostPaint = Paint(valuePaint).apply {
            color = muted
            textSize = 11.5f
        }
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        y += 6f
        val brandIconDrawSize = 14f
        val brandIconPx = (brandIconDrawSize * scale).toInt()
        for (tool in tools) {
            y += 23f
            val brandBmp = BrandIconRegistry.loadReceiptBitmap(
                context = context,
                provider = tool.providerKey ?: tool.key,
                targetPx = brandIconPx,
                tintColorInt = ink,
            )
            val textX = if (brandBmp != null) {
                canvas.drawBitmap(
                    brandBmp,
                    null,
                    RectF(left, y - 11.5f, left + brandIconDrawSize, y - 11.5f + brandIconDrawSize),
                    bmpPaint,
                )
                brandBmp.recycle()
                left + brandIconDrawSize + 6f
            } else {
                left
            }
            canvas.drawText(tool.label.take(16), textX, y, rowTitlePaint)
            canvas.drawText(Formatters.formatTokens(tool.tokens), right - 74f, y, rowTokPaint)
            canvas.drawText(Formatters.formatCostCompact(tool.costUsd, currency, cnyPerUsd), right, y, rowCostPaint)
        }

        y += 16f
        canvas.drawLine(left, y, right, y, dashPaint)

        val detailRows = buildList {
            add("输入 Token" to Formatters.formatTokens(snapshot.inputTokens))
            add("输出 Token" to Formatters.formatTokens(snapshot.outputTokens + snapshot.reasoningOutputTokens))
            add("缓存读取" to Formatters.formatTokens(snapshot.cachedInputTokens))
            add("缓存写入" to Formatters.formatTokens(snapshot.cacheCreationInputTokens))
            snapshot.cacheHitRate?.let { add("缓存命中率" to String.format("%.1f%%", it * 100f)) }
            if (snapshot.requestCount > 0L) {
                add("请求次数" to Formatters.formatExactNumber(snapshot.requestCount))
            }
        }
        for ((k, v) in detailRows) {
            y += 18f
            canvas.drawText(k, left, y, labelPaint)
            canvas.drawText(v, right, y, valuePaint)
        }

        y += 16f
        val solidLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            strokeWidth = 1.4f
        }
        canvas.drawLine(left, y, right, y, solidLine)

        y += 26f
        val totalLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val totalValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("总用量", left, y, totalLabelPaint)
        canvas.drawText(Formatters.formatTokens(snapshot.totalTokens), right, y, totalValPaint)

        y += 24f
        canvas.drawText("预估费用", left, y, totalLabelPaint)
        canvas.drawText(
            Formatters.formatCostPrimary(snapshot.totalCostUsd, currency, cnyPerUsd),
            right,
            y,
            Paint(totalValPaint).apply { color = ink },
        )

        y += 16f
        val secondaryCost = if (currency == CurrencyMode.CNY) {
            Formatters.formatUsd(snapshot.totalCostUsd)
        } else {
            Formatters.formatCny(snapshot.totalCostUsd, cnyPerUsd)
        }
        canvas.drawText(
            "${Formatters.formatExactNumber(snapshot.totalTokens)} Token · ≈ $secondaryCost",
            right,
            y,
            Paint(valuePaint).apply { color = muted; textSize = 10f },
        )

        // Thermal barcode
        y += 22f
        val bars = listOf(2, 1, 3, 1, 2, 1, 3, 2, 1, 2, 3, 1, 2, 1, 3, 1, 2, 2, 1, 3, 1, 2, 1, 3, 2, 1, 2, 1)
        val totalUnits = bars.sum() + bars.size * 1.15f
        val unit = minOf((right - left) / totalUnits, 3.4f)
        var bx = (logicalW - totalUnits * unit) / 2f
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; alpha = 220 }
        for (w in bars) {
            canvas.drawRect(bx, y, bx + w * unit, y + 30f, barPaint)
            bx += (w + 1.15f) * unit
        }

        y += 42f
        canvas.drawText("TALLY · LOCAL FIRST", logicalW / 2f, y, subPaint)

        return bmp
    }

    fun saveToGallery(context: Context, bitmap: Bitmap): Result<String> = runCatching {
        val fileName = "tally-usage-${LocalDateTime.now().format(FILE_TS_FMT)}.png"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Tally")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val uri = resolver.insert(collection, values)
            ?: error("无法创建相册图片（请检查存储权限）")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
                if (!ok) error("PNG 编码失败")
            } ?: error("无法写入相册输出流")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, done, null, null)
            }
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
        fileName
    }

    fun shareReceipt(context: Context, bitmap: Bitmap): Result<Unit> = runCatching {
        val shareDir = File(context.cacheDir, "shared_receipts").apply { mkdirs() }
        val file = File(shareDir, "tally-usage-${LocalDateTime.now().format(FILE_TS_FMT)}.png")
        // Clean up older temporary receipt files so cache stays tiny
        shareDir.listFiles()?.forEach { existing ->
            if (existing.isFile && existing.name != file.name) {
                runCatching { existing.delete() }
            }
        }
        FileOutputStream(file).use { out ->
            val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.flush()
            if (!ok) error("PNG 编码失败")
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, "Tally 用量小票")
            clipData = ClipData.newRawUri("Tally 用量小票", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "分享 Tally 用量小票").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }
}
