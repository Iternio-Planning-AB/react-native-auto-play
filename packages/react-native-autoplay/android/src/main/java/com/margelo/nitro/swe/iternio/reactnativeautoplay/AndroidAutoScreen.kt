package com.margelo.nitro.swe.iternio.reactnativeautoplay

import android.util.Log
import androidx.activity.OnBackPressedCallback
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.ScreenManager
import androidx.car.app.model.Template
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.facebook.react.bridge.UiThreadUtil
import com.margelo.nitro.swe.iternio.reactnativeautoplay.template.AndroidAutoTemplate
import com.margelo.nitro.swe.iternio.reactnativeautoplay.template.GridTemplate
import com.margelo.nitro.swe.iternio.reactnativeautoplay.template.InformationTemplate
import com.margelo.nitro.swe.iternio.reactnativeautoplay.template.ListTemplate
import com.margelo.nitro.swe.iternio.reactnativeautoplay.template.MapTemplate
import com.margelo.nitro.swe.iternio.reactnativeautoplay.template.MessageTemplate
import com.margelo.nitro.swe.iternio.reactnativeautoplay.template.Parser
import com.margelo.nitro.swe.iternio.reactnativeautoplay.template.SearchTemplate
import com.margelo.nitro.swe.iternio.reactnativeautoplay.template.SectionedItemTemplate
import com.margelo.nitro.swe.iternio.reactnativeautoplay.template.SignInTemplate
import java.util.concurrent.ConcurrentHashMap

class AndroidAutoScreen(
    carContext: CarContext, private val moduleName: String, @Volatile private var template: Template
) : Screen(carContext) {

    init {
        marker = moduleName
        screens[moduleName] = this

        lifecycle.addObserver(object : LifecycleEventObserver {
            override fun onStateChanged(
                source: LifecycleOwner, event: Lifecycle.Event
            ) {
                // Templates are keyed by id only: once a newer screen for the same id registered (a
                // new session, or the same root template set again), a late pause/stop of this one
                // must not report the template the newer screen shows as disappearing
                if (screens[moduleName] !== this@AndroidAutoScreen) {
                    Log.i(TAG, "$moduleName: a newer screen took over, ignoring $event")
                    return
                }

                when (event) {
                    Lifecycle.Event.ON_CREATE -> {
                        AndroidAutoTemplate.getTemplate(moduleName)?.onWillAppear()
                    }

                    Lifecycle.Event.ON_RESUME -> {
                        AndroidAutoTemplate.getTemplate(moduleName)?.onDidAppear()
                    }

                    Lifecycle.Event.ON_PAUSE -> {
                        AndroidAutoTemplate.getTemplate(moduleName)?.onWillDisappear()
                    }

                    Lifecycle.Event.ON_STOP -> {
                        AndroidAutoTemplate.getTemplate(moduleName)?.onDidDisappear()
                    }

                    Lifecycle.Event.ON_DESTROY -> {
                        screens.remove(moduleName)
                        HybridAutoPlay.removeListeners(moduleName)
                        AndroidAutoTemplate.getTemplate(moduleName)?.onPopped()
                    }

                    else -> {}
                }
            }
        })

        carContext.onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val config = AndroidAutoTemplate.getConfig(moduleName)
                val backButton = when (config) {
                    is MapTemplateConfig -> config.headerActions?.find { it.type == NitroActionType.BACK }
                    is ListTemplateConfig -> config.headerActions?.find { it.type == NitroActionType.BACK }
                    is GridTemplateConfig -> config.headerActions?.find { it.type == NitroActionType.BACK }
                    is MessageTemplateConfig -> config.headerActions?.find { it.type == NitroActionType.BACK }
                    is SearchTemplateConfig -> config.headerActions?.find { it.type == NitroActionType.BACK }
                    is SectionedItemTemplateConfig -> config.headerActions?.find { it.type == NitroActionType.BACK }
                    is InformationTemplateConfig -> config.headerActions?.find { it.type == NitroActionType.BACK }
                    is SignInTemplateConfig -> config.headerActions?.find { it.type == NitroActionType.BACK }
                    else -> null
                }

                if (backButton == null) {
                    isEnabled = false
                    carContext.onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                    return
                }

                backButton.onPress()
            }
        })
    }

    /**
     * rebuilds the template from the registered config, must run on the TemplateUpdateQueue
     */
    fun applyConfigUpdate(invalidate: Boolean = false) {
        val config = AndroidAutoTemplate.getConfig(moduleName) ?: return

        when (config) {
            is MapTemplateConfig -> MapTemplate(carContext, config)
            is ListTemplateConfig -> ListTemplate(carContext, config)
            is GridTemplateConfig -> GridTemplate(carContext, config)
            is MessageTemplateConfig -> MessageTemplate(carContext, config)
            is SearchTemplateConfig -> SearchTemplate(carContext, config)
            is SectionedItemTemplateConfig -> SectionedItemTemplate(carContext, config)
            is InformationTemplateConfig -> InformationTemplate(carContext, config)
            is SignInTemplateConfig -> SignInTemplate(carContext, config)
            else -> null
        }?.let {
            AndroidAutoTemplate.setTemplate(moduleName, it)
            this.template = it.render()

            if (!invalidate) {
                return
            }

            UiThreadUtil.runOnUiThread {
                invalidate()
            }
        }
    }

    override fun onGetTemplate(): Template {
        return template
    }

    companion object {
        const val TAG = "AndroidAutoScreen"

        private val screens = ConcurrentHashMap<String, AndroidAutoScreen>()

        fun getScreen(marker: String): AndroidAutoScreen? {
            return screens[marker]
        }

        fun getScreenManager(): ScreenManager? {
            val clusterSessions = AndroidAutoSession.getClusterSessions().toSet()
            return screens.entries
                .firstOrNull { !clusterSessions.contains(it.key) }
                ?.value?.screenManager
        }

        fun invalidateScreens() {
            for (screen in screens) {
                screen.value.applyConfigUpdate(true)
            }
        }

        /**
         * rebuilds every screen shown with a `mapConfig` that reads the given root map
         * template controls at parse time, after the root `MapTemplate` changed them. Covered
         * screens need this too, since `onGetTemplate()` hands out the cached template when they
         * are revealed again; their `invalidate()` is a no-op until they are started.
         * must run on the TemplateUpdateQueue
         */
        fun refreshMapContentScreens(
            mapButtons: Boolean = false,
            headerActions: Boolean = false,
            hideControls: Boolean = false
        ) {
            screens.forEach { (key, screen) ->
                val mapConfig = Parser.getMapConfig(AndroidAutoTemplate.getConfig(key))
                    ?: return@forEach
                val affected = hideControls ||
                    (mapButtons && mapConfig.keepRootMapButtons == true) ||
                    (headerActions && mapConfig.keepRootHeaderActions == true)
                if (affected) {
                    screen.applyConfigUpdate(invalidate = true)
                }
            }
        }

        fun invalidateSurfaceScreens() {
            val sessions =
                AndroidAutoSession.getClusterSessions().plus(AndroidAutoSession.ROOT_SESSION)
            screens.forEach { (key, value) ->
                if (sessions.contains(key)) {
                    value.applyConfigUpdate(invalidate = true)
                }
            }
        }
    }
}
