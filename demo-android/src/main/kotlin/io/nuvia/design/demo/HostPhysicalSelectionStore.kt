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
import io.nuvia.design.core.DeviceBootstrapGate
import io.nuvia.design.core.DeviceCapability
import io.nuvia.design.core.CapabilityUiDisposition
import io.nuvia.design.core.DeviceDiagnosticReport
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

    fun hasDiagnosticAcknowledgement(revision: Long): Boolean =
        runCatching { preferences.getLong(DIAGNOSTIC_REVISION_KEY, 0L) == revision }.getOrDefault(false)

    fun acknowledgeDiagnostic(revision: Long): Boolean {
        val saved = read() as? ReadResult.Saved ?: return false
        if (saved.record.revision != revision) return false
        return preferences.edit().putLong(DIAGNOSTIC_REVISION_KEY, revision).commit()
    }

    private companion object {
        const val RECORD_KEY = "confirmed_physical_selection"
        const val DIAGNOSTIC_REVISION_KEY = "acknowledged_diagnostic_revision"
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
    private val gate = DeviceBootstrapGate()
    private var observationSequence = 0L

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
        if (record != null && store.hasDiagnosticAcknowledgement(record.revision)) {
            prepareDiagnostic(record, previouslyAcknowledged = true)
        }
    }

    fun showFirstRunIfNeeded() {
        when (val value = current) {
            HostPhysicalSelectionStore.ReadResult.FirstRun -> showChooser()
            is HostPhysicalSelectionStore.ReadResult.Saved ->
                if (!store.hasDiagnosticAcknowledgement(value.record.revision)) showDiagnostic()
            HostPhysicalSelectionStore.ReadResult.Unreadable -> Unit
        }
    }

    private fun prepareDiagnostic(record: PhysicalSelectionRecord, previouslyAcknowledged: Boolean): DeviceDiagnosticReport {
        val report = capabilityObserver.collectDiagnostic(record, ++observationSequence)
        gate.prepare(report)
        Log.i("PhysicalSelection", "bootstrap_prepared selection=${record.selection.name};revision=${record.revision};generation=${report.token.topologyGeneration}")
        if (previouslyAcknowledged && gate.acknowledge(report.token)) logReady(record)
        return report
    }

    private fun logReady(record: PhysicalSelectionRecord) {
        Log.i("PhysicalSelection", "bootstrap_ready selection=${record.selection.name};revision=${record.revision};generation=${capabilityObserver.cache.generation()}")
    }

    /** Future profile-specific menus must use this gated decision, never raw metadata. */
    fun controlDisposition(capability: DeviceCapability, explicitlyRequested: Boolean = false): CapabilityUiDisposition {
        val record = (current as? HostPhysicalSelectionStore.ReadResult.Saved)?.record
            ?: return CapabilityUiDisposition.HIDDEN
        if (!store.hasDiagnosticAcknowledgement(record.revision)) return CapabilityUiDisposition.HIDDEN
        if (!gate.ready(capabilityObserver.cache.generation())) prepareDiagnostic(record, previouslyAcknowledged = true)
        return gate.control(capability, System.currentTimeMillis(), capabilityObserver.cache.generation(), explicitlyRequested)
    }

    fun liveDisposition(hasValidatedUsableSource: Boolean): CapabilityUiDisposition {
        val record = (current as? HostPhysicalSelectionStore.ReadResult.Saved)?.record
            ?: return CapabilityUiDisposition.HIDDEN
        if (!store.hasDiagnosticAcknowledgement(record.revision)) return CapabilityUiDisposition.HIDDEN
        if (!gate.ready(capabilityObserver.cache.generation())) prepareDiagnostic(record, previouslyAcknowledged = true)
        return gate.liveOption(System.currentTimeMillis(), capabilityObserver.cache.generation(), hasValidatedUsableSource)
    }

    fun showDiagnostic() {
        if (dialog?.isShowing == true || activity.isFinishing || activity.isDestroyed) return
        val record = (current as? HostPhysicalSelectionStore.ReadResult.Saved)?.record
        if (record == null) {
            AlertDialog.Builder(activity).setTitle("Diagnostic appareil")
                .setMessage("Aucun choix physique lisible et confirmé. Toutes les fonctions spécifiques restent masquées.")
                .setPositiveButton("Fermer", null).show()
            return
        }
        val alreadyAcknowledged = store.hasDiagnosticAcknowledgement(record.revision)
        val report = prepareDiagnostic(record, previouslyAcknowledged = false)
        val message = buildString {
            appendLine("Type choisi : ${label(record.selection)}")
            appendLine("Type effectif : ${report.profile.physicalDeviceKindAt(report.collectedAtEpochMillis).name}")
            appendLine("Plateforme : ${report.profile.platformAt(report.collectedAtEpochMillis).classification.name}")
            appendLine("Build : ${report.buildLabel}")
            appendLine("Leanback (indice seulement) : ${report.leanbackHint ?: "UNKNOWN"}")
            appendLine("Connexions écran : ${report.displayHints.joinToString { it.connection.name }.ifEmpty { "UNKNOWN" }}")
            appendLine("HOME résolu : ${report.resolvedHomePackage ?: "UNKNOWN"}")
            appendLine()
            for (capability in DeviceCapability.entries) {
                val assessment = report.profile.capabilityAt(capability, report.collectedAtEpochMillis)
                appendLine("${capability.name} : ${assessment.status.name} — ${assessment.evidence?.source?.name ?: "sans preuve"}")
            }
            appendLine()
            appendLine("Entrées découvertes : ${report.tvInputs.status.name} (${report.tvInputs.inputs.size})")
            report.tvInputs.inputs.forEach { input ->
                appendLine("• ${input.label ?: input.id} — type ${input.platformType}, état ${input.platformState ?: "UNKNOWN"}")
            }
            appendLine("Énumération ≠ accès ni lecture.")
            appendLine("Menus constructeur : ${report.oemMenuAccess.name}")
        }
        val diagnostic = AlertDialog.Builder(activity)
            .setTitle("Diagnostic appareil")
            .setMessage(message)
            .setPositiveButton("Continuer", null)
            .setCancelable(alreadyAcknowledged)
            .create()
        dialog = diagnostic
        diagnostic.setOnDismissListener { if (dialog === diagnostic) dialog = null }
        diagnostic.show()
        Log.i("PhysicalSelection", "bootstrap_diagnostic_presented selection=${record.selection.name};revision=${record.revision}")
        diagnostic.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (!store.acknowledgeDiagnostic(record.revision)) {
                Toast.makeText(activity, "Impossible de confirmer le diagnostic.", Toast.LENGTH_LONG).show()
            } else {
                // Topology may have changed while the dialog was open: refresh it
                // before making any profile-specific action eligible.
                if (report.token.topologyGeneration == capabilityObserver.cache.generation()) {
                    gate.acknowledge(report.token)
                    logReady(record)
                } else prepareDiagnostic(record, previouslyAcknowledged = true)
                diagnostic.dismiss()
            }
        }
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
        chooser.setOnDismissListener { if (dialog === chooser) dialog = null }
        chooser.show()
        chooser.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val record = store.save(selected, System.currentTimeMillis())
            if (record == null) {
                Toast.makeText(activity, "Impossible d’enregistrer le choix.", Toast.LENGTH_LONG).show()
            } else {
                current = HostPhysicalSelectionStore.ReadResult.Saved(record)
                Log.i("PhysicalSelection", "saved selection=${record.selection.name};revision=${record.revision};effective=${profile.physicalDeviceKindAt(System.currentTimeMillis()).name}")
                gate.invalidate()
                chooser.dismiss()
                dialog = null
                showDiagnostic()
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
