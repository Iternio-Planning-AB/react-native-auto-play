package com.margelo.nitro.swe.iternio.reactnativeautoplay

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.Display
import com.facebook.react.internal.ChoreographerProvider
import com.facebook.react.modules.core.ReactChoreographer
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * React Native's frame clock with a fallback for car screens.
 *
 * Fabric applies its mount items from a [ReactChoreographer] frame callback, which React Native
 * posts to [Choreographer] as an animation callback. Samsung One UI stops running animation
 * callbacks for a process that has an Activity but no visible window ("CoreRune.
 * SYSPERF_ACTIVE_APP_BBA_ENABLE : stop animation in background states"), and the car presentation
 * does not count as visible. Open the app, go home, connect Android Auto a few seconds later, and
 * the React surface never mounts: the car map stays white, with only the template's own UI on top.
 *
 * While a car renderer exists, a callback that the Choreographer has not run within
 * [FALLBACK_DELAY_FRAMES] frames of the phone display is run from a main thread Handler instead. Whichever comes first
 * runs it, the other is cancelled, so phones that deliver frames normally never see the fallback.
 * The Choreographer follows the phone display, which idles down to 24 or 10 Hz, so the timeout
 * follows its refresh rate rather than assuming 60 Hz.
 *
 * Once a fallback ran the Choreographer counts as stalled: frames run every [STALLED_FRAME_MS]
 * from the Handler, and a single probe stays posted to the Choreographer, whose arrival ends it.
 *
 * Has to be installed before React Native initializes [ReactChoreographer], whose first
 * [ReactChoreographer.initialize] call wins; [ActivityRenderStateProvider] does that at process
 * start.
 */
object CarChoreographerProvider : ChoreographerProvider {
    private const val TAG = "CarChoreographer"

    // A healthy Choreographer runs a posted callback at the next vsync, so within one frame. One
    // frame more covers a busy main thread or a dropped frame, half a frame more covers timing
    // jitter. Anything between 2 and 3 works, 2.5 is the middle; fewer makes the fallback fire on a
    // healthy phone, more only delays detecting a real stall.
    private const val FALLBACK_DELAY_FRAMES = 2.5f

    // Never sooner than two frames at 60 Hz: at 120 Hz 2.5 frames are only 21 ms, which ordinary
    // jank (a long layout pass, a GC pause) could exceed while the Choreographer is fine.
    private const val MIN_FALLBACK_DELAY_MS = 34L

    // the frame rate the car screen is streamed at
    private const val STALLED_FRAME_MS = 33L

    @Volatile private var current: CarChoreographer? = null
    private var phoneDisplay: Display? = null

    fun install(context: Context) {
        // Only the navigation manifest requests a surface, so other categories never render React
        // on the car and keep React Native's own choreographer.
        if (!BuildConfig.IS_NAVIGATION_APP) {
            return
        }
        phoneDisplay = context.getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)
        ReactChoreographer.initialize(this)
    }

    /**
     * Arms the fallback for frames posted while no car renderer existed. ReactChoreographer keeps a
     * single frame posted until it runs and posts no other meanwhile, so one posted between two car
     * sessions, without a fallback, would leave the next session white.
     */
    fun onCarRendererAdded() {
        val choreographer = current
        if (choreographer == null) {
            // React Native asks for its choreographer right after initialize, long before a car
            // renderer can exist, so another ReactChoreographer.initialize call won the race
            Log.w(TAG, "React Native uses another choreographer, the stall fallback is inactive")
            return
        }
        choreographer.armFallbacks()
    }

    override fun getChoreographer(): ChoreographerProvider.Choreographer =
        CarChoreographer().also { current = it }

    private fun fallbackDelayMs(): Long {
        val refreshRate = phoneDisplay?.refreshRate?.takeIf { it > 0f } ?: 60f
        val frameMs = 1000f / refreshRate
        return max(MIN_FALLBACK_DELAY_MS, (FALLBACK_DELAY_FRAMES * frameMs).roundToLong())
    }

    private class CarChoreographer : ChoreographerProvider.Choreographer {
        private val choreographer = Choreographer.getInstance()
        private val handler = Handler(Looper.getMainLooper())
        private val pending = HashMap<Choreographer.FrameCallback, Frame>()

        @Volatile private var stalled = false

        // main thread only
        private var probePosted = false
        private val probe = Choreographer.FrameCallback {
            probePosted = false
            if (stalled) {
                stalled = false
                Log.i(TAG, "Choreographer frames resumed")
            }
        }

        private inner class Frame(val callback: Choreographer.FrameCallback) :
            Choreographer.FrameCallback, Runnable {
            // Choreographer frame
            override fun doFrame(frameTimeNanos: Long) {
                if (!take()) {
                    return
                }
                handler.removeCallbacks(this)
                callback.doFrame(frameTimeNanos)
            }

            // fallback frame
            override fun run() {
                if (!take()) {
                    return
                }
                choreographer.removeFrameCallback(this)
                if (!stalled) {
                    stalled = true
                    Log.w(TAG, "Choreographer stalled, running frames from a Handler")
                }
                if (!probePosted) {
                    probePosted = true
                    choreographer.postFrameCallback(probe)
                }
                // same time base as Choreographer frame times
                callback.doFrame(SystemClock.uptimeMillis() * 1_000_000L)
            }

            private fun take(): Boolean = synchronized(pending) {
                if (pending[callback] !== this) {
                    return false
                }
                pending.remove(callback)
                true
            }
        }

        private fun delayMs(): Long = if (stalled) STALLED_FRAME_MS else fallbackDelayMs()

        override fun postFrameCallback(callback: Choreographer.FrameCallback) {
            val frame = Frame(callback)
            val replaced = synchronized(pending) { pending.put(callback, frame) }
            replaced?.let { cancel(it) }
            choreographer.postFrameCallback(frame)
            if (VirtualRenderer.hasActiveRenderer) {
                handler.postDelayed(frame, delayMs())
            }
        }

        override fun removeFrameCallback(callback: Choreographer.FrameCallback) {
            val frame = synchronized(pending) { pending.remove(callback) } ?: return
            cancel(frame)
        }

        fun armFallbacks() {
            val frames = synchronized(pending) { pending.values.toList() }
            val delay = delayMs()
            frames.forEach {
                handler.removeCallbacks(it)
                handler.postDelayed(it, delay)
            }
        }

        private fun cancel(frame: Frame) {
            choreographer.removeFrameCallback(frame)
            handler.removeCallbacks(frame)
        }
    }
}
