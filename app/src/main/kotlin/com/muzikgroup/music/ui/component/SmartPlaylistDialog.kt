/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.ui.component

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.muzikgroup.music.R
import com.muzikgroup.music.db.entities.SmartPlaylistConfig
import com.muzikgroup.music.db.entities.SmartPlaylistEvaluator
import com.muzikgroup.music.db.entities.SmartPlaylistField
import com.muzikgroup.music.db.entities.SmartPlaylistOperator
import com.muzikgroup.music.db.entities.SmartPlaylistRule
import com.muzikgroup.music.db.entities.SmartPlaylistSort

/**
 * Create/edit dialog for rule-based smart playlists. Shows one-tap templates,
 * editable rule rows, match mode, sort order and a result-size limit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartPlaylistDialog(
    onDismiss: () -> Unit,
    initialName: String? = null,
    initialConfig: SmartPlaylistConfig? = null,
    onSave: (name: String, config: SmartPlaylistConfig) -> Unit,
) {
    var name by remember { mutableStateOf(initialName ?: "") }
    var rules by remember {
        mutableStateOf(
            initialConfig?.rules?.map { it } ?: listOf(
                SmartPlaylistRule(SmartPlaylistField.PLAYS, SmartPlaylistOperator.GREATER_THAN, 9.0)
            )
        )
    }
    var matchAll by remember { mutableStateOf(initialConfig?.matchAll ?: true) }
    var sortBy by remember { mutableStateOf(initialConfig?.sortBy ?: SmartPlaylistSort.RECENTLY_ADDED) }
    var limitText by remember { mutableStateOf((initialConfig?.limitCount ?: 0).toString()) }

    fun buildConfig(): SmartPlaylistConfig = SmartPlaylistConfig(
        rules = rules,
        matchAll = matchAll,
        limitCount = limitText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        sortBy = sortBy,
    )

    val valid = name.isNotBlank() && rules.isNotEmpty()

    DefaultDialog(
        icon = { Icon(painterResource(R.drawable.wrapped_playlistv1), contentDescription = null) },
        title = {
            Text(
                text = stringResource(
                    if (initialConfig == null) R.string.new_smart_playlist else R.string.edit_smart_playlist
                ),
                fontWeight = FontWeight.Bold,
            )
        },
        onDismiss = onDismiss,
        buttons = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
            TextButton(
                enabled = valid,
                onClick = { onSave(name.trim(), buildConfig()) },
            ) {
                Text(stringResource(R.string.save))
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.playlist_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = stringResource(R.string.smart_playlist_templates),
                style = MaterialTheme.typography.titleSmall,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssistChip(
                    onClick = {
                        val t = SmartPlaylistEvaluator.templateAllTimeFavorites()
                        rules = t.rules; matchAll = t.matchAll; sortBy = t.sortBy; limitText = t.limitCount.toString()
                    },
                    label = { Text(stringResource(R.string.smart_template_top)) },
                )
                AssistChip(
                    onClick = {
                        val t = SmartPlaylistEvaluator.templateOnRepeat()
                        rules = t.rules; matchAll = t.matchAll; sortBy = t.sortBy; limitText = t.limitCount.toString()
                    },
                    label = { Text(stringResource(R.string.smart_template_on_repeat)) },
                )
                AssistChip(
                    onClick = {
                        val t = SmartPlaylistEvaluator.templateFreshFinds()
                        rules = t.rules; matchAll = t.matchAll; sortBy = t.sortBy; limitText = t.limitCount.toString()
                    },
                    label = { Text(stringResource(R.string.smart_template_fresh)) },
                )
                AssistChip(
                    onClick = {
                        val t = SmartPlaylistEvaluator.templateNeverSkipped()
                        rules = t.rules; matchAll = t.matchAll; sortBy = t.sortBy; limitText = t.limitCount.toString()
                    },
                    label = { Text(stringResource(R.string.smart_template_never_skipped)) },
                )
            }

            Text(
                text = stringResource(R.string.smart_playlist_rules),
                style = MaterialTheme.typography.titleSmall,
            )

            rules.forEachIndexed { index, rule ->
                var fieldExpanded by remember { mutableStateOf(false) }
                var operatorExpanded by remember { mutableStateOf(false) }
                var valueText by remember(rule) { mutableStateOf(formatRuleValue(rule.value)) }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        // Field selector
                        ExposedDropdownMenuBox(
                            expanded = fieldExpanded,
                            onExpandedChange = { fieldExpanded = it },
                            modifier = Modifier.weight(1.2f),
                        ) {
                            OutlinedTextField(
                                value = fieldLabel(rule.field),
                                onValueChange = {},
                                readOnly = true,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium,
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = fieldExpanded)
                                },
                                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                modifier = Modifier
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth(),
                            )
                            ExposedDropdownMenu(
                                expanded = fieldExpanded,
                                onDismissRequest = { fieldExpanded = false },
                            ) {
                                SmartPlaylistField.entries.forEach { field ->
                                    DropdownMenuItemCompat(
                                        label = fieldLabel(field),
                                        onClick = {
                                            rules = rules.toMutableList().also {
                                                it[index] = rule.copy(field = field)
                                            }
                                            fieldExpanded = false
                                        },
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.width(6.dp))

                        // Operator selector
                        ExposedDropdownMenuBox(
                            expanded = operatorExpanded,
                            onExpandedChange = { operatorExpanded = it },
                            modifier = Modifier.weight(1.2f),
                        ) {
                            OutlinedTextField(
                                value = operatorLabel(rule.operator),
                                onValueChange = {},
                                readOnly = true,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium,
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = operatorExpanded)
                                },
                                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                modifier = Modifier
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth(),
                            )
                            ExposedDropdownMenu(
                                expanded = operatorExpanded,
                                onDismissRequest = { operatorExpanded = false },
                            ) {
                                SmartPlaylistOperator.entries.forEach { operator ->
                                    DropdownMenuItemCompat(
                                        label = operatorLabel(operator),
                                        onClick = {
                                            rules = rules.toMutableList().also {
                                                it[index] = rule.copy(operator = operator)
                                            }
                                            operatorExpanded = false
                                        },
                                    )
                                }
                            }
                        }

                        IconButton(onClick = { rules = rules.filterIndexed { i, _ -> i != index } }) {
                            Icon(
                                painter = painterResource(R.drawable.close),
                                contentDescription = stringResource(R.string.remove_rule),
                                modifier = Modifier.padding(4.dp),
                            )
                        }
                    }

                    // Value input; meaning depends on the field (plays / minutes / days).
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { input ->
                            valueText = input
                            input.toDoubleOrNull()?.let { value ->
                                rules = rules.toMutableList().also {
                                    it[index] = rule.copy(value = value)
                                }
                            }
                        },
                        label = { Text(valueLabel(rule.field)) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .fillMaxWidth(),
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    rules = rules + SmartPlaylistRule(
                        SmartPlaylistField.PLAYS, SmartPlaylistOperator.GREATER_THAN, 0.0
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.add_rule))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (matchAll) R.string.smart_match_all else R.string.smart_match_any
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(R.string.smart_match_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                Switch(checked = matchAll, onCheckedChange = { matchAll = it })
            }

            var sortExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = sortExpanded,
                onExpandedChange = { sortExpanded = it },
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = sortLabel(sortBy),
                    onValueChange = {},
                    readOnly = true,
                    singleLine = true,
                    label = { Text(stringResource(R.string.smart_sort_by)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sortExpanded) },
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth(),
                )
                ExposedDropdownMenu(
                    expanded = sortExpanded,
                    onDismissRequest = { sortExpanded = false },
                ) {
                    SmartPlaylistSort.entries.forEach { sort ->
                        DropdownMenuItemCompat(
                            label = sortLabel(sort),
                            onClick = {
                                sortBy = sort
                                sortExpanded = false
                            },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = limitText,
                onValueChange = { limitText = it.filter { c -> c.isDigit() }.take(5) },
                label = { Text(stringResource(R.string.smart_limit)) },
                supportingText = { Text(stringResource(R.string.smart_limit_desc)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun DropdownMenuItemCompat(
    label: String,
    onClick: () -> Unit,
) {
    androidx.compose.material3.DropdownMenuItem(
        text = { Text(label) },
        onClick = onClick,
    )
}

private fun formatRuleValue(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

@Composable
private fun fieldLabel(field: SmartPlaylistField): String = when (field) {
    SmartPlaylistField.PLAYS -> stringResource(R.string.smart_field_plays)
    SmartPlaylistField.LISTEN_TIME -> stringResource(R.string.smart_field_listen_time)
    SmartPlaylistField.ADDED_ON -> stringResource(R.string.smart_field_added_on)
    SmartPlaylistField.LAST_PLAYED -> stringResource(R.string.smart_field_last_played)
    SmartPlaylistField.SKIPS -> stringResource(R.string.smart_field_skips)
}

@Composable
private fun operatorLabel(operator: SmartPlaylistOperator): String = when (operator) {
    SmartPlaylistOperator.GREATER_THAN -> stringResource(R.string.smart_op_gt)
    SmartPlaylistOperator.LESS_THAN -> stringResource(R.string.smart_op_lt)
    SmartPlaylistOperator.EQUALS -> stringResource(R.string.smart_op_eq)
    SmartPlaylistOperator.NOT_EQUALS -> stringResource(R.string.smart_op_neq)
    SmartPlaylistOperator.IN_LAST_DAYS -> stringResource(R.string.smart_op_in_last_days)
}

@Composable
private fun valueLabel(field: SmartPlaylistField): String = when (field) {
    SmartPlaylistField.PLAYS, SmartPlaylistField.SKIPS -> stringResource(R.string.smart_value_plays)
    SmartPlaylistField.LISTEN_TIME -> stringResource(R.string.smart_value_minutes)
    SmartPlaylistField.ADDED_ON, SmartPlaylistField.LAST_PLAYED -> stringResource(R.string.smart_value_days)
}

@Composable
private fun sortLabel(sort: SmartPlaylistSort): String = when (sort) {
    SmartPlaylistSort.RECENTLY_ADDED -> stringResource(R.string.smart_sort_recently_added)
    SmartPlaylistSort.RECENTLY_PLAYED -> stringResource(R.string.smart_sort_recently_played)
    SmartPlaylistSort.MOST_PLAYED -> stringResource(R.string.smart_sort_most_played)
    SmartPlaylistSort.TITLE -> stringResource(R.string.smart_sort_title)
}
