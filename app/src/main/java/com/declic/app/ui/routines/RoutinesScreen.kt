package com.declic.app.ui.routines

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Battery2Bar
import androidx.compose.material.icons.rounded.Battery5Bar
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.declic.app.data.local.entity.EnergyLevel
import com.declic.app.data.local.entity.RoutinePeriod
import com.declic.app.data.local.entity.RoutineStepEntity
import com.declic.app.ui.theme.DeclicTheme

@Composable
fun RoutinesScreen(
    viewModel: RoutinesViewModel,
    onGuidedRoutineLaunched: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val extendedColors = DeclicTheme.extendedColors

    var showEditorDialog by remember { mutableStateOf(false) }
    var editingStep by remember { mutableStateOf<RoutineStepEntity?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // 1. Header with Victories badge + Edit toggle
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Mes Routines",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(9999.dp),
                        color = extendedColors.terracottaContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = extendedColors.terracotta,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${uiState.totalVictoriesCount} victoires",
                                style = MaterialTheme.typography.labelMedium,
                                color = extendedColors.onTerracottaContainer,
                            )
                        }
                    }

                    Surface(
                        onClick = viewModel::toggleEditMode,
                        shape = CircleShape,
                        color = if (uiState.isEditMode) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (uiState.isEditMode) {
                                    Icons.Rounded.Check
                                } else {
                                    Icons.Outlined.Edit
                                },
                                contentDescription = if (uiState.isEditMode) {
                                    "Terminer la modification"
                                } else {
                                    "Personnaliser la routine"
                                },
                                tint = if (uiState.isEditMode) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        // 2. Period Segmented Selector (Matin / Soir / Départ)
        item(key = "period_tabs") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(9999.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        RoutinePeriod.MORNING to "Matin",
                        RoutinePeriod.EVENING to "Soir",
                        RoutinePeriod.DEPARTURE to "Départ",
                    ).forEach { (period, label) ->
                        val selected = uiState.selectedPeriod == period
                        Surface(
                            onClick = { viewModel.selectPeriod(period) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(9999.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.surfaceContainer
                            } else {
                                Color.Transparent
                            },
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Energy Battery Selector Card
        item(key = "battery_selector") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Quelle est ta batterie aujourd'hui ?",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BatteryEnergyTile(
                            label = "Survie",
                            minutes = uiState.minutesByEnergyLevel[EnergyLevel.SURVIVAL] ?: 0,
                            icon = Icons.Rounded.Battery2Bar,
                            selected = uiState.energyLevel == EnergyLevel.SURVIVAL,
                            iconTint = extendedColors.slateBlue,
                            onClick = { viewModel.selectEnergyLevel(EnergyLevel.SURVIVAL) },
                            modifier = Modifier.weight(1f),
                        )
                        BatteryEnergyTile(
                            label = "Normale",
                            minutes = uiState.minutesByEnergyLevel[EnergyLevel.NORMAL] ?: 0,
                            icon = Icons.Rounded.Battery5Bar,
                            selected = uiState.energyLevel == EnergyLevel.NORMAL,
                            iconTint = MaterialTheme.colorScheme.primary,
                            onClick = { viewModel.selectEnergyLevel(EnergyLevel.NORMAL) },
                            modifier = Modifier.weight(1f),
                        )
                        BatteryEnergyTile(
                            label = "Pleine",
                            minutes = uiState.minutesByEnergyLevel[EnergyLevel.FULL] ?: 0,
                            icon = Icons.Rounded.BatteryFull,
                            selected = uiState.energyLevel == EnergyLevel.FULL,
                            iconTint = MaterialTheme.colorScheme.primary,
                            onClick = { viewModel.selectEnergyLevel(EnergyLevel.FULL) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // 4. Gentle reassuring mode banner
        item(key = "mode_banner") {
            val message = when (uiState.energyLevel) {
                EnergyLevel.SURVIVAL ->
                    "Mode Survie activé : l'essentiel suffit largement aujourd'hui."
                EnergyLevel.NORMAL ->
                    "Mode Normale activé : un rythme doux et équilibré."
                EnergyLevel.FULL ->
                    "Mode Pleine énergie activé : profite de ton élan sans te presser."
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = extendedColors.slateBlueContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Spa,
                        contentDescription = null,
                        tint = extendedColors.slateBlue,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = extendedColors.onSlateBlueContainer,
                    )
                }
            }
        }

        // 5. Adaptive Routine Steps Checklist
        itemsIndexed(
            items = uiState.visibleSteps,
            key = { _, item -> item.step.id },
        ) { index, item ->
            RoutineStepCard(
                item = item,
                index = index,
                totalCount = uiState.visibleSteps.size,
                isEditMode = uiState.isEditMode,
                onToggleCheck = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.toggleStepChecked(item)
                },
                onMoveUp = { viewModel.moveStepUp(index) },
                onMoveDown = { viewModel.moveStepDown(index) },
                onEdit = {
                    editingStep = item.step
                    showEditorDialog = true
                },
                onDelete = { viewModel.deleteStep(item.step) },
            )
        }

        // Add step button (always accessible in edit mode, or quietly below list)
        item(key = "add_routine_step") {
            if (uiState.isEditMode) {
                OutlinedButton(
                    onClick = {
                        editingStep = null
                        showEditorDialog = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(9999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Ajouter une étape à cette routine",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        // 6. Launch Guided Routine primary pill CTA
        item(key = "launch_guided") {
            Button(
                onClick = {
                    if (viewModel.startGuidedRoutine()) {
                        onGuidedRoutineLaunched()
                    }
                },
                enabled = uiState.visibleSteps.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(9999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                contentPadding = PaddingValues(vertical = 16.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Lancer la routine guidée",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }

    if (showEditorDialog) {
        RoutineStepEditorDialog(
            existingStep = editingStep,
            defaultEnergyLevel = uiState.energyLevel,
            onDismiss = { showEditorDialog = false },
            onSave = { title, minutes, energy, isMed, reminderTime ->
                viewModel.saveStep(
                    existingStep = editingStep,
                    title = title,
                    estimatedMinutes = minutes,
                    energyLevel = energy,
                    isMedicationReminder = isMed,
                    reminderTime = reminderTime,
                )
                showEditorDialog = false
            },
        )
    }
}

@Composable
private fun BatteryEnergyTile(
    label: String,
    minutes: Int,
    icon: ImageVector,
    selected: Boolean,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extendedColors = DeclicTheme.extendedColors

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = if (selected) {
            extendedColors.slateBlueContainer
        } else {
            MaterialTheme.colorScheme.background
        },
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                extendedColors.slateBlue
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) extendedColors.slateBlue else iconTint,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    extendedColors.onSlateBlueContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            Text(
                text = "$minutes min",
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) {
                    extendedColors.onSlateBlueContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun RoutineStepCard(
    item: RoutineStepItemUi,
    index: Int,
    totalCount: Int,
    isEditMode: Boolean,
    onToggleCheck: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val step = item.step
    val extendedColors = DeclicTheme.extendedColors

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = if (item.isDoneToday) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (item.isDoneToday) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // 48dp accessible touch target around the 24dp visual circle
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .semantics {
                                contentDescription = if (item.isDoneToday) {
                                    "${step.title} — fait, appuyer pour décocher"
                                } else {
                                    "Marquer ${step.title} comme fait"
                                }
                            }
                            .clickable(role = Role.Checkbox, onClick = onToggleCheck),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(
                                    if (item.isDoneToday) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .border(
                                    width = 2.dp,
                                    color = if (item.isDoneToday || step.isMedicationReminder) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    },
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (item.isDoneToday) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Fait",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = step.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                textDecoration = if (item.isDoneToday) {
                                    TextDecoration.LineThrough
                                } else {
                                    TextDecoration.None
                                },
                            ),
                            color = if (item.isDoneToday) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )

                        // Medication tracker badge — eliminates double-dosing doubt
                        if (step.isMedicationReminder) {
                            if (item.medicationTakenTimeFormatted != null) {
                                Surface(
                                    shape = RoundedCornerShape(9999.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = "Pris aujourd'hui à ${item.medicationTakenTimeFormatted}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(9999.dp),
                                    color = extendedColors.terracottaContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (step.reminderTime != null) {
                                                Icons.Rounded.Schedule
                                            } else {
                                                Icons.Rounded.Medication
                                            },
                                            contentDescription = null,
                                            tint = extendedColors.onTerracottaContainer,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = step.reminderTime?.let { "Rappel $it" } ?: "Traitement",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extendedColors.onTerracottaContainer,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(9999.dp),
                    color = if (item.isDoneToday) {
                        MaterialTheme.colorScheme.surfaceContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                ) {
                    Text(
                        text = "${step.estimatedMinutes} min",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.isDoneToday) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            if (isEditMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (totalCount > 1) {
                        IconButton(
                            onClick = onMoveUp,
                            enabled = index > 0,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Monter l'étape",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = onMoveDown,
                            enabled = index < totalCount - 1,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Descendre l'étape",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Modifier l'étape",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Supprimer l'étape",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutineStepEditorDialog(
    existingStep: RoutineStepEntity?,
    defaultEnergyLevel: EnergyLevel,
    onDismiss: () -> Unit,
    onSave: (String, Int, EnergyLevel, Boolean, String?) -> Unit,
) {
    var title by remember { mutableStateOf(existingStep?.title.orEmpty()) }
    var minutes by remember { mutableIntStateOf(existingStep?.estimatedMinutes ?: 2) }
    var energyLevel by remember { mutableStateOf(existingStep?.energyLevel ?: defaultEnergyLevel) }
    var isMedication by remember { mutableStateOf(existingStep?.isMedicationReminder ?: false) }
    var reminderTime by remember { mutableStateOf(existingStep?.reminderTime.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                text = if (existingStep == null) "Nouvelle étape" else "Modifier l'étape",
                style = MaterialTheme.typography.headlineMedium,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Intitulé") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Durée :", style = MaterialTheme.typography.labelLarge)
                    listOf(1, 2, 5, 10).forEach { m ->
                        Surface(
                            onClick = { minutes = m },
                            shape = RoundedCornerShape(9999.dp),
                            color = if (minutes == m) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                        ) {
                            Text(
                                text = "$m min",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        EnergyLevel.SURVIVAL to "Survie",
                        EnergyLevel.NORMAL to "Normale",
                        EnergyLevel.FULL to "Pleine",
                    ).forEach { (level, label) ->
                        Surface(
                            onClick = { energyLevel = level },
                            shape = RoundedCornerShape(9999.dp),
                            color = if (energyLevel == level) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Rappel de traitement",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Switch(
                        checked = isMedication,
                        onCheckedChange = { isMedication = it },
                    )
                }

                if (isMedication) {
                    OutlinedTextField(
                        value = reminderTime,
                        onValueChange = { reminderTime = it },
                        label = { Text("Heure de rappel (ex. 08:30)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, minutes, energyLevel, isMedication, reminderTime) },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(9999.dp),
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        },
    )
}
