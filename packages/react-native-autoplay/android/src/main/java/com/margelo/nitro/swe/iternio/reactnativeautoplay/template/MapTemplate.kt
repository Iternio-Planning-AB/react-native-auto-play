package com.margelo.nitro.swe.iternio.reactnativeautoplay.template

import android.app.Service
import android.graphics.Color
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Alert
import androidx.car.app.model.AlertCallback
import androidx.car.app.model.CarColor
import androidx.car.app.model.Template
import androidx.car.app.navigation.NavigationManager
import androidx.car.app.navigation.NavigationManagerCallback
import androidx.car.app.navigation.model.Destination
import androidx.car.app.navigation.model.MessageInfo
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.navigation.model.RoutingInfo
import androidx.car.app.navigation.model.TravelEstimate
import androidx.car.app.navigation.model.Trip
import androidx.lifecycle.Lifecycle
import com.facebook.react.bridge.UiThreadUtil
import com.margelo.nitro.swe.iternio.reactnativeautoplay.AlertActionStyle
import com.margelo.nitro.swe.iternio.reactnativeautoplay.AlertDismissalReason
import com.margelo.nitro.swe.iternio.reactnativeautoplay.AndroidAutoScreen
import com.margelo.nitro.swe.iternio.reactnativeautoplay.AndroidAutoService
import com.margelo.nitro.swe.iternio.reactnativeautoplay.AndroidAutoSession
import com.margelo.nitro.swe.iternio.reactnativeautoplay.HideControls
import com.margelo.nitro.swe.iternio.reactnativeautoplay.MapTemplateConfig
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroAction
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroManeuver
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroMapButton
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroNavigationAlert
import com.margelo.nitro.swe.iternio.reactnativeautoplay.TripConfig
import com.margelo.nitro.swe.iternio.reactnativeautoplay.TripPoint
import com.margelo.nitro.swe.iternio.reactnativeautoplay.VisibleTravelEstimate
import com.margelo.nitro.swe.iternio.reactnativeautoplay.utils.TemplateUpdateQueue
import java.security.InvalidParameterException

class MapTemplate(
    context: CarContext, config: MapTemplateConfig, initNavigationManager: Boolean = false
) : AndroidAutoTemplate<MapTemplateConfig>(context, config) {

    override val isRenderTemplate = true
    override val templateId: String
        get() = config.id
    override val autoDismissMs = config.autoDismissMs

    private var alertPriority = 0
    private var alertIds: HashSet<Int> = HashSet()
    private var visibleAlertId: Int? = null
    private var reportVisibleAlertDismissedByApp: (() -> Unit)? = null

    // alerts are shown and dismissed from the JS thread, the host calls them back on the main thread
    private val alertLock = Any()

    init {
        if (initNavigationManager) {
            // Captured now: by the time a stop arrives the session may be gone from the store, or
            // replaced by a newer one on reconnect.
            val sessionLifecycle = AndroidAutoSession.getLifecycle(config.id)
            val navigationManagerCallback = object : NavigationManagerCallback {
                override fun onAutoDriveEnabled() {
                    config.onAutoDriveEnabled?.let {
                        it()
                    }
                }

                override fun onStopNavigation() {
                    TemplateUpdateQueue.post { navigationEnded() }

                    // NavigationManager also stops navigation when its session is destroyed.
                    // That is a disconnect, not the user ending navigation, so JS is not told.
                    if (sessionLifecycle?.currentState == Lifecycle.State.DESTROYED) {
                        return
                    }

                    config.onStopNavigation()
                }
            }

            UiThreadUtil.runOnUiThread {
                navigationManager = context.getCarService(NavigationManager::class.java)
                navigationManager.setNavigationManagerCallback(navigationManagerCallback)
            }
        }
    }

    override fun parse(): Template {
        return NavigationTemplate.Builder().apply {
            setBackgroundColor(cardBackgroundColor)
            config.mapButtons?.let { buttons ->
                setMapActionStrip(Parser.parseMapActions(context, buttons, config.hideControls))
            }
            config.headerActions?.let { headerActions ->
                setActionStrip(
                    Parser.parseMapHeaderActions(context, headerActions, config.hideControls)
                )
            } ?: run {
                setActionStrip(
                    ActionStrip.Builder()
                        .addAction(Parser.parseMapAppIconAction(context, config.hideControls))
                        .build()
                )
            }
            val travelEstimates =
                if (config.visibleTravelEstimate == VisibleTravelEstimate.FIRST) destinationTravelEstimates.firstOrNull() else destinationTravelEstimates.lastOrNull()
            travelEstimates?.let {
                setDestinationTravelEstimate(
                    Parser.parseTravelEstimates(it.travelEstimates)
                )
            }
            if (isNavigating) {
                navigationInfo?.let {
                    setNavigationInfo(it)
                }
            }
            config.onDidChangePanningInterface?.let {
                setPanModeListener { isInPanMode ->
                    it(isInPanMode)
                }
            }
        }.build()
    }

    override fun setTemplateHeaderActions(headerActions: Array<NitroAction>?) {
        updateConfig { it.copy(headerActions = headerActions) }
        AndroidAutoScreen.refreshMapContentScreens(headerActions = true)
    }

    override fun onWillAppear() {
        config.onWillAppear?.let { it(null) }
    }

    override fun onWillDisappear() {
        config.onWillDisappear?.let { it(null) }
    }

    override fun onDidAppear() {
        config.onDidAppear?.let { it(null) }
    }

    override fun onDidDisappear() {
        config.onDidDisappear?.let { it(null) }
    }

    override fun onPopped() {
        config.onPopped?.let { it() }
        templates.remove(templateId)
    }

    fun setMapActions(buttons: Array<NitroMapButton>?) {
        updateConfig { it.copy(mapButtons = buttons) }
        AndroidAutoScreen.refreshMapContentScreens(mapButtons = true)
    }

    fun setHideControls(hideControls: HideControls) {
        updateConfig { it.copy(hideControls = hideControls) }
        AndroidAutoScreen.refreshMapContentScreens(hideControls = true)
    }

    /**
     * @return false if the visible alert's priority kept this one from showing
     */
    fun showAlert(alertConfig: NitroNavigationAlert): Boolean {
        val title = Parser.parseText(alertConfig.title)
        val durationMillis = alertConfig.durationMs.toLong()

        var isDismissalReported = false
        val reportDismissal = { reason: AlertDismissalReason ->
            if (!isDismissalReported) {
                isDismissalReported = true
                alertConfig.onDidDismiss?.let { it(reason) }
            }
        }

        // highlight as CarPlay does: a cancel primary is plain and the other action stands out; a
        // lone cancel, or two of them, keep the flag on the primary
        val isPrimaryCancel = alertConfig.primaryAction.style == AlertActionStyle.CANCEL &&
            alertConfig.secondaryAction?.let { it.style != AlertActionStyle.CANCEL } == true

        val alert = Alert.Builder(alertConfig.id.toInt(), title, durationMillis).apply {
            var isAutoDismissal = false
            // Android Auto presses the default action right after it reports the timeout, CarPlay
            // presses nothing
            var isTimedOut = false
            // Android Auto delivers an action press as two calls, the action's click and a bare
            // onDismiss, in either order: the dismissal is reported after the press either way
            var isPressed = false
            var isPressDismissalPending = false

            val onActionPressed = { onPress: () -> Unit ->
                synchronized(alertLock) {
                    if (!isTimedOut) {
                        isPressed = true
                        onPress()
                        if (isPressDismissalPending) {
                            isPressDismissalPending = false
                            reportDismissal(AlertDismissalReason.USER)
                        }
                    }
                }
            }

            alertConfig.subtitle?.let { subtitle -> setSubtitle(Parser.parseText(subtitle)) }
            alertConfig.image?.let { image -> setIcon(Parser.parseImage(context, image)) }
            addAction(Action.Builder().apply {
                setTitle(alertConfig.primaryAction.title)
                if (!isPrimaryCancel) {
                    setFlags(Action.FLAG_PRIMARY)
                }
                setFlags(Action.FLAG_DEFAULT)
                setOnClickListener { onActionPressed(alertConfig.primaryAction.onPress) }
                alertConfig.primaryAction.style?.let { style ->
                    if (style == AlertActionStyle.DESTRUCTIVE) {
                        setBackgroundColor(CarColor.RED)
                    }
                }
            }.build())
            alertConfig.secondaryAction?.let { action ->
                addAction(Action.Builder().apply {
                    setTitle(action.title)
                    if (isPrimaryCancel) {
                        setFlags(Action.FLAG_PRIMARY)
                    }
                    setOnClickListener { onActionPressed(action.onPress) }
                    action.style?.let { style ->
                        if (style == AlertActionStyle.DESTRUCTIVE) {
                            setBackgroundColor(CarColor.RED)
                        }
                    }
                }.build())
            }
            setCallback(object : AlertCallback {
                override fun onCancel(reason: Int) = synchronized(alertLock) {
                    isAutoDismissal = true
                    when (reason) {
                        AlertCallback.REASON_TIMEOUT -> {
                            isTimedOut = true
                            reportDismissal(AlertDismissalReason.TIMEOUT)
                        }

                        AlertCallback.REASON_USER_ACTION -> reportDismissal(AlertDismissalReason.USER)

                        AlertCallback.REASON_NOT_SUPPORTED -> {
                            // The Android Automotive host drops an alert right away while the app
                            // is not on screen, and sends no onDismiss after it
                            alertIds.remove(alertConfig.id.toInt())
                            if (alertIds.isEmpty()) {
                                alertPriority = 0
                            }
                            reportDismissal(AlertDismissalReason.SYSTEM)
                        }
                    }
                }

                override fun onDismiss() = synchronized(alertLock) {
                    alertIds.remove(alertConfig.id.toInt())
                    if (alertIds.isEmpty()) {
                        alertPriority = 0
                    }

                    if (!isAutoDismissal) {
                        // an action press; a dismissal by the app has been reported already. Its
                        // click may not have run yet, which then reports the dismissal after it
                        if (isPressed) {
                            reportDismissal(AlertDismissalReason.USER)
                        } else {
                            isPressDismissalPending = true
                            // only a fallback, should the click never arrive: it came within 2 ms
                            UiThreadUtil.runOnUiThread({
                                synchronized(alertLock) {
                                    if (isPressDismissalPending) {
                                        isPressDismissalPending = false
                                        reportDismissal(AlertDismissalReason.USER)
                                    }
                                }
                            }, PRESS_DISMISSAL_FALLBACK_MS)
                        }
                    }
                }
            })
        }.build()

        return synchronized(alertLock) {
            if (alertPriority > alertConfig.priority) {
                // ignore alerts with lower priority than current alert
                return false
            }

            if (!alertIds.contains(alert.id)) {
                // the host reports the dismissal of the alert this one replaces only after this one
                // shows, so report it first, in the order CarPlay does
                reportVisibleAlertDismissedByApp?.let { it() }
                alertConfig.onWillShow?.let { it() }
                alertIds.add(alert.id)
            }
            alertPriority = alertConfig.priority.toInt()
            visibleAlertId = alert.id
            reportVisibleAlertDismissedByApp = { reportDismissal(AlertDismissalReason.SYSTEM) }

            context.getCarService(AppManager::class.java).showAlert(alert)
            true
        }
    }

    fun dismissAlert(alertId: Int) = synchronized(alertLock) {
        if (alertId == visibleAlertId) {
            // the host reports this as it does an action press, so report it here
            reportVisibleAlertDismissedByApp?.let { it() }
        }
        context.getCarService(AppManager::class.java).dismissAlert(alertId)
    }

    fun updateVisibleTravelEstimate(
        visibleTravelEstimate: VisibleTravelEstimate
    ) {
        updateConfig { it.copy(visibleTravelEstimate = visibleTravelEstimate) }
    }

    companion object {
        // the fallback for an action press whose click never follows its onDismiss
        private const val PRESS_DISMISSAL_FALLBACK_MS = 1000L

        private lateinit var navigationManager: NavigationManager
        var isNavigating = false
        var navigationInfo: NavigationTemplate.NavigationInfo? = null
        var cardBackgroundColor: CarColor = CarColor.createCustom(Color.BLACK, Color.BLACK)

        private var destinationTravelEstimates: Array<TripPoint> = arrayOf()

        fun getTripDestinations(): Map<Destination, TravelEstimate> {
            return mutableMapOf<Destination, TravelEstimate>().apply {
                destinationTravelEstimates.forEach { step ->
                    val destination = Destination.Builder().apply {
                        setName(step.name)
                    }.build()

                    val travelEstimates = Parser.parseTravelEstimates(step.travelEstimates)

                    put(destination, travelEstimates)
                }
            }
        }

        fun updateTripDestinations() {
            val tripDestinations = getTripDestinations()
            UiThreadUtil.runOnUiThread {
                val trip = Trip.Builder().apply {
                    tripDestinations.forEach {
                        addDestination(it.key, it.value)
                    }
                }.build()
                try {
                    navigationManager.updateTrip(trip)
                } catch (e: IllegalStateException) {
                    // Sometimes we get a "java.lang.IllegalStateException: Navigation is not started" here, although the navigation
                    // is started already (we check for isNavigating at the top). So i guess this is a race condition, that we start navigation
                    // and the AA app is not ready yet. Unfortunately we can not ask the AA app for it's state, so we just catch the error.
                }
            }
        }

        fun startNavigation(trip: TripConfig) {
            isNavigating = true
            val steps = trip.routeChoice.steps

            destinationTravelEstimates = steps

            AndroidAutoScreen.invalidateSurfaceScreens()

            UiThreadUtil.runOnUiThread {
                navigationManager.navigationStarted()

                updateTripDestinations()
            }

            AndroidAutoService.instance?.startForeground()
        }

        fun updateTravelEstimates(steps: Array<TripPoint>) {
            destinationTravelEstimates = steps

            AndroidAutoScreen.invalidateSurfaceScreens()
        }

        fun stopNavigation() {
            if (!this::navigationManager.isInitialized) {
                return
            }

            UiThreadUtil.runOnUiThread {
                navigationManager.navigationEnded()
            }
            navigationEnded()
        }

        fun navigationEnded() {
            isNavigating = false
            destinationTravelEstimates = arrayOf()
            navigationInfo = null

            AndroidAutoScreen.invalidateSurfaceScreens()

            AndroidAutoService.instance?.stopForeground(Service.STOP_FOREGROUND_REMOVE)
        }

        fun updateManeuvers(maneuvers: NitroManeuver) {
            if (!isNavigating) {
                return
            }

            val context = AndroidAutoSession.getRootContext()
                ?: throw InvalidParameterException("updateManeuvers, could not get root car context")

            if (!this::navigationManager.isInitialized) {
                throw InvalidParameterException("updateManeuvers, navigationManager not initialized, did you call startNavigation?")
            }

            val routingInfo = maneuvers.asFirstOrNull()
            val messageInfo = maneuvers.asSecondOrNull()
            val loadingInfo = maneuvers.asThirdOrNull()

            if (routingInfo.isNullOrEmpty() && messageInfo == null && loadingInfo == null) {
                navigationInfo = null
                AndroidAutoScreen.invalidateSurfaceScreens()
                return
            }

            if (loadingInfo != null) {
                cardBackgroundColor = Parser.parseColor(loadingInfo.cardBackgroundColor)
                navigationInfo = RoutingInfo.Builder().setLoading(true).build()
                AndroidAutoScreen.invalidateSurfaceScreens()
                return
            }

            if (messageInfo != null) {
                val backgroundColor =
                    if (context.isDarkMode) messageInfo.cardBackgroundColor.darkColor else messageInfo.cardBackgroundColor.lightColor
                cardBackgroundColor = Parser.parseColor(backgroundColor)

                navigationInfo = MessageInfo.Builder(messageInfo.title).apply {
                    messageInfo.text?.let {
                        setText(it)
                    }
                    messageInfo.image?.let {
                        setImage(Parser.parseImage(context, it))
                    }
                }.build()

                AndroidAutoScreen.invalidateSurfaceScreens()
                return
            }

            val current = routingInfo?.getOrNull(0)
            val next = routingInfo?.getOrNull(1)

            if (current == null) {
                return
            }

            val backgroundColor =
                if (context.isDarkMode) current.cardBackgroundColor.darkColor else current.cardBackgroundColor.lightColor
            cardBackgroundColor = Parser.parseColor(backgroundColor)

            val currentStep = Parser.parseStep(context, current)
            val currentDistance = Parser.parseDistance(current.travelEstimates.distanceRemaining)

            val nextStep = next?.let { Parser.parseStep(context, it) }

            AndroidAutoService.instance?.let {
                val notificationIcon = Parser.parseImageToBitmap(
                    context,
                    current.symbolImage.asFirstOrNull(),
                    current.symbolImage.asSecondOrNull(),
                    current.symbolImage.asThirdOrNull()
                )

                val notificationText = currentStep.cue?.toString()

                val notificationTitle = "${currentDistance.displayDistance.toInt()} ${
                    Parser.parseDistanceUnit(currentDistance.displayUnit)
                }"

                it.notify(
                    notificationTitle, notificationText, notificationIcon
                )
            }

            navigationInfo = RoutingInfo.Builder().apply {
                setCurrentStep(
                    currentStep, currentDistance
                )
                nextStep?.let { setNextStep(it) }
                current.junctionImage?.let { setJunctionImage(Parser.parseImage(context, it)) }
            }.build()

            AndroidAutoScreen.invalidateSurfaceScreens()

            UiThreadUtil.runOnUiThread {
                val trip = Trip.Builder().apply {
                    addStep(
                        currentStep, Parser.parseTravelEstimates(current.travelEstimates)
                    )
                    nextStep?.let {
                        addStep(it, Parser.parseTravelEstimates(next.travelEstimates))
                    }
                    getTripDestinations().forEach {
                        addDestination(it.key, it.value)
                    }
                }.build()
                try {
                    navigationManager.updateTrip(trip)
                } catch (exception: IllegalStateException) {
                    // Sometimes we get a "java.lang.IllegalStateException: Navigation is not started" here, although the navigation
                    // is started already (we check for isNavigating at the top). So i guess this is a race condition, that we start navigation
                    // and the AA app is not ready yet. Unfortunately we can not ask the AA app for it's state, so we just catch the error.
                }
            }
        }
    }
}
