package com.margelo.nitro.swe.iternio.reactnativeautoplay.template

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.text.Spannable
import android.text.SpannableString
import android.text.Spanned
import android.util.Log
import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.CarIconSpan
import androidx.car.app.model.CarText
import androidx.car.app.model.DateTimeWithZone
import androidx.car.app.model.Distance
import androidx.car.app.model.DistanceSpan
import androidx.car.app.model.DurationSpan
import androidx.car.app.model.GridItem
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ParkedOnlyOnClickListener
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.model.Toggle
import androidx.car.app.navigation.model.Lane
import androidx.car.app.navigation.model.LaneDirection
import androidx.car.app.navigation.model.Maneuver
import androidx.car.app.navigation.model.MapController
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.car.app.navigation.model.Step
import androidx.car.app.navigation.model.TravelEstimate
import androidx.car.app.versioning.CarAppApiLevels
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.scale
import androidx.core.net.toUri
import com.facebook.datasource.DataSources
import com.facebook.drawee.backends.pipeline.Fresco
import com.facebook.imagepipeline.common.ResizeOptions
import com.facebook.imagepipeline.image.CloseableBitmap
import com.facebook.imagepipeline.image.CloseableXml
import com.facebook.imagepipeline.request.ImageRequest
import com.facebook.imagepipeline.request.ImageRequestBuilder
import com.facebook.react.views.imagehelper.ImageSource
import com.margelo.nitro.swe.iternio.reactnativeautoplay.AndroidAutoScreen
import com.margelo.nitro.swe.iternio.reactnativeautoplay.AndroidAutoSession
import com.margelo.nitro.swe.iternio.reactnativeautoplay.AssetImage
import com.margelo.nitro.swe.iternio.reactnativeautoplay.AutoText
import com.margelo.nitro.swe.iternio.reactnativeautoplay.DistanceUnits
import com.margelo.nitro.swe.iternio.reactnativeautoplay.DurationWithTimeZone
import com.margelo.nitro.swe.iternio.reactnativeautoplay.ForkType
import com.margelo.nitro.swe.iternio.reactnativeautoplay.GlyphImage
import com.margelo.nitro.swe.iternio.reactnativeautoplay.GridTemplateConfig
import com.margelo.nitro.swe.iternio.reactnativeautoplay.HideControls
import com.margelo.nitro.swe.iternio.reactnativeautoplay.InformationTemplateConfig
import com.margelo.nitro.swe.iternio.reactnativeautoplay.KeepType
import com.margelo.nitro.swe.iternio.reactnativeautoplay.ListImageType
import com.margelo.nitro.swe.iternio.reactnativeautoplay.ListTemplateConfig
import com.margelo.nitro.swe.iternio.reactnativeautoplay.ManeuverType
import com.margelo.nitro.swe.iternio.reactnativeautoplay.MapTemplateConfig
import com.margelo.nitro.swe.iternio.reactnativeautoplay.MessageTemplateConfig
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroAction
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroActionType
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroAlignment
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroAttributedString
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroBaseMapTemplateConfig
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroButtonStyle
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroColor
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroGridButton
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroImage
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroMapButton
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroMapButtonType
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroRoutingManeuver
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroRow
import com.margelo.nitro.swe.iternio.reactnativeautoplay.NitroSectionType
import com.margelo.nitro.swe.iternio.reactnativeautoplay.OffRampType
import com.margelo.nitro.swe.iternio.reactnativeautoplay.OnRampType
import com.margelo.nitro.swe.iternio.reactnativeautoplay.RemoteImage
import com.margelo.nitro.swe.iternio.reactnativeautoplay.SectionedItemTemplateConfig
import com.margelo.nitro.swe.iternio.reactnativeautoplay.TrafficSide
import com.margelo.nitro.swe.iternio.reactnativeautoplay.TravelEstimates
import com.margelo.nitro.swe.iternio.reactnativeautoplay.TurnType
import com.margelo.nitro.swe.iternio.reactnativeautoplay.Variant_GlyphImage_AssetImage_RemoteImage
import com.margelo.nitro.swe.iternio.reactnativeautoplay.utils.BitmapCache
import com.margelo.nitro.swe.iternio.reactnativeautoplay.utils.RemoteImageLoader
import com.margelo.nitro.swe.iternio.reactnativeautoplay.utils.SymbolFont
import com.margelo.nitro.swe.iternio.reactnativeautoplay.utils.TemplateUpdateQueue
import com.margelo.nitro.swe.iternio.reactnativeautoplay.utils.cacheKey
import com.margelo.nitro.swe.iternio.reactnativeautoplay.utils.get
import com.margelo.nitro.swe.iternio.reactnativeautoplay.utils.hasPlaceholder
import com.margelo.nitro.swe.iternio.reactnativeautoplay.utils.placeholderAssetImage
import com.margelo.nitro.swe.iternio.reactnativeautoplay.utils.placeholderGlyphImage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object Parser {
    // IMAGE_TYPE_MEDIUM was added to androidx.car.app in 1.8.0. Keep the protocol value here
    // while this library continues to depend on 1.7.0.
    private const val ROW_IMAGE_TYPE_MEDIUM = 16

    const val TAG = "Parser"

    fun parseHeader(
        context: CarContext, title: AutoText, headerActions: Array<NitroAction>?
    ): Header {
        return Header.Builder().apply {
            setTitle(parseText(title))
            headerActions?.forEach { action ->
                when (action.alignment) {
                    NitroAlignment.LEADING -> {
                        setStartHeaderAction(parseAction(context, action))
                    }

                    NitroAlignment.TRAILING -> {
                        addEndHeaderAction(parseAction(context, action))
                    }

                    else -> {
                        throw IllegalArgumentException("missing alignment in action ${action.type} ${action.title}")
                    }
                }
            }
        }.build()
    }

    // FLAG_IS_PERSISTENT keeps an action visible while the host hides idle controls. It
    // requires Car API 5, older hosts keep hiding all controls.
    private fun persistentFlag(context: CarContext, persistent: Boolean): Int {
        if (!persistent || context.carAppApiLevel < CarAppApiLevels.LEVEL_5) {
            return 0
        }
        return Action.FLAG_IS_PERSISTENT
    }

    private fun withFlags(action: Action, flags: Int): Action {
        if (flags == 0) {
            return action
        }
        return Action.Builder(action).setFlags(action.flags or flags).build()
    }

    private fun headerActionFlags(context: CarContext, hideControls: HideControls?): Int {
        return persistentFlag(context, hideControls == HideControls.NONE)
    }

    private fun mapButtonFlags(context: CarContext, hideControls: HideControls?): Int {
        return persistentFlag(
            context, hideControls == HideControls.HEADER || hideControls == HideControls.NONE
        )
    }

    /**
     * the app icon shown in the header when a map template has no header actions
     */
    fun parseMapAppIconAction(context: CarContext, hideControls: HideControls?): Action {
        return withFlags(Action.APP_ICON, headerActionFlags(context, hideControls))
    }

    fun parseMapHeaderActions(
        context: CarContext, headerActions: Array<NitroAction>, hideControls: HideControls?
    ): ActionStrip {
        val flags = headerActionFlags(context, hideControls)
        return ActionStrip.Builder().apply {
            headerActions.forEach { action ->
                if (action.type == NitroActionType.BACK) {
                    addAction(withFlags(Action.BACK, flags))
                    return@forEach
                }
                if (action.type == NitroActionType.APPICON) {
                    addAction(withFlags(Action.APP_ICON, flags))
                    return@forEach
                }
                addAction(Action.Builder().apply {
                    action.title?.let {
                        setTitle(it)
                    }
                    action.image?.let { image ->
                        setIcon(
                            parseImage(
                                context, image
                            )
                        )
                    }
                    if (action.flags != null || flags != 0) {
                        setFlags((action.flags?.toInt() ?: 0) or flags)
                    }
                    action.onPress.let {
                        setOnClickListener(it)
                    }
                }.build())
            }
        }.build()
    }

    fun parseMapActions(
        context: CarContext, buttons: Array<NitroMapButton>, hideControls: HideControls?
    ): ActionStrip {
        val flags = mapButtonFlags(context, hideControls)
        // make the pan button the first button so it can be access all the time
        // when in pan mode AA locks onto this button
        // once the buttons reappear after the hide timeout AA locks onto the first button
        // in case the pan button is not the first button you can never get out of pan mode then
        buttons.sortBy {
            if (it.type == NitroMapButtonType.PAN) 0 else 1
        }
        return ActionStrip.Builder().apply {
            buttons.forEach { button ->
                if (button.type == NitroMapButtonType.PAN) {
                    addAction(
                        Action.Builder(Action.PAN).setIcon(
                            parseImage(
                                context, button.image
                            )
                        ).setFlags(flags).build()
                    )
                    return@forEach
                }

                addAction(Action.Builder().apply {
                    setFlags(flags)
                    button.onPress?.let {
                        setOnClickListener(it)
                    }
                    setIcon(
                        parseImage(
                            context, button.image
                        )
                    )
                }.build())
            }
        }.build()
    }

    fun parseAction(
        context: CarContext, action: NitroAction, useParkedOnlyClickListener: Boolean = false
    ): Action {
        if (action.type == NitroActionType.APPICON) {
            return Action.APP_ICON
        }

        if (action.type == NitroActionType.BACK) {
            return Action.BACK
        }

        return Action.Builder().apply {
            if (useParkedOnlyClickListener) {
                setOnClickListener(ParkedOnlyOnClickListener.create(action.onPress))
            } else {
                setOnClickListener(action.onPress)
            }

            action.image?.let { image ->
                setIcon(parseImage(context, image))
            }
            action.title?.let { title ->
                setTitle(title)
            }
            action.flags?.let { flags ->
                setFlags(flags.toInt())
            }
            action.style?.let { style ->
                if (style == NitroButtonStyle.CANCEL || style == NitroButtonStyle.DESTRUCTIVE) {
                    setBackgroundColor(CarColor.RED)
                }
                if (style == NitroButtonStyle.CONFIRM || style == NitroButtonStyle.DEFAULT) {
                    setBackgroundColor(CarColor.BLUE)
                }
            }
        }.build()
    }

    fun parseImage(context: CarContext, image: Variant_GlyphImage_AssetImage_RemoteImage): CarIcon {
        return parseImage(
            context, image.asFirstOrNull(), image.asSecondOrNull(), image.asThirdOrNull()
        )
    }

    fun parseImage(context: CarContext, image: NitroImage): CarIcon {
        return parseImage(
            context, image.asFirstOrNull(), image.asSecondOrNull(), image.asThirdOrNull()
        )
    }

    fun parseImage(
        context: CarContext,
        glyphImage: GlyphImage?,
        assetImage: AssetImage?,
        remoteImage: RemoteImage?,
        glyphSizeDp: Int = SymbolFont.DEFAULT_SIZE_DP
    ): CarIcon {
        // the placeholder gets its own tint handling, not the one of the remote image
        if (remoteImage != null && remoteImage.hasPlaceholder && glyphImage == null &&
            assetImage == null && parseRemoteImage(context, remoteImage) == null
        ) {
            return parseImage(
                context,
                remoteImage.placeholderGlyphImage,
                remoteImage.placeholderAssetImage,
                null,
                SymbolFont.PLACEHOLDER_SIZE_DP
            )
        }

        val bitmap = parseImageToBitmap(context, glyphImage, assetImage, remoteImage, glyphSizeDp)

        // the tint recolors every opaque pixel, so it would also fill the background drawn in SymbolFont
        val hasGlyphBackground =
            glyphImage != null && (glyphImage.backgroundColor.get(context) ushr 24) != 0

        val applyDefaultTint =
            !hasGlyphBackground && (glyphImage?.color?.isDefault ?: assetImage?.color?.isDefault
                ?: remoteImage?.color?.isDefault ?: false)

        bitmap?.let {
            return CarIcon.Builder(IconCompat.createWithBitmap(it)).apply {
                if (applyDefaultTint) {
                    setTint(CarColor.DEFAULT)
                }
            }.build()
        }

        // remote images might fail to load so we provide some placeholder then
        return CarIcon.ALERT
    }

    fun parseImageToBitmap(
        context: CarContext,
        glyphImage: GlyphImage?,
        assetImage: AssetImage?,
        remoteImage: RemoteImage?,
        glyphSizeDp: Int = SymbolFont.DEFAULT_SIZE_DP
    ): Bitmap? {
        glyphImage?.let {
            return SymbolFont.imageFromNitroImage(
                context, it, glyphSizeDp
            )
        }
        assetImage?.let {
            return parseAssetImage(context, it)
        }
        remoteImage?.let {
            return parseRemoteImage(context, it)
                ?: it.placeholderGlyphImage?.let { placeholder ->
                    SymbolFont.imageFromNitroImage(
                        context, placeholder, SymbolFont.PLACEHOLDER_SIZE_DP
                    )
                }
                ?: it.placeholderAssetImage?.let { placeholder ->
                    parseAssetImage(context, placeholder)
                }
        }

        return null
    }

    fun parseImages(context: CarContext, images: List<NitroImage>): CarIcon {
        return CarIcon.Builder(imageFromNitroImages(context, images)).build()
    }

    fun imageFromNitroImages(
        context: CarContext, images: List<NitroImage>
    ): IconCompat {
        val bitmaps = images.mapNotNull {
            parseImageToBitmap(
                context, it.asFirstOrNull(), it.asSecondOrNull(), it.asThirdOrNull()
            )
        }

        if (bitmaps.isEmpty()) {
            return IconCompat.createWithBitmap(createBitmap(1, 1))
        }

        val height = bitmaps.maxOf { it.height }
        val width = bitmaps.maxOf { it.width }
        val totalWidth = width * images.size

        val bitmap = createBitmap(totalWidth, height)
        val canvas = Canvas(bitmap)

        bitmaps.forEachIndexed { index, it ->
            canvas.drawBitmap(it, (index * width).toFloat(), 0f, null)
        }

        return IconCompat.createWithBitmap(bitmap)
    }

    const val PLACEHOLDER_DISTANCE = "{distance}"
    const val PLACEHOLDER_DURATION = "{duration}"

    fun parseText(text: AutoText): CarText {
        val span = SpannableString(text.text)
        text.distance?.let { distance ->
            if (!text.text.contains(PLACEHOLDER_DISTANCE)) {
                Log.w(TAG, "got duration without $PLACEHOLDER_DISTANCE placeholder")
                return@let
            }
            span.setSpan(
                DistanceSpan.create(parseDistance(distance)),
                text.text.indexOf(PLACEHOLDER_DISTANCE),
                text.text.indexOf(PLACEHOLDER_DISTANCE) + PLACEHOLDER_DISTANCE.length,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        text.duration?.let { duration ->
            if (!text.text.contains(PLACEHOLDER_DURATION)) {
                Log.w(TAG, "got duration without $PLACEHOLDER_DURATION placeholder")
                return@let
            }
            span.setSpan(
                DurationSpan.create(duration.toLong()),
                text.text.indexOf(PLACEHOLDER_DURATION),
                text.text.indexOf(PLACEHOLDER_DURATION) + PLACEHOLDER_DURATION.length,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        return CarText.Builder(span).build()
    }

    fun parseDistance(distance: com.margelo.nitro.swe.iternio.reactnativeautoplay.Distance): Distance {
        val unit = when (distance.unit) {
            DistanceUnits.METERS -> Distance.UNIT_METERS
            DistanceUnits.MILES -> Distance.UNIT_MILES
            DistanceUnits.YARDS -> Distance.UNIT_YARDS
            DistanceUnits.FEET -> Distance.UNIT_FEET
            DistanceUnits.KILOMETERS -> Distance.UNIT_KILOMETERS
        }
        return Distance.create(distance.value, unit)
    }

    fun parseSearchResult(
        context: CarContext,
        rows: Array<NitroRow>,
    ): ItemList {
        return ItemList.Builder().apply {
            rows.forEachIndexed { index, row ->
                addItem(Row.Builder().apply {
                    setTitle(parseText(row.title))
                    row.detailedText?.let { detailedText ->
                        addText(parseText(detailedText))
                    }
                    row.image?.let { image ->
                        setImage(parseImage(context, image))
                    }
                    row.onPress?.let {
                        setOnClickListener {
                            it(null)
                        }
                    }
                    row.browsable?.let {
                        setBrowsable(it)
                    }
                }.build())
            }
        }.build()
    }

    fun parseRows(
        context: CarContext,
        rows: Array<NitroRow>,
        sectionIndex: Int,
        templateId: String,
        sectionType: NitroSectionType
    ): ItemList {
        val selectedIndex = rows.indexOfFirst { item -> item.selected == true }
            .let { if (it == -1) if (sectionType == NitroSectionType.RADIO) 0 else null else it }

        return ItemList.Builder().apply {
            selectedIndex?.let {
                setSelectedIndex(selectedIndex)
                setOnSelectedListener {
                    // onPress is always defined on radio lists
                    rows[it].onPress!!(null)
                    TemplateUpdateQueue.post {
                        AndroidAutoTemplate.getTypedConfig<ListTemplateConfig>(templateId)
                            ?.let { config ->
                                val items =
                                    config.sections?.get(sectionIndex)?.items?.mapIndexed { index, item ->
                                        item.copy(selected = it == index)
                                    }?.toTypedArray() ?: return@let

                                val section = config.sections[sectionIndex].copy(items = items)
                                config.sections[sectionIndex] = section

                                AndroidAutoScreen.getScreen(templateId)?.applyConfigUpdate()
                            }
                    }
                }
            }
            rows.forEachIndexed { index, row ->
                addItem(parseRow(context, row, onToggle = { isChecked ->
                    // onpPress is always defined on toggle rows
                    row.onPress!!(isChecked)
                    TemplateUpdateQueue.post {
                        val item = row.copy(checked = isChecked)
                        rows[index] = item
                        AndroidAutoScreen.getScreen(templateId)?.applyConfigUpdate()
                    }
                }, onClick = if (selectedIndex == null && row.onPress != null) {
                    { row.onPress(null) }
                } else {
                    null
                }))
            }
        }.build()
    }

    /**
     * a toggle row calls [onToggle], any other row gets [onClick] as its click listener if set.
     */
    fun parseRow(
        context: CarContext, row: NitroRow, onToggle: (Boolean) -> Unit, onClick: (() -> Unit)?
    ): Row = Row.Builder().apply {
        setTitle(parseText(row.title))
        setEnabled(row.enabled)
        row.detailedText?.let { detailedText ->
            addText(parseText(detailedText))
        }
        row.image?.let { image ->
            val parsedImage = parseImage(context, image)
            val imageType = row.imageType
            if (imageType == null) {
                setImage(parsedImage)
            } else {
                setImage(parsedImage, imageType.toRowImageType())
            }
        }
        row.browsable?.let { browsable ->
            setBrowsable(browsable)
        }
        row.checked?.let { checked ->
            setToggle(Toggle.Builder { isChecked ->
                onToggle(isChecked)
            }.apply {
                setEnabled(row.enabled)
                setChecked(checked)
            }.build())
        } ?: run {
            onClick?.let { setOnClickListener(it) }
        }
    }.build()

    fun parseGridItem(context: CarContext, button: NitroGridButton): GridItem =
        GridItem.Builder().apply {
            setTitle(parseGridButtonTitle(button.title))
            setOnClickListener(button.onPress)
            setImage(parseImage(context, button.image))
        }.build()

    /** Android Auto crashes on an empty grid item or row title, a whitespace is fine */
    fun parseGridButtonTitle(title: AutoText): CarText =
        if (title.text.isBlank()) CarText.create(" ") else parseText(title)

    private fun ListImageType.toRowImageType(): Int = when (this) {
        ListImageType.LARGE -> Row.IMAGE_TYPE_LARGE
        ListImageType.MEDIUM -> ROW_IMAGE_TYPE_MEDIUM
        ListImageType.SMALL -> Row.IMAGE_TYPE_SMALL
        ListImageType.EXTRA_SMALL -> Row.IMAGE_TYPE_EXTRA_SMALL
        ListImageType.ICON -> Row.IMAGE_TYPE_ICON
    }

    fun formatToTimestamp(time: DurationWithTimeZone): String {
        val calendar = Calendar.getInstance().apply {
            add(Calendar.SECOND, time.seconds.toInt())
        }

        val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
        return formatter.format(calendar.time)
    }

    fun parseDurationWithTimeZone(time: DurationWithTimeZone): DateTimeWithZone {
        val calendar = Calendar.getInstance().apply {
            add(Calendar.SECOND, time.seconds.toInt())
        }

        return DateTimeWithZone.create(
            calendar.time.time, TimeZone.getTimeZone(time.timezone)
        )
    }

    fun parseText(strings: Array<String>): CarText {
        return CarText.Builder(strings.first()).apply {
            strings.forEachIndexed { index, string ->
                if (index == 0) {
                    // the first one is on the constructor of the CarText.Builder
                    return@forEachIndexed
                }
                addVariant(string)
            }
        }.build()
    }

    fun parseText(context: CarContext, variant: NitroAttributedString): SpannableString {
        val images =
            variant.images?.sortedBy { it.position } ?: return SpannableString(variant.text)

        val builder = StringBuilder(variant.text)
        images.forEachIndexed { index, image ->
            val pos = image.position.toInt().coerceIn(0, builder.length)
            builder.insert(pos + index, " ")
        }

        val text = SpannableString(builder.toString())
        images.forEachIndexed { index, image ->
            val carIcon = parseImage(context, image.image)
            val start = (image.position.toInt() + index).coerceIn(0, text.length - 1)
            val end = start + 1

            text.setSpan(
                CarIconSpan.create(carIcon), start, end, Spanned.SPAN_INCLUSIVE_EXCLUSIVE
            )
        }
        return text
    }

    fun parseText(context: CarContext, variants: Array<NitroAttributedString>): CarText {
        val text = parseText(context, variants.first())

        return CarText.Builder(text).apply {
            variants.forEachIndexed { index, variant ->
                if (index == 0) {
                    // the first one is on the constructor of the CarText.Builder
                    return@forEachIndexed
                }
                addVariant(parseText(context, variant))
            }
        }.build()
    }

    fun parseTravelEstimates(travelEstimates: TravelEstimates): TravelEstimate {
        val travelEstimate = TravelEstimate.Builder(
            parseDistance(travelEstimates.distanceRemaining),
            parseDurationWithTimeZone(travelEstimates.timeRemaining)
        ).apply {
            setRemainingTimeSeconds(travelEstimates.timeRemaining.seconds.toLong())
            travelEstimates.tripText?.let {
                setTripText(parseText(it))
            }
//            travelEstimates.tripIcon?.let {
//                setTripIcon(CarIcon.APP_ICON)
//            }
        }.build()

        return travelEstimate
    }

    fun parseColor(color: Double): CarColor {
        return CarColor.createCustom(
            color.toInt(), color.toInt()
        )
    }

    fun parseColor(color: NitroColor): CarColor {
        return CarColor.createCustom(
            color.lightColor.toInt(), color.darkColor.toInt()
        )
    }

    fun parseColor(color: Double, colorDark: Double): CarColor {
        return CarColor.createCustom(
            color.toInt(), colorDark.toInt()
        )
    }

    fun parseAssetImage(context: CarContext, assetImage: AssetImage): Bitmap? {
        BitmapCache.get(context, assetImage)?.let { return it }

        val imageRequest = buildImageRequest(ImageSource(context, assetImage.uri).uri)
        val bitmap = fetchBitmap(context, imageRequest, timeoutMs = null) ?: return null

        return applyTintAndCache(
            context = context,
            color = assetImage.color,
            bitmap = bitmap,
            cache = { result -> BitmapCache.put(context, assetImage, result) })
    }

    /**
     * null while an image with placeholder downloads in the background, the template that is
     * being built gets rebuilt once it is cached, see [RemoteImageLoader]
     */
    fun parseRemoteImage(context: CarContext, remoteImage: RemoteImage): Bitmap? {
        BitmapCache.get(context, remoteImage)?.let { return it }

        val maxSizePx = RemoteImageLoader.maxImageSizePx(context)
        val imageRequest = buildImageRequest(remoteImage.uri.toUri(), maxSizePx)

        if (remoteImage.hasPlaceholder && RemoteImageLoader.isBuildingTemplate) {
            val timeoutMs =
                remoteImage.timeoutMs?.toLong() ?: RemoteImageLoader.DEFAULT_BACKGROUND_TIMEOUT_MS

            RemoteImageLoader.loadInBackground(remoteImage.cacheKey(context)) {
                val bitmap = fetchBitmap(context, imageRequest, timeoutMs = timeoutMs)
                    ?.downscale(maxSizePx)
                    ?: return@loadInBackground false

                applyTintAndCache(
                    context = context,
                    color = remoteImage.color,
                    bitmap = bitmap,
                    cache = { result -> BitmapCache.put(context, remoteImage, result) })
                true
            }
            return null
        }
        // with a placeholder timeoutMs limits the background download, waiting that long here
        // would hold up the update
        val timeoutMs = if (remoteImage.hasPlaceholder) {
            RemoteImageLoader.DEFAULT_BLOCKING_TIMEOUT_MS
        } else {
            remoteImage.timeoutMs?.toLong() ?: RemoteImageLoader.DEFAULT_BLOCKING_TIMEOUT_MS
        }
        val bitmap = fetchBitmap(context, imageRequest, timeoutMs = timeoutMs)
            ?.downscale(maxSizePx) ?: return null

        return applyTintAndCache(
            context = context,
            color = remoteImage.color,
            bitmap = bitmap,
            cache = { result -> BitmapCache.put(context, remoteImage, result) })
    }

    // Disable Fresco's own caching — BitmapCache handles all caching uniformly
    private fun buildImageRequest(uri: android.net.Uri, maxSizePx: Int? = null): ImageRequest =
        ImageRequestBuilder.newBuilderWithSource(uri).disableDiskCache().disableMemoryCache()
            .apply {
                // decodes JPEGs smaller right away, other formats are scaled after decoding
                maxSizePx?.let { resizeOptions = ResizeOptions(it, it) }
            }
            .build()

    private fun Bitmap.downscale(maxSizePx: Int): Bitmap {
        val longerSide = maxOf(width, height)
        if (longerSide <= maxSizePx) {
            return this
        }
        val scale = maxSizePx.toFloat() / longerSide
        return this.scale(
            (width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1)
        )
    }

    /**
     * Fetches a bitmap via Fresco's image pipeline.
     * When [timeoutMs] is provided, the fetch runs on a background thread and is abandoned on timeout.
     * When `null`, the fetch runs synchronously (bundled assets, no network I/O).
     */
    private fun fetchBitmap(
        context: CarContext, imageRequest: ImageRequest, timeoutMs: Long?
    ): Bitmap? {
        if (timeoutMs == null) return fetchSync(context, imageRequest)

        var fetched: Bitmap? = null
        val thread = Thread { fetched = fetchSync(context, imageRequest) }
        thread.start()
        thread.join(timeoutMs)
        if (thread.isAlive) {
            // Fresco's waitForFinalResult is not interruptible, but setting the flag
            // lets any subsequent interruptible call exit and signals intent to exit.
            thread.interrupt()
            return null
        }
        return fetched
    }

    private fun fetchSync(context: CarContext, imageRequest: ImageRequest): Bitmap? {
        val dataSource = try {
            Fresco.getImagePipeline().fetchDecodedImage(imageRequest, context)
        } catch (_: Exception) {
            return null
        }
        val result = try {
            DataSources.waitForFinalResult(dataSource)
        } catch (_: Exception) {
            dataSource.close(); return null
        }
        val image = result?.get()
        try {
            if (image is CloseableBitmap) {
                // underlyingBitmap can be null when Fresco decodes to a CloseableBitmap
                // whose backing bitmap has already been recycled or failed to allocate;
                // copy() can also throw (e.g., OOM on very large remote images). Either
                // way we return null so the caller falls back to a placeholder icon.
                return image.underlyingBitmap?.copy(Bitmap.Config.ARGB_8888, false)
            } else if (image is CloseableXml) {
                val drawable = image.buildDrawable()
                return drawable?.toBitmap(
                    width = image.width, height = image.height, Bitmap.Config.ARGB_8888
                )
            }
        } catch (_: Exception) {
            // Any decode/copy failure (OOM, recycled bitmap, invalid config, …) should
            // not crash the car app — the image is optional decoration and the caller
            // handles a null return with CarIcon.ALERT.
            return null
        } finally {
            image?.close()
            result?.close()
            dataSource.close()
        }
        return null
    }

    private fun applyTintAndCache(
        context: CarContext, color: NitroColor?, bitmap: Bitmap, cache: (Bitmap) -> Unit
    ): Bitmap {
        color?.get(context)?.let { tint ->
            val tinted = createBitmap(bitmap.width, bitmap.height)
            val canvas = Canvas(tinted)
            val paint = Paint()

            paint.colorFilter = PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(bitmap, 0f, 0f, paint)

            cache(tinted)
            return tinted
        }

        cache(bitmap)
        return bitmap
    }

    fun parseManeuver(context: CarContext, nitroManeuver: NitroRoutingManeuver): Maneuver {
        val maneuverType = when (nitroManeuver.maneuverType) {
            ManeuverType.DEPART -> Maneuver.TYPE_DEPART
            ManeuverType.ARRIVE -> Maneuver.TYPE_DESTINATION
            ManeuverType.ARRIVELEFT -> Maneuver.TYPE_DESTINATION_LEFT
            ManeuverType.ARRIVERIGHT -> Maneuver.TYPE_DESTINATION_RIGHT
            ManeuverType.STRAIGHT -> Maneuver.TYPE_STRAIGHT
            ManeuverType.TURN -> {
                when (nitroManeuver.turnType) {
                    TurnType.NOTURN -> Maneuver.TYPE_STRAIGHT
                    TurnType.SLIGHTLEFT -> Maneuver.TYPE_TURN_SLIGHT_LEFT
                    TurnType.SLIGHTRIGHT -> Maneuver.TYPE_TURN_SLIGHT_RIGHT
                    TurnType.NORMALLEFT -> Maneuver.TYPE_TURN_NORMAL_LEFT
                    TurnType.NORMALRIGHT -> Maneuver.TYPE_TURN_NORMAL_RIGHT
                    TurnType.SHARPLEFT -> Maneuver.TYPE_TURN_SHARP_LEFT
                    TurnType.SHARPRIGHT -> Maneuver.TYPE_TURN_SHARP_RIGHT
                    TurnType.UTURNLEFT -> Maneuver.TYPE_U_TURN_LEFT
                    TurnType.UTURNRIGHT -> Maneuver.TYPE_U_TURN_RIGHT
                    null -> Maneuver.TYPE_UNKNOWN
                }
            }

            ManeuverType.ROUNDABOUT -> {
                if (nitroManeuver.exitNumber != null && nitroManeuver.angle != null) {
                    if (nitroManeuver.trafficSide == TrafficSide.LEFT) {
                        Maneuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CW_WITH_ANGLE
                    } else {
                        Maneuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CCW_WITH_ANGLE
                    }
                } else if (nitroManeuver.exitNumber != null) {
                    if (nitroManeuver.trafficSide == TrafficSide.LEFT) {
                        Maneuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CW
                    } else {
                        Maneuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CCW
                    }
                } else {
                    if (nitroManeuver.trafficSide == TrafficSide.LEFT) {
                        Maneuver.TYPE_ROUNDABOUT_ENTER_CW
                    } else {
                        Maneuver.TYPE_ROUNDABOUT_ENTER_CCW
                    }
                }
            }

            ManeuverType.OFFRAMP -> {
                when (nitroManeuver.offRampType) {
                    OffRampType.SLIGHTLEFT -> Maneuver.TYPE_OFF_RAMP_SLIGHT_LEFT
                    OffRampType.SLIGHTRIGHT -> Maneuver.TYPE_OFF_RAMP_SLIGHT_RIGHT
                    OffRampType.NORMALLEFT -> Maneuver.TYPE_OFF_RAMP_NORMAL_LEFT
                    OffRampType.NORMALRIGHT -> Maneuver.TYPE_OFF_RAMP_NORMAL_RIGHT
                    null -> Maneuver.TYPE_UNKNOWN
                }
            }

            ManeuverType.ONRAMP -> {
                when (nitroManeuver.onRampType) {
                    OnRampType.SLIGHTLEFT -> Maneuver.TYPE_ON_RAMP_SLIGHT_LEFT
                    OnRampType.SLIGHTRIGHT -> Maneuver.TYPE_ON_RAMP_SLIGHT_RIGHT
                    OnRampType.NORMALLEFT -> Maneuver.TYPE_ON_RAMP_NORMAL_LEFT
                    OnRampType.NORMALRIGHT -> Maneuver.TYPE_ON_RAMP_NORMAL_RIGHT
                    OnRampType.SHARPLEFT -> Maneuver.TYPE_ON_RAMP_SHARP_LEFT
                    OnRampType.SHARPRIGHT -> Maneuver.TYPE_ON_RAMP_SHARP_RIGHT
                    OnRampType.UTURNLEFT -> Maneuver.TYPE_ON_RAMP_U_TURN_LEFT
                    OnRampType.UTURNRIGHT -> Maneuver.TYPE_ON_RAMP_U_TURN_RIGHT
                    null -> Maneuver.TYPE_UNKNOWN
                }
            }

            ManeuverType.FORK -> {
                when (nitroManeuver.forkType) {
                    ForkType.LEFT -> Maneuver.TYPE_FORK_LEFT
                    ForkType.RIGHT -> Maneuver.TYPE_FORK_RIGHT
                    null -> Maneuver.TYPE_UNKNOWN
                }
            }

            ManeuverType.ENTERFERRY -> {
                Maneuver.TYPE_FERRY_BOAT
            }

            ManeuverType.KEEP -> {
                when (nitroManeuver.keepType) {
                    KeepType.LEFT -> Maneuver.TYPE_KEEP_LEFT
                    KeepType.RIGHT -> Maneuver.TYPE_KEEP_RIGHT
                    KeepType.FOLLOWROAD -> Maneuver.TYPE_STRAIGHT
                    null -> Maneuver.TYPE_UNKNOWN
                }
            }
        }

        return Maneuver.Builder(maneuverType).apply {
            setIcon(parseImage(context, nitroManeuver.symbolImage))
            if (nitroManeuver.maneuverType == ManeuverType.ROUNDABOUT) {
                nitroManeuver.exitNumber?.let {
                    setRoundaboutExitNumber(it.toInt())
                }
                nitroManeuver.angle?.let { roundaboutExitAngle ->
                    if (nitroManeuver.trafficSide == TrafficSide.LEFT) {
                        val angle = ((180 + roundaboutExitAngle) % 360).toInt()
                            .let { if (it == 0) 360 else it }
                        setRoundaboutExitAngle(angle)
                    } else {
                        val angle = ((180 - roundaboutExitAngle) % 360).toInt()
                            .let { if (it == 0) 360 else it }
                        setRoundaboutExitAngle(angle)
                    }
                }
            }
        }.build()
    }

    fun parseStep(context: CarContext, nitroManeuver: NitroRoutingManeuver): Step {
        return Step.Builder(parseText(context, nitroManeuver.attributedInstructionVariants)).apply {
            nitroManeuver.roadName?.firstOrNull()?.let {
                setRoad(it)
            }
            setManeuver(parseManeuver(context, nitroManeuver))
            nitroManeuver.linkedLaneGuidance?.let { laneGuidance ->
                val lanes = laneGuidance.lanes.mapNotNull { it.asFirstOrNull() }
                if (lanes.isEmpty()) {
                    return@let
                }
                lanes.forEach { lane ->
                    addLane(Lane.Builder().apply {
                        addDirection(
                            LaneDirection.create(
                                parseAngle(lane.highlightedAngle.toInt()), lane.isPreferred
                            )
                        )
                    }.build())
                }

                val laneImages = laneGuidance.lanes.mapNotNull {
                    it.asFirstOrNull()?.image ?: it.asSecondOrNull()?.image
                }
                if (laneImages.isNotEmpty()) {
                    setLanesImage(parseImages(context, laneImages))
                }
            }
        }.build()
    }

    fun parseAngle(angle: Int): Int {
        val absAngle = abs(angle)

        return when {
            absAngle < 10 -> LaneDirection.SHAPE_STRAIGHT
            angle in 10 until 45 -> LaneDirection.SHAPE_SLIGHT_RIGHT
            angle in -45 until -10 -> LaneDirection.SHAPE_SLIGHT_LEFT
            angle in 45 until 135 -> LaneDirection.SHAPE_NORMAL_RIGHT
            angle in -135 until -45 -> LaneDirection.SHAPE_NORMAL_LEFT
            angle in 135 until 175 -> LaneDirection.SHAPE_SHARP_RIGHT
            angle in -175 until -135 -> LaneDirection.SHAPE_SHARP_LEFT
            angle in 175..180 -> LaneDirection.SHAPE_U_TURN_RIGHT
            angle in -180..-175 -> LaneDirection.SHAPE_U_TURN_LEFT
            else -> LaneDirection.SHAPE_UNKNOWN
        }
    }

    fun parseDistanceUnit(@Distance.Unit displayUnit: Int): String {
        return when (displayUnit) {
            Distance.UNIT_FEET -> "ft"
            Distance.UNIT_KILOMETERS, Distance.UNIT_KILOMETERS_P1 -> "km"
            Distance.UNIT_METERS -> "m"
            Distance.UNIT_MILES, Distance.UNIT_MILES_P1 -> "mi"
            Distance.UNIT_YARDS -> "yd"
            else -> ""
        }
    }

    fun getRootMapTemplateConfig(): MapTemplateConfig? {
        val marker = AndroidAutoScreen.getScreen(AndroidAutoSession.ROOT_SESSION)?.marker
            ?: return null
        return AndroidAutoTemplate.getTypedConfig<MapTemplateConfig>(marker)
    }

    /**
     * the `mapConfig` of a template config that can be shown on the map, null for any other
     */
    fun getMapConfig(config: Any?): NitroBaseMapTemplateConfig? {
        return when (config) {
            is ListTemplateConfig -> config.mapConfig
            is GridTemplateConfig -> config.mapConfig
            is MessageTemplateConfig -> config.mapConfig
            is SectionedItemTemplateConfig -> config.mapConfig
            is InformationTemplateConfig -> config.mapConfig
            else -> null
        }
    }

    fun parseMapWithContentConfig(
        context: CarContext, mapConfig: NitroBaseMapTemplateConfig?, template: Template
    ): Template {
        if (mapConfig == null) {
            return template
        }

        // MapWithContentTemplate requires Car API 7 but minCarApiLevel is 1, so older hosts
        // fall back to the content template full screen, as iOS does below 27.
        if (context.carAppApiLevel < CarAppApiLevels.LEVEL_7) {
            return template
        }

        val rootConfig = getRootMapTemplateConfig()
        val mapButtons =
            if (mapConfig.keepRootMapButtons == true) {
                rootConfig?.mapButtons
            } else {
                mapConfig.mapButtons
            }
        val headerActions =
            if (mapConfig.keepRootHeaderActions == true) {
                rootConfig?.headerActions
            } else {
                mapConfig.headerActions
            }

        return MapWithContentTemplate.Builder().apply {
            setContentTemplate(template)
            mapButtons?.let { mapButtons ->
                setMapController(
                    MapController.Builder().apply {
                        setMapActionStrip(
                            parseMapActions(context, mapButtons, rootConfig?.hideControls)
                        ).build()
                        // the map behind the content belongs to the root MapTemplate, so pan mode is
                        // reported there, like CarPlay does for a panel on the root map template
                        setPanModeListener { isInPanMode ->
                            getRootMapTemplateConfig()?.onDidChangePanningInterface?.let {
                                it(isInPanMode)
                            }
                        }
                    }.build()
                )
            }
            headerActions?.let { headerActions ->
                setActionStrip(
                    parseMapHeaderActions(context, headerActions, rootConfig?.hideControls)
                )
            }
        }.build()
    }
}
