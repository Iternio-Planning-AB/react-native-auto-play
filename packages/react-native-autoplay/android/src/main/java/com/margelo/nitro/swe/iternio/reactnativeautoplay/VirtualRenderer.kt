package com.margelo.nitro.swe.iternio.reactnativeautoplay

import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Bundle
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.TextView
import androidx.annotation.MainThread
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import com.facebook.react.ReactApplication
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.ReactContext
import com.facebook.react.fabric.FabricUIManager
import com.facebook.react.runtime.ReactSurfaceImpl
import com.facebook.react.runtime.ReactSurfaceView
import com.facebook.react.uimanager.DisplayMetricsHolder
import com.facebook.react.uimanager.UIManagerHelper
import com.facebook.react.uimanager.common.UIManagerType
import com.margelo.nitro.NitroModules
import com.margelo.nitro.swe.iternio.reactnativeautoplay.template.AndroidAutoTemplate
import com.margelo.nitro.swe.iternio.reactnativeautoplay.utils.AlertNotification
import com.margelo.nitro.swe.iternio.reactnativeautoplay.utils.AppInfo
import com.margelo.nitro.swe.iternio.reactnativeautoplay.utils.Debouncer
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor

class VirtualRenderer(
    private val context: CarContext,
    private val moduleName: String,
    private val isCluster: Boolean = false
) {
    private var virtualDisplay: VirtualDisplay? = null
    private val pendingDisplays = mutableListOf<VirtualDisplay>()

    // Optional host view under the React surface (see NativeBackdrop), one per presentation;
    // parked ones are destroyed in the same sweep as pendingDisplays
    private var currentBackdrop: NativeBackdrop? = null
    private val pendingBackdrops = mutableListOf<NativeBackdrop>()

    private var reactSurfaceImpl: ReactSurfaceImpl? = null
    private var reactSurfaceView: ReactSurfaceView? = null
    private var reactSurfaceId: Int? = null

    private var height: Int = 0
    private var width: Int = 0
    private var dpi: Int = 0

    // the stable area of the current surface without a navigation alert's card, empty until the
    // host reported one, see updateLayoutArea
    private var layoutArea = Rect()

    // whether the visible area reaches past the stable area, see updateMinimized
    private var hidesReservedControls = false

    private var splashWillDisappear = false

    // set by stop(): the SurfaceCallback stays registered on this renderer's CarContext, and a
    // surface it still delivers must not bring a stopped renderer back to life
    private var isStopped = false

    // A React instance reload keeps the car session alive but destroys every surface rendered in
    // the old instance, so a renderer is only reusable while this is still the current context
    private val reactContext = NitroModules.applicationContext

    // The surface is started on the FabricUIManager directly, so ReactHost does not know about it
    // and does not stop it on reload. A surface still registered when the instance is destroyed
    // fails the "Scheduler was destroyed with outstanding Surfaces" assertion and aborts debug builds.
    private val reactHost = (context.applicationContext as? ReactApplication)?.reactHost
    private val onBeforeReactDestroy: () -> Unit = {
        Log.i(TAG, "$moduleName: React instance is being destroyed, stopping its renderer")
        stop()
    }

    /**
     * scale is the actual scale factor required to calculate proper insets and is passed in initialProperties to js side.
     * The density is derived from the surface container's dpi so it always matches the VirtualDisplay,
     * and is recomputed on every onSurfaceAvailable since the host may recreate the surface with new metrics.
     */
    private var virtualScreenDensity = context.resources.displayMetrics.density
    var scale = BuildConfig.SCALE_FACTOR * virtualScreenDensity
        private set

    private fun isSurfaceReady(surfaceContainer: SurfaceContainer): Boolean {
        return surfaceContainer.surface != null && surfaceContainer.dpi != 0 && surfaceContainer.height != 0 && surfaceContainer.width != 0
    }

    init {
        context.getCarService(AppManager::class.java).setSurfaceCallback(object : SurfaceCallback {
            val areaDebouncer = Debouncer(200)

            // 12dp seems to be the default margin on AA for the ETA widget and the maneuver so use it as fallback
            val defaultMargin get() = (12.0 * virtualScreenDensity).toInt()
            var minMargin = Int.MAX_VALUE
            var stableArea = Rect(0, 0, 0, 0)
            var visibleArea = Rect(0, 0, 0, 0)

            override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
                if (!isSurfaceReady(surfaceContainer)) {
                    return
                }

                applySurface(surfaceContainer)

                // The host only guarantees this runs before the area callbacks, not that the first
                // surface passes isSurfaceReady: areas that arrived while width/height were still 0
                // were stored without their negative edges rewritten, so redo that now. Only then: a
                // new submit cancels a pending one, and with it that area's minMargin update.
                val rewrittenVisibleArea = surfaceArea(visibleArea)
                val rewrittenStableArea = surfaceArea(stableArea)
                if (rewrittenVisibleArea != visibleArea || rewrittenStableArea != stableArea) {
                    visibleArea = rewrittenVisibleArea
                    stableArea = rewrittenStableArea
                    areaDebouncer.submit {
                        updateSafeAreaInsets()
                    }
                }
                updateLayoutArea(stableArea, visibleArea)
            }

            override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
                // the host re-emits visible/stable areas for the next surface, so drop state derived
                // from the old surface instead of combining it with the new dimensions
                minMargin = Int.MAX_VALUE
                stableArea = Rect(0, 0, 0, 0)
                visibleArea = Rect(0, 0, 0, 0)
                layoutArea = Rect()
                hidesReservedControls = false

                // Not releasing virtualDisplay here, and not relying on this firing at all (unreliable on
                // some Automotive devices) -- see applySurface/onDraw sweep for where the old display actually gets freed.
            }

            override fun onScroll(distanceX: Float, distanceY: Float) {
                getMapTemplateConfig()?.onDidPan?.let {
                    it(
                        Point((-distanceX / scale).toDouble(), (-distanceY / scale).toDouble()),
                        null
                    )
                }
            }

            override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) {
                val config = getMapTemplateConfig() ?: return
                val center = Point((focusX / scale).toDouble(), (focusY / scale).toDouble())

                if (scaleFactor == 2f) {
                    config.onDoubleClick?.let {
                        it(center)
                    }
                    return
                }

                getMapTemplateConfig()?.onDidUpdateZoomGestureWithCenter?.let {
                    it(
                        center, scaleFactor.toDouble()
                    )
                }
            }

            override fun onClick(x: Float, y: Float) {
                getMapTemplateConfig()?.onClick?.let {
                    it(Point((x / scale).toDouble(), (y / scale).toDouble()))
                }
            }

            override fun onVisibleAreaChanged(reportedArea: Rect) {
                val visibleArea = surfaceArea(reportedArea)
                this.visibleArea = visibleArea
                updateLayoutArea(stableArea, visibleArea)
                areaDebouncer.submit {
                    this.minMargin = minMargin.coerceAtMost(
                        minOf(
                            visibleArea.top, visibleArea.left, visibleArea.bottom, visibleArea.right
                        )
                    )
                    updateSafeAreaInsets()
                }
            }

            override fun onStableAreaChanged(reportedArea: Rect) {
                val stableArea = surfaceArea(reportedArea)
                this.stableArea = stableArea
                updateLayoutArea(stableArea, visibleArea)
                areaDebouncer.submit {
                    this.minMargin = minMargin.coerceAtMost(
                        minOf(
                            stableArea.top, stableArea.left, stableArea.bottom, stableArea.right
                        )
                    )
                    updateSafeAreaInsets()
                }
            }

            fun updateSafeAreaInsets() {
                if (maxOf(
                        stableArea.top, stableArea.left, stableArea.bottom, stableArea.right
                    ) == 0
                ) {
                    // wait for stable area to be initialized first
                    return
                }

                if (maxOf(
                        visibleArea.top, visibleArea.left, visibleArea.bottom, visibleArea.right
                    ) == 0
                ) {
                    // wait for visible area to be initialized first
                    return
                }

                if (minMargin == 0) {
                    // probably legacy AA layout
                    val additionalMarginLeft =
                        if (stableArea.left == visibleArea.left) defaultMargin else 0
                    val additionalMarginRight =
                        if (stableArea.right == visibleArea.right && visibleArea.right != width) 0 else defaultMargin
                    val additionalMarginTop =
                        if (visibleArea.top != stableArea.top || (visibleArea.top > 0 && visibleArea.right < width)) 0 else defaultMargin
                    val additionalMarginBottom =
                        if (stableArea.bottom == visibleArea.bottom) defaultMargin else 0

                    val top = floor((visibleArea.top + additionalMarginTop) / scale).toDouble()
                    val bottom =
                        floor((height - visibleArea.bottom + additionalMarginBottom) / scale).toDouble()
                    val left = floor((visibleArea.left + additionalMarginLeft) / scale).toDouble()
                    val right =
                        floor((width - visibleArea.right + additionalMarginRight) / scale).toDouble()
                    HybridAutoPlay.emitSafeAreaInsets(
                        moduleName = moduleName,
                        top = top,
                        bottom = bottom,
                        left = left,
                        right = right,
                        isLegacyLayout = true
                    )
                } else {
                    // material expression 3 seems to apply always some margin and never reports 0
                    val additionalMarginLeft =
                        if (stableArea.left == visibleArea.left) defaultMargin else 0
                    val additionalMarginRight =
                        if (stableArea.right == visibleArea.right) defaultMargin else 0

                    val top = floor(visibleArea.top.coerceAtLeast(defaultMargin) / scale).toDouble()
                    val bottom =
                        floor((height - visibleArea.bottom).coerceAtLeast(defaultMargin) / scale).toDouble()
                    val left =
                        floor((visibleArea.left + additionalMarginLeft).coerceAtLeast(defaultMargin) / scale).toDouble()
                    val right = floor(
                        (width - visibleArea.right + additionalMarginRight).coerceAtLeast(
                            defaultMargin
                        ) / scale
                    ).toDouble()
                    HybridAutoPlay.emitSafeAreaInsets(
                        moduleName = moduleName,
                        top = top,
                        bottom = bottom,
                        left = left,
                        right = right,
                        isLegacyLayout = false
                    )
                }
            }
        })

        // Renderers are keyed by module name only, so a renderer an earlier session left behind
        // under the same name would otherwise keep its virtual display and React surface running
        // with no reference left to stop it. Registered last, so a renderer whose init threw never
        // makes hasRenderer skip the retry.
        virtualRenderer.put(moduleName, this)?.let {
            Log.i(TAG, "$moduleName: stopping the renderer an earlier session left behind")
            // the replacement is registered and working by now, its creation must not fail on this
            runCatching { it.stop() }
                .onFailure { e -> Log.w(TAG, "$moduleName: stopping the replaced renderer failed", e) }
        }
        // a frame React Native posted before this renderer existed has no fallback armed yet
        CarChoreographerProvider.onCarRendererAdded()

        reactHost?.addBeforeDestroyListener(onBeforeReactDestroy)
    }

    @MainThread
    private fun applySurface(surfaceContainer: SurfaceContainer) {
        if (isStopped) {
            return
        }

        val surfaceWidth = surfaceContainer.width
        val surfaceHeight = surfaceContainer.height

        // The host signals surface size changes only via onSurfaceDestroyed -> onSurfaceAvailable
        // with new dimensions, so all size-derived state (layout params, scale, Fabric measure
        // specs) must be recomputed when the metrics differ from the current ones. The react
        // surface itself is kept alive so JS state survives the resize; the JS side is informed
        // via the windowInformation listener since the window initial prop stays stale.
        val isResize = reactSurfaceView != null && (width != surfaceWidth ||
            height != surfaceHeight || dpi != surfaceContainer.dpi)

        val manager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager

        virtualDisplay?.let {
            // released once its replacement (created below) has drawn
            pendingDisplays.add(it)
        }

        virtualDisplay = manager.createVirtualDisplay(
            moduleName,
            surfaceWidth,
            surfaceHeight,
            surfaceContainer.dpi,
            surfaceContainer.surface,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION,
        )

        val display = virtualDisplay?.display ?: return
        height = surfaceHeight
        width = surfaceWidth
        dpi = surfaceContainer.dpi
        virtualScreenDensity = surfaceContainer.dpi / 160f
        scale = BuildConfig.SCALE_FACTOR * virtualScreenDensity

        initRenderer(display)
        updateMinimized()

        if (isResize) {
            getWindowInformation(moduleName)?.let {
                HybridAndroidWindowInformation.emitWindowInformation(moduleName, it)
            }
        }
    }

    /**
     * The host draws a navigation alert's card over the left of the stable area and reports the
     * stable area without it, moving only its left edge. While an alert is active such a change
     * is kept out of [layoutArea], any other change is a new layout, e.g. a tile swap.
     */
    private fun updateLayoutArea(stableArea: Rect, visibleArea: Rect) {
        hidesReservedControls = !stableArea.isEmpty && visibleArea != stableArea &&
            visibleArea.contains(stableArea)
        val isAlertCard = AlertNotification.hasActiveAlert() && !layoutArea.isEmpty &&
            stableArea.top == layoutArea.top && stableArea.right == layoutArea.right &&
            stableArea.bottom == layoutArea.bottom && stableArea.left != layoutArea.left
        if (!isAlertCard) {
            layoutArea = Rect(stableArea)
        }
        updateMinimized()
    }

    /**
     * Android Auto renders a template app as minimized, and drops its navigation alerts, in narrow
     * layouts such as the small split-screen tile. The host does not report that state, so it is
     * estimated from the width of the stable area, see [MINIMIZED_MAX_STABLE_WIDTH_DP].
     *
     * A visible area larger than the stable area means the host keeps room for controls it hides
     * right now, e.g. the map controls behind an alert's card or an auto-hidden header. The
     * minimized tile has no such controls, so that layout is not minimized whatever its width.
     * This covers an alert card that is already drawn in the first stable area of a surface, e.g.
     * after a tile swap, where [updateLayoutArea] has no earlier area to compare with.
     */
    private fun updateMinimized() {
        // a new surface reports its areas right after, until then the layout is unknown and
        // e.g. a tile swap would pass through a not minimized state
        if (isCluster || moduleName != AndroidAutoSession.ROOT_SESSION || layoutArea.isEmpty) {
            return
        }
        val usableWidth = layoutArea.width()
        val isMinimized = !hidesReservedControls &&
            usableWidth / virtualScreenDensity < MINIMIZED_MAX_STABLE_WIDTH_DP
        AlertNotification.onMinimizedChanged(isMinimized)
    }

    /**
     * Some hosts report an area whose right/bottom are negative, e.g. Rect(12, 12, -12, -12) on an
     * Android Automotive cluster: read as offsets from the far edge, that is a 12 px margin on
     * every side. Taken literally it made the insets larger than the surface itself. An area that
     * is still empty after that is treated as the whole surface. An area without negative edges
     * is returned as reported, so an empty Rect(0, 0, 0, 0) still waits in updateSafeAreaInsets.
     */
    private fun surfaceArea(reported: Rect): Rect {
        if (width <= 0 || height <= 0 || (reported.right >= 0 && reported.bottom >= 0)) {
            return reported
        }
        val area = Rect(
            reported.left,
            reported.top,
            if (reported.right <= 0) width + reported.right else reported.right,
            if (reported.bottom <= 0) height + reported.bottom else reported.bottom
        )
        return if (area.isEmpty || area.left < 0 || area.top < 0) Rect(0, 0, width, height) else area
    }

    /**
     * the MapTemplate rendering on this surface, its id is the module name. Not the top screen's
     * template: while a template with mapConfig is shown, its MapWithContentTemplate is on top and
     * the gestures on the map behind it still belong to this MapTemplate.
     */
    private fun getMapTemplateConfig(): MapTemplateConfig? {
        return AndroidAutoTemplate.getTypedConfig<MapTemplateConfig>(moduleName)
    }

    private fun initRenderer(display: Display) {
        // the instance this renderer belongs to: after a reload it is no longer active, so nothing
        // renders here until hasRenderer has a renderer of the current instance replace this one
        val reactContext = this.reactContext ?: return

        val fabricUiManager = UIManagerHelper.getUIManager(
            reactContext, UIManagerType.FABRIC
        ) as? FabricUIManager? ?: return

        val initialProperties = Bundle().apply {
            putString("id", moduleName)
            putString("colorScheme", if (context.isDarkMode) "dark" else "light")
            putBundle("window", Bundle().apply {
                putInt("height", (height / scale).toInt())
                putInt("width", (width / scale).toInt())
                putFloat("scale", scale)
            })
        }

        // since react-native renders everything with the density/scaleFactor from the main display
        // we have to adjust scaling on AA to take this into account
        DisplayMetricsHolder.initDisplayMetricsIfNotInitialized(reactContext)
        val mainScreenDensity = DisplayMetricsHolder.getScreenDisplayMetrics().density
        val reactNativeScale = virtualScreenDensity / mainScreenDensity * BuildConfig.SCALE_FACTOR

        FabricMapPresentation(
            reactContext,
            display,
            fabricUiManager,
            height,
            width,
            initialProperties,
            reactNativeScale
        ).show()
    }

    inner class FabricMapPresentation(
        private val context: ReactContext,
        display: Display,
        private val fabricUiManager: FabricUIManager,
        private val height: Int,
        private val width: Int,
        private val initialProperties: Bundle,
        private val reactNativeScale: Float
    ) : Presentation(context, display) {
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)

            // Wrap applicationContext with the app theme so AppCompat widgets (e.g. ReactTextView)
            // can resolve their required text-appearance attrs on OEM themes that don't define them
            // (notably Polestar/Volvo Android Automotive: Theme.DeviceDefault.Light.DarkActionBar).
            val appTheme = context.applicationContext.applicationInfo.theme
            val themedContext = ContextThemeWrapper(context.applicationContext, appTheme)

            val surfaceImpl = reactSurfaceImpl ?: ReactSurfaceImpl(
                themedContext, moduleName, initialProperties
            ).also {
                reactSurfaceImpl = it
            }

            var splashScreenView: View? = null

            reactSurfaceView?.let {
                (it.parent as ViewGroup).removeView(it)

                // the surface may have been recreated with new dimensions, so reapply all
                // size-derived values and push the new layout specs into the running Fabric surface
                it.layoutParams = FrameLayout.LayoutParams(
                    (width / reactNativeScale).toInt(), (height / reactNativeScale).toInt()
                )
                it.scaleX = reactNativeScale
                it.scaleY = reactNativeScale

                reactSurfaceId?.let { surfaceId ->
                    fabricUiManager.updateRootLayoutSpecs(
                        surfaceId,
                        View.MeasureSpec.makeMeasureSpec(
                            (width / reactNativeScale).toInt(), View.MeasureSpec.EXACTLY
                        ),
                        View.MeasureSpec.makeMeasureSpec(
                            (height / reactNativeScale).toInt(), View.MeasureSpec.EXACTLY
                        ),
                        0,
                        0
                    )
                }
            } ?: run {
                // skip the splash when the surface is rebuilt after a resize, content is already loaded
                splashScreenView =
                    if (isCluster && !splashWillDisappear) {
                        getClusterSplashScreen(themedContext, height, width)
                    } else {
                        null
                    }

                val surfaceView = ReactSurfaceView(themedContext, surfaceImpl).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        (width / reactNativeScale).toInt(), (height / reactNativeScale).toInt()
                    )
                    scaleX = reactNativeScale
                    scaleY = reactNativeScale
                    pivotX = 0f
                    pivotY = 0f
                    setBackgroundColor(Color.DKGRAY)

                    splashScreenView?.let {
                        removeClusterSplashScreen({ viewTreeObserver }, it)
                    }
                }

                reactSurfaceId = fabricUiManager.startSurface(
                    surfaceView,
                    moduleName,
                    Arguments.fromBundle(initialProperties),
                    View.MeasureSpec.makeMeasureSpec(
                        (width / reactNativeScale).toInt(), View.MeasureSpec.EXACTLY
                    ),
                    View.MeasureSpec.makeMeasureSpec(
                        (height / reactNativeScale).toInt(), View.MeasureSpec.EXACTLY
                    )
                )

                // remove ui-managers lifecycle listener to not stop rendering when app is not in foreground/phone screen is off
                context.removeLifecycleEventListener(fabricUiManager)
                // trigger ui-managers onHostResume to make sure the surface is rendered properly even when AA only is starting without the phone app
                fabricUiManager.onHostResume()

                reactSurfaceView = surfaceView
            }

            // Ask the host for a native backdrop for this display; the host is told whether it
            // is the root or a cluster and may answer null for either. `this@VirtualRenderer.context`
            // is the CarContext — the presentation's own `context` parameter is the ReactContext
            // and shadows it. A throwing factory is logged and ignored so the React surface still
            // renders.
            val display = if (isCluster) NativeBackdropDisplay.CLUSTER else NativeBackdropDisplay.ROOT
            val backdrop: NativeBackdrop? = NativeBackdropRegistry.factory?.let { factory ->
                runCatching { factory(this@VirtualRenderer.context, display) }
                    .onFailure { Log.w(TAG, "native backdrop factory failed ($display); rendering without it", it) }
                    .getOrNull()
            }
            currentBackdrop?.let { pendingBackdrops.add(it) }
            currentBackdrop = backdrop

            val rootContainer = FrameLayout(themedContext).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
                )
                clipChildren = false

                backdrop?.let {
                    // A view the host hands out more than once must not crash Presentation.onCreate
                    (it.view.parent as? ViewGroup)?.removeView(it.view)
                    addView(it.view, FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
                    ))
                }
                addView(reactSurfaceView)
            }
            // The surface view is painted opaque DKGRAY at construction and survives resizes by
            // re-parenting, so (re)apply per presentation: see-through only while a backdrop is
            // actually attached.
            reactSurfaceView?.setBackgroundColor(if (backdrop != null) Color.TRANSPARENT else Color.DKGRAY)

            splashScreenView?.let {
                rootContainer.addView(it)
            }

            rootContainer.viewTreeObserver.addOnDrawListener(object :
                ViewTreeObserver.OnDrawListener {
                override fun onDraw() {
                    rootContainer.post {
                        rootContainer.viewTreeObserver.removeOnDrawListener(this)
                        // Releasing here, only once a new display has drawn, avoids the window-absent gap that
                        // stops Choreographer. Releasing old displays any earlier reintroduces that suspension. It
                        // freezes the map (Mapbox ValueAnimator) and RN (setInterval/setTimeout) until the phone
                        // screen is woken.
                        pendingDisplays.forEach {
                            it.release()
                        }
                        pendingDisplays.clear()
                        // Backdrops share the lifetime of the displays they drew on
                        pendingBackdrops.forEach { destroyBackdropQuietly(it, "parked") }
                        pendingBackdrops.clear()
                    }
                }
            })

            setContentView(rootContainer)
        }
    }

    private fun getClusterSplashScreen(
        context: Context, containerHeight: Int, containerWidth: Int
    ): View {
        val root = FrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val layout =
            LayoutInflater.from(context).inflate(R.layout.cluster_splashscreen, root, false)
        val text = layout.findViewById<TextView>(R.id.splash_text)

        AppInfo.getApplicationIcon(context)?.let {
            val maxIconSize = minOf(64, (0.25 * maxOf(containerHeight, containerWidth)).toInt())

            it.setBounds(0, 0, maxIconSize, maxIconSize)
            text.setCompoundDrawables(null, it, null, null)
        }

        text.text = AppInfo.getApplicationLabel(context)

        return layout
    }

    private fun removeClusterSplashScreen(
        getViewTreeObserver: () -> ViewTreeObserver, splashScreenView: View
    ) {
        getViewTreeObserver().addOnGlobalLayoutListener(object :
            ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                if (splashWillDisappear) {
                    return
                }
                splashWillDisappear = true

                splashScreenView.animate().alpha(0f)
                    .setStartDelay(BuildConfig.CLUSTER_SPLASH_DELAY_MS)
                    .setDuration(BuildConfig.CLUSTER_SPLASH_DURATION_MS).withEndAction {
                        (splashScreenView.parent as? ViewGroup)?.removeView(splashScreenView)
                        getViewTreeObserver().removeOnGlobalLayoutListener(this)
                    }
            }
        })
    }

    @MainThread
    private fun stopReactSurface() {
        // the instance that started the surface; null from getUIManager once it was reloaded
        val uiManager = reactContext?.let {
            UIManagerHelper.getUIManager(
                it, UIManagerType.FABRIC
            ) as? FabricUIManager?
        }

        try {
            reactSurfaceId?.let {
                uiManager?.stopSurface(it)
            }
        } catch (_: AssertionError) {
            // Fabric already invalidated
        } finally {
            reactSurfaceId = null
            reactSurfaceView = null
            reactSurfaceImpl = null
        }
    }

    /** Host code, same trust boundary as the factory: log and continue on failure. */
    private fun destroyBackdropQuietly(backdrop: NativeBackdrop, which: String) {
        runCatching { backdrop.destroy() }
            .onFailure { Log.w(TAG, "native backdrop ($which) destroy failed; continuing teardown", it) }
    }

    @MainThread
    private fun stop() {
        isStopped = true
        reactHost?.removeBeforeDestroyListener(onBeforeReactDestroy)

        // Current and parked — a stop during a resize must not leak the backdrop whose
        // replacement never drew. Host destroy() is guarded like the factory call: a
        // throwing host must not skip the virtual-display release and surface teardown below.
        currentBackdrop?.let { destroyBackdropQuietly(it, "current") }
        currentBackdrop = null
        pendingBackdrops.forEach { destroyBackdropQuietly(it, "parked") }
        pendingBackdrops.clear()

        virtualDisplay?.release()
        virtualDisplay = null

        pendingDisplays.forEach {
            // make sure to release any pending displays in case
            // the new one did not draw yet but stop is called
            it.release()
        }
        pendingDisplays.clear()

        try {
            stopReactSurface()
        } finally {
            // only if still registered: a replacing renderer may own the name by now
            virtualRenderer.remove(moduleName, this)
        }
    }

    companion object {
        const val TAG = "VirtualRenderer"

        // stable area widths seen in testing, minimized ones marked: 720p full screen 1090dp, large
        // tile 670dp, small tile 386dp (minimized); 480p full screen 700dp, split-screen tile
        // 442dp (minimized); portrait 1250x1562 626dp full screen and in the upper split; 1080p
        // checked as well
        private const val MINIMIZED_MAX_STABLE_WIDTH_DP = 600

        private val virtualRenderer = ConcurrentHashMap<String, VirtualRenderer>()

        // read by CarChoreographerProvider, which only needs its frame fallback while a car screen exists
        val hasActiveRenderer: Boolean
            get() = virtualRenderer.isNotEmpty()

        /**
         * Whether [moduleId] already has a renderer for [carContext] in the current React instance.
         * A renderer of another (ended) session or of a reloaded React instance does not count, the
         * caller has to create a new one, which replaces it.
         *
         * Not `virtualRenderer.contains(moduleId)`: on a ConcurrentHashMap that resolves to the Java
         * member `contains(Object)`, which is `containsValue`, so it was always false.
         */
        fun hasRenderer(moduleId: String, carContext: CarContext): Boolean {
            val renderer = virtualRenderer[moduleId] ?: return false
            return renderer.context === carContext && renderer.reactContext === NitroModules.applicationContext
        }

        fun getWindowInformation(moduleId: String): WindowInformation? {
            val renderer = virtualRenderer[moduleId] ?: return null
            if (renderer.width == 0 || renderer.height == 0) {
                return null
            }

            return WindowInformation(
                width = (renderer.width / renderer.scale).toInt().toDouble(),
                height = (renderer.height / renderer.scale).toInt().toDouble(),
                scale = renderer.scale.toDouble()
            )
        }

        /**
         * Stops the renderer of [moduleId] if it belongs to [carContext]. A session that ends after
         * its successor already registered under the same name must not stop the successor's.
         */
        @MainThread
        fun removeRenderer(moduleId: String, carContext: CarContext) {
            val renderer = virtualRenderer[moduleId] ?: return
            if (renderer.context !== carContext) {
                Log.i(TAG, "$moduleId: renderer belongs to a newer session, not stopping it")
                return
            }
            renderer.stop()
        }

        // Forwarded by AndroidAutoSession.onCarConfigurationChanged
        fun onColorSchemeChanged(moduleId: String, dark: Boolean) {
            virtualRenderer[moduleId]?.currentBackdrop?.onColorSchemeChanged(dark)
        }
    }
}
