package com.music.bitchord.feature.library.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.ui.icons.BitChordIcons
import coil3.compose.AsyncImage
import dev.chrisbanes.haze.HazeState

/**
 * Grid presentation card for the user's Favorites collection.
 */
@Composable
fun LibraryFavoritesCard(
    songCount: Int,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    useStarIcon: Boolean = false,
    showPlayButton: Boolean = true,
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
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        color = Color.Transparent,
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFE91E63),
                                Color(0xFF8E24AA),
                                Color(0xFF3F51B5),
                            ),
                        ),
                    ),
            ) {
                if (!customCoverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = customCoverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.12f)))
                } else {
                    Icon(
                        imageVector = if (useStarIcon) BitChordIcons.StarFilled else BitChordIcons.HeartFilled,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.95f),
                        modifier = Modifier
                            .size(52.dp)
                            .align(Alignment.Center),
                    )
                }

                if (showPlayButton && songCount > 0) {
                    IconButton(
                        onClick = onPlay,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(40.dp),
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.55f),
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.shuffle),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (!customLogoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = customLogoUrl,
                            contentDescription = stringResource(R.string.favorites),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.widthIn(max = 150.dp).height(28.dp),
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.favorites),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface,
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

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "$songCount ${if (songCount == 1) "song" else "songs"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
