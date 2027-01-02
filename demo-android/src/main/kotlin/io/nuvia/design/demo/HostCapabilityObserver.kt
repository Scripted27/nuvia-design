package io.nuvia.design.demo

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DeviceProductInfo
import android.hardware.display.DisplayManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.tv.TvInputManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import io.nuvia.design.core.CapabilityObservationCache
import io.nuvia.design.core.CapabilityAssessment
import io.nuvia.design.core.CapabilityEvidence
import io.nuvia.design.core.CapabilityEvidenceScope
import io.nuvia.design.core.CapabilityEvidenceSource
import io.nuvia.design.core.CapabilityStatus
import io.nuvia.design.core.DeviceCapability
import io.nuvia.design.core.DeviceCapabilityProfile
import io.nuvia.design.core.DeviceDiagnosticReport
import io.nuvia.design.core.DeviceDiagnosticToken
import io.nuvia.design.core.DiagnosticTvInput
import io.nuvia.design.core.PhysicalDeviceDetection
import io.nuvia.design.core.PhysicalSelectionRecord
import io.nuvia.design.core.PlatformAssessment
import io.nuvia.design.core.TvInputDiagnosticCatalog
import io.nuvia.design.core.CapabilityTopologyDomain
import io.nuvia.design.core.CapabilityTopologyEvent
import io.nuvia.design.core.DisplayConnection
import io.nuvia.design.core.DisplayConnectionHint

/**
 * Public Android callbacks only. Registration and display metadata are
 * observations, never proof of a tuner, an exact host family or access rights.
 * All callbacks are delivered on the host main looper.
 */
internal class HostCapabilityObserver(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val displays = app.getSystemService(DisplayManager::class.java)
    private val audio = app.getSystemService(AudioManager::class.java)
    private val tv = app.getSystemService(TvInputManager::class.java)
    val cache = CapabilityObservationCache()
    private var sequence = 0L
    private var active = false
    private var displayRegistered = false
    private var audioRegistered = false
    private var tvRegistered = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = changed(CapabilityTopologyDomain.DISPLAY)
        override fun onDisplayChanged(displayId: Int) = changed(CapabilityTopologyDomain.DISPLAY)
        override fun onDisplayRemoved(displayId: Int) = changed(CapabilityTopologyDomain.DISPLAY)
    }
    private val audioCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            if (addedDevices.any { it.isSink }) changed(CapabilityTopologyDomain.AUDIO_OUTPUT)
        }
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            if (removedDevices.any { it.isSink }) changed(CapabilityTopologyDomain.AUDIO_OUTPUT)
        }
    }
    private val tvCallback = object : TvInputManager.TvInputCallback() {
        override fun onInputAdded(inputId: String) = changed(CapabilityTopologyDomain.TV_INPUT)
        override fun onInputRemoved(inputId: String) = changed(CapabilityTopologyDomain.TV_INPUT)
        override fun onInputUpdated(inputId: String) = changed(CapabilityTopologyDomain.TV_INPUT)
        override fun onInputStateChanged(inputId: String, state: Int) = changed(CapabilityTopologyDomain.TV_INPUT)
    }

    fun start() {
        if (active) return
        active = true
        displayRegistered = displays != null && register("display") {
            requireNotNull(displays).registerDisplayListener(displayListener, handler)
        }
        audioRegistered = audio != null && register("audio") {
            requireNotNull(audio).registerAudioDeviceCallback(audioCallback, handler)
        }
        tvRegistered = tv != null && register("tv_input") {
            requireNotNull(tv).registerCallback(tvCallback, handler)
        }
        Log.i("PhysicalSelection", "capability_observer_started display=$displayRegistered;audio=$audioRegistered;tv_input=$tvRegistered")
        val hints = displayHints(System.currentTimeMillis())
        Log.i("PhysicalSelection", "display_hints count=${hints.size};connections=${hints.joinToString(",") { it.connection.name }};physical_family=UNKNOWN")
    }

    private fun register(domain: String, action: () -> Unit): Boolean = try {
        action()
        true
    } catch (failure: RuntimeException) {
        Log.w("PhysicalSelection", "capability_observer_unavailable domain=$domain;reason=${failure.javaClass.simpleName}")
        false
    }

    private fun changed(domain: CapabilityTopologyDomain) {
        if (!active) return
        if (cache.invalidate(CapabilityTopologyEvent(domain, ++sequence))) {
            Log.i("PhysicalSelection", "topology_invalidated domain=${domain.name};generation=${cache.generation()}")
        }
    }

    /** No EDID digest is fabricated when the public API does not expose raw EDID. */
    fun displayHints(nowEpochMillis: Long): List<DisplayConnectionHint> =
        runCatching {
            displays?.displays.orEmpty().map { display ->
                val connection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    when (display.deviceProductInfo?.connectionToSinkType) {
                        DeviceProductInfo.CONNECTION_TO_SINK_BUILT_IN -> DisplayConnection.INTEGRATED
                        DeviceProductInfo.CONNECTION_TO_SINK_DIRECT -> DisplayConnection.DIRECT
                        DeviceProductInfo.CONNECTION_TO_SINK_TRANSITIVE -> DisplayConnection.TRANSITIVE
                        else -> DisplayConnection.UNKNOWN
                    }
                } else DisplayConnection.UNKNOWN
                DisplayConnectionHint(
                    connection = connection,
                    displayName = display.name.takeIf { it.isNotBlank() },
                    observedAtEpochMillis = nowEpochMillis,
                )
            }
        }.getOrElse { emptyList() }

    /**
     * Local diagnostic only: a resolved HOME activity is not a delivered key,
     * and a listed TV input is not a playable or authorized input.
     */
    fun collectDiagnostic(selection: PhysicalSelectionRecord, observationSequence: Long): DeviceDiagnosticReport {
        val now = System.currentTimeMillis()
        val pm = app.packageManager
        fun evidence(description: String) = CapabilityEvidence(
            CapabilityEvidenceSource.SYSTEM_API, description, CapabilityEvidenceScope.SESSION, now,
        )
        fun observed(status: CapabilityStatus, description: String) =
            CapabilityAssessment(status, evidence(description), description)
        val homeRole = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val roles = app.getSystemService(RoleManager::class.java)
                when {
                    roles == null -> CapabilityAssessment.unknown("RoleManager inaccessible.")
                    !roles.isRoleAvailable(RoleManager.ROLE_HOME) ->
                        observed(CapabilityStatus.UNAVAILABLE, "HOME role unavailable on this system.")
                    roles.isRoleHeld(RoleManager.ROLE_HOME) ->
                        observed(CapabilityStatus.SUPPORTED, "Host holds HOME role.")
                    else -> observed(CapabilityStatus.UNAVAILABLE, "Host does not hold HOME role.")
                }
            }.getOrElse { CapabilityAssessment.unknown("HOME role observation denied or failed.") }
        } else CapabilityAssessment.unknown("RoleManager requires API 29.")
        val homePackage = runCatching {
            pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName?.takeIf { it.isNotBlank() && it != "android" }
        }.getOrNull()
        val homeResolution = when (homePackage) {
            null -> CapabilityAssessment.unknown("No unambiguous HOME activity resolved.")
            app.packageName -> observed(CapabilityStatus.SUPPORTED, "HOME resolution targets the host.")
            else -> observed(CapabilityStatus.UNAVAILABLE, "HOME resolution targets another package.")
        }
        cache.publish(cache.beginObservation(DeviceCapability.HOME_ROLE_ASSIGNED), homeRole)
        cache.publish(cache.beginObservation(DeviceCapability.HOME_ACTIVITY_RESOLVED), homeResolution)
        val catalog = if (tv == null) {
            TvInputDiagnosticCatalog(CapabilityStatus.UNKNOWN, emptyList(), "TV input service unavailable.")
        } else runCatching {
            val manager = requireNotNull(tv)
            val inputs = manager.tvInputList.orEmpty().filter { it.id.isNotBlank() }.distinctBy { it.id }.map { input ->
                DiagnosticTvInput(
                    id = input.id,
                    label = runCatching { input.loadLabel(app)?.toString()?.takeIf { it.isNotBlank() } }.getOrNull(),
                    platformType = input.type,
                    platformState = runCatching { manager.getInputState(input.id) }.getOrNull(),
                )
            }
            TvInputDiagnosticCatalog(CapabilityStatus.SUPPORTED, inputs, "Enumeration only; playback and access remain unproven.")
        }.getOrElse {
            TvInputDiagnosticCatalog(CapabilityStatus.UNKNOWN, emptyList(), "TV input enumeration denied or failed.")
        }
        val hints = displayHints(now)
        val generation = cache.generation()
        val profile = selection.applyTo(DeviceCapabilityProfile.detected(
            platform = PlatformAssessment.unknown("No independent certification proof."),
            physicalDevice = hints.firstOrNull()?.physicalDetection()
                ?: PhysicalDeviceDetection.unknown("No display topology evidence."),
            capabilities = cache.snapshotAt(now),
            version = generation,
        ))
        return DeviceDiagnosticReport(
            token = DeviceDiagnosticToken(selection.revision, generation, observationSequence),
            profile = profile,
            collectedAtEpochMillis = now,
            buildLabel = "${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT} / ${Build.ID}",
            leanbackHint = runCatching { pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) }.getOrNull(),
            displayHints = hints,
            resolvedHomePackage = homePackage,
            tvInputs = catalog,
            oemMenuAccess = CapabilityStatus.UNKNOWN,
        )
    }

    override fun close() {
        if (!active) return
        active = false
        if (displayRegistered) register("display_unregister") { displays?.unregisterDisplayListener(displayListener) }
        if (audioRegistered) register("audio_unregister") { audio?.unregisterAudioDeviceCallback(audioCallback) }
        if (tvRegistered) register("tv_input_unregister") { tv?.unregisterCallback(tvCallback) }
        displayRegistered = false
        audioRegistered = false
        tvRegistered = false
        // Reject late completions from a stopped session before any later restart.
        cache.invalidate(CapabilityTopologyEvent(CapabilityTopologyDomain.DISPLAY, ++sequence))
    }
}
