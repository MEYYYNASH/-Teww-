package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.UserPreferences
import com.example.ui.TewwTab
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.NavBarStyle
import com.example.ui.theme.NavDensity
import com.example.ui.theme.NavHighlightStyle
import com.example.ui.theme.NavLabelMode
import com.example.ui.theme.tewwGlassSurface

/**
 * Interactive Navigation Studio Settings Card embedded in Profile > Settings:
 * lets users switch seamlessly between "Split Liquid (New)" and "Classic Dock (Old)",
 * choose label behavior, active indicator highlight, and dock height with a live interactive preview.
 */
@Composable
fun NavigationStudioSettingsCard(
    preferences: UserPreferences,
    onSelectStyle: (NavBarStyle) -> Unit,
    onSelectLabelMode: (NavLabelMode) -> Unit,
    onSelectHighlightStyle: (NavHighlightStyle) -> Unit,
    onSelectDensity: (NavDensity) -> Unit,
    onOpenQuickSheet: () -> Unit = {}
) {
    val c = LocalTewwColors.current
    var previewSelectedTab by remember { mutableStateOf(TewwTab.HOME) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tewwGlassSurface(colors = c, shape = RoundedCornerShape(28.dp))
            .padding(18.dp)
            .testTag("navigation_studio_card"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Navigation Dock Studio",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.text
                )
                Text(
                    text = "Switch between New Split Liquid & Old Classic Dock",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(c.softTint)
                    .clickable(onClick = onOpenQuickSheet)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("nav_studio_open_sheet_chip")
            ) {
                Text(
                    text = "Quick Popout",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = c.accent
                )
            }
        }

        // Live Interactive Miniature Dock Preview
        NavigationLivePreviewBox(
            navBarStyle = preferences.navBarStyle,
            navLabelMode = preferences.navLabelMode,
            navHighlightStyle = preferences.navHighlightStyle,
            navDensity = preferences.navDensity,
            previewTab = previewSelectedTab,
            onPreviewTabSelected = { previewSelectedTab = it }
        )

        NavigationCustomizerControls(
            navBarStyle = preferences.navBarStyle,
            navLabelMode = preferences.navLabelMode,
            navHighlightStyle = preferences.navHighlightStyle,
            navDensity = preferences.navDensity,
            onSelectStyle = onSelectStyle,
            onSelectLabelMode = onSelectLabelMode,
            onSelectHighlightStyle = onSelectHighlightStyle,
            onSelectDensity = onSelectDensity
        )

        Text(
            text = "Tip: Long-press the bottom navigation bar anytime to swap between Old and New styles.",
            style = MaterialTheme.typography.labelMedium,
            color = c.muted
        )
    }
}

/**
 * Quick Navigation Customizer Bottom Sheet launched by long-pressing the floating bottom nav bar.
 */
@Composable
fun NavigationCustomizerBottomSheet(
    navBarStyle: NavBarStyle,
    navLabelMode: NavLabelMode,
    navHighlightStyle: NavHighlightStyle,
    navDensity: NavDensity,
    onSelectStyle: (NavBarStyle) -> Unit,
    onSelectLabelMode: (NavLabelMode) -> Unit,
    onSelectHighlightStyle: (NavHighlightStyle) -> Unit,
    onSelectDensity: (NavDensity) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    var previewTab by remember { mutableStateOf(TewwTab.HOME) }
    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.58f))
            .clickable(onClick = onDismiss)
            .testTag("navigation_customizer_sheet"),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
            color = c.cardOpaque,
            border = BorderStroke(1.dp, c.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(c.border)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Customize Navigation",
                            style = MaterialTheme.typography.titleLarge,
                            color = c.text
                        )
                        Text(
                            text = "Old & New bottom bar styles with live preview",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.softTint)
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("nav_customizer_done_btn")
                    ) {
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = c.accent
                        )
                    }
                }

                NavigationLivePreviewBox(
                    navBarStyle = navBarStyle,
                    navLabelMode = navLabelMode,
                    navHighlightStyle = navHighlightStyle,
                    navDensity = navDensity,
                    previewTab = previewTab,
                    onPreviewTabSelected = { previewTab = it }
                )

                NavigationCustomizerControls(
                    navBarStyle = navBarStyle,
                    navLabelMode = navLabelMode,
                    navHighlightStyle = navHighlightStyle,
                    navDensity = navDensity,
                    onSelectStyle = onSelectStyle,
                    onSelectLabelMode = onSelectLabelMode,
                    onSelectHighlightStyle = onSelectHighlightStyle,
                    onSelectDensity = onSelectDensity
                )
            }
        }
    }
}

@Composable
private fun NavigationLivePreviewBox(
    navBarStyle: NavBarStyle,
    navLabelMode: NavLabelMode,
    navHighlightStyle: NavHighlightStyle,
    navDensity: NavDensity,
    previewTab: TewwTab,
    onPreviewTabSelected: (TewwTab) -> Unit
) {
    val c = LocalTewwColors.current
    val previewShowLabels = when (navLabelMode) {
        NavLabelMode.ALWAYS -> true
        NavLabelMode.ICONS_ONLY -> false
        NavLabelMode.AUTO -> navBarStyle == NavBarStyle.CLASSIC_PILL
    }
    val previewBarHeight = when {
        navDensity == NavDensity.COMPACT -> 46.dp
        navBarStyle == NavBarStyle.SPLIT_PILL && !previewShowLabels -> 50.dp
        else -> 54.dp
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        c.bg.copy(alpha = 0.85f),
                        c.orbPrimary.copy(alpha = if (c.isDark) 0.18f else 0.12f),
                        c.bg
                    )
                )
            )
            .border(1.dp, c.border, RoundedCornerShape(22.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LIVE PREVIEW · TAP TO TEST",
                style = MaterialTheme.typography.labelSmall,
                color = c.muted
            )
            Text(
                text = navBarStyle.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = c.accent
            )
        }

        if (navBarStyle == NavBarStyle.SPLIT_PILL) {
            val splitTabs = listOf(
                TewwTab.HOME to "Home",
                TewwTab.DISCOVER to "YouTube",
                TewwTab.LIBRARY to "Library",
                TewwTab.PROFILE to "Profile"
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(previewBarHeight)
                        .clip(CircleShape)
                        .background(c.cardOpaque.copy(alpha = 0.96f))
                        .border(1.dp, c.border, CircleShape)
                        .padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    splitTabs.forEach { (tab, label) ->
                        val active = previewTab == tab
                        val pillFill = when {
                            !active -> Color.Transparent
                            navHighlightStyle == NavHighlightStyle.LIQUID_CIRCLE ->
                                if (c.isDark) Color.White.copy(alpha = 0.22f) else Color.White
                            else -> c.accent.copy(alpha = 0.22f)
                        }
                        val tint = when {
                            active && navHighlightStyle == NavHighlightStyle.LIQUID_CIRCLE && !c.isDark -> c.text
                            active && navHighlightStyle == NavHighlightStyle.LIQUID_CIRCLE -> Color.White
                            active -> c.accent
                            else -> c.muted
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(previewBarHeight - 8.dp)
                                .clip(CircleShape)
                                .background(pillFill)
                                .clickable { onPreviewTabSelected(tab) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            when (tab) {
                                TewwTab.HOME -> HomeIcon(tint = tint, size = 16.dp)
                                TewwTab.DISCOVER -> PlayIcon(tint = tint, size = 15.dp)
                                TewwTab.LIBRARY -> LibraryIcon(tint = tint, size = 16.dp)
                                TewwTab.PROFILE -> ProfileIcon(tint = tint, size = 16.dp)
                                TewwTab.SEARCH -> SearchIcon(tint = tint, size = 16.dp)
                            }
                            if (previewShowLabels) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                    color = tint,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                val searchActive = previewTab == TewwTab.SEARCH
                val searchFill = when {
                    searchActive && navHighlightStyle == NavHighlightStyle.LIQUID_CIRCLE ->
                        if (c.isDark) Color.White.copy(alpha = 0.22f) else Color.White
                    searchActive -> c.accent.copy(alpha = 0.25f)
                    else -> c.cardOpaque.copy(alpha = 0.96f)
                }
                val searchTint = when {
                    searchActive && navHighlightStyle == NavHighlightStyle.LIQUID_CIRCLE && !c.isDark -> c.text
                    searchActive -> c.accent
                    else -> c.text.copy(alpha = 0.80f)
                }
                Box(
                    modifier = Modifier
                        .size(previewBarHeight)
                        .clip(CircleShape)
                        .background(searchFill)
                        .border(1.dp, if (searchActive) c.accent else c.border, CircleShape)
                        .clickable { onPreviewTabSelected(TewwTab.SEARCH) },
                    contentAlignment = Alignment.Center
                ) {
                    SearchIcon(tint = searchTint, size = 17.dp)
                }
            }
        } else {
            val classicTabs = listOf(
                TewwTab.HOME to "Home",
                TewwTab.DISCOVER to "YouTube",
                TewwTab.SEARCH to "Search",
                TewwTab.LIBRARY to "Library",
                TewwTab.PROFILE to "Profile"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(previewBarHeight)
                    .clip(CircleShape)
                    .background(c.cardOpaque.copy(alpha = 0.96f))
                    .border(1.dp, c.border, CircleShape)
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                classicTabs.forEach { (tab, label) ->
                    val active = previewTab == tab
                    val pillFill = when {
                        !active -> Color.Transparent
                        navHighlightStyle == NavHighlightStyle.LIQUID_CIRCLE ->
                            if (c.isDark) Color.White.copy(alpha = 0.22f) else Color.White
                        else -> c.accent.copy(alpha = 0.22f)
                    }
                    val tint = when {
                        active && navHighlightStyle == NavHighlightStyle.LIQUID_CIRCLE && !c.isDark -> c.text
                        active && navHighlightStyle == NavHighlightStyle.LIQUID_CIRCLE -> Color.White
                        active -> c.accent
                        else -> c.muted
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(previewBarHeight - 8.dp)
                            .clip(CircleShape)
                            .background(pillFill)
                            .clickable { onPreviewTabSelected(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        when (tab) {
                            TewwTab.HOME -> HomeIcon(tint = tint, size = 16.dp)
                            TewwTab.DISCOVER -> PlayIcon(tint = tint, size = 15.dp)
                            TewwTab.SEARCH -> SearchIcon(tint = tint, size = 16.dp)
                            TewwTab.LIBRARY -> LibraryIcon(tint = tint, size = 16.dp)
                            TewwTab.PROFILE -> ProfileIcon(tint = tint, size = 16.dp)
                        }
                        if (previewShowLabels) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                color = tint,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavigationCustomizerControls(
    navBarStyle: NavBarStyle,
    navLabelMode: NavLabelMode,
    navHighlightStyle: NavHighlightStyle,
    navDensity: NavDensity,
    onSelectStyle: (NavBarStyle) -> Unit,
    onSelectLabelMode: (NavLabelMode) -> Unit,
    onSelectHighlightStyle: (NavHighlightStyle) -> Unit,
    onSelectDensity: (NavDensity) -> Unit
) {
    val c = LocalTewwColors.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "DOCK LAYOUT",
            style = MaterialTheme.typography.labelSmall,
            color = c.muted
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NavBarStyle.entries.forEach { style ->
                val selected = navBarStyle == style
                val badge = if (style == NavBarStyle.SPLIT_PILL) "NEW" else "OLD"
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (selected) c.softTint else c.segmentedBg)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) c.accent else c.border,
                            shape = RoundedCornerShape(20.dp)
                        )
                        .clickable { onSelectStyle(style) }
                        .padding(14.dp)
                        .testTag("nav_style_option_${style.id}")
                        .semantics {
                            role = Role.RadioButton
                            contentDescription = style.displayName
                        },
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) c.accent else c.muted
                        )
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (selected) c.accent else c.border)
                        )
                    }
                    Text(
                        text = style.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.text,
                        maxLines = 1
                    )
                    Text(
                        text = style.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        HorizontalDivider(color = c.border, thickness = 1.dp)

        // Labels selector
        OptionChipSelectorRow(
            title = "Labels",
            options = NavLabelMode.entries.map { it.id to it.displayName },
            selectedId = navLabelMode.id,
            testTagPrefix = "nav_label_mode",
            onSelectId = { id -> onSelectLabelMode(NavLabelMode.fromId(id)) }
        )

        // Highlight style selector
        OptionChipSelectorRow(
            title = "Active Indicator",
            options = NavHighlightStyle.entries.map { it.id to it.displayName },
            selectedId = navHighlightStyle.id,
            testTagPrefix = "nav_highlight_style",
            onSelectId = { id -> onSelectHighlightStyle(NavHighlightStyle.fromId(id)) }
        )

        // Bar height / density selector
        OptionChipSelectorRow(
            title = "Dock Size",
            options = NavDensity.entries.map { it.id to it.displayName },
            selectedId = navDensity.id,
            testTagPrefix = "nav_density",
            onSelectId = { id -> onSelectDensity(NavDensity.fromId(id)) }
        )
    }
}

@Composable
private fun OptionChipSelectorRow(
    title: String,
    options: List<Pair<String, String>>,
    selectedId: String,
    testTagPrefix: String,
    onSelectId: (String) -> Unit
) {
    val c = LocalTewwColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = c.text
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (id, label) ->
                val active = id == selectedId
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(if (active) c.accent else c.segmentedBg)
                        .border(1.dp, if (active) c.accent else c.border, CircleShape)
                        .clickable { onSelectId(id) }
                        .testTag("${testTagPrefix}_$id"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (active) c.onAccent else c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
