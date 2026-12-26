package com.adamixeraiop.android.eclipsehome.ui.screens

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.adamixeraiop.android.eclipsehome.core.SavedMapPlace
import com.adamixeraiop.android.eclipsehome.core.SavedPlaceCategory
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.SolarGold
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File
import java.util.Locale

private enum class OsmLayerStyle {
    STANDARD,
    TOPO,
    DARK
}

private fun configureOsmdroidZeroPermission(context: Context) {
    val osmBase = File(context.cacheDir, "osmdroid").apply { mkdirs() }
    val osmTiles = File(osmBase, "tiles").apply { mkdirs() }
    val config = Configuration.getInstance()
    config.userAgentValue = context.packageName
    config.osmdroidBasePath = osmBase
    config.osmdroidTileCache = osmTiles
}

private fun buildDarkTileColorFilter(): ColorMatrixColorFilter {
    val matrix = ColorMatrix(
        floatArrayOf(
            -0.88f, 0f, 0f, 0f, 232f,
            0f, -0.88f, 0f, 0f, 236f,
            0f, 0f, -0.85f, 0f, 245f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    return ColorMatrixColorFilter(matrix)
}

@Composable
internal fun BetaOpenStreetMapView(
    savedPlaces: List<SavedMapPlace>,
    onSavePlace: (SavedMapPlace) -> Unit,
    onDeletePlace: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    extraBottomPadding: Dp = 96.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = EclipseTheme.palette

    var layerStyle by remember(palette.isDark) {
        mutableStateOf(if (palette.isDark) OsmLayerStyle.DARK else OsmLayerStyle.STANDARD)
    }
    var isPlacesExpanded by remember { mutableStateOf(true) }
    var pendingPinPoint by remember { mutableStateOf<GeoPoint?>(null) }
    var showAddPlaceDialog by remember { mutableStateOf(false) }
    var selectedPlace by remember { mutableStateOf<SavedMapPlace?>(null) }

    val homePlace = remember(savedPlaces) { savedPlaces.firstOrNull { it.category == SavedPlaceCategory.HOME } }
    val workPlace = remember(savedPlaces) { savedPlaces.firstOrNull { it.category == SavedPlaceCategory.WORK } }
    val initialCenter = remember(homePlace) {
        homePlace?.let { GeoPoint(it.latitude, it.longitude) } ?: GeoPoint(20.0, 0.0)
    }
    val initialZoom = if (homePlace != null) 13.0 else 2.5

    val mapView = remember(context) {
        configureOsmdroidZeroPermission(context)
        MapView(context).apply {
            setMultiTouchControls(true)
            setTileSource(TileSourceFactory.MAPNIK)
            controller.setZoom(initialZoom)
            controller.setCenter(initialCenter)
            minZoomLevel = 2.0
            maxZoomLevel = 19.0
        }
    }

    val darkFilter = remember { buildDarkTileColorFilter() }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    val glassSurfaceColor = palette.sheetSurface.copy(alpha = if (palette.isDark) 0.88f else 0.94f)
    val glassBorderColor = if (palette.isDark) Color.White.copy(alpha = 0.22f) else palette.hairline

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("eclipse_map_screen")
    ) {
        AndroidView(
            factory = { mapView },
            update = { view ->
                val targetSource = when (layerStyle) {
                    OsmLayerStyle.TOPO -> TileSourceFactory.OpenTopo
                    OsmLayerStyle.STANDARD, OsmLayerStyle.DARK -> TileSourceFactory.MAPNIK
                }
                if (view.tileProvider.tileSource != targetSource) {
                    view.setTileSource(targetSource)
                }
                view.overlayManager.tilesOverlay.setColorFilter(
                    if (layerStyle == OsmLayerStyle.DARK) darkFilter else null
                )

                view.overlays.clear()
                view.overlays.add(
                    MapEventsOverlay(
                        object : MapEventsReceiver {
                            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean = false
                            override fun longPressHelper(p: GeoPoint?): Boolean {
                                if (p != null) {
                                    pendingPinPoint = p
                                    showAddPlaceDialog = true
                                }
                                return true
                            }
                        }
                    )
                )
                savedPlaces.forEach { place ->
                    val marker = Marker(view).apply {
                        position = GeoPoint(place.latitude, place.longitude)
                        title = place.label
                        snippet = place.notes.ifBlank { place.category.label }
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        setOnMarkerClickListener { clicked, _ ->
                            selectedPlace = place
                            clicked.showInfoWindow()
                            view.controller.animateTo(clicked.position, 15.0, 400L)
                            true
                        }
                    }
                    view.overlays.add(marker)
                }
                view.invalidate()
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("eclipse_osm_map_view")
        )

        // Top quick-jump chips
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MapQuickChip(
                label = "Home",
                icon = Icons.Rounded.Home,
                selected = selectedPlace?.category == SavedPlaceCategory.HOME,
                glassColor = glassSurfaceColor,
                borderColor = glassBorderColor,
                onClick = {
                    val target = homePlace
                    if (target != null) {
                        selectedPlace = target
                        mapView.controller.animateTo(GeoPoint(target.latitude, target.longitude), 15.0, 450L)
                    } else {
                        pendingPinPoint = mapView.mapCenter as? GeoPoint ?: initialCenter
                        showAddPlaceDialog = true
                    }
                },
                testTag = "eclipse_map_chip_home"
            )
            MapQuickChip(
                label = "Work",
                icon = Icons.Rounded.Work,
                selected = selectedPlace?.category == SavedPlaceCategory.WORK,
                glassColor = glassSurfaceColor,
                borderColor = glassBorderColor,
                onClick = {
                    val target = workPlace
                    if (target != null) {
                        selectedPlace = target
                        mapView.controller.animateTo(GeoPoint(target.latitude, target.longitude), 15.0, 450L)
                    } else {
                        pendingPinPoint = mapView.mapCenter as? GeoPoint ?: initialCenter
                        showAddPlaceDialog = true
                    }
                },
                testTag = "eclipse_map_chip_work"
            )
            MapQuickChip(
                label = "World",
                icon = Icons.Rounded.Public,
                selected = false,
                glassColor = glassSurfaceColor,
                borderColor = glassBorderColor,
                onClick = {
                    selectedPlace = null
                    mapView.controller.animateTo(GeoPoint(20.0, 0.0), 2.5, 450L)
                },
                testTag = "eclipse_map_chip_world"
            )
            MapQuickChip(
                label = "Add Pin",
                icon = Icons.Rounded.AddLocationAlt,
                selected = false,
                glassColor = glassSurfaceColor,
                borderColor = glassBorderColor,
                onClick = {
                    pendingPinPoint = mapView.mapCenter as? GeoPoint ?: initialCenter
                    showAddPlaceDialog = true
                },
                testTag = "eclipse_map_chip_add_pin"
            )
        }

        // Right-side OpenStreetMap layer controls
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FloatingMapLayerButton(
                icon = Icons.Rounded.Map,
                contentDescription = "Standard OpenStreetMap layer",
                active = layerStyle == OsmLayerStyle.STANDARD,
                glassColor = glassSurfaceColor,
                borderColor = glassBorderColor,
                activeColor = palette.primary,
                onClick = { layerStyle = OsmLayerStyle.STANDARD },
                testTag = "eclipse_osm_layer_standard"
            )
            FloatingMapLayerButton(
                icon = Icons.Rounded.Terrain,
                contentDescription = "OpenTopo map layer",
                active = layerStyle == OsmLayerStyle.TOPO,
                glassColor = glassSurfaceColor,
                borderColor = glassBorderColor,
                activeColor = EmeraldSafe,
                onClick = { layerStyle = OsmLayerStyle.TOPO },
                testTag = "eclipse_osm_layer_topo"
            )
            FloatingMapLayerButton(
                icon = Icons.Rounded.DarkMode,
                contentDescription = "Dark map layer",
                active = layerStyle == OsmLayerStyle.DARK,
                glassColor = glassSurfaceColor,
                borderColor = glassBorderColor,
                activeColor = SolarGold,
                onClick = { layerStyle = OsmLayerStyle.DARK },
                testTag = "eclipse_osm_layer_dark"
            )
        }

        // Bottom collapsible Saved Places sheet with OpenStreetMap attribution
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = extraBottomPadding)
                .shadow(12.dp, RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(glassSurfaceColor)
                .border(1.dp, glassBorderColor, RoundedCornerShape(24.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { isPlacesExpanded = !isPlacesExpanded }
                    .testTag("eclipse_map_places_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bookmark,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Saved Places (${savedPlaces.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                }
                Icon(
                    imageVector = if (isPlacesExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                    contentDescription = if (isPlacesExpanded) "Collapse saved places" else "Expand saved places",
                    tint = palette.inkSecondary
                )
            }

            AnimatedVisibility(visible = isPlacesExpanded) {
                if (savedPlaces.isEmpty()) {
                    Text(
                        text = "No saved pins yet. Long-press Eclipse Map (OpenStreetMap) or tap Add Pin to save Home, Work, or favorite locations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 160.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(savedPlaces, key = { it.id }) { place ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.cardColor.copy(alpha = 0.7f))
                                    .clickable {
                                        selectedPlace = place
                                        mapView.controller.animateTo(
                                            GeoPoint(place.latitude, place.longitude),
                                            15.0,
                                            420L
                                        )
                                    }
                                    .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val icon = when (place.category) {
                                    SavedPlaceCategory.HOME -> Icons.Rounded.Home
                                    SavedPlaceCategory.WORK -> Icons.Rounded.Work
                                    SavedPlaceCategory.FAVORITE -> Icons.Rounded.Bookmark
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = place.category.label,
                                    tint = palette.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = place.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${place.category.label} • ${String.format(Locale.US, "%.4f, %.4f", place.latitude, place.longitude)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val osmUrl = "https://www.openstreetmap.org/directions?to=${place.latitude},${place.longitude}"
                                        if (!openGoogleMapsUrl(context, osmUrl)) {
                                            onShowMessage("No browser or maps app available for directions.")
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Directions,
                                        contentDescription = "Directions to ${place.label}",
                                        tint = EmeraldSafe
                                    )
                                }
                                IconButton(onClick = { onDeletePlace(place.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove ${place.label}",
                                        tint = palette.inkSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "© OpenStreetMap contributors",
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkSecondary.copy(alpha = 0.78f),
                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
            )
        }
    }

    if (showAddPlaceDialog) {
        val seed = pendingPinPoint ?: (mapView.mapCenter as? GeoPoint) ?: initialCenter
        AddSavedPlaceDialog(
            initialLat = seed.latitude,
            initialLng = seed.longitude,
            onSave = { place ->
                onSavePlace(place)
                selectedPlace = place
                mapView.controller.animateTo(GeoPoint(place.latitude, place.longitude), 15.0, 420L)
                showAddPlaceDialog = false
            },
            onDismiss = { showAddPlaceDialog = false }
        )
    }
}
