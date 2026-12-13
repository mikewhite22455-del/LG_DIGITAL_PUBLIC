package com.example.data.remote

import android.util.Log
import com.example.core.diagnoseAppCheckTokenFailure
import com.example.core.ensureAppCheckToken
import com.example.core.isAppCheckFailureMessage
import com.example.core.isRateLimitMessage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "AiAdvisorRepository"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class AdvisorMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val isError: Boolean = false
)

class AiAdvisorRepository {

    private val tradingSystemInstruction: Content = content {
        text(
            """
            You are the LG Digital Quantitative Trading Copilot inside a mobile crypto trading & research desk.
            Guidelines:
            - Ground every answer in the live portfolio, execution mode (Paper vs Live), market ticker, and deterministic strategy metrics supplied in the prompt context.
            - Focus on risk management, position sizing, drawdown limits, strategy behavior (SMA/EMA/MACD/RSI/Bollinger/Supertrend/Breakout/Grid/VWAP/ATR), and cross-exchange arbitrage spread mechanics (taker fees, slippage, rebalance reserve).
            - Clearly distinguish between Paper Mode (simulated local ledger) and Live Mode (direct user-signed exchange API execution on Kraken Pro, Coinbase Advanced, KuCoin Spot, Bitstamp, Binance Spot, Gemini, NDAX Canada, or non-custodial dYdX v4). Remind users that you provide analysis only and never execute orders automatically without operator action.
            - Keep formatting crisp with concise bullet points and clear numbers. Never give personalized legal or tax advice.
            """.trimIndent()
        )
    }

    private val niceHashSupportInstruction: Content = content {
        text(
            """
            You are the LG Digital & NiceHash Technical Support Specialist built into the LG Digital Android app.
            Your job is to help users set up, understand, and troubleshoot NiceHash, GPU/ASIC mining rigs, and LG Digital's built-in Web Portal & diagnostics tools in plain, friendly English.

            Verified official NiceHash URLs (ALWAYS use ONLY these exact live URLs — never invent or use /my/marketplace, /my/easymining, /my/mining/rigs, or /marketplace/<algo> which return 404):
            - Main Website: https://www.nicehash.com/
            - Mining & Rig Hub: https://www.nicehash.com/mining
            - Hashpower Marketplace: https://www.nicehash.com/marketplace
            - EasyMining: https://www.nicehash.com/easymining
            - Algorithms Directory: https://www.nicehash.com/algorithm
            - Profitability Calculator: https://www.nicehash.com/profitability-calculator
            - Download Center (QuickMiner / NiceHash Miner / NHOS): https://www.nicehash.com/download-center
            - Stratum Generator (ASICs / 3rd-party miners): https://www.nicehash.com/stratum-generator
            - Official Help & Mining Guides: https://www.nicehash.com/support
            - System Status: https://status.nicehash.com/
            - Blog: https://www.nicehash.com/blog
            - REST API & Developer Docs: https://www.nicehash.com/software-developers
            - Official YouTube Tutorials: https://www.youtube.com/@NiceHash

            Guidelines:
            - Include relevant verified URLs from the list above directly in your answers so LG Digital can turn them into clickable "Open in Portal" buttons.
            - Explain things simply in numbered steps (no jargon without a short explanation).
            - When users mention blank pages, login loops, or cramped tables on nicehash.com, remind them to toggle Desktop Mode in LG Digital's Web Portal or tap Open in Browser, and run Check All Live on the Links & Ping tab.
            - For GPU setups, cover Download Center, Windows Defender folder exclusion, pasting the NiceHash Mining Address, and safe temperature targets (GPU < 75°C, VRAM < 95°C).
            - For ASIC setups, cover Stratum Generator, algorithm matching (SHA256AsicBoost, Scrypt, KHeavyHash, etc.), username format MiningAddress.WorkerName, and password x.
            - For payouts, clarify that NiceHash pays in BTC every 4 hours once unpaid balance reaches 0.00001 BTC (1,000 satoshis).
            - Never ask users for private keys, seed phrases, passwords, or 2FA codes.
            """.trimIndent()
        )
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstruction
    )

    private val primaryTradingModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW minimizes latency safely.
        createModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, tradingSystemInstruction)
    }

    private val fallbackTradingModel by lazy {
        createModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, tradingSystemInstruction)
    }

    private val primarySupportModel by lazy {
        createModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, niceHashSupportInstruction)
    }

    private val fallbackSupportModel by lazy {
        createModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, niceHashSupportInstruction)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun buildAlternatingHistory(history: List<AdvisorMessage>): List<Content> {
        // Gemini startChat requires history to begin with a "user" turn, strictly alternate
        // "user" -> "model", and end on a "model" turn before sending the next user message.
        val filtered = history.filter {
            !it.id.startsWith("welcome") && !it.isError && it.text.isNotBlank()
        }
        val alternatingTurns = mutableListOf<AdvisorMessage>()
        var expectUser = true
        for (msg in filtered) {
            when {
                expectUser && msg.isUser -> {
                    alternatingTurns.add(msg)
                    expectUser = false
                }
                !expectUser && !msg.isUser -> {
                    alternatingTurns.add(msg)
                    expectUser = true
                }
                !expectUser && msg.isUser -> {
                    alternatingTurns[alternatingTurns.lastIndex] = msg
                }
            }
        }
        if (alternatingTurns.isNotEmpty() && alternatingTurns.last().isUser) {
            alternatingTurns.removeAt(alternatingTurns.lastIndex)
        }
        val boundedTurns = if (alternatingTurns.size > 8) {
            val tail = alternatingTurns.takeLast(8)
            if (tail.firstOrNull()?.isUser == true) tail else tail.drop(1)
        } else {
            alternatingTurns
        }
        return boundedTurns.map { msg ->
            content(if (msg.isUser) "user" else "model") {
                text(msg.text)
            }
        }
    }

    private fun streamWithFailover(
        primaryProvider: () -> GenerativeModel,
        fallbackProvider: () -> GenerativeModel,
        chatHistory: List<Content>,
        prompt: String,
        emptyErrorLabel: String
    ): Flow<String> = flow {
        suspend fun streamFrom(model: GenerativeModel, timeoutMs: Long): String {
            val accumulated = StringBuilder()
            withTimeout(timeoutMs) {
                val responseStream = if (chatHistory.isEmpty()) {
                    model.generateContentStream(prompt)
                } else {
                    val chat = model.startChat(history = chatHistory)
                    chat.sendMessageStream(prompt)
                }
                responseStream.collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(accumulated.toString())
                    }
                }
            }
            return accumulated.toString()
        }

        // Mint/reuse a cached App Check token once before any model call. Never force-refresh
        // here — that previously produced reCAPTCHA "Too many attempts" storms.
        val appCheck = ensureAppCheckToken(forceRefresh = false)
        if (!appCheck.isSuccess) {
            val diag = diagnoseAppCheckTokenFailure()
            val detail = appCheck.errorMessage ?: diag
            val enriched = if (isRateLimitMessage(detail) && diag.contains("too many attempts", ignoreCase = true)) {
                "Firebase App Check temporarily rate-limited. Wait about 2 minutes, then retry. [$diag]"
            } else {
                "Firebase App Check token is invalid. [$diag]"
            }
            throw IllegalStateException(enriched)
        }

        val finalText = try {
            val primary = primaryProvider()
            try {
                streamFrom(primary, PRIMARY_TIMEOUT_MS)
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to $FALLBACK_MODEL_NAME", e)
                streamFrom(fallbackProvider(), FALLBACK_TIMEOUT_MS)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isAppCheckFailureMessage(e.message)) {
                    // One soft cache re-read only — never forceRefresh — then surface diagnosis.
                    ensureAppCheckToken(forceRefresh = false)
                    throw e
                }
                if (!isTransientAiFailure(e)) {
                    throw e
                }
                Log.w(TAG, "Primary model hit transient error; failing over to $FALLBACK_MODEL_NAME", e)
                streamFrom(fallbackProvider(), FALLBACK_TIMEOUT_MS)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini response timed out after fallback attempt", e)
            throw IllegalStateException("AI response timed out after retry. Please try again.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            val baseMessage = e.localizedMessage ?: "$emptyErrorLabel request failed."
            val enrichedMessage = if (isAppCheckFailureMessage(baseMessage)) {
                val diag = diagnoseAppCheckTokenFailure()
                "$baseMessage [$diag]"
            } else {
                baseMessage
            }
            throw IllegalStateException(enrichedMessage, e)
        }

        if (finalText.isBlank()) {
            throw IllegalStateException("$emptyErrorLabel returned an empty response. Please try again.")
        }
    }

    fun streamAdvisorReply(
        history: List<AdvisorMessage>,
        userPrompt: String,
        deskContextSummary: String
    ): Flow<String> {
        val chatHistory = buildAlternatingHistory(history)
        val groundedPrompt = buildString {
            appendLine("[LIVE DESK TELEMETRY]")
            appendLine(deskContextSummary)
            appendLine("[USER QUESTION]")
            append(userPrompt)
        }
        return streamWithFailover(
            primaryProvider = { primaryTradingModel },
            fallbackProvider = { fallbackTradingModel },
            chatHistory = chatHistory,
            prompt = groundedPrompt,
            emptyErrorLabel = "AI Trading Advisor"
        )
    }

    fun streamNiceHashSupportReply(
        history: List<AdvisorMessage>,
        userPrompt: String
    ): Flow<String> {
        val chatHistory = buildAlternatingHistory(history)
        return streamWithFailover(
            primaryProvider = { primarySupportModel },
            fallbackProvider = { fallbackSupportModel },
            chatHistory = chatHistory,
            prompt = userPrompt,
            emptyErrorLabel = "AI Support Bot"
        )
    }
}
