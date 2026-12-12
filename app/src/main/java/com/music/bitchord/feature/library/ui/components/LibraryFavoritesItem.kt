package com.music.bitchord.feature.library.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.ui.icons.BitChordIcons
import coil3.compose.AsyncImage
import dev.chrisbanes.haze.HazeState

/**
 * List row presentation for the user's Favorites collection.
 */
@Composable
fun LibraryFavoritesItem(
    songCount: Int,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    useStarIcon: Boolean = false,
    customCoverUrl: String? = null,
    customLogoUrl: String? = null,
    onChangeCover: () -> Unit = {},
    onResetCover: () -> Unit = {},
    onChangeLogo: () -> Unit = {},
    onResetLogo: () -> Unit = {},
    onExportM3u: () -> Unit = {},
    frostedOverflowMenu: Boolean = false,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFE91E63),
                                Color(0xFF8E24AA),
                                Color(0xFF3F51B5),
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (!customCoverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = customCoverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(54.dp),
                    )
                } else {
                    Icon(
                        imageVector = if (useStarIcon) BitChordIcons.StarFilled else BitChordIcons.HeartFilled,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                if (!customLogoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = customLogoUrl,
                        contentDescription = stringResource(R.string.favorites),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.widthIn(max = 180.dp).height(26.dp),
                    )
                } else {
                    Text(
                        text = stringResource(R.string.favorites),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = "$songCount ${if (songCount == 1) "song" else "songs"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (songCount > 0) {
                IconButton(onClick = onPlay) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.play),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            LibraryFavoritesActionsMenu(
                hasCover = !customCoverUrl.isNullOrBlank(),
                hasLogo = !customLogoUrl.isNullOrBlank(),
                onChangeCover = onChangeCover,
                onResetCover = onResetCover,
                onChangeLogo = onChangeLogo,
                onResetLogo = onResetLogo,
                onExportM3u = onExportM3u,
                frosted = frostedOverflowMenu,
                hazeState = hazeState,
                artworkUrl = customCoverUrl,
            )
        }
    }
}
