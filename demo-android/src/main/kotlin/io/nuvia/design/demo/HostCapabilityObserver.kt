package io.nuvia.design.demo

import android.content.Context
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
