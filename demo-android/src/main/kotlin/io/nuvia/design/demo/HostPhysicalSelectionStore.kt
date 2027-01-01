package io.nuvia.design.demo

import android.content.Context
import io.nuvia.design.core.PhysicalDeviceSelection
import io.nuvia.design.core.PhysicalSelectionRecord

/** App-private host storage; never clears the app's library, history or other preferences. */
internal class HostPhysicalSelectionStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "physical_device_preferences", Context.MODE_PRIVATE,
    )

    sealed interface ReadResult {
        data object FirstRun : ReadResult
        data object Unreadable : ReadResult
        data class Saved(val record: PhysicalSelectionRecord) : ReadResult
    }

    fun read(): ReadResult {
        if (!preferences.contains(RECORD_KEY)) return ReadResult.FirstRun
        val encoded = try {
            preferences.getString(RECORD_KEY, null)
        } catch (_: ClassCastException) {
            return ReadResult.Unreadable
        }
        return encoded?.let { PhysicalSelectionRecord.decode(it) }?.let { ReadResult.Saved(it) }
            ?: ReadResult.Unreadable
    }

    /**
     * Called by the host's single UI-thread controller after explicit confirmation.
     * A failed write must not be presented as saved. Unknown schemas stay intact.
     */
    fun save(selection: PhysicalDeviceSelection, nowEpochMillis: Long): PhysicalSelectionRecord? {
        val next = when (val current = read()) {
            ReadResult.FirstRun -> PhysicalSelectionRecord(selection, 1L, nowEpochMillis)
            ReadResult.Unreadable -> return null
            is ReadResult.Saved -> {
                if (current.record.revision == Long.MAX_VALUE) return null
                current.record.next(selection, nowEpochMillis)
            }
        }
        return if (preferences.edit().putString(RECORD_KEY, next.encode()).commit()) next else null
    }

    private companion object {
        const val RECORD_KEY = "confirmed_physical_selection"
    }
}
