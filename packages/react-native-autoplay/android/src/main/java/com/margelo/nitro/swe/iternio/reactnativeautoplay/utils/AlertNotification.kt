package com.margelo.nitro.swe.iternio.reactnativeautoplay.utils

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.icu.text.MeasureFormat
import android.icu.text.NumberFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.icu.util.ULocale
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.car.app.CarContext
import androidx.car.app.model.Alert
import androidx.car.app.notification.CarAppExtender
import androidx.car.app.notification.CarPendingIntent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.margelo.nitro.swe.iternio.reactnativeautoplay.AndroidAutoService
import com.margelo.nitro.swe.iternio.reactnativeautoplay.AutoText
import com.margelo.nitro.swe.iternio.reactnativeautoplay.DistanceUnits
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroNavigationAlert
import com.margelo.nitro.swe.iternio.reactnativeautoplay.R
import com.margelo.nitro.swe.iternio.reactnativeautoplay.template.Parser

/**
 * Android Auto draws no navigation alert while the app runs in a minimized tile, e.g. the small
 * split-screen tile, or is not on the car screen at all. For alerts with
 * shouldShowNotificationWhenBackgrounded this posts the alert as a notification instead: title,
 * subtitle and image, no actions, tapping it brings the app to the large tile where the host draws
 * the alert again.
 *
 * The phone channel is IMPORTANCE_MIN so the phone only lists it silently, the car reads the
 * importance from the CarAppExtender first and shows it as a heads-up notification.
 */
object AlertNotification {
    private const val TAG = "AlertNotification"
    private const val CHANNEL_ID = "AutoPlayNavigationAlerts"
    private const val NOTIFICATION_TAG = "AutoPlayNavigationAlert"

    const val ACTION_ALERT_NOTIFICATION =
        "com.margelo.nitro.swe.iternio.reactnativeautoplay.ACTION_ALERT_NOTIFICATION"
    private const val EXTRA_ALERT_ID =
        "com.margelo.nitro.swe.iternio.reactnativeautoplay.EXTRA_ALERT_ID"

    private class ActiveAlert(
        val context: CarContext,
        val id: Int,
        val title: String,
        val subtitle: String?,
        val image: Bitmap?,
        val durationMs: Long,
        val shownAt: Long,
        // the host drew the alert at some point, the user does not need the notification anymore
        var wasSeen: Boolean,
    )

    private val lock = Any()

    // any alert the host shows, with or without the flag
    private var visibleAlertId: Int? = null

    // the visible alert if it has the flag
    private var activeAlert: ActiveAlert? = null
    private var postedAlertId: Int? = null

    // the context the posted notification belongs to, to cancel it once its alert is gone
    private var postedContext: CarContext? = null
    private var isMinimized = false

    // the root session is started, i.e. the app is on the car screen in full screen or a tile
    private var isVisible = false

    /**
     * Call for every alert that was shown or updated, [shownAt] is the elapsedRealtime the alert's
     * countdown started at. A show alerts again, an update changes a posted notification quietly.
     */
    fun onAlertShown(
        context: CarContext,
        alert: NitroNavigationAlert,
        shownAt: Long,
        isUpdate: Boolean
    ) {
        val alertId = alert.id.toInt()
        if (alert.shouldShowNotificationWhenBackgrounded != true || isAutomotive(context)) {
            synchronized(lock) {
                visibleAlertId = alertId
                activeAlert = null
                sync()
            }
            return
        }

        // the bitmap is resolved here, minimized changes call sync on the main thread
        val image = alert.image?.let {
            Parser.parseImageToBitmap(
                context, it.asFirstOrNull(), it.asSecondOrNull(), it.asThirdOrNull()
            )
        }

        synchronized(lock) {
            val wasSeen = isUpdate && activeAlert?.let { it.id == alertId && it.wasSeen } == true
            visibleAlertId = alertId
            activeAlert = ActiveAlert(
                context = context,
                id = alertId,
                title = plainText(alert.title),
                subtitle = alert.subtitle?.let { plainText(it) },
                image = image,
                durationMs = alert.durationMs.toLong(),
                shownAt = shownAt,
                wasSeen = wasSeen,
            )
            // setOnlyAlertOnce keeps a repost of the same notification quiet
            if (!isUpdate && postedAlertId == alertId) {
                postedContext?.let { cancel(it, alertId) }
                postedAlertId = null
                postedContext = null
            }
            sync()
        }
    }

    /**
     * Call when an alert went away for any reason.
     */
    fun onAlertDismissed(alertId: Int) = synchronized(lock) {
        if (visibleAlertId != alertId) {
            return
        }
        visibleAlertId = null
        activeAlert = null
        sync()
    }

    /**
     * Whether the host shows an alert, its card then takes part of the stable area.
     */
    fun hasActiveAlert(): Boolean = synchronized(lock) { visibleAlertId != null }

    fun onMinimizedChanged(minimized: Boolean) = synchronized(lock) {
        if (isMinimized == minimized) {
            return
        }
        isMinimized = minimized
        sync()
    }

    fun onVisibilityChanged(visible: Boolean) = synchronized(lock) {
        if (isVisible == visible) {
            return
        }
        isVisible = visible
        sync()
    }

    /**
     * @return true if [intent] is the tap on an alert notification
     */
    fun onNewIntent(intent: Intent): Boolean {
        if (intent.action != ACTION_ALERT_NOTIFICATION) {
            return false
        }
        // the host swaps the app into the large tile and draws the alert again, the notification
        // has done its job
        synchronized(lock) {
            val alertId = intent.getIntExtra(EXTRA_ALERT_ID, -1)
            if (postedAlertId == alertId) {
                postedContext?.let { cancel(it, alertId) }
                postedAlertId = null
                postedContext = null
            }
        }
        return true
    }

    /**
     * Call when the head unit session ends, the notification must not outlive it on the phone.
     */
    fun clear() = synchronized(lock) {
        visibleAlertId = null
        activeAlert = null
        isMinimized = false
        isVisible = false
        sync()
    }

    private fun sync() {
        val alert = activeAlert
        val remainingMs = alert?.let { remainingMs(it) }
        // the host draws the alert only for an app it shows and does not minimize
        if (alert != null && isVisible && !isMinimized) {
            alert.wasSeen = true
        }

        postedAlertId?.let { id ->
            if (alert == null || alert.wasSeen || id != alert.id) {
                postedContext?.let { cancel(it, id) }
                postedAlertId = null
                postedContext = null
            }
        }

        if (alert == null || alert.wasSeen || (remainingMs != null && remainingMs <= 0)) {
            return
        }

        if (post(alert, remainingMs)) {
            postedAlertId = alert.id
            postedContext = alert.context
        }
    }

    /**
     * @return null for alerts that are shown until dismissed
     */
    private fun remainingMs(alert: ActiveAlert): Long? {
        if (alert.durationMs >= Alert.DURATION_SHOW_INDEFINITELY) {
            return null
        }
        return alert.durationMs - (SystemClock.elapsedRealtime() - alert.shownAt)
    }

    private fun post(alert: ActiveAlert, remainingMs: Long?): Boolean {
        val context = alert.context
        val notificationManager = NotificationManagerCompat.from(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "POST_NOTIFICATIONS not granted, not posting the notification of alert ${alert.id}")
            return false
        }
        if (!notificationManager.areNotificationsEnabled()) {
            Log.w(TAG, "notifications are disabled, not posting the notification of alert ${alert.id}")
            return false
        }

        notificationManager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_MIN)
                .setName(context.getString(R.string.AutoPlayAlertNotificationChannelName))
                .setShowBadge(false)
                .build()
        )

        val tapIntent = Intent(ACTION_ALERT_NOTIFICATION)
            .setComponent(ComponentName(context, AndroidAutoService::class.java))
            .putExtra(EXTRA_ALERT_ID, alert.id)
        val contentIntent = CarPendingIntent.getCarApp(context, alert.id, tapIntent, 0)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(alert.title)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .extend(
                CarAppExtender.Builder().apply {
                    setContentTitle(alert.title)
                    alert.subtitle?.let { setContentText(it) }
                    alert.image?.let { setLargeIcon(it) }
                    setSmallIcon(R.drawable.ic_notification)
                    // the car shows it as heads-up, the phone channel keeps it silent there
                    setImportance(NotificationManagerCompat.IMPORTANCE_HIGH)
                    setContentIntent(contentIntent)
                }.build()
            )
            .apply {
                alert.subtitle?.let { setContentText(it) }
                alert.image?.let { setLargeIcon(it) }
                remainingMs?.let { setTimeoutAfter(it) }
            }
            .build()

        return try {
            notificationManager.notify(NOTIFICATION_TAG, alert.id, notification)
            true
        } catch (e: SecurityException) {
            Log.e(TAG, "failed to post the notification of alert ${alert.id}", e)
            false
        }
    }

    private fun cancel(context: CarContext, alertId: Int) {
        // the application context, a session that ends cancels with its destroyed CarContext
        NotificationManagerCompat.from(context.applicationContext).cancel(NOTIFICATION_TAG, alertId)
    }

    private fun isAutomotive(context: CarContext): Boolean {
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE)
    }

    /**
     * Notifications take no CarText spans, so the distance and duration placeholders are
     * formatted into the string.
     */
    private fun plainText(text: AutoText): String {
        var result = text.text
        val format = MeasureFormat.getInstance(
            ULocale.getDefault(),
            MeasureFormat.FormatWidth.SHORT,
            NumberFormat.getInstance(ULocale.getDefault()).apply { maximumFractionDigits = 1 }
        )

        text.distance?.let { distance ->
            val unit = when (distance.unit) {
                DistanceUnits.METERS -> MeasureUnit.METER
                DistanceUnits.MILES -> MeasureUnit.MILE
                DistanceUnits.YARDS -> MeasureUnit.YARD
                DistanceUnits.FEET -> MeasureUnit.FOOT
                DistanceUnits.KILOMETERS -> MeasureUnit.KILOMETER
            }
            result = result.replace(
                Parser.PLACEHOLDER_DISTANCE, format.formatMeasures(Measure(distance.value, unit))
            )
        }
        text.duration?.let { duration ->
            val totalMinutes = Math.round(duration / 60.0)
            val hours = totalMinutes / 60
            val minutes = totalMinutes % 60
            val measures = buildList {
                if (hours > 0) {
                    add(Measure(hours, MeasureUnit.HOUR))
                }
                if (minutes > 0 || hours == 0L) {
                    add(Measure(minutes, MeasureUnit.MINUTE))
                }
            }
            result = result.replace(
                Parser.PLACEHOLDER_DURATION, format.formatMeasures(*measures.toTypedArray())
            )
        }

        return result
    }
}
