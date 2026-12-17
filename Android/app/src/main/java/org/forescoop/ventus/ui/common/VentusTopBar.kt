//
//  VentusTopBar.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

package org.forescoop.ventus.ui.common

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import org.forescoop.ventus.ui.R as UiR
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.ViewQuilt
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.forescoop.ventus.R

val LocalNavigateToOverview = androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }
val LocalOpenProviderSettings = androidx.compose.runtime.staticCompositionLocalOf<((String) -> Unit)?> { null }

@Composable
fun VentusTopBar(
    currentRoute: String,
    onNavigateToDashboard: () -> Unit,
    onNavigateToGrid: () -> Unit,
    onNavigateToGraph: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onCurrentLocationClick: () -> Unit,
    onRefresh: (() -> Unit)? = null,
    onOpenModels: (() -> Unit)? = null,
    compareLevel: Int? = null,
    onSetCompareLevel: (Int) -> Unit = {},
    center: (@Composable () -> Unit)? = null
) {
    var showMenu by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showTutorial by remember { mutableStateOf(false) }
    var guideChapter by remember { mutableStateOf<org.forescoop.ventus.ui.guide.GuideChapter?>(null) }
    var showGuide by remember { mutableStateOf(false) }
    if (showGuide) {
        org.forescoop.ventus.ui.guide.VentusGuideDialog(initialChapter = guideChapter, onDismiss = { showGuide = false })
    }
    if (showTutorial) {
        VentusTutorial(onDismiss = { showTutorial = false })
    }
    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
    if (showHelp) {
        VentusHelpDialog(onDismiss = { showHelp = false })
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
                ) {
                    Icon(imageVector = Icons.Default.Menu, contentDescription = stringResource(R.string.menu), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    if (currentRoute != "dashboard") {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_dashboard)) },
                            onClick = { showMenu = false; onNavigateToDashboard() },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.ViewQuilt, contentDescription = null) }
                        )
                    }
                    if (currentRoute != "grid") {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_grid)) },
                            onClick = { showMenu = false; onNavigateToGrid() },
                            leadingIcon = { Icon(Icons.Default.TableChart, contentDescription = null) }
                        )
                    }
                    if (currentRoute != "graph") {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_graph)) },
                            onClick = { showMenu = false; onNavigateToGraph() },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.ShowChart, contentDescription = null) }
                        )
                    }
                    val navigateToOverview = LocalNavigateToOverview.current
                    if (currentRoute != "overview" && navigateToOverview != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_overview)) },
                            onClick = { showMenu = false; navigateToOverview() },
                            leadingIcon = { Icon(Icons.Default.GridView, contentDescription = null) }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_settings)) },
                        onClick = { showMenu = false; onNavigateToSettings() },
                        leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_tutorial)) },
                        onClick = { showMenu = false; showTutorial = true },
                        leadingIcon = { Icon(Icons.Default.School, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.guide_title)) },
                        onClick = { showMenu = false; guideChapter = null; showGuide = true },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_help)) },
                        onClick = { showMenu = false; showHelp = true },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_about)) },
                        onClick = { showMenu = false; showAbout = true },
                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) }
                    )
                }
            }

            compareLevel?.let { level ->
                CompareButton(level, onSetCompareLevel)
            }
            onOpenModels?.let {
                IconButton(
                    onClick = it,
                    colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
                ) {
                    Icon(imageVector = Icons.Outlined.Memory, contentDescription = stringResource(R.string.models_title), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            onRefresh?.let {
                IconButton(
                    onClick = it,
                    colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
                ) {
                    Icon(imageVector = Icons.Outlined.Refresh, contentDescription = stringResource(R.string.refresh_forecast), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(
                onClick = onNavigateToSearch,
                colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
            ) {
                Icon(imageVector = Icons.Default.Search, contentDescription = stringResource(UiR.string.search_placeholder), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            IconButton(
                onClick = onCurrentLocationClick,
                colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
            ) {
                Icon(imageVector = Icons.Default.MyLocation, contentDescription = stringResource(R.string.current_location), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            val routeChapter = when (currentRoute) {
                "grid" -> org.forescoop.ventus.ui.guide.GuideChapter.GRID
                "graph" -> org.forescoop.ventus.ui.guide.GuideChapter.GRAPH
                "overview" -> org.forescoop.ventus.ui.guide.GuideChapter.OVERVIEW
                else -> org.forescoop.ventus.ui.guide.GuideChapter.DASHBOARD
            }
            IconButton(
                onClick = { guideChapter = routeChapter; showGuide = true },
                colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = stringResource(R.string.guide_open_chapter, stringResource(routeChapter.title)),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        center?.let {
            Box(modifier = Modifier.weight(1f).padding(start = 12.dp)) { it() }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun CompareButton(level: Int, onSetLevel: (Int) -> Unit) {
    var showMenu by remember { mutableStateOf(false) }
    val label = stringResource(
        when (level) {
            0 -> R.string.compare_models
            1 -> R.string.compare_all
            else -> R.string.stop_comparing
        }
    )
    val container = when (level) {
        0 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
        1 -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.primary
    }
    val tint = when (level) {
        0 -> MaterialTheme.colorScheme.onSurfaceVariant
        1 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onPrimary
    }
    Box {
        Box(
            modifier = Modifier
                .padding(4.dp)
                .size(40.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(container)
                .combinedClickable(
                    onClickLabel = label,
                    role = androidx.compose.ui.semantics.Role.Button,
                    onLongClick = { showMenu = true },
                    onClick = { onSetLevel((level + 1) % 3) }
                )
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (level == 0) Icons.Outlined.Layers else Icons.Filled.Layers,
                contentDescription = null,
                tint = tint
            )
        }
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            listOf(1 to R.string.compare_models, 2 to R.string.compare_all, 0 to R.string.stop_comparing).forEach { (value, title) ->
                DropdownMenuItem(
                    text = { Text(stringResource(title)) },
                    onClick = { showMenu = false; onSetLevel(value) }
                )
            }
        }
    }
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_name)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(stringResource(R.string.launch_intro_tagline))
                TextButton(onClick = { runCatching { uriHandler.openUri(org.forescoop.ventus.data.remote.RemoteSettings.current.websiteUrl) } }) {
                    Text(stringResource(R.string.about_website))
                }
                Text(stringResource(R.string.about_launch_video), style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = { uriHandler.openUri("https://www.pexels.com/video/dramatic-storm-clouds-over-torres-del-paine-37271731/") }) {
                    Text(stringResource(R.string.about_launch_video_title))
                }
                TextButton(onClick = { uriHandler.openUri("https://www.pexels.com/@marek-piwnicki-3907296/") }) {
                    Text(stringResource(R.string.about_launch_video_author))
                }
                Text(stringResource(R.string.about_launch_video_thanks), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.about_data_sources), style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = { runCatching { uriHandler.openUri("https://open-meteo.com") } }) {
                    Text(stringResource(R.string.about_powered_by))
                }
                TextButton(onClick = { runCatching { uriHandler.openUri("https://www.met.no/en") } }) {
                    Text(stringResource(R.string.about_metno))
                }
                ProviderLogoRow(
                    org.forescoop.ventus.data.provider.ForecastProviderRegistry.providers.filter { it.logo != null },
                    Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
                TextButton(onClick = { runCatching { uriHandler.openUri("https://creativecommons.org/licenses/by/4.0/") } }) {
                    Text(stringResource(R.string.about_data_license))
                }
                Text(stringResource(R.string.about_data_detail), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.about_independent), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.about_metno_independent), style = MaterialTheme.typography.bodySmall)
                Text("© 2023–2026 southfox · MIT License", style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.about_license), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) }
        }
    )
}
