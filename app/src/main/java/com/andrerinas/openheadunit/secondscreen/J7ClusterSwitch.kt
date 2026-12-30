package com.andrerinas.openheadunit.secondscreen

import android.content.Context
import android.os.Bundle
import com.andrerinas.openheadunit.utils.AppLog
import com.desaysv.ivi.vdb.client.VDBus
import com.desaysv.ivi.vdb.event.VDEvent
import com.desaysv.ivi.vdb.event.base.VDKey
import com.desaysv.ivi.vdb.event.id.carlan.bean.VDNaviDisplayArea
import com.desaysv.ivi.vdb.event.id.carlan.bean.VDNaviDisplayCluster

/** Pure rule kept separate from the vendor client so the JVM tests can cover it. */
internal object J7ClusterPolicy {
    const val CLUSTER_DISPLAY_ID = 2

    fun shouldSwitch(displayId: Int): Boolean = displayId == CLUSTER_DISPLAY_ID
}

/**
 * For J7: tells the QNX cluster (through Desay's carlan VDBus service) to show Android display 2's
 * navigation area while the second Android Auto picture is presented on display 2, and to give it
 * back when the presentation closes. This is the same handshake as jconfig-carbus
 * `ClusterNavigation.toCluster()/toCenter()`; without it the cluster keeps drawing its own view over
 * the presentation. Best-effort: on any other unit the carlan service is absent and errors are
 * contained so the main projection is never affected.
 */
internal object J7ClusterSwitch {
    private const val NAVIGATION_DISPLAY_TO_CLUSTER = 721699
    private const val NAVIGATION_DISPLAY_AREA = 721702
    private const val AREA_CENTER = 0
    private const val AREA_CLUSTER = 10

    private var initialized = false
    private var active = false
    private var runtimeUp = false

    fun shouldSwitch(displayId: Int): Boolean = J7ClusterPolicy.shouldSwitch(displayId)

    /** Called on the main thread when the auxiliary presentation on display 2 is shown. */
    fun toCluster(context: Context) {
        if (!ensureInitialized(context)) return
        try {
            if (!runtimeUp) {
                sendDisplayToCluster(false)
                runtimeUp = true
            }
            sendArea(AREA_CLUSTER)
            // Re-send every time: the cluster's view may have been switched by the driver.
            sendDisplayToCluster(true)
            active = true
            AppLog.i("J7ClusterSwitch: requested cluster navigation area (display 2)")
        } catch (e: RuntimeException) {
            AppLog.w("J7ClusterSwitch: toCluster failed: ${e.message}", e)
        } catch (e: LinkageError) {
            AppLog.w("J7ClusterSwitch: toCluster unavailable: ${e.message}", e)
        }
    }

    /** Called when the display 2 presentation closes; gives the navigation area back. */
    fun toCenter() {
        if (!initialized || !active) return
        try {
            sendArea(AREA_CENTER)
            active = false
            AppLog.i("J7ClusterSwitch: returned navigation area to centre")
        } catch (e: RuntimeException) {
            AppLog.w("J7ClusterSwitch: toCenter failed: ${e.message}", e)
        } catch (e: LinkageError) {
            AppLog.w("J7ClusterSwitch: toCenter unavailable: ${e.message}", e)
        }
    }

    private fun ensureInitialized(context: Context): Boolean {
        if (initialized) return true
        return try {
            VDBus.getDefault().init(context.applicationContext)
            initialized = true
            true
        } catch (e: RuntimeException) {
            AppLog.w("J7ClusterSwitch: VDBus init failed: ${e.message}", e)
            false
        } catch (e: LinkageError) {
            AppLog.w("J7ClusterSwitch: VDBus unavailable: ${e.message}", e)
            false
        }
    }

    private fun sendArea(area: Int) = send(
        NAVIGATION_DISPLAY_AREA,
        VDNaviDisplayArea().apply {
            naviDisplayArea = area
            naviDisplayAreaResult = "true"
        },
    )

    private fun sendDisplayToCluster(show: Boolean) = send(
        NAVIGATION_DISPLAY_TO_CLUSTER,
        VDNaviDisplayCluster().apply {
            naviFrontDeskStatus = "true"
            displayCluster = show.toString()
            perspective = 0
            perspectiveResult = "false"
            requestDisplayNaviArea = (!show).toString()
        },
    )

    private fun send(id: Int, bean: android.os.Parcelable) {
        val payload = Bundle().apply {
            classLoader = bean.javaClass.classLoader
            putParcelable(VDKey.DATA, bean)
        }
        VDBus.getDefault().set(VDEvent(id, payload))
    }
}
