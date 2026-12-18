package com.example.core

import android.content.ClipData
import android.content.ClipboardManager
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
import java.security.SecureRandom
import java.util.Locale

data class TraderInviteProfile(
    val inviteCode: String,
    val displayHandle: String,
    val invitesSharedCount: Int,
    val inviteUrl: String,
    val ambassadorTier: String,
    val nextTierTarget: Int
)

/**
 * Local-only Invite-a-Trader referral code generator, share counter, and 1080x1350 branded
 * PNG Welcome Card renderer. Uses app cache + FileProvider (zero storage permissions) and
 * never embeds personal emails, phone numbers, or API credentials into share links.
 */
object TraderInviteManager {

    private const val PREFS_NAME = "lg_digital_trader_invite_v1"
    private const val KEY_INVITE_CODE = "invite_code"
    private const val KEY_HANDLE = "display_handle"
    private const val KEY_SHARE_COUNT = "invites_shared_count"
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val HANDLE_REGEX = Regex("[^A-Za-z0-9_ .-]")
    private val CODE_REGEX = Regex("^LGD-[A-Z0-9]{4,10}$")

    fun getOrCreateInviteCode(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_INVITE_CODE, null)?.trim()?.uppercase(Locale.US)
        if (existing != null && CODE_REGEX.matches(existing)) {
            return existing
        }
        val rng = SecureRandom()
        val suffix = buildString(6) {
            repeat(6) {
                append(CODE_ALPHABET[rng.nextInt(CODE_ALPHABET.length)])
            }
        }
        val generated = "LGD-$suffix"
        prefs.edit().putString(KEY_INVITE_CODE, generated).apply()
        return generated
    }

    fun sanitizeHandle(raw: String): String {
        return raw.trim()
            .replace(HANDLE_REGEX, "")
            .replace(Regex("\\s+"), " ")
            .take(18)
    }

    fun saveDisplayHandle(context: Context, rawHandle: String): TraderInviteProfile {
        val clean = sanitizeHandle(rawHandle)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_HANDLE, clean).apply()
        return getProfile(context)
    }

    fun recordShareAction(context: Context): TraderInviteProfile {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val next = (prefs.getInt(KEY_SHARE_COUNT, 0) + 1).coerceAtMost(99_999)
        prefs.edit().putInt(KEY_SHARE_COUNT, next).apply()
        return getProfile(context)
    }

    fun buildInviteUrl(inviteCode: String, medium: String = "invite_card"): String {
        val safeCode = inviteCode.trim().uppercase(Locale.US).takeIf { CODE_REGEX.matches(it) } ?: "LGD-DESK"
        val safeMedium = medium.lowercase(Locale.US).replace(Regex("[^a-z0-9_-]"), "").ifBlank { "invite_card" }
        return "https://lg-digital.ca/links?ref=$safeCode&utm_source=trader_invite&utm_medium=$safeMedium&utm_campaign=$safeCode"
    }

    fun getProfile(context: Context): TraderInviteProfile {
        val code = getOrCreateInviteCode(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val handle = sanitizeHandle(prefs.getString(KEY_HANDLE, "").orEmpty())
        val count = prefs.getInt(KEY_SHARE_COUNT, 0).coerceAtLeast(0)
        val (tier, nextTarget) = when {
            count >= 10 -> "Desk Ambassador" to 25
            count >= 3 -> "Community Scout" to 10
            count >= 1 -> "Active Referrer" to 3
            else -> "Starter Member" to 3
        }
        return TraderInviteProfile(
            inviteCode = code,
            displayHandle = handle,
            invitesSharedCount = count,
            inviteUrl = buildInviteUrl(code, "invite_link"),
            ambassadorTier = tier,
            nextTierTarget = nextTarget
        )
    }

    fun copyInviteLink(context: Context): TraderInviteProfile {
        val profile = getProfile(context)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(
            ClipData.newPlainText("LG Digital Invite Link", profile.inviteUrl)
        )
        return profile
    }

    fun buildShareCaption(profile: TraderInviteProfile): String {
        val fromTag = if (profile.displayHandle.isNotBlank()) " from ${profile.displayHandle}" else ""
        val features = if (ReviewTrading.spotSessionEnabled)
            "Paper Mode and opt-in Spot Autopilot for eligible Kraken Pro, Coinbase Advanced and NDAX accounts. Availability varies by account and region."
        else "Paper Mode and optional read-only views of Kraken Pro, Coinbase Advanced and NDAX accounts."
        return "Try LG Digital: $features Use my invite link$fromTag (${profile.inviteCode}): ${profile.inviteUrl}"
    }

    fun shareInviteText(context: Context): Result<TraderInviteProfile> {
        return runCatching {
            val profile = recordShareAction(context)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "LG Digital Trader Invite (${profile.inviteCode})")
                putExtra(Intent.EXTRA_TEXT, buildShareCaption(profile))
            }
            val chooser = Intent.createChooser(sendIntent, "Invite a Trader to LG Digital").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            profile
        }
    }

    fun renderInviteCardBitmap(profile: TraderInviteProfile): Bitmap {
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
        val inkPrimary = Color.parseColor("#F2FAFC")
        val inkMuted = Color.parseColor("#98BAC6")
        val inkDim = Color.parseColor("#658896")

        // 1. Base Gradient Backdrop
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(bgDeep, bgSlate, Color.parseColor("#030A0F")),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // 2. Atmospheric Radial Glows
        val topGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.82f, height * 0.16f, 520f,
                intArrayOf(Color.argb(74, 240, 189, 76), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(width * 0.82f, height * 0.16f, 520f, topGlow)

        val bottomGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.2f, height * 0.82f, 500f,
                intArrayOf(Color.argb(66, 28, 232, 208), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(width * 0.2f, height * 0.82f, 500f, bottomGlow)

        // 3. Subtle Cyber Grid
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(24, 28, 232, 208)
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

        // 4. Outer Cyber Frame
        val frameRect = RectF(44f, 44f, width - 44f, height - 44f)
        val frameStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            shader = LinearGradient(
                frameRect.left, frameRect.top, frameRect.right, frameRect.bottom,
                intArrayOf(goldBright, borderColor, teal),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(frameRect, 42f, 42f, frameStroke)

        // 5. Header Brand + Official Pass Pill
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkPrimary
            textSize = 48f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText("LG DIGITAL", 92f, 148f, brandPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = teal
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        canvas.drawText("CANADIAN NON-CUSTODIAL CRYPTO DESK", 92f, 186f, subPaint)

        val pillText = "TRADER INVITE PASS"
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldBright
            textSize = 23f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val pillW = pillTextPaint.measureText(pillText)
        val pillRect = RectF(width - 92f - pillW - 52f, 102f, width - 92f, 162f)
        canvas.drawRoundRect(pillRect, 30f, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(42, 240, 189, 76) })
        canvas.drawRoundRect(
            pillRect, 30f, 30f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = gold
            }
        )
        canvas.drawText(pillText, pillRect.left + 26f, pillRect.centerY() + 8f, pillTextPaint)

        // 6. Hero Invite Pass Card
        val heroRect = RectF(84f, 248f, width - 84f, 650f)
        canvas.drawRoundRect(heroRect, 34f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(236, 10, 30, 41) })
        canvas.drawRoundRect(
            heroRect, 34f, 34f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = Color.argb(175, 240, 189, 76)
            }
        )

        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = teal
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        val inviteHeader = if (profile.displayHandle.isNotBlank()) {
            "PERSONAL INVITE FROM ${profile.displayHandle.uppercase(Locale.US)}"
        } else {
            "YOU'RE INVITED TO TRADE SMARTER"
        }
        canvas.drawText(inviteHeader, heroRect.left + 44f, heroRect.top + 68f, eyebrowPaint)

        val headlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkPrimary
            textSize = 54f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("Practice Free in Paper Mode.", heroRect.left + 44f, heroRect.top + 146f, headlinePaint)
        canvas.drawText("Automate With Guardrails.", heroRect.left + 44f, heroRect.top + 210f, headlinePaint)

        // Glowing Invite Code Box
        val codeBox = RectF(heroRect.left + 44f, heroRect.top + 250f, heroRect.right - 44f, heroRect.top + 362f)
        canvas.drawRoundRect(codeBox, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 4, 15, 20) })
        canvas.drawRoundRect(
            codeBox, 22f, 22f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = teal
            }
        )

        val codeLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("INVITE CODE", codeBox.left + 32f, codeBox.top + 42f, codeLblPaint)

        val codeValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldBright
            textSize = 52f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText(profile.inviteCode, codeBox.left + 32f, codeBox.top + 96f, codeValPaint)

        val tierPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = teal
            textSize = 23f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(profile.ambassadorTier.uppercase(Locale.US), codeBox.right - 32f, codeBox.centerY() + 8f, tierPaint)

        // 7. 4 Feature Highlights Grid (2x2)
        val features = listOf(
            "PAPER SANDBOX" to "$10,000 live-price practice desk",
            "3 SPOT VENUES" to "Kraken Pro, Coinbase, NDAX",
            if (ReviewTrading.spotSessionEnabled) "SPOT AUTOPILOT" to "Opt-in for eligible accounts"
            else "READ-ONLY VIEWS" to "Balances stay on your exchange",
            "1-TAP CSV TAXES" to "Hardware AES-256 vault · No custody"
        )
        val neutralBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = borderColor
        }
        val featTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = teal
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val featBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkPrimary
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val cardW = (width - 84f * 2 - 24f) / 2f
        val cardH = 152f
        features.forEachIndexed { idx, (title, desc) ->
            val col = idx % 2
            val row = idx / 2
            val left = 84f + col * (cardW + 24f)
            val top = 692f + row * (cardH + 22f)
            val rect = RectF(left, top, left + cardW, top + cardH)
            canvas.drawRoundRect(rect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = panelFill })
            canvas.drawRoundRect(rect, 24f, 24f, neutralBorder)
            featTitlePaint.color = if (idx % 2 == 0) teal else goldBright
            canvas.drawText(title, rect.left + 28f, rect.top + 56f, featTitlePaint)
            canvas.drawText(desc, rect.left + 28f, rect.top + 106f, featBodyPaint)
        }

        // 8. Footer CTA Banner
        val footerRect = RectF(84f, 1080f, width - 84f, 1252f)
        val footerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                footerRect.left, footerRect.top, footerRect.right, footerRect.bottom,
                intArrayOf(Color.argb(66, 28, 232, 208), Color.argb(64, 240, 189, 76)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(footerRect, 28f, 28f, footerBg)
        canvas.drawRoundRect(
            footerRect, 28f, 28f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = gold
            }
        )

        val ctaUrlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldBright
            textSize = 36f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("lg-digital.ca/links?ref=${profile.inviteCode}", footerRect.left + 38f, footerRect.top + 70f, ctaUrlPaint)

        val ctaSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkPrimary
            textSize = 25f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(
            if (ReviewTrading.spotSessionEnabled) "Android App · Paper Mode · Opt-In Spot Autopilot"
            else "Android App · Paper Mode · Read-Only Exchange Views",
            footerRect.left + 38f,
            footerRect.top + 124f,
            ctaSubPaint
        )

        val disclaimerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDim
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            if (ReviewTrading.spotSessionEnabled)
                "No custody · Trade-only keys · Withdrawals / transfers OFF · Not financial advice"
            else "Paper Mode · Read-only exchange views · No custody · Not financial advice",
            width / 2f,
            height - 60f,
            disclaimerPaint
        )

        return bitmap
    }

    fun shareInviteCardImage(context: Context): Result<TraderInviteProfile> {
        return runCatching {
            val profile = recordShareAction(context)
            val bitmap = renderInviteCardBitmap(profile)
            val shareDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val outFile = File(shareDir, "lg_digital_trader_invite.png")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, buildShareCaption(profile))
                putExtra(Intent.EXTRA_SUBJECT, "LG Digital Trader Invite (${profile.inviteCode})")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(sendIntent, "Share LG Digital Invite Card").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            profile
        }
    }
}
