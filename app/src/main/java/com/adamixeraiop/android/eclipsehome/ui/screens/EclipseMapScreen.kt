package com.adamixeraiop.android.eclipsehome.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.BuildConfig
import com.adamixeraiop.android.eclipsehome.core.SavedMapPlace
import com.adamixeraiop.android.eclipsehome.core.SavedPlaceCategory
import com.adamixeraiop.android.eclipsehome.ui.components.GlassCard
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.launch
import java.util.Locale

fun hasConfiguredMapsApiKey(rawKey: String = runCatching { BuildConfig.MAPS_API_KEY }.getOrDefault("")): Boolean {
    val clean = rawKey.trim()
    return clean.isNotEmpty() &&
        !clean.equals("YOUR_GOOGLE_MAPS_API_KEY", ignoreCase = true) &&
        !clean.contains("PLACEHOLDER", ignoreCase = true)
}

fun openGoogleMapsUrl(context: Context, url: String): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

fun openExternalDirections(context: Context, lat: Double, lng: Double): Boolean =
    openGoogleMapsUrl(
        context,
        "https://www.google.com/maps/dir/?api=1&destination=$lat,$lng&travelmode=driving"
    )

@Composable
fun EclipseMapScreen(
    savedPlaces: List<SavedMapPlace>,
    onSavePlace: (SavedMapPlace) -> Unit,
    onDeletePlace: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    hasLocationPermission: Boolean,
    extraBottomPadding: Dp = 96.dp,
    modifier: Modifier = Modifier
) {
    BetaOpenStreetMapView(
        savedPlaces = savedPlaces,
        onSavePlace = onSavePlace,
        onDeletePlace = onDeletePlace,
        onShowMessage = onShowMessage,
        extraBottomPadding = extraBottomPadding,
        modifier = modifier
    )
    return
    val context = LocalContext.current
    val palette = EclipseTheme.palette
    val scope = rememberCoroutineScope()
    val hasMapsKey = remember { hasConfiguredMapsApiKey() }

    var isTrafficEnabled by remember { mutableStateOf(false) }
    var isTransitEnabled by remember { mutableStateOf(false) }
    var isSatelliteEnabled by remember { mutableStateOf(false) }
    var isPlacesExpanded by remember { mutableStateOf(true) }
    var pendingPinCoords by remember { mutableStateOf<LatLng?>(null) }
    var showAddPlaceDialog by remember { mutableStateOf(false) }
    var selectedPlace by remember { mutableStateOf<SavedMapPlace?>(null) }

    val homePlace = remember(savedPlaces) { savedPlaces.firstOrNull { it.category == SavedPlaceCategory.HOME } }
    val workPlace = remember(savedPlaces) { savedPlaces.firstOrNull { it.category == SavedPlaceCategory.WORK } }
    val initialCenter = remember(homePlace) {
        homePlace?.let { LatLng(it.latitude, it.longitude) } ?: LatLng(20.0, 0.0)
    }
    val initialZoom = if (homePlace != null) 12f else 2f

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(initialCenter, initialZoom)
    }

    val glassSurfaceColor = palette.sheetSurface.copy(alpha = if (palette.isDark) 0.86f else 0.92f)
    val glassBorderColor = if (palette.isDark) Color.White.copy(alpha = 0.22f) else palette.hairline

    // On Android Google Maps SDK, Transit lines/stations are styled via MapStyleOptions
    val transitMapStyle = remember(isTransitEnabled) {
        if (isTransitEnabled) {
            MapStyleOptions(
                """
                [
                  {"featureType":"transit","elementType":"all","stylers":[{"visibility":"on"}]},
                  {"featureType":"transit.line","elementType":"geometry","stylers":[{"visibility":"on"},{"color":"#00b4d8"},{"weight":3}]},
                  {"featureType":"transit.station","elementType":"labels.icon","stylers":[{"visibility":"on"},{"saturation":40}]},
                  {"featureType":"transit.station","elementType":"labels.text.fill","stylers":[{"color":"#023e8a"}]}
                ]
                """.trimIndent()
            )
        } else {
            MapStyleOptions(
                """
                [
                  {"featureType":"transit.line","elementType":"geometry","stylers":[{"visibility":"off"}]}
                ]
                """.trimIndent()
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("eclipse_map_screen")
    ) {
        if (hasMapsKey) {
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
                properties = MapProperties(
                    mapType = if (isSatelliteEnabled) MapType.HYBRID else MapType.NORMAL,
                    isTrafficEnabled = isTrafficEnabled,
                    isMyLocationEnabled = hasLocationPermission,
                    mapStyleOptions = if (!isSatelliteEnabled) transitMapStyle else null
                ),
                uiSettings = MapUiSettings(
                    zoomControlsEnabled = false,
                    compassEnabled = true,
                    myLocationButtonEnabled = hasLocationPermission,
                    mapToolbarEnabled = true,
                    zoomGesturesEnabled = true,
                    scrollGesturesEnabled = true,
                    tiltGesturesEnabled = true,
                    rotationGesturesEnabled = true
                ),
                onMapLongClick = { latLng ->
                    pendingPinCoords = latLng
                    showAddPlaceDialog = true
                }
            ) {
                savedPlaces.forEach { place ->
                    val state = remember(place.id, place.latitude, place.longitude) {
                        MarkerState(position = LatLng(place.latitude, place.longitude))
                    }
                    Marker(
                        state = state,
                        title = place.label,
                        snippet = place.notes.ifBlank { place.category.label },
                        onClick = {
                            selectedPlace = place
                            false
                        }
                    )
                }
            }
        } else {
            // Safe setup card when MAPS_API_KEY is not configured in Secrets yet
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.backdropMid)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("eclipse_map_setup_card")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = "Eclipse Map",
                            tint = palette.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Eclipse Map (Google Maps)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Add your Google Maps API key as MAPS_API_KEY in the AI Studio Secrets panel to show the embedded world map with Traffic, Transit, and Satellite layers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    pendingPinCoords = homePlace?.let { LatLng(it.latitude, it.longitude) } ?: LatLng(37.7749, -122.4194)
                                    showAddPlaceDialog = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("eclipse_map_add_pin_fallback_btn")
                            ) {
                                Text("Add Pin")
                            }
                            OutlinedButton(
                                onClick = {
                                    val target = homePlace ?: workPlace
                                    val url = if (target != null) {
                                        "https://www.google.com/maps/@${target.latitude},${target.longitude},14z"
                                    } else {
                                        "https://www.google.com/maps"
                                    }
                                    if (!openGoogleMapsUrl(context, url)) {
                                        onShowMessage("Google Maps app or browser is unavailable.")
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("eclipse_map_open_gmaps_btn")
                            ) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open Maps")
                            }
                        }
                    }
                }
            }
        }

        // Top floating liquid-glass header & quick jump chips
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(10.dp, RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(glassSurfaceColor)
                    .border(1.dp, glassBorderColor, RoundedCornerShape(24.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Map,
                        contentDescription = "Eclipse Map",
                        tint = palette.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Eclipse Map",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = if (hasMapsKey) "Google Maps • Long-press to drop a house pin" else "Google Maps ready • awaiting MAPS_API_KEY",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = {
                        pendingPinCoords = cameraPositionState.position.target
                        showAddPlaceDialog = true
                    },
                    modifier = Modifier.testTag("eclipse_map_add_pin_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddLocationAlt,
                        contentDescription = "Add saved place",
                        tint = palette.primary
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MapQuickChip(
                    label = "Home",
                    icon = Icons.Rounded.Home,
                    selected = homePlace != null && selectedPlace?.id == homePlace.id,
                    glassColor = glassSurfaceColor,
                    borderColor = glassBorderColor,
                    onClick = {
                        if (homePlace != null) {
                            selectedPlace = homePlace
                            if (hasMapsKey) {
                                scope.launch {
                                    cameraPositionState.animate(
                                        CameraUpdateFactory.newLatLngZoom(
                                            LatLng(homePlace.latitude, homePlace.longitude),
                                            15f
                                        )
                                    )
                                }
                            }
                        } else {
                            onShowMessage("Tap + or long-press Eclipse Map to save your Home pin.")
                        }
                    },
                    testTag = "eclipse_map_chip_home"
                )
                MapQuickChip(
                    label = "Work",
                    icon = Icons.Rounded.Work,
                    selected = workPlace != null && selectedPlace?.id == workPlace.id,
                    glassColor = glassSurfaceColor,
                    borderColor = glassBorderColor,
                    onClick = {
                        if (workPlace != null) {
                            selectedPlace = workPlace
                            if (hasMapsKey) {
                                scope.launch {
                                    cameraPositionState.animate(
                                        CameraUpdateFactory.newLatLngZoom(
                                            LatLng(workPlace.latitude, workPlace.longitude),
                                            15f
                                        )
                                    )
                                }
                            }
                        } else {
                            onShowMessage("Tap + or long-press Eclipse Map to save your Work pin.")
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
                        if (hasMapsKey) {
                            scope.launch {
                                cameraPositionState.animate(
                                    CameraUpdateFactory.newLatLngZoom(LatLng(20.0, 0.0), 2f)
                                )
                            }
                        }
                    },
                    testTag = "eclipse_map_chip_world"
                )
            }
        }

        // Right-edge floating liquid-glass layer toggles
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp, bottom = 72.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FloatingMapLayerButton(
                icon = Icons.Rounded.Traffic,
                contentDescription = "Toggle Traffic layer",
                active = isTrafficEnabled,
                glassColor = glassSurfaceColor,
                borderColor = glassBorderColor,
                activeColor = palette.primary,
                onClick = { isTrafficEnabled = !isTrafficEnabled },
                testTag = "eclipse_map_toggle_traffic"
            )
            FloatingMapLayerButton(
                icon = Icons.Rounded.DirectionsTransit,
                contentDescription = "Toggle Transit layer",
                active = isTransitEnabled,
                glassColor = glassSurfaceColor,
                borderColor = glassBorderColor,
                activeColor = EmeraldSafe,
                onClick = { isTransitEnabled = !isTransitEnabled },
                testTag = "eclipse_map_toggle_transit"
            )
            FloatingMapLayerButton(
                icon = Icons.Rounded.SatelliteAlt,
                contentDescription = "Toggle Satellite layer",
                active = isSatelliteEnabled,
                glassColor = glassSurfaceColor,
                borderColor = glassBorderColor,
                activeColor = AmberWarning,
                onClick = { isSatelliteEnabled = !isSatelliteEnabled },
                testTag = "eclipse_map_toggle_satellite"
            )
        }

        // Bottom collapsible liquid-glass Saved Places sheet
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
                        text = "No saved pins yet. Long-press Eclipse Map or tap + to add Home, Work, or favorite smart-house locations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 160.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 6.dp),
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
                                        if (hasMapsKey) {
                                            scope.launch {
                                                cameraPositionState.animate(
                                                    CameraUpdateFactory.newLatLngZoom(
                                                        LatLng(place.latitude, place.longitude),
                                                        15f
                                                    )
                                                )
                                            }
                                        }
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
                                        if (!openExternalDirections(context, place.latitude, place.longitude)) {
                                            onShowMessage("No maps app available to open directions.")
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
        }
    }

    if (showAddPlaceDialog) {
        val seed = pendingPinCoords ?: cameraPositionState.position.target
        AddSavedPlaceDialog(
            initialLat = seed.latitude,
            initialLng = seed.longitude,
            onSave = { place ->
                onSavePlace(place)
                selectedPlace = place
                if (hasMapsKey) {
                    scope.launch {
                        cameraPositionState.animate(
                            CameraUpdateFactory.newLatLngZoom(
                                LatLng(place.latitude, place.longitude),
                                15f
                            )
                        )
                    }
                }
                showAddPlaceDialog = false
            },
            onDismiss = { showAddPlaceDialog = false }
        )
    }
}

@Composable
internal fun MapQuickChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    glassColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = EclipseTheme.palette
    Surface(
        shape = CircleShape,
        color = if (selected) palette.primary else glassColor,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .shadow(4.dp, CircleShape)
            .border(1.dp, if (selected) palette.primary else borderColor, CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) WhitePure else palette.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) WhitePure else palette.inkPrimary
            )
        }
    }
}

@Composable
internal fun FloatingMapLayerButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    glassColor: Color,
    borderColor: Color,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = EclipseTheme.palette
    Surface(
        shape = CircleShape,
        color = if (active) activeColor else glassColor,
        modifier = Modifier
            .size(48.dp)
            .shadow(6.dp, CircleShape)
            .border(1.dp, if (active) activeColor else borderColor, CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) WhitePure else palette.inkPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
internal fun AddSavedPlaceDialog(
    initialLat: Double,
    initialLng: Double,
    onSave: (SavedMapPlace) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    var label by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(SavedPlaceCategory.HOME) }
    var latText by remember { mutableStateOf(String.format(Locale.US, "%.5f", initialLat)) }
    var lngText by remember { mutableStateOf(String.format(Locale.US, "%.5f", initialLng)) }
    var notes by remember { mutableStateOf("") }

    val parsedLat = latText.trim().toDoubleOrNull()
    val parsedLng = lngText.trim().toDoubleOrNull()
    val isValid = parsedLat != null && parsedLat in -90.0..90.0 &&
        parsedLng != null && parsedLng in -180.0..180.0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.sheetSurface,
        icon = { Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, tint = palette.primary) },
        title = {
            Text(
                text = "Save Eclipse Map Pin",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.inkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SavedPlaceCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primary.copy(alpha = 0.22f),
                                selectedLabelColor = palette.primary
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Pin name") },
                    placeholder = { Text(category.label) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("eclipse_map_pin_label_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        label = { Text("Lat") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = { lngText = it },
                        label = { Text("Lng") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isValid && parsedLat != null && parsedLng != null) {
                        onSave(
                            SavedMapPlace(
                                label = label.ifBlank { category.label },
                                category = category,
                                latitude = parsedLat,
                                longitude = parsedLng,
                                notes = notes
                            )
                        )
                    }
                },
                enabled = isValid,
                modifier = Modifier.heightIn(min = 48.dp).testTag("eclipse_map_pin_save_btn")
            ) {
                Text("Save Pin")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = palette.inkSecondary)
            }
        }
    )
}
