package com.example.domain.engine

import org.junit.Assert.*
import org.junit.Test

class MiningOptimizerHistoryTest {
    @Test fun historySurvivesRestartWithUnitsAndAssumptions() {
        val snapshot = MiningComparisonSnapshot(12345, -2.0, 3.0, mapOf("currency" to "CAD", "fx" to "1.42", "algorithm" to "EQUIHASH"))
        val state = MiningOptimizerState(inputs = snapshot.inputs, history = listOf(snapshot))
        assertEquals(state, MiningOptimizerHistory.read(MiningOptimizerHistory.write(state)))
    }
    @Test fun corruptOrUnsupportedStateCannotCreateFakeHistory() {
        assertTrue(MiningOptimizerHistory.read("{bad").history.isEmpty())
        assertTrue(MiningOptimizerHistory.read("""{"version":2,"history":[]}""").history.isEmpty())
        val invalid = MiningComparisonSnapshot(0, 1.0, 2.0, emptyMap())
        assertTrue(MiningOptimizerHistory.read(MiningOptimizerHistory.write(MiningOptimizerState(history = listOf(invalid)))).history.isEmpty())
    }
    @Test fun boundedHistoryKeepsNewestSnapshots() {
        val snapshots = (1L..200L).map { MiningComparisonSnapshot(it, 1.0, 2.0, emptyMap()) }
        val read = MiningOptimizerHistory.read(MiningOptimizerHistory.write(MiningOptimizerState(history = snapshots)))
        assertEquals(180, read.history.size)
        assertEquals(21L, read.history.first().savedAtMs)
    }
}
