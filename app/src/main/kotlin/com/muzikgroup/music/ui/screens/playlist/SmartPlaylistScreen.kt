/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.ui.screens.playlist

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.fastSumBy
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.muzikgroup.music.LocalPlayerAwareWindowInsets
import com.muzikgroup.music.LocalPlayerConnection
import com.muzikgroup.music.R
import com.muzikgroup.music.db.entities.SmartPlaylistField
import com.muzikgroup.music.db.entities.SmartPlaylistOperator
import com.muzikgroup.music.db.entities.SmartPlaylistRule
import com.muzikgroup.music.extensions.toMediaItem
import com.muzikgroup.music.playback.queues.ListQueue
import com.muzikgroup.music.ui.component.DefaultDialog
import com.muzikgroup.music.ui.component.IconButton
import com.muzikgroup.music.ui.component.LocalMenuState
import com.muzikgroup.music.ui.component.SongListItem
import com.muzikgroup.music.ui.component.SmartPlaylistDialog
import com.muzikgroup.music.ui.menu.SmartPlaylistMenu
import com.muzikgroup.music.ui.menu.SongMenu
import com.muzikgroup.music.ui.utils.backToMain
import com.muzikgroup.music.utils.makeTimeString
import com.muzikgroup.music.viewmodels.SmartPlaylistViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartPlaylistScreen(
    navController: NavController,
    viewModel: SmartPlaylistViewModel = hiltViewModel(),
) {
    val menuState = LocalMenuState.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

    val playlist by viewModel.playlist.collectAsStateWithLifecycle()
    val config by viewModel.config.collectAsStateWithLifecycle()
    val songs by viewModel.songs.collectAsStateWithLifecycle()

    val name = playlist?.playlist?.name ?: stringResource(R.string.smart_playlist)

    val durationMillis = remember(songs) {
        songs.fastSumBy { it.song.duration } * 1000L
    }

    var showEditDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    if (showEditDialog) {
        SmartPlaylistDialog(
            initialName = playlist?.playlist?.name,
            initialConfig = config,
            onDismiss = { showEditDialog = false },
            onSave = { _, newConfig ->
                viewModel.updateConfig(newConfig)
                showEditDialog = false
            },
        )
    }

    if (showDeleteDialog) {
        DefaultDialog(
            onDismiss = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_smart_playlist_title)) },
            content = {
                Text(
                    text = stringResource(R.string.delete_smart_playlist_confirm, name),
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            },
            buttons = {
                TextButton(
                    onClick = { showDeleteDialog = false },
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.delete {
                            navController.backToMain()
                        }
                    },
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
        )
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = rememberLazyListState(),
            contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
        ) {
            item(key = "header") {
                Column {
                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = name,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = buildString {
                            append(pluralStringResource(R.plurals.n_song, songs.size, songs.size))
                            if (durationMillis > 0) {
                                append(" ")
                                append(makeTimeString(durationMillis))
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    if (config.rules.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            config.rules.forEach { rule ->
                                AssistChip(
                                    onClick = {},
                                    label = { Text(ruleSummary(rule)) },
                                )
                            }
                            if (!config.matchAll && config.rules.size > 1) {
                                AssistChip(
                                    onClick = {},
                                    label = { Text(stringResource(R.string.smart_match_any)) },
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            onClick = {
                                playerConnection.playQueue(
                                    ListQueue(
                                        title = name,
                                        items = songs.shuffled().map { it.toMediaItem() },
                                    ),
                                )
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    painter = painterResource(R.drawable.shuffle),
                                    contentDescription = stringResource(R.string.shuffle),
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                playerConnection.playQueue(
                                    ListQueue(
                                        title = name,
                                        items = songs.map { it.toMediaItem() },
                                    ),
                                )
                            },
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                            modifier = Modifier.size(72.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    painter = painterResource(R.drawable.play),
                                    contentDescription = stringResource(R.string.play),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                menuState.show {
                                    SmartPlaylistMenu(
                                        onEdit = {
                                            menuState.dismiss()
                                            showEditDialog = true
                                        },
                                        onDelete = {
                                            menuState.dismiss()
                                            showDeleteDialog = true
                                        },
                                        onDismiss = menuState::dismiss,
                                    )
                                }
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    painter = painterResource(R.drawable.more_vert),
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                }
            }

            if (songs.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.smart_playlist_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(32.dp),
                    )
                }
            }

            itemsIndexed(
                items = songs,
                key = { _, song -> song.id },
            ) { index, song ->
                SongListItem(
                    song = song,
                    albumIndex = index + 1,
                    isActive = song.song.id == mediaMetadata?.id,
                    isPlaying = isPlaying,
                    showInLibraryIcon = true,
                    trailingContent = {
                        IconButton(
                            onClick = {
                                menuState.show {
                                    SongMenu(
                                        originalSong = song,
                                        onDismiss = menuState::dismiss,
                                    )
                                }
                            },
                            onLongClick = {},
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.more_vert),
                                contentDescription = null,
                            )
                        }
                    },
                    modifier = Modifier.animateItem(),
                )
            }
        }

        TopAppBar(
            title = { Text(stringResource(R.string.smart_playlist)) },
            navigationIcon = {
                IconButton(
                    onClick = { navController.navigateUp() },
                    onLongClick = { navController.backToMain() },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.arrow_back),
                        contentDescription = null,
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = { showEditDialog = true },
                    onLongClick = {},
                ) {
                    Icon(
                        painter = painterResource(R.drawable.edit),
                        contentDescription = stringResource(R.string.edit_smart_playlist),
                    )
                }
            },
        )
    }
}

@Composable
private fun ruleSummary(rule: SmartPlaylistRule): String {
    val field = when (rule.field) {
        SmartPlaylistField.PLAYS -> stringResource(R.string.smart_field_plays)
        SmartPlaylistField.LISTEN_TIME -> stringResource(R.string.smart_field_listen_time)
        SmartPlaylistField.ADDED_ON -> stringResource(R.string.smart_field_added_on)
        SmartPlaylistField.LAST_PLAYED -> stringResource(R.string.smart_field_last_played)
        SmartPlaylistField.SKIPS -> stringResource(R.string.smart_field_skips)
    }
    val value = if (rule.value % 1.0 == 0.0) rule.value.toInt().toString() else rule.value.toString()
    return when (rule.operator) {
        SmartPlaylistOperator.GREATER_THAN -> "$field > $value"
        SmartPlaylistOperator.LESS_THAN -> "$field < $value"
        SmartPlaylistOperator.EQUALS -> "$field = $value"
        SmartPlaylistOperator.NOT_EQUALS -> "$field != $value"
        SmartPlaylistOperator.IN_LAST_DAYS -> "$field ≤ $value"
    }
}
