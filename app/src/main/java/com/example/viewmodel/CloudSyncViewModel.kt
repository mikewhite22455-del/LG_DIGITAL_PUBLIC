package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.TradeLogEntity
import com.example.data.remote.CloudPortfolioSnapshot
import com.example.data.remote.CloudPriceAlert
import com.example.data.remote.CloudStrategyRule
import com.example.data.remote.CloudSyncRepository
import com.example.domain.engine.AutopilotAnalyticsEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

internal fun cloudPaperTradeRecords(entries: List<TradeLogEntity>): List<TradeLogEntity> =
    entries.asSequence().filter(AutopilotAnalyticsEngine::paperOnly).take(60).toList()

data class CloudSyncUiState(
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    val syncedSnapshot: CloudPortfolioSnapshot? = null,
    val syncedAlerts: List<CloudPriceAlert> = emptyList(),
    val syncedStrategies: List<CloudStrategyRule> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class CloudSyncViewModel(
    private val repository: CloudSyncRepository,
    private val currentUserId: String
) : ViewModel() {

    private data class ActionState(
        val isSyncing: Boolean = false,
        val statusMessage: String? = null,
        val errorMessage: String? = null
    )

    private val actionState = MutableStateFlow(ActionState())

    private fun unwrapFirestoreError(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    val uiState: StateFlow<CloudSyncUiState> = combine(
        repository.observePortfolioSnapshot(currentUserId),
        repository.observeAlerts(currentUserId),
        repository.observeStrategies(currentUserId),
        actionState
    ) { snapshot, alerts, strategies, action ->
        CloudSyncUiState(
            isLoading = false,
            isSyncing = action.isSyncing,
            syncedSnapshot = snapshot,
            syncedAlerts = alerts,
            syncedStrategies = strategies,
            statusMessage = action.statusMessage,
            errorMessage = action.errorMessage
        )
    }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing cloud sync streams", root)
            emit(
                CloudSyncUiState(
                    isLoading = false,
                    errorMessage = root.localizedMessage ?: "Cloud sync temporarily unavailable."
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudSyncUiState(isLoading = true)
        )

    fun upsertUserProfile(displayName: String, email: String?, photoUrl: String?) {
        viewModelScope.launch {
            repository.upsertUserProfile(displayName, email, photoUrl)
                .onFailure { err ->
                    Log.w(TAG, "Profile sync warning: ${err.localizedMessage}")
                }
        }
    }

    fun pushVaultToCloud(
        vaultState: VaultUiState,
        volatilityThreshold: Int = 55,
        volatilityAlertEnabled: Boolean = true
    ) {
        viewModelScope.launch {
            actionState.update { it.copy(isSyncing = true, errorMessage = null, statusMessage = null) }

            val holdingsArr = JSONArray()
            vaultState.holdings.forEach { h ->
                holdingsArr.put(
                    JSONObject().apply {
                        put("symbol", h.symbol)
                        put("quantity", h.quantity)
                        put("avgEntryPrice", h.avgEntryPrice)
                    }
                )
            }

            val ordersArr = JSONArray()
            cloudPaperTradeRecords(vaultState.tradeLog).forEach { t ->
                ordersArr.put(
                    JSONObject().apply {
                        put("symbol", t.symbol)
                        put("side", t.side)
                        put("amount", t.notionalUsd)
                        put("price", t.priceUsd)
                        put("quantity", t.quantity)
                        put("timestampMs", t.timestampMs)
                    }
                )
            }

            val snapshot = CloudPortfolioSnapshot(
                userId = currentUserId,
                cashUsd = vaultState.account.usdBalance.coerceAtLeast(0.0),
                totalEquityUsd = vaultState.totalPortfolioEquityUsd.coerceAtLeast(0.0),
                holdingsJson = holdingsArr.toString(),
                ordersJson = ordersArr.toString(),
                volatilityThreshold = volatilityThreshold.toLong().coerceIn(1L, 99L),
                volatilityAlertEnabled = volatilityAlertEnabled,
                sourceDevice = "android"
            )

            val pushResult = repository.pushPortfolioSnapshot(currentUserId, snapshot)

            // Also sync enabled local price triggers
            vaultState.priceTriggers.take(15).forEach { trig ->
                if (trig.targetPriceUsd > 0.0) {
                    repository.savePriceAlert(
                        userId = currentUserId,
                        alertId = "${trig.symbol.uppercase()}_TRIGGER",
                        alert = CloudPriceAlert(
                            userId = currentUserId,
                            symbol = trig.symbol.uppercase(),
                            direction = "ABOVE",
                            targetPriceUsd = trig.targetPriceUsd,
                            enabled = trig.enabled
                        )
                    )
                }
            }

            pushResult.fold(
                onSuccess = {
                    actionState.update {
                        it.copy(
                            isSyncing = false,
                            statusMessage = "Synced portfolio (${vaultState.holdings.size} holdings, ${vaultState.tradeLog.size} trades) to cloud.",
                            errorMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    actionState.update {
                        it.copy(
                            isSyncing = false,
                            errorMessage = err.localizedMessage ?: "Cloud sync failed."
                        )
                    }
                }
            )
        }
    }

    fun saveStrategyRuleToCloud(
        symbol: String,
        dcaAmountUsd: Double,
        cadenceDays: Int,
        trailingStopPct: Double,
        takeProfitPct: Double
    ) {
        viewModelScope.launch {
            actionState.update { it.copy(isSyncing = true, errorMessage = null, statusMessage = null) }
            val safeSym = symbol.trim().uppercase().take(16).ifEmpty { "BTC" }
            val rule = CloudStrategyRule(
                userId = currentUserId,
                symbol = safeSym,
                dcaAmountUsd = dcaAmountUsd.coerceIn(1.0, 1_000_000.0),
                cadenceDays = cadenceDays.toLong().coerceIn(1L, 90L),
                trailingStopPct = trailingStopPct.coerceIn(0.5, 80.0),
                takeProfitPct = takeProfitPct.coerceIn(1.0, 500.0),
                active = true
            )
            repository.saveStrategyRule(currentUserId, "${safeSym}_dca_trailing", rule).fold(
                onSuccess = {
                    actionState.update {
                        it.copy(
                            isSyncing = false,
                            statusMessage = "Saved $safeSym DCA + Trailing Stop rule to cloud."
                        )
                    }
                },
                onFailure = { err ->
                    actionState.update {
                        it.copy(
                            isSyncing = false,
                            errorMessage = err.localizedMessage ?: "Failed to save strategy rule."
                        )
                    }
                }
            )
        }
    }

    fun deleteStrategyRule(ruleId: String) {
        viewModelScope.launch {
            repository.deleteStrategyRule(currentUserId, ruleId)
                .onFailure { err ->
                    actionState.update { it.copy(errorMessage = err.localizedMessage ?: "Delete failed.") }
                }
        }
    }

    private companion object {
        const val TAG = "CloudSyncVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
