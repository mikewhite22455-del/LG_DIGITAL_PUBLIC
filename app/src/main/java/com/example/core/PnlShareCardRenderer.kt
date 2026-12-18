package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.data.remote.ReviewTrading
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class ShareHoldingSlice(
    val symbol: String,
    val weightPct: Int,
    val changePct: Double
)

data class PnlShareSnapshot(
    val isLiveMode: Boolean,
    val venueLabel: String,
    val timeframeLabel: String,
    val totalEquityUsd: Double,
    val cashUsd: Double,
    val holdingsValueUsd: Double,
    val headlinePnlUsd: Double,
    val headlinePnlPct: Double,
    val topHoldings: List<ShareHoldingSlice>,
    val hideDollarAmounts: Boolean = false,
    val timestampLabel: String = SimpleDateFormat("MMM dd, yyyy · HH:mm", Locale.US).format(Date())
)

object PnlShareCardRenderer {

    const val SHARE_REFERRAL_URL =
        "https://lg-digital.ca/links?utm_source=app_share&utm_medium=pnl_card&utm_campaign=organic_share"

    fun renderCardBitmap(snapshot: PnlShareSnapshot): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgDeep = Color.parseColor("#040F14")
        val bgSlate = Color.parseColor("#091B24")
        val panelFill = Color.parseColor("#0C222E")
        val borderColor = Color.parseColor("#1D4454")
        val teal = Color.parseColor("#1CE8D0")
        val gold = Color.parseColor("#F0BD4C")
        val goldBright = Color.parseColor("#FFD86B")
        val crimson = Color.parseColor("#FF5A6E")
        val inkPrimary = Color.parseColor("#F2FAFC")
        val inkMuted = Color.parseColor("#98BAC6")
        val inkDim = Color.parseColor("#658896")

        val isPositive = snapshot.headlinePnlPct >= 0.0 && snapshot.headlinePnlUsd >= 0.0
        val accentColor = if (isPositive) teal else crimson

        // 1. Base Gradient Backdrop
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(bgDeep, bgSlate, Color.parseColor("#030A0F")),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // 2. Atmospheric Radial Glows
        val topGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.85f, height * 0.14f, 520f,
                intArrayOf(Color.argb(72, 28, 232, 208), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(width * 0.85f, height * 0.14f, 520f, topGlowPaint)

        val bottomGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.18f, height * 0.84f, 460f,
                intArrayOf(Color.argb(56, 240, 189, 76), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(width * 0.18f, height * 0.84f, 460f, bottomGlowPaint)

        // 3. Subtle Cyber Grid Lines
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(26, 28, 232, 208)
            strokeWidth = 1.5f
        }
        var gx = 72f
        while (gx < width) {
            canvas.drawLine(gx, 0f, gx, height.toFloat(), gridPaint)
            gx += 108f
        }
        var gy = 72f
        while (gy < height) {
            canvas.drawLine(0f, gy, width.toFloat(), gy, gridPaint)
            gy += 108f
        }

        // 4. Outer Frame Border
        val frameRect = RectF(44f, 44f, width - 44f, height - 44f)
        val frameStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            shader = LinearGradient(
                frameRect.left, frameRect.top, frameRect.right, frameRect.bottom,
                intArrayOf(teal, borderColor, gold),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(frameRect, 42f, 42f, frameStroke)

        // 5. Header Brand + Mode Pill
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkPrimary
            textSize = 48f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText("LG DIGITAL", 92f, 148f, brandPaint)

        val subBrandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = teal
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        canvas.drawText("QUANT COMMAND · NON-CUSTODIAL DESK", 92f, 186f, subBrandPaint)

        val modeText = when {
            !snapshot.isLiveMode -> "PAPER SIMULATED"
            ReviewTrading.spotSessionEnabled -> "LIVE · ${snapshot.venueLabel.uppercase(Locale.US)}"
            else -> "ACCOUNT · ${snapshot.venueLabel.uppercase(Locale.US)}"
        }
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (snapshot.isLiveMode) teal else goldBright
            textSize = 23f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val pillTextW = pillTextPaint.measureText(modeText)
        val pillRect = RectF(width - 92f - pillTextW - 52f, 102f, width - 92f, 162f)
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (snapshot.isLiveMode) Color.argb(45, 28, 232, 208) else Color.argb(42, 240, 189, 76)
        }
        val pillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = if (snapshot.isLiveMode) teal else gold
        }
        canvas.drawRoundRect(pillRect, 30f, 30f, pillBg)
        canvas.drawRoundRect(pillRect, 30f, 30f, pillBorder)
        canvas.drawText(modeText, pillRect.left + 26f, pillRect.centerY() + 8f, pillTextPaint)

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDim
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(snapshot.timestampLabel, width - 92f, 198f, datePaint)

        // 6. Hero Performance Card
        val heroRect = RectF(84f, 246f, width - 84f, 650f)
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(232, 10, 30, 41)
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.argb(145, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        }
        canvas.drawRoundRect(heroRect, 34f, 34f, cardFillPaint)
        canvas.drawRoundRect(heroRect, 34f, 34f, cardBorderPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.1f
        }
        canvas.drawText(snapshot.timeframeLabel.uppercase(Locale.US), heroRect.left + 44f, heroRect.top + 68f, labelPaint)

        val pctPrefix = if (snapshot.headlinePnlPct > 0.0) "+" else ""
        val pctFormatted = String.format(Locale.US, "%s%.2f%%", pctPrefix, snapshot.headlinePnlPct)
        val heroNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 136f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(pctFormatted, heroRect.left + 40f, heroRect.top + 224f, heroNumPaint)

        val pnlUsdDisplay = if (snapshot.hideDollarAmounts) {
            "NET P&L: •••••• (PRIVACY MODE)"
        } else {
            val sign = if (snapshot.headlinePnlUsd > 0.0) "+" else ""
            "NET P&L: $sign${Formatters.formatUsd(snapshot.headlinePnlUsd)}"
        }
        val pnlSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkPrimary
            textSize = 36f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(pnlUsdDisplay, heroRect.left + 44f, heroRect.top + 292f, pnlSubPaint)

        // Divider inside Hero Card
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            strokeWidth = 2f
        }
        canvas.drawLine(heroRect.left + 44f, heroRect.top + 328f, heroRect.right - 44f, heroRect.top + 328f, divPaint)

        // Portfolio Equity & Cash Mini Strip
        val equityVal = if (snapshot.hideDollarAmounts) "••••••" else Formatters.formatUsd(snapshot.totalEquityUsd)
        val cashVal = if (snapshot.hideDollarAmounts) "••••••" else Formatters.formatUsd(snapshot.cashUsd)
        val investedPct = if (snapshot.totalEquityUsd > 0.0) {
            ((snapshot.holdingsValueUsd / snapshot.totalEquityUsd) * 100.0).roundToInt().coerceIn(0, 100)
        } else 0

        val miniLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDim
            textSize = 21f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val miniValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldBright
            textSize = 30f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("EQUITY", heroRect.left + 44f, heroRect.top + 364f, miniLblPaint)
        canvas.drawText(equityVal, heroRect.left + 44f, heroRect.top + 398f, miniValPaint)

        canvas.drawText("AVAILABLE CASH", heroRect.left + 360f, heroRect.top + 364f, miniLblPaint)
        miniValPaint.color = inkPrimary
        canvas.drawText(cashVal, heroRect.left + 360f, heroRect.top + 398f, miniValPaint)

        canvas.drawText("DEPLOYED", heroRect.left + 685f, heroRect.top + 364f, miniLblPaint)
        miniValPaint.color = teal
        canvas.drawText("$investedPct%", heroRect.left + 685f, heroRect.top + 398f, miniValPaint)

        // 7. Top Holdings Allocation Panel
        val holdRect = RectF(84f, 686f, width - 84f, 976f)
        val neutralBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = borderColor
        }
        canvas.drawRoundRect(holdRect, 30f, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = panelFill })
        canvas.drawRoundRect(holdRect, 30f, 30f, neutralBorderPaint)

        canvas.drawText("TOP PORTFOLIO POSITIONS", holdRect.left + 40f, holdRect.top + 56f, labelPaint)

        if (snapshot.topHoldings.isEmpty()) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 29f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            canvas.drawText(
                "100% USD Cash Ready · Waiting for next high-conviction entry",
                holdRect.left + 40f,
                holdRect.top + 148f,
                emptyPaint
            )
        } else {
            val slices = snapshot.topHoldings.take(3)
            var rowY = holdRect.top + 114f
            val symPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkPrimary
                textSize = 31f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 27f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val barTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#041118")
            }
            val barFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)

            slices.forEachIndexed { idx, slice ->
                canvas.drawText(slice.symbol, holdRect.left + 40f, rowY, symPaint)
                val chgUp = slice.changePct >= 0.0
                pctPaint.color = if (chgUp) teal else crimson
                val chgSign = if (slice.changePct > 0.0) "+" else ""
                canvas.drawText(
                    "${slice.weightPct}% wt · ${String.format(Locale.US, "%s%.2f%%", chgSign, slice.changePct)}",
                    holdRect.right - 40f,
                    rowY,
                    pctPaint
                )

                val trackRect = RectF(holdRect.left + 40f, rowY + 14f, holdRect.right - 40f, rowY + 30f)
                canvas.drawRoundRect(trackRect, 8f, 8f, barTrackPaint)

                val fillW = ((trackRect.width()) * (slice.weightPct.coerceIn(4, 100) / 100f))
                val fillRect = RectF(trackRect.left, trackRect.top, trackRect.left + fillW, trackRect.bottom)
                barFillPaint.color = when (idx) {
                    0 -> teal
                    1 -> goldBright
                    else -> Color.parseColor("#5CD6FF")
                }
                canvas.drawRoundRect(fillRect, 8f, 8f, barFillPaint)
                rowY += 66f
            }
        }

        // 8. Risk & Security Strip
        val riskRect = RectF(84f, 1006f, width - 84f, 1084f)
        canvas.drawRoundRect(riskRect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(180, 12, 34, 46) })
        canvas.drawRoundRect(riskRect, 20f, 20f, neutralBorderPaint)
        val riskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            if (ReviewTrading.spotSessionEnabled)
                "PAPER MODE · OPT-IN SPOT AUTOPILOT · 3 ELIGIBLE VENUES"
            else "PAPER MODE · READ-ONLY VIEWS · 3 EXCHANGES",
            riskRect.centerX(),
            riskRect.centerY() + 8f,
            riskPaint
        )

        // 9. Organic Growth Referral Footer Banner
        val footerRect = RectF(84f, 1114f, width - 84f, 1266f)
        val footerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                footerRect.left, footerRect.top, footerRect.right, footerRect.bottom,
                intArrayOf(Color.argb(65, 28, 232, 208), Color.argb(55, 240, 189, 76)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        val footerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = gold
        }
        canvas.drawRoundRect(footerRect, 28f, 28f, footerBg)
        canvas.drawRoundRect(footerRect, 28f, 28f, footerBorder)

        val ctaTopPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldBright
            textSize = 34f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("lg-digital.ca/links", footerRect.left + 38f, footerRect.top + 66f, ctaTopPaint)

        val ctaSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkPrimary
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(
            "Start Risk-Free in Paper Mode · Android App & Web Desk",
            footerRect.left + 38f,
            footerRect.top + 114f,
            ctaSubPaint
        )

        val disclaimerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDim
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "Non-custodial software snapshot · Not financial advice · Past or simulated results do not guarantee future returns",
            width / 2f,
            height - 62f,
            disclaimerPaint
        )

        return bitmap
    }

    fun shareCardImage(context: Context, snapshot: PnlShareSnapshot): Result<Unit> {
        return runCatching {
            val bitmap = renderCardBitmap(snapshot)
            val shareDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val outFile = File(shareDir, "lg_digital_pnl_card.png")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )

            val sign = if (snapshot.headlinePnlPct > 0.0) "+" else ""
            val pctText = String.format(Locale.US, "%s%.2f%%", sign, snapshot.headlinePnlPct)
            val modeWord = when {
                !snapshot.isLiveMode -> "Paper Desk"
                ReviewTrading.spotSessionEnabled -> "Live Spot"
                else -> "Read-Only Exchange View"
            }
            val personalCode = TraderInviteManager.getOrCreateInviteCode(context)
            val referralUrl = TraderInviteManager.buildInviteUrl(personalCode, medium = "pnl_card")
            val features = if (ReviewTrading.spotSessionEnabled)
                "Paper Mode and opt-in Spot Autopilot for eligible Kraken Pro, Coinbase Advanced and NDAX accounts. Availability varies by account and region."
            else "Paper Mode and optional read-only views of Kraken Pro, Coinbase Advanced and NDAX accounts."
            val caption = "Tracking $pctText (${snapshot.timeframeLabel}) on LG Digital $modeWord. $features Try Paper Mode ($personalCode): $referralUrl"

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                putExtra(Intent.EXTRA_SUBJECT, "LG Digital Portfolio Snapshot ($pctText)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(sendIntent, "Share LG Digital PnL Card").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
