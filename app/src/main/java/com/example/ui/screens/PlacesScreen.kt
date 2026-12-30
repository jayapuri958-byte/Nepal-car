package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.GameCatalog
import com.example.data.NepalLocation
import com.example.data.PlayerProgressUi
import com.example.ui.theme.AlpineGoldBright
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.EverestSnow
import com.example.ui.theme.GlacierBlue
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NepalCrimson
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface
import kotlin.math.roundToInt

@Composable
fun PlacesScreen(
    progress: PlayerProgressUi,
    onSelectPlace: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(ObsidianNight, SlateSurface.copy(alpha = 0.72f), ObsidianNight))
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            // Slim Widescreen Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("places_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = EverestSnow,
                        )
                    }
                    Text(
                        text = stringResource(R.string.places_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = EverestSnow,
                    )
                }

                Surface(
                    color = SlateSurface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, SlateOutline),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("LV ${progress.level}", style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp), color = GlacierBlue)
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = AlpineGoldBright, modifier = Modifier.size(15.dp))
                        Text("${progress.totalStars} stars", style = MaterialTheme.typography.labelSmall, color = EverestSnow)
                        Text("•  6 Locations", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                    }
                }
            }

            // 2-Column 16:9 Grid for all 6 Nepal Locations
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 10.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(GameCatalog.locations, key = { it.id }) { loc ->
                    val unlocked = progress.level >= loc.requiredLevel
                    val selected = progress.selectedPlaceId == loc.id
                    val bestSec = progress.bestTimeSecondsByPlace[loc.id]
                    PlaceGridCard(
                        loc = loc,
                        unlocked = unlocked,
                        selected = selected,
                        bestSeconds = bestSec,
                        currentLevel = progress.level,
                        onClick = { if (unlocked) onSelectPlace(loc.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaceGridCard(
    loc: NepalLocation,
    unlocked: Boolean,
    selected: Boolean,
    bestSeconds: Float?,
    currentLevel: Int,
    onClick: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(loc.previewRes) else null

    Surface(
        color = SlateSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (selected) 2.2.dp else 1.dp,
            color = when {
                selected -> AlpineGoldBright
                unlocked -> SlateOutline
                else -> SlateOutline.copy(alpha = 0.4f)
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .alpha(if (unlocked) 1f else 0.68f)
            .testTag("place_card_${loc.id}")
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = unlocked, onClick = onClick),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = loc.previewRes,
                contentDescription = stringResource(R.string.cd_place_preview),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to ObsidianNight.copy(alpha = 0.94f),
                                0.65f to ObsidianNight.copy(alpha = 0.72f),
                                1.0f to loc.accentColor.copy(alpha = 0.25f),
                            )
                        )
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = loc.region.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                            color = loc.accentColor,
                            maxLines = 1,
                        )
                        Text(
                            text = loc.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = EverestSnow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    if (selected) {
                        Row(
                            modifier = Modifier
                                .background(AlpineGoldBright, RoundedCornerShape(16.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ObsidianNight, modifier = Modifier.size(13.dp))
                            Text("ACTIVE", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold), color = ObsidianNight)
                        }
                    } else if (!unlocked) {
                        Row(
                            modifier = Modifier
                                .background(ObsidianNight.copy(alpha = 0.86f), RoundedCornerShape(16.dp))
                                .border(1.dp, NepalCrimson.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = NepalCrimson, modifier = Modifier.size(12.dp))
                            Text("LV ${loc.requiredLevel}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = EverestSnow)
                        }
                    }
                }

                Text(
                    text = loc.description,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp, lineHeight = 14.sp),
                    color = EverestSnow.copy(alpha = 0.84f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.Terrain, contentDescription = null, tint = GlacierBlue, modifier = Modifier.size(13.dp))
                            Text("${loc.altitudeMeters}m", style = MaterialTheme.typography.labelSmall, color = EverestSnow)
                        }
                        Text(loc.difficulty, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = loc.accentColor)
                    }
                    if (bestSeconds != null) {
                        val secs = bestSeconds.roundToInt()
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = EmeraldSafe, modifier = Modifier.size(13.dp))
                            Text("%d:%02d".format(secs / 60, secs % 60), style = MaterialTheme.typography.labelSmall, color = EmeraldSafe)
                        }
                    } else if (!unlocked) {
                        Text("+${loc.requiredLevel - currentLevel} LV", style = MaterialTheme.typography.labelSmall, color = NepalCrimson)
                    }
                }
            }
        }
    }
}
