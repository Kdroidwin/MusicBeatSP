package com.music.bitchord.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaController
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.feature.localsearch.ui.components.LocalSearchField
import com.music.bitchord.playback.beginRadioQueue
import com.music.bitchord.playback.playSongs
import com.music.bitchord.radio.data.WorldRadioCity
import com.music.bitchord.radio.data.WorldRadioMap
import com.music.bitchord.radio.data.WorldRadioPoint
import com.music.bitchord.radio.data.WorldRadioRepository
import com.music.bitchord.radio.data.WorldRadioStation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
internal fun WorldRadioScreen(
    controller: MediaController?,
    currentSong: Song?,
    isPlaying: Boolean,
    contentPadding: PaddingValues,
    networkUnavailable: Boolean,
    onChangeService: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var geography by remember { mutableStateOf<WorldRadioMap?>(null) }
    var geographyFailed by remember { mutableStateOf(false) }
    var cityQuery by remember { mutableStateOf("") }
    var selectedCity by remember { mutableStateOf<WorldRadioCity?>(null) }
    var stations by remember { mutableStateOf<List<WorldRadioStation>>(emptyList()) }
    var stationsLoading by remember { mutableStateOf(false) }
    var stationsFailed by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var startingStationId by remember { mutableStateOf<String?>(null) }
    val currentStationId = currentSong?.takeIf { it.videoId.startsWith("worldradio:") }
        ?.videoId?.removePrefix("worldradio:")

    LaunchedEffect(Unit) {
        try {
            geography = withContext(Dispatchers.IO) { WorldRadioRepository.geography(context) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            geographyFailed = true
        }
    }
    LaunchedEffect(selectedCity?.id, networkUnavailable, refreshKey) {
        val city = selectedCity ?: run {
            stations = emptyList()
            return@LaunchedEffect
        }
        if (networkUnavailable) {
            stations = emptyList()
            stationsFailed = true
            stationsLoading = false
            return@LaunchedEffect
        }
        stationsLoading = true
        stationsFailed = false
        val result = try {
            WorldRadioRepository.stations(city)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        if (result == null) {
            stations = emptyList()
            stationsFailed = true
        } else {
            stations = result
        }
        stationsLoading = false
    }

    val cityMatches = remember(geography, cityQuery) {
        geography?.let { WorldRadioRepository.searchCities(it, cityQuery) }.orEmpty()
    }
    val popularCities = remember(geography) {
        geography?.cities.orEmpty()
            .asSequence()
            .filter { it.stationCount > 0 }
            .sortedByDescending { it.stationCount }
            .take(6)
            .toList()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "world-radio-header") {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.radio_service_world_radio), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = stringResource(R.string.world_radio_choose_city),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = onChangeService) {
                        Icon(Icons.Rounded.Radio, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.radio_change_service))
                    }
                }
                LocalSearchField(
                    query = cityQuery,
                    onQueryChange = { cityQuery = it },
                    onSearch = {},
                    placeholder = stringResource(R.string.world_radio_search_city),
                )
                if (networkUnavailable) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(
                            stringResource(R.string.radio_offline_unavailable),
                            modifier = Modifier.padding(14.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (geography != null) {
                    WorldRadioGlobe(
                        map = geography!!,
                        selectedCity = selectedCity,
                        onCitySelected = { city ->
                            selectedCity = city
                            cityQuery = city.name
                        },
                    )
                } else if (!geographyFailed) {
                    Box(Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    Text(stringResource(R.string.world_radio_map_error), color = MaterialTheme.colorScheme.error)
                }
                val cityChoices = if (cityQuery.trim().length >= 2) cityMatches else popularCities
                if (cityChoices.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(cityChoices, key = { it.id }) { city ->
                            FilterChip(
                                selected = selectedCity?.id == city.id,
                                onClick = { selectedCity = city; cityQuery = city.name },
                                label = {
                                    Text(
                                        "${city.name} · ${WorldRadioRepository.countryName(city.countryCode)}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(),
                            )
                        }
                    }
                }
                selectedCity?.let { city ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.world_radio_city_country, city.name, WorldRadioRepository.countryName(city.countryCode)),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                stringResource(R.string.world_radio_station_count, stations.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { refreshKey++ }, enabled = !networkUnavailable && !stationsLoading) {
                            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.radio_onsen_refresh))
                        }
                    }
                }
                if (currentSong?.videoId?.startsWith("worldradio:") == true) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Radio, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.radio_now_playing), style = MaterialTheme.typography.labelMedium)
                                Text(currentSong.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                            }
                            Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                        }
                    }
                }
            }
        }
        when {
            selectedCity == null -> item(key = "world-radio-prompt") {
                Text(
                    stringResource(R.string.world_radio_select_city_hint),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            stationsLoading -> item(key = "world-radio-loading") {
                Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            stationsFailed -> item(key = "world-radio-error") {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.world_radio_load_error), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { refreshKey++ }, enabled = !networkUnavailable) { Text(stringResource(R.string.retry)) }
                }
            }
            stations.isEmpty() -> item(key = "world-radio-empty") {
                Text(
                    stringResource(R.string.world_radio_no_stations),
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> items(stations, key = { "world-radio-${it.uuid}" }) { station ->
                WorldRadioStationRow(
                    station = station,
                    isPlaying = isPlaying && station.uuid == currentStationId,
                    isStarting = startingStationId == station.uuid,
                    onClick = {
                        if (station.uuid == currentStationId && controller != null) {
                            if (isPlaying) controller.pause() else controller.play()
                        } else if (networkUnavailable) {
                            Toast.makeText(context, R.string.radio_offline_unavailable, Toast.LENGTH_SHORT).show()
                        } else if (controller == null) {
                            Toast.makeText(context, R.string.radio_play_failed, Toast.LENGTH_SHORT).show()
                        } else {
                            scope.launch {
                                startingStationId = station.uuid
                                runCatching {
                                    val activeController = controller
                                    activeController.beginRadioQueue()
                                    activeController.playSongs(
                                        listOf(
                                            Song(
                                                videoId = "worldradio:${station.uuid}",
                                                title = station.name,
                                                artist = selectedCity?.let {
                                                    context.getString(R.string.world_radio_station_artist, it.name, WorldRadioRepository.countryName(it.countryCode))
                                                } ?: context.getString(R.string.radio_service_world_radio),
                                                thumbnailUrl = station.faviconUrl,
                                                radioName = station.name,
                                                isLiveRadio = true,
                                                radioStreamUrl = station.streamUrl,
                                                radioStreamIsHls = station.hls,
                                                radioStreamMimeType = station.mimeType,
                                            ),
                                        ),
                                        0,
                                    )
                                    scope.launch { WorldRadioRepository.reportPlay(station.uuid) }
                                }.onFailure {
                                    Toast.makeText(context, R.string.radio_play_failed, Toast.LENGTH_LONG).show()
                                }
                                startingStationId = null
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun WorldRadioStationRow(
    station: WorldRadioStation,
    isPlaying: Boolean,
    isStarting: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (station.faviconUrl != null) {
                AsyncImage(
                    model = station.faviconUrl,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
                )
            } else {
                Box(
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Radio, contentDescription = null) }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(station.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                val detail = listOfNotNull(
                    station.codec.takeIf(String::isNotBlank),
                    station.bitrate.takeIf { it > 0 }?.let { "$it kbps" },
                    station.tags.split(',').firstOrNull()?.trim()?.takeIf(String::isNotBlank),
                ).joinToString(" · ")
                if (detail.isNotBlank()) {
                    Text(detail, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (isStarting) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun WorldRadioGlobe(
    map: WorldRadioMap,
    selectedCity: WorldRadioCity?,
    onCitySelected: (WorldRadioCity) -> Unit,
) {
    var centerLatitude by remember(map) { mutableFloatStateOf(18f) }
    var centerLongitude by remember(map) { mutableFloatStateOf(0f) }
    LaunchedEffect(map, selectedCity?.id) {
        selectedCity?.let { city ->
            centerLatitude = city.latitude.toFloat() / map.scale
            centerLongitude = city.longitude.toFloat() / map.scale
        }
    }
    val activeCities = remember(map) { map.cities.filter { it.stationCount > 0 } }
    val colors = MaterialTheme.colorScheme
    Canvas(
        modifier = Modifier.fillMaxWidth().height(260.dp)
            .pointerInput(map) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val factor = 145f / min(size.width, size.height).toFloat().coerceAtLeast(1f)
                    centerLongitude = (centerLongitude - dragAmount.x * factor).coerceIn(-360f, 360f)
                    centerLatitude = (centerLatitude + dragAmount.y * factor).coerceIn(-75f, 75f)
                }
            }
            .pointerInput(map, centerLatitude, centerLongitude) {
                detectTapGestures { tap ->
                    val radius = min(size.width, size.height).toFloat() * 0.45f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val nearest = activeCities.asSequence()
                        .mapNotNull { city -> project(city, map.scale, center, radius, centerLatitude, centerLongitude)?.let { city to it } }
                        .minByOrNull { (_, point) -> (point.x - tap.x) * (point.x - tap.x) + (point.y - tap.y) * (point.y - tap.y) }
                    val maxDistance = 28.dp.toPx()
                    if (nearest != null) {
                        val dx = nearest.second.x - tap.x
                        val dy = nearest.second.y - tap.y
                        if (dx * dx + dy * dy <= maxDistance * maxDistance) onCitySelected(nearest.first)
                    }
                }
            },
    ) {
        val diameter = min(size.width, size.height) * 0.9f
        val radius = diameter / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val globe = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius)) }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.primary.copy(alpha = 0.23f), colors.surfaceVariant, colors.surface),
                center = Offset(center.x - radius * 0.28f, center.y - radius * 0.38f),
                radius = radius * 1.55f,
            ),
            radius = radius,
            center = center,
        )
        clipPath(globe) {
            val coastlineColor = colors.primary.copy(alpha = 0.5f)
            map.coastline.forEach { line ->
                var previous: Offset? = null
                line.forEach { point ->
                    val projected = project(point, map.scale, center, radius, centerLatitude, centerLongitude)
                    if (projected != null && previous != null) {
                        drawLine(coastlineColor, previous, projected, strokeWidth = 1.3f)
                    }
                    previous = projected
                }
            }
            activeCities.forEach { city ->
                val point = project(city, map.scale, center, radius, centerLatitude, centerLongitude) ?: return@forEach
                val selected = city.id == selectedCity?.id
                drawCircle(
                    color = if (selected) colors.tertiary else colors.primary.copy(alpha = 0.82f),
                    radius = if (selected) 5.5.dp.toPx() else 2.5.dp.toPx(),
                    center = point,
                )
            }
        }
        drawCircle(
            color = colors.primary.copy(alpha = 0.42f),
            radius = radius,
            center = center,
            style = Stroke(width = 1.2.dp.toPx()),
        )
    }
}

private fun project(
    city: WorldRadioCity,
    scale: Int,
    center: Offset,
    radius: Float,
    centerLatitude: Float,
    centerLongitude: Float,
): Offset? = project(
    WorldRadioPoint(city.longitude.toFloat(), city.latitude.toFloat()),
    scale,
    center,
    radius,
    centerLatitude,
    centerLongitude,
)

private fun project(
    point: WorldRadioPoint,
    scale: Int,
    center: Offset,
    radius: Float,
    centerLatitude: Float,
    centerLongitude: Float,
): Offset? {
    val lat = (point.latitude / scale) * PI.toFloat() / 180f
    val lonDelta = ((point.longitude / scale) - centerLongitude) * PI.toFloat() / 180f
    val lat0 = centerLatitude * PI.toFloat() / 180f
    val visibility = sin(lat0) * sin(lat) + cos(lat0) * cos(lat) * cos(lonDelta)
    if (visibility < 0f) return null
    val x = cos(lat) * sin(lonDelta)
    val y = cos(lat0) * sin(lat) - sin(lat0) * cos(lat) * cos(lonDelta)
    return Offset(center.x + radius * x, center.y - radius * y)
}
