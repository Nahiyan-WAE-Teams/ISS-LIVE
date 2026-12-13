package com.example.feature.settings.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.designsystem.BubbleButton
import com.example.core.designsystem.BubbleButtonStyle
import com.example.core.designsystem.BubbleCard
import com.example.core.designsystem.BubbleSegmentedTrack
import com.example.core.designsystem.IssTokens
import com.example.core.designsystem.LocalIssColors
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusTone
import com.example.domain.model.PlaybackBackend
import com.example.domain.model.ThemePreference
import com.example.feature.settings.viewmodel.SettingsUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onSelectBackend: (PlaybackBackend) -> Unit,
    onSelectQuality: (String?) -> Unit,
    onSetAutoplay: (Boolean) -> Unit,
    onSetAutoReconnect: (Boolean) -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = uiState.preferences
    val issColors = LocalIssColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = IssTokens.ScreenHorizontalPadding),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("settings_scroll_list"),
            verticalArrangement = Arrangement.spacedBy(IssTokens.Space16),
            contentPadding = PaddingValues(top = IssTokens.Space16, bottom = 108.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.settings_screen_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            item {
                BubbleCard {
                    SettingsSectionHeader(
                        icon = Icons.Rounded.Tune,
                        title = stringResource(R.string.settings_section_playback)
                    )
                    Spacer(modifier = Modifier.height(IssTokens.Space16))

                    Text(
                        text = stringResource(R.string.settings_backend_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(IssTokens.Space4))
                    Text(
                        text = stringResource(R.string.settings_backend_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(IssTokens.Space12))

                    BubbleSegmentedTrack(
                        options = listOf(
                            PlaybackBackend.AUTO to stringResource(R.string.settings_backend_auto),
                            PlaybackBackend.MEDIA3 to stringResource(R.string.settings_backend_media3),
                            PlaybackBackend.LIBVLC to stringResource(R.string.settings_backend_libvlc)
                        ),
                        selected = prefs.playbackBackend,
                        onSelected = onSelectBackend,
                        tagPrefix = "backend_option"
                    )

                    Spacer(modifier = Modifier.height(IssTokens.Space20))

                    Text(
                        text = stringResource(R.string.settings_quality_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(IssTokens.Space8))

                    if (uiState.availableQualities.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = issColors.recessedTrack,
                            border = BorderStroke(1.dp, issColors.subtleBorder.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = stringResource(R.string.settings_quality_unavailable),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(IssTokens.Space8),
                            verticalArrangement = Arrangement.spacedBy(IssTokens.Space8)
                        ) {
                            val isAutoSelected = prefs.preferredQualityId == null
                            BubbleButton(
                                text = stringResource(R.string.settings_quality_auto),
                                icon = if (isAutoSelected) Icons.Rounded.Check else null,
                                onClick = { onSelectQuality(null) },
                                style = if (isAutoSelected) {
                                    BubbleButtonStyle.ACCENT_TINT
                                } else {
                                    BubbleButtonStyle.SECONDARY
                                },
                                cornerRadius = IssTokens.PillRadius,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            )
                            uiState.availableQualities.forEach { quality ->
                                val isQualitySelected = prefs.preferredQualityId == quality.id
                                BubbleButton(
                                    text = quality.label,
                                    icon = if (isQualitySelected) Icons.Rounded.Check else null,
                                    onClick = { onSelectQuality(quality.id) },
                                    style = if (isQualitySelected) {
                                        BubbleButtonStyle.ACCENT_TINT
                                    } else {
                                        BubbleButtonStyle.SECONDARY
                                    },
                                    cornerRadius = IssTokens.PillRadius,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(IssTokens.Space20))

                    SettingsToggleBubbleRow(
                        icon = Icons.Rounded.PlayCircle,
                        title = stringResource(R.string.settings_autoplay_title),
                        subtitle = stringResource(R.string.settings_autoplay_subtitle),
                        checked = prefs.autoplayOnLaunch,
                        onCheckedChange = onSetAutoplay,
                        testTag = "autoplay_switch"
                    )

                    Spacer(modifier = Modifier.height(IssTokens.Space12))

                    SettingsToggleBubbleRow(
                        icon = Icons.Rounded.Autorenew,
                        title = stringResource(R.string.settings_retry_title),
                        subtitle = stringResource(R.string.settings_retry_subtitle),
                        checked = prefs.autoReconnectEnabled,
                        onCheckedChange = onSetAutoReconnect,
                        testTag = "auto_reconnect_switch"
                    )
                }
            }

            item {
                BubbleCard {
                    SettingsSectionHeader(
                        icon = Icons.Rounded.Palette,
                        title = stringResource(R.string.settings_section_appearance)
                    )
                    Spacer(modifier = Modifier.height(IssTokens.Space16))
                    Text(
                        text = stringResource(R.string.settings_theme_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(IssTokens.Space12))
                    BubbleSegmentedTrack(
                        options = listOf(
                            ThemePreference.SYSTEM to stringResource(R.string.settings_theme_system),
                            ThemePreference.DARK to stringResource(R.string.settings_theme_dark),
                            ThemePreference.LIGHT to stringResource(R.string.settings_theme_light)
                        ),
                        selected = prefs.themePreference,
                        onSelected = onSelectTheme,
                        tagPrefix = "theme_option"
                    )
                }
            }

            item {
                BubbleCard {
                    SettingsSectionHeader(
                        icon = Icons.Rounded.Security,
                        title = stringResource(R.string.settings_section_about)
                    )
                    Spacer(modifier = Modifier.height(IssTokens.Space16))

                    InfoSubBubble(
                        icon = Icons.Rounded.Security,
                        title = stringResource(R.string.settings_privacy_title),
                        body = stringResource(R.string.settings_privacy_body)
                    )
                    Spacer(modifier = Modifier.height(IssTokens.Space12))
                    InfoSubBubble(
                        icon = Icons.Rounded.Code,
                        title = stringResource(R.string.settings_notices_title),
                        body = stringResource(R.string.settings_notices_body)
                    )
                    Spacer(modifier = Modifier.height(IssTokens.Space12))
                    StatusPill(
                        text = stringResource(R.string.settings_version_format, BuildConfig.VERSION_NAME),
                        tone = StatusTone.NEUTRAL,
                        showDot = false
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    icon: ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(IssTokens.Space8)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun SettingsToggleBubbleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val issColors = LocalIssColors.current
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) },
        shape = shape,
        color = issColors.recessedTrack,
        border = BorderStroke(
            1.dp,
            if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else issColors.subtleBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(IssTokens.Space12)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (checked) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (checked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(IssTokens.Space12))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
private fun InfoSubBubble(
    icon: ImageVector,
    title: String,
    body: String
) {
    val issColors = LocalIssColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = issColors.recessedTrack,
        border = BorderStroke(1.dp, issColors.subtleBorder.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(IssTokens.Space8)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
