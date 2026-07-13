package com.lumi.app.presentation.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lumi.app.R
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.theme.LumiBackground
import com.lumi.app.presentation.theme.LumiOnSurface
import com.lumi.app.presentation.theme.LumiOnSurfaceVariant
import com.lumi.app.presentation.theme.LumiSurface

@Composable
fun FeatureSkinSurface(
    surfaceId: String,
    client: String,
    modifier: Modifier = Modifier,
) {
    val surface = LocalLumiSkin.current.bundle.featureSurface(surfaceId)
    if (surface == null) {
        ErrorScreen(message = stringResource(R.string.skin_feature_unavailable), modifier = modifier)
        return
    }

    val snapshot = SkinFeatureSurfaceController.describe(surface, client)
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(LumiBackground),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = titleForSurface(surface.surface),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = LumiOnSurface,
                )
                Text(
                    text = snapshot.layout,
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiOnSurfaceVariant,
                )
            }
        }

        items(snapshot.renderedRegions, key = { it.id }) { region ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = LumiSurface),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = titleForRegion(region.role),
                        style = MaterialTheme.typography.titleMedium,
                        color = LumiOnSurface,
                    )
                    Text(
                        text = "${region.widget} / ${region.variant}",
                        style = MaterialTheme.typography.bodySmall,
                        color = LumiOnSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun titleForSurface(surfaceId: String): String = when (surfaceId) {
    "search" -> stringResource(R.string.search)
    "liveTv" -> stringResource(R.string.live_tv)
    "epgGuide" -> stringResource(R.string.schedule)
    "dvr" -> stringResource(R.string.dvr)
    "player" -> stringResource(R.string.skin_feature_player)
    else -> surfaceId
}

@Composable
private fun titleForRegion(role: String): String = when (role) {
    "query" -> stringResource(R.string.skin_feature_query)
    "filters" -> stringResource(R.string.skin_feature_filters)
    "sort" -> stringResource(R.string.skin_feature_sort)
    "results" -> stringResource(R.string.skin_feature_results)
    "channels" -> stringResource(R.string.channels)
    "timeline" -> stringResource(R.string.skin_feature_timeline)
    "tabs" -> stringResource(R.string.skin_feature_tabs)
    "recordings" -> stringResource(R.string.recordings)
    "rules" -> stringResource(R.string.skin_feature_rules)
    "detail" -> stringResource(R.string.skin_feature_detail)
    "overlay" -> stringResource(R.string.skin_feature_overlay)
    "controls" -> stringResource(R.string.skin_feature_controls)
    else -> role
}
