package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Point
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.GeoPoint
import com.example.data.ObrenovacGeo
import com.example.data.ReportType
import com.example.data.TrafficReport
import com.example.ui.theme.ClearEmerald
import com.example.ui.theme.RadarCyan
import com.example.ui.theme.VoidMidnight
import java.io.File
import java.lang.ref.WeakReference
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polygon

class MapController {
    private var mapRef: WeakReference<MapView>? = null

    internal fun attach(mapView: MapView) {
        mapRef = WeakReference(mapView)
    }

    internal fun detach() {
        mapRef?.clear()
        mapRef = null
    }

    fun zoomIn() {
        mapRef?.get()?.controller?.zoomIn()
    }

    fun zoomOut() {
        mapRef?.get()?.controller?.zoomOut()
    }

    fun recenter(target: GeoPoint? = null) {
        val map = mapRef?.get() ?: return
        val dest = target ?: GeoPoint(ObrenovacGeo.CENTER_LAT, ObrenovacGeo.CENTER_LON)
        map.mapOrientation = 0f
        map.controller.animateTo(OsmGeoPoint(dest.lat, dest.lon), DEFAULT_ZOOM, 350L)
    }

    fun focusOn(target: GeoPoint, zoom: Double = FOCUS_ZOOM) {
        val map = mapRef?.get() ?: return
        map.mapOrientation = 0f
        map.controller.animateTo(OsmGeoPoint(target.lat, target.lon), zoom.coerceIn(MIN_ZOOM, MAX_ZOOM), 350L)
    }

    fun followTo(target: GeoPoint) {
        val map = mapRef?.get() ?: return
        map.mapOrientation = 0f
        map.controller.animateTo(OsmGeoPoint(target.lat, target.lon), map.zoomLevelDouble, 450L)
    }

    companion object {
        const val DEFAULT_ZOOM = 15.2
        const val FOCUS_ZOOM = 16.8
        const val MIN_ZOOM = 11.5
        const val MAX_ZOOM = 19.5
    }
}

@Composable
fun ObrenovacRadarMap(
    reports: List<TrafficReport>,
    selectedReportId: String?,
    userLocation: GeoPoint?,
    pendingTapCoords: GeoPoint?,
    driverDots: List<GeoPoint> = emptyList(),
    controller: MapController,
    onSelectReport: (TrafficReport?) -> Unit,
    onMapTap: (GeoPoint) -> Unit,
    onUserDraggedMap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnSelectReport by rememberUpdatedState(onSelectReport)
    val currentOnMapTap by rememberUpdatedState(onMapTap)
    val currentOnUserDraggedMap by rememberUpdatedState(onUserDraggedMap)

    // Configure osmdroid cache strictly inside app cacheDir (zero storage permissions needed)
    remember(context) {
        val config = Configuration.getInstance()
        config.userAgentValue = "${context.packageName}/1.2"
        val basePath = File(context.cacheDir, "osmdroid")
        val tileCache = File(basePath, "tiles")
        basePath.mkdirs()
        tileCache.mkdirs()
        config.osmdroidBasePath = basePath
        config.osmdroidTileCache = tileCache
        true
    }

    val darkTileFilter = remember { buildDarkRadarColorFilter() }
    val userDrawable = remember(context) { createUserLocationDrawable(context) }
    val pendingDrawable = remember(context) { createPendingPinDrawable(context) }
    val markerDrawables = remember(context) {
        buildMap {
            ReportType.entries.forEach { type ->
                put(type to false, createReportPinDrawable(context, type, isSelected = false))
                put(type to true, createReportPinDrawable(context, type, isSelected = true))
            }
        }
    }

    val mapView = remember(context) {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            setUseDataConnection(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = MapController.MIN_ZOOM
            maxZoomLevel = MapController.MAX_ZOOM
            isVerticalMapRepetitionEnabled = false
            isHorizontalMapRepetitionEnabled = false
            setScrollableAreaLimitDouble(
                BoundingBox(44.90, 20.60, 44.40, 19.80)
            )
            // Strictly North-up: no rotation overlay added, orientation locked at 0°
            mapOrientation = 0f
            overlayManager.tilesOverlay.setColorFilter(darkTileFilter)
            overlayManager.tilesOverlay.loadingBackgroundColor = VoidMidnight.toArgb()
            overlayManager.tilesOverlay.loadingLineColor = Color(0xFF1A263A).toArgb()
            setBackgroundColor(VoidMidnight.toArgb())
            clipToOutline = true

            val start = userLocation ?: GeoPoint(ObrenovacGeo.CENTER_LAT, ObrenovacGeo.CENTER_LON)
            this.controller.setZoom(MapController.DEFAULT_ZOOM)
            this.controller.setCenter(OsmGeoPoint(start.lat, start.lon))

            // Detect real manual pan without blocking osmdroid's own touch handling
            val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
            var downX = 0f
            var downY = 0f
            var dragReported = false
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.x
                        downY = event.y
                        dragReported = false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!dragReported && event.pointerCount == 1) {
                            val dx = event.x - downX
                            val dy = event.y - downY
                            if (dx * dx + dy * dy > touchSlop * touchSlop) {
                                dragReported = true
                                currentOnUserDraggedMap()
                            }
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        dragReported = false
                    }
                }
                false
            }
        }
    }

    // Center smoothly on the selected report when coming from the Live Feed
    LaunchedEffect(selectedReportId) {
        if (selectedReportId != null) {
            val target = reports.firstOrNull { it.id == selectedReportId }
            if (target != null) {
                controller.focusOn(GeoPoint(target.latitude, target.longitude), MapController.FOCUS_ZOOM)
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView, controller) {
        controller.attach(mapView)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    mapView.mapOrientation = 0f
                    mapView.onResume()
                }
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.detach()
            mapView.onDetach()
        }
    }

    AndroidView(
        factory = { ctx ->
            (mapView.parent as? ViewGroup)?.removeView(mapView)
            FrameLayout(ctx).apply {
                clipChildren = true
                clipToPadding = true
                addView(
                    mapView,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }
        },
        modifier = modifier.clipToBounds(),
        update = {
            val mv = mapView
            mv.mapOrientation = 0f
            mv.overlays.clear()

            // 1. Background tap receiver (below markers so pin taps take priority)
            val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: OsmGeoPoint): Boolean {
                    currentOnMapTap(GeoPoint(p.latitude, p.longitude))
                    return true
                }

                override fun longPressHelper(p: OsmGeoPoint): Boolean = false
            })
            mv.overlays.add(eventsOverlay)

            // 2. 500m allowed map-reporting radius around user's real GPS location
            if (userLocation != null) {
                val radiusCircle = Polygon(mv).apply {
                    points = Polygon.pointsAsCircle(
                        OsmGeoPoint(userLocation.lat, userLocation.lon),
                        ObrenovacGeo.MAX_MAP_REPORT_DISTANCE_METERS
                    )
                    fillPaint.color = ClearEmerald.copy(alpha = 0.08f).toArgb()
                    outlinePaint.color = ClearEmerald.copy(alpha = 0.50f).toArgb()
                    outlinePaint.strokeWidth = 3f
                    infoWindow = null
                    setOnClickListener { _, _, eventPos ->
                        if (eventPos != null) {
                            currentOnMapTap(GeoPoint(eventPos.latitude, eventPos.longitude))
                            true
                        } else {
                            false
                        }
                    }
                }
                mv.overlays.add(radiusCircle)

                val userMarker = Marker(mv).apply {
                    position = OsmGeoPoint(userLocation.lat, userLocation.lon)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = userDrawable
                    infoWindow = null
                    setOnMarkerClickListener { _, _ ->
                        currentOnMapTap(userLocation)
                        true
                    }
                }
                mv.overlays.add(userMarker)
            }

            // 2b. Discreet, non-clickable, unlabeled dots for other active drivers (no PII)
            if (driverDots.isNotEmpty()) {
                val density = context.resources.displayMetrics.density
                val dotRadius = 3.2f * density
                val ringRadius = 4.2f * density
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = RadarCyan.copy(alpha = 0.55f).toArgb()
                    style = Paint.Style.FILL
                }
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = VoidMidnight.copy(alpha = 0.65f).toArgb()
                    style = Paint.Style.FILL
                }
                val reusablePoint = Point()
                val snapshotDots = driverDots.toList()
                val dotsOverlay = object : Overlay() {
                    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
                        if (shadow) return
                        val projection = mapView.projection ?: return
                        for (dot in snapshotDots) {
                            projection.toPixels(OsmGeoPoint(dot.lat, dot.lon), reusablePoint)
                            canvas.drawCircle(
                                reusablePoint.x.toFloat(),
                                reusablePoint.y.toFloat(),
                                ringRadius,
                                ringPaint
                            )
                            canvas.drawCircle(
                                reusablePoint.x.toFloat(),
                                reusablePoint.y.toFloat(),
                                dotRadius,
                                fillPaint
                            )
                        }
                    }
                }
                mv.overlays.add(dotsOverlay)
            }

            // 3. Pending tap indicator while ReportSheet is open for a tapped map spot
            if (pendingTapCoords != null) {
                val pendingMarker = Marker(mv).apply {
                    position = OsmGeoPoint(pendingTapCoords.lat, pendingTapCoords.lon)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = pendingDrawable
                    infoWindow = null
                }
                mv.overlays.add(pendingMarker)
            }

            // 4. Live traffic report pins (selected pin drawn last so it sits on top)
            val orderedReports = reports.sortedBy { if (it.id == selectedReportId) 1 else 0 }
            orderedReports.forEach { report ->
                val isSelected = report.id == selectedReportId
                val marker = Marker(mv).apply {
                    position = OsmGeoPoint(report.latitude, report.longitude)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = markerDrawables[report.reportType to isSelected]
                    infoWindow = null
                    setOnMarkerClickListener { _, _ ->
                        currentOnSelectReport(report)
                        true
                    }
                }
                mv.overlays.add(marker)
            }

            mv.invalidate()
        }
    )
}

/**
 * Inverts light OpenStreetMap tiles and applies a 180-degree hue rotation with a subtle
 * slate-navy lift so water stays deep blue, parks stay dark green, roads remain crisp,
 * and street names/house numbers stay easy to read in night driving mode.
 */
private fun buildDarkRadarColorFilter(): ColorMatrixColorFilter {
    val invert = ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    val hue180 = ColorMatrix(
        floatArrayOf(
            -0.574f, 1.430f, 0.144f, 0f, 0f,
            0.426f, 0.430f, 0.144f, 0f, 0f,
            0.426f, 1.430f, -0.856f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    val navyTone = ColorMatrix(
        floatArrayOf(
            0.84f, 0f, 0f, 0f, 10f,
            0f, 0.88f, 0f, 0f, 18f,
            0f, 0f, 0.96f, 0f, 30f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    invert.postConcat(hue180)
    invert.postConcat(navyTone)
    return ColorMatrixColorFilter(invert)
}

private fun createReportPinDrawable(
    context: Context,
    type: ReportType,
    isSelected: Boolean
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val sizeDp = if (isSelected) 44f else 34f
    val sizePx = (sizeDp * density).toInt()
    val cx = sizePx / 2f
    val cy = sizePx / 2f

    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    val outerRadius = if (isSelected) 18f * density else 14f * density
    val fillRadius = if (isSelected) 14.5f * density else 11.5f * density

    // Soft outer halo for contrast over dense street names
    paint.color = type.color.copy(alpha = if (isSelected) 0.35f else 0.20f).toArgb()
    canvas.drawCircle(cx, cy, cx - 1f, paint)

    // Dark bezel
    paint.color = VoidMidnight.toArgb()
    canvas.drawCircle(cx, cy, outerRadius, paint)

    // Pin fill
    paint.color = type.color.toArgb()
    canvas.drawCircle(cx, cy, fillRadius, paint)

    // White ring on selected marker
    if (isSelected) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f * density
        paint.color = android.graphics.Color.WHITE
        canvas.drawCircle(cx, cy, outerRadius, paint)
        paint.style = Paint.Style.FILL
    }

    // Crisp symbol letter
    val symbol = when (type) {
        ReportType.PATROLA -> "P"
        ReportType.RADAR -> "R"
        ReportType.KONTROLA -> "K"
        ReportType.PRESRETAC -> "!"
        ReportType.ZASTOJ -> "Z"
    }
    paint.color = VoidMidnight.toArgb()
    paint.textAlign = Paint.Align.CENTER
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    paint.textSize = (if (isSelected) 14f else 11.5f) * density
    val fm = paint.fontMetrics
    canvas.drawText(symbol, cx, cy - (fm.ascent + fm.descent) / 2f, paint)

    return BitmapDrawable(context.resources, bitmap)
}

private fun createUserLocationDrawable(context: Context): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (26f * density).toInt()
    val cx = sizePx / 2f
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    paint.color = ClearEmerald.copy(alpha = 0.28f).toArgb()
    canvas.drawCircle(cx, cx, 12f * density, paint)

    paint.color = VoidMidnight.toArgb()
    canvas.drawCircle(cx, cx, 8f * density, paint)

    paint.color = ClearEmerald.toArgb()
    canvas.drawCircle(cx, cx, 5.5f * density, paint)

    return BitmapDrawable(context.resources, bitmap)
}

private fun createPendingPinDrawable(context: Context): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (28f * density).toInt()
    val cx = sizePx / 2f
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    paint.color = RadarCyan.copy(alpha = 0.30f).toArgb()
    canvas.drawCircle(cx, cx, 13f * density, paint)

    paint.color = VoidMidnight.toArgb()
    canvas.drawCircle(cx, cx, 8.5f * density, paint)

    paint.color = RadarCyan.toArgb()
    canvas.drawCircle(cx, cx, 5.5f * density, paint)

    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 1.6f * density
    paint.color = android.graphics.Color.WHITE
    canvas.drawCircle(cx, cx, 8.5f * density, paint)

    return BitmapDrawable(context.resources, bitmap)
}
