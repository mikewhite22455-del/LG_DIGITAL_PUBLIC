package com.example.domain.engine

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class MiningComparisonSnapshot(
    val savedAtMs: Long,
    val baselineNetUsd: Double?,
    val alternativeNetUsd: Double?,
    val inputs: Map<String, String>
)

@Serializable
data class MiningOptimizerState(
    val version: Int = 1,
    val inputs: Map<String, String> = emptyMap(),
    val history: List<MiningComparisonSnapshot> = emptyList()
)

object MiningOptimizerHistory {
    private val json = Json { ignoreUnknownKeys = true }
    fun read(value: String?): MiningOptimizerState = runCatching {
        val decoded = json.decodeFromString<MiningOptimizerState>(value ?: "")
        require(decoded.version == 1)
        decoded.copy(history = decoded.history.filter {
            it.savedAtMs > 0 && (it.baselineNetUsd != null || it.alternativeNetUsd != null) &&
                listOfNotNull(it.baselineNetUsd, it.alternativeNetUsd).all(Double::isFinite)
        }.takeLast(180))
    }.getOrDefault(MiningOptimizerState())
    fun write(state: MiningOptimizerState): String = json.encodeToString(state.copy(history = state.history.takeLast(180)))
}
