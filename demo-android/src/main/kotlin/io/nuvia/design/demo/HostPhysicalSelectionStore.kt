package io.nuvia.design.demo

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.nuvia.design.core.DeviceCapabilityProfile
import io.nuvia.design.core.PlatformAssessment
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


/** Owns the host selection UI; observation of actual platform capabilities is separate. */
internal class HostPhysicalSelectionController(
    private val activity: Activity,
    private val capabilityObserver: HostCapabilityObserver,
) {
    private val store = HostPhysicalSelectionStore(activity)
    private var current by mutableStateOf(store.read())
    private var dialog: AlertDialog? = null

    val profile: DeviceCapabilityProfile
        get() {
            val now = System.currentTimeMillis()
            val detected = DeviceCapabilityProfile.detected(
                platform = PlatformAssessment.unknown("No independent certification proof."),
                capabilities = capabilityObserver.cache.snapshotAt(now),
                version = capabilityObserver.cache.generation(),
            )
            return (current as? HostPhysicalSelectionStore.ReadResult.Saved)?.record?.applyTo(detected) ?: detected
        }

    val summary: String
        get() = when (val value = current) {
            HostPhysicalSelectionStore.ReadResult.FirstRun -> "À choisir"
            HostPhysicalSelectionStore.ReadResult.Unreadable -> "Préférence illisible"
            is HostPhysicalSelectionStore.ReadResult.Saved -> label(value.record.selection)
        }

    init {
        val record = (current as? HostPhysicalSelectionStore.ReadResult.Saved)?.record
        Log.i("PhysicalSelection", "loaded selection=${record?.selection?.name ?: "NONE"};revision=${record?.revision ?: 0};effective=${profile.physicalDeviceKindAt(System.currentTimeMillis()).name}")
    }

    fun showFirstRunIfNeeded() {
        if (current == HostPhysicalSelectionStore.ReadResult.FirstRun) showChooser()
    }

    fun showChooser() {
        if (dialog?.isShowing == true || activity.isFinishing || activity.isDestroyed) return
        if (current == HostPhysicalSelectionStore.ReadResult.Unreadable) {
            AlertDialog.Builder(activity)
                .setTitle("Type d’appareil")
                .setMessage("La préférence enregistrée est inconnue ou illisible. Elle est conservée sans modification.")
                .setPositiveButton("Fermer", null)
                .show()
            return
        }
        val choices = PhysicalDeviceSelection.entries
        val firstRun = current == HostPhysicalSelectionStore.ReadResult.FirstRun
        val saved = (current as? HostPhysicalSelectionStore.ReadResult.Saved)?.record
        var selected = saved?.selection ?: PhysicalDeviceSelection.AUTOMATIC
        val builder = AlertDialog.Builder(activity)
            .setTitle("Type d’appareil")
            .setSingleChoiceItems(choices.map(::label).toTypedArray(), choices.indexOf(selected)) { _, index ->
                selected = choices[index]
            }
            .setPositiveButton("Confirmer", null)
            .setCancelable(!firstRun)
        if (!firstRun) builder.setNegativeButton("Annuler", null)
        val chooser = builder.create()
        dialog = chooser
        chooser.setOnDismissListener { dialog = null }
        chooser.show()
        chooser.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val record = store.save(selected, System.currentTimeMillis())
            if (record == null) {
                Toast.makeText(activity, "Impossible d’enregistrer le choix.", Toast.LENGTH_LONG).show()
            } else {
                current = HostPhysicalSelectionStore.ReadResult.Saved(record)
                Log.i("PhysicalSelection", "saved selection=${record.selection.name};revision=${record.revision};effective=${profile.physicalDeviceKindAt(System.currentTimeMillis()).name}")
                chooser.dismiss()
            }
        }
    }

    fun close() {
        dialog?.dismiss()
        dialog = null
    }

    private fun label(selection: PhysicalDeviceSelection): String = when (selection) {
        PhysicalDeviceSelection.AUTOMATIC -> "Automatique"
        PhysicalDeviceSelection.BOX_OR_HDMI_STICK -> "Box ou clé HDMI"
        PhysicalDeviceSelection.TELEVISION -> "Téléviseur"
        PhysicalDeviceSelection.OPERATOR_STB -> "Décodeur opérateur"
        PhysicalDeviceSelection.PROJECTOR -> "Projecteur"
    }
}
