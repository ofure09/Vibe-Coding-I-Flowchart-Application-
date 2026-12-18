package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AlignHorizontalLeft
import androidx.compose.material.icons.automirrored.outlined.AlignHorizontalRight
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FlowchartEdge
import com.example.model.FlowchartNode
import com.example.model.NodeTextAlign
import com.example.ui.theme.LocalFlowchartColors

@Composable
fun FlowchartTopBar(
    isCompact: Boolean,
    projectTitle: String,
    hasUnsavedChanges: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    isDarkMode: Boolean,
    onRenameClick: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onOpenProjects: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extColors = LocalFlowchartColors.current
    var showOverflowMenu by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .background(extColors.chromeSurface)
            .statusBarsPadding(),
        color = extColors.chromeSurface,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = if (isCompact) 8.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 2.dp else 6.dp),
            ) {
                // Brand badge
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountTree,
                        contentDescription = stringResource(R.string.app_name),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                if (!isCompact) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = extColors.inkPrimary,
                        modifier = Modifier.padding(start = 4.dp, end = 6.dp),
                    )
                }

                // Editable Project Title Pill
                Surface(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(min = 96.dp, max = if (isCompact) 170.dp else 260.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onRenameClick)
                        .testTag("project_title_button"),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, extColors.chromeBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (hasUnsavedChanges) "$projectTitle •" else projectTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = extColors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.rename_project_title),
                            tint = extColors.inkSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Undo & Redo
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.testTag("undo_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Undo,
                        contentDescription = stringResource(R.string.action_undo),
                        tint = if (canUndo) extColors.inkPrimary else extColors.inkSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(21.dp),
                    )
                }

                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier.testTag("redo_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Redo,
                        contentDescription = stringResource(R.string.action_redo),
                        tint = if (canRedo) extColors.inkPrimary else extColors.inkSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(21.dp),
                    )
                }

                if (!isCompact) {
                    IconButton(
                        onClick = onSave,
                        modifier = Modifier.testTag("save_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Save,
                            contentDescription = stringResource(R.string.action_save),
                            tint = if (hasUnsavedChanges) extColors.selectionAccent else extColors.inkPrimary,
                            modifier = Modifier.size(21.dp),
                        )
                    }

                    IconButton(
                        onClick = onOpenProjects,
                        modifier = Modifier.testTag("projects_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = stringResource(R.string.action_projects),
                            tint = extColors.inkPrimary,
                            modifier = Modifier.size(21.dp),
                        )
                    }

                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = stringResource(R.string.action_toggle_theme),
                            tint = extColors.inkPrimary,
                            modifier = Modifier.size(21.dp),
                        )
                    }

                    Button(
                        onClick = onOpenExport,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag("export_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_export),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else {
                    IconButton(
                        onClick = onOpenExport,
                        modifier = Modifier.testTag("export_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = stringResource(R.string.action_export),
                            tint = extColors.selectionAccent,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("more_menu_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "More actions",
                                tint = extColors.inkPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_save)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Save, contentDescription = null)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onSave()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_projects)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenProjects()
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(if (isDarkMode) "Light Mode" else "Dark Mode")
                                },
                                leadingIcon = {
                                    Icon(
                                        if (isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onToggleTheme()
                                },
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(extColors.chromeBorder),
            )
        }
    }
}

@Composable
fun ConnectModeBanner(
    visible: Boolean,
    hasSourceNode: Boolean,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extColors = LocalFlowchartColors.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, extColors.selectionAccent),
            shadowElevation = 4.dp,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            ) {
                Text(
                    text = if (hasSourceNode) {
                        stringResource(R.string.connect_prompt)
                    } else {
                        "Tap starting shape, then target shape"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("cancel_connect_button"),
                ) {
                    Text(
                        text = stringResource(R.string.connect_cancel),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
fun SelectionContextualToolbar(
    selectedNode: FlowchartNode?,
    selectedEdge: FlowchartEdge?,
    selectedEdgeSourceIsDecision: Boolean,
    onEditNodeText: (String) -> Unit,
    onCycleAlign: (String) -> Unit,
    onStartConnect: () -> Unit,
    onDuplicateNode: () -> Unit,
    onEditEdgeLabel: (String) -> Unit,
    onQuickEdgeLabel: (String, String) -> Unit,
    onFlipEdge: (String) -> Unit,
    onDeleteSelected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extColors = LocalFlowchartColors.current
    val visible = selectedNode != null || selectedEdge != null

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = extColors.chromeSurface,
            border = BorderStroke(1.dp, extColors.chromeBorder),
            shadowElevation = 6.dp,
            modifier = Modifier.testTag("contextual_toolbar"),
        ) {
            if (selectedNode != null) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(
                        onClick = { onEditNodeText(selectedNode.id) },
                        modifier = Modifier.testTag("ctx_edit_text"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.action_edit_text),
                            tint = extColors.inkPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    val alignIcon = when (selectedNode.textAlign) {
                        NodeTextAlign.START -> Icons.AutoMirrored.Outlined.AlignHorizontalLeft
                        NodeTextAlign.CENTER -> Icons.Outlined.FormatAlignCenter
                        NodeTextAlign.END -> Icons.AutoMirrored.Outlined.AlignHorizontalRight
                    }
                    IconButton(
                        onClick = { onCycleAlign(selectedNode.id) },
                        modifier = Modifier.testTag("ctx_align_text"),
                    ) {
                        Icon(
                            imageVector = alignIcon,
                            contentDescription = stringResource(R.string.action_align),
                            tint = extColors.inkPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = onStartConnect,
                        modifier = Modifier.testTag("ctx_connect_shape"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountTree,
                            contentDescription = stringResource(R.string.action_connect),
                            tint = extColors.selectionAccent,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = onDuplicateNode,
                        modifier = Modifier.testTag("ctx_duplicate_shape"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.action_duplicate),
                            tint = extColors.inkPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = onDeleteSelected,
                        modifier = Modifier.testTag("ctx_delete_selected"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            } else if (selectedEdge != null) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = { onEditEdgeLabel(selectedEdge.id) },
                        modifier = Modifier.testTag("ctx_edit_edge_label"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.action_edit_label),
                            tint = extColors.inkPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    if (selectedEdgeSourceIsDecision) {
                        QuickBranchChip(
                            text = "YES",
                            selected = selectedEdge.label.equals("YES", ignoreCase = true),
                            onClick = { onQuickEdgeLabel(selectedEdge.id, "YES") },
                        )
                        QuickBranchChip(
                            text = "NO",
                            selected = selectedEdge.label.equals("NO", ignoreCase = true),
                            onClick = { onQuickEdgeLabel(selectedEdge.id, "NO") },
                        )
                    }

                    IconButton(
                        onClick = { onFlipEdge(selectedEdge.id) },
                        modifier = Modifier.testTag("ctx_flip_edge"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SwapHoriz,
                            contentDescription = stringResource(R.string.action_flip_direction),
                            tint = extColors.inkPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = onDeleteSelected,
                        modifier = Modifier.testTag("ctx_delete_selected"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickBranchChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val extColors = LocalFlowchartColors.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            )
            .border(
                width = 1.dp,
                color = if (selected) extColors.selectionAccent else extColors.chromeBorder,
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) extColors.selectionAccent else extColors.inkPrimary,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
