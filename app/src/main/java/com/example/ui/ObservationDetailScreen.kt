package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ExportFormat
import com.example.data.ObservationEntity
import com.example.data.ReportExporter
import com.example.ui.theme.LocalFieldStatusColors
import kotlinx.coroutines.launch
import java.io.File

private enum class ComparisonMode {
    SIDE_BY_SIDE,
    SLIDER
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ObservationDetailScreen(
    observationId: Long,
    viewModel: ObservationViewModel,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val statusColors = LocalFieldStatusColors.current

    val observation by viewModel.observeObservation(observationId)
        .collectAsStateWithLifecycle(initialValue = null)

    var comparisonMode by remember { mutableStateOf(ComparisonMode.SIDE_BY_SIDE) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var zoomedPhoto by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }

    val cameraDeniedMsg = stringResource(R.string.error_camera_permission)
    val photoController = rememberPhotoPickerController(
        onPhotoPersisted = { slot, savedPath ->
            val current = observation ?: return@rememberPhotoPickerController
            if (slot == PhotoSlot.AFTER) {
                viewModel.attachAfterPhoto(current, savedPath)
            } else {
                scope.launch {
                    viewModel.updateObservation(
                        existing = current,
                        title = current.title,
                        location = current.location,
                        description = current.description,
                        beforePhotoPath = savedPath,
                        afterPhotoPath = current.afterPhotoPath,
                        category = current.category,
                        priority = current.priority,
                        isResolved = current.isResolved
                    )
                }
            }
        },
        onPermissionDenied = {
            scope.launch { snackbarHostState.showSnackbar(cameraDeniedMsg) }
        },
        onProcessingChanged = { isProcessingPhoto = it }
    )

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                title = {
                    Text(
                        text = observation?.caseCode ?: "Observation",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    if (observation != null) {
                        IconButton(
                            onClick = { onEdit(observation!!.id) },
                            modifier = Modifier.testTag("detail_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.action_edit)
                            )
                        }
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier.testTag("detail_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        val item = observation
        if (item == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Loading observation…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Scaffold
        }

        val hasBefore = !item.beforePhotoPath.isNullOrBlank() && File(item.beforePhotoPath).exists()
        val hasAfter = !item.afterPhotoPath.isNullOrBlank() && File(item.afterPhotoPath).exists()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AnimatedVisibility(visible = isProcessingPhoto || isExporting) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                // Mode Switcher when BOTH photos are attached
                if (hasBefore && hasAfter) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = comparisonMode == ComparisonMode.SIDE_BY_SIDE,
                            onClick = { comparisonMode = ComparisonMode.SIDE_BY_SIDE },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.ViewColumn,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        ) {
                            Text(stringResource(R.string.mode_side_by_side))
                        }
                        SegmentedButton(
                            selected = comparisonMode == ComparisonMode.SLIDER,
                            onClick = { comparisonMode = ComparisonMode.SLIDER },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.Compare,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        ) {
                            Text(stringResource(R.string.mode_slider))
                        }
                    }
                }

                // Photos Showcase
                if (hasBefore && hasAfter && comparisonMode == ComparisonMode.SLIDER) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        BeforeAfterComparisonSlider(
                            beforePath = item.beforePhotoPath!!,
                            afterPath = item.afterPhotoPath!!,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f)
                                .testTag("before_after_slider")
                        )
                        Text(
                            text = stringResource(R.string.slider_instruction),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val wide = maxWidth >= 540.dp
                        if (wide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                DetailPhotoPane(
                                    photoPath = item.beforePhotoPath,
                                    badgeLabel = stringResource(R.string.badge_before),
                                    isAfter = false,
                                    onZoom = { zoomedPhoto = it to false },
                                    onCamera = { photoController.launchCamera(PhotoSlot.BEFORE) },
                                    onGallery = { photoController.launchGallery(PhotoSlot.BEFORE) },
                                    modifier = Modifier.weight(1f)
                                )
                                DetailPhotoPane(
                                    photoPath = item.afterPhotoPath,
                                    badgeLabel = stringResource(R.string.badge_after),
                                    isAfter = true,
                                    onZoom = { zoomedPhoto = it to true },
                                    onCamera = { photoController.launchCamera(PhotoSlot.AFTER) },
                                    onGallery = { photoController.launchGallery(PhotoSlot.AFTER) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                DetailPhotoPane(
                                    photoPath = item.beforePhotoPath,
                                    badgeLabel = stringResource(R.string.badge_before),
                                    isAfter = false,
                                    onZoom = { zoomedPhoto = it to false },
                                    onCamera = { photoController.launchCamera(PhotoSlot.BEFORE) },
                                    onGallery = { photoController.launchGallery(PhotoSlot.BEFORE) }
                                )
                                DetailPhotoPane(
                                    photoPath = item.afterPhotoPath,
                                    badgeLabel = stringResource(R.string.badge_after),
                                    isAfter = true,
                                    onZoom = { zoomedPhoto = it to true },
                                    onCamera = { photoController.launchCamera(PhotoSlot.AFTER) },
                                    onGallery = { photoController.launchGallery(PhotoSlot.AFTER) }
                                )
                            }
                        }
                    }
                }

                // Observation Overview Card
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = item.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                PriorityBadge(priority = item.priority)
                            }
                            StatusBadge(isResolved = item.isResolved)
                        }

                        Text(
                            text = item.title.ifBlank { item.caseCode },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = "Updated ${formatRelativeDate(item.updatedAtMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FilledTonalButton(
                            onClick = { viewModel.toggleResolved(item) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("toggle_resolved_button"),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (item.isResolved) {
                                    statusColors.beforeContainer
                                } else {
                                    statusColors.afterContainer
                                },
                                contentColor = if (item.isResolved) {
                                    statusColors.onBeforeContainer
                                } else {
                                    statusColors.onAfterContainer
                                }
                            )
                        ) {
                            Icon(
                                imageVector = if (item.isResolved) Icons.Rounded.Replay else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    if (item.isResolved) R.string.action_reopen_issue
                                    else R.string.action_mark_resolved
                                ),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                // Location Card
                DetailInfoCard(
                    icon = Icons.Rounded.LocationOn,
                    label = stringResource(R.string.section_location),
                    content = item.location.ifBlank { stringResource(R.string.empty_location_note) },
                    isEmpty = item.location.isBlank()
                )

                // Share & Export Section
                val exportErrorMsg = stringResource(R.string.error_export_failed)
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileDownload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.section_export),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExportFormatButton(
                                label = stringResource(R.string.export_pdf),
                                icon = Icons.Rounded.PictureAsPdf,
                                enabled = !isExporting,
                                onClick = {
                                    scope.launch {
                                        isExporting = true
                                        val ok = ReportExporter.shareObservation(context, item, ExportFormat.PDF)
                                        isExporting = false
                                        if (!ok) snackbarHostState.showSnackbar(exportErrorMsg)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_pdf_button")
                            )
                            ExportFormatButton(
                                label = stringResource(R.string.export_excel),
                                icon = Icons.Rounded.TableChart,
                                enabled = !isExporting,
                                onClick = {
                                    scope.launch {
                                        isExporting = true
                                        val ok = ReportExporter.shareObservation(context, item, ExportFormat.EXCEL)
                                        isExporting = false
                                        if (!ok) snackbarHostState.showSnackbar(exportErrorMsg)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_excel_button")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExportFormatButton(
                                label = stringResource(R.string.export_word),
                                icon = Icons.Rounded.Article,
                                enabled = !isExporting,
                                onClick = {
                                    scope.launch {
                                        isExporting = true
                                        val ok = ReportExporter.shareObservation(context, item, ExportFormat.WORD)
                                        isExporting = false
                                        if (!ok) snackbarHostState.showSnackbar(exportErrorMsg)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_word_button")
                            )
                            ExportFormatButton(
                                label = stringResource(R.string.export_ppt),
                                icon = Icons.Rounded.Slideshow,
                                enabled = !isExporting,
                                onClick = {
                                    scope.launch {
                                        isExporting = true
                                        val ok = ReportExporter.shareObservation(context, item, ExportFormat.PPT)
                                        isExporting = false
                                        if (!ok) snackbarHostState.showSnackbar(exportErrorMsg)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_ppt_button")
                            )
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    isExporting = true
                                    val ok = ReportExporter.shareComparisonCard(context, item)
                                    isExporting = false
                                    if (!ok) snackbarHostState.showSnackbar(exportErrorMsg)
                                }
                            },
                            enabled = !isExporting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("share_card_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = stringResource(R.string.action_share_card))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showDeleteDialog && observation != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteObservation(observation!!) {
                            onBack()
                        }
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    zoomedPhoto?.let { (path, isAfter) ->
        FullScreenPhotoDialog(
            photoPath = path,
            badgeLabel = stringResource(if (isAfter) R.string.badge_after else R.string.badge_before),
            isAfter = isAfter,
            onDismiss = { zoomedPhoto = null }
        )
    }
}

@Composable
private fun DetailPhotoPane(
    photoPath: String?,
    badgeLabel: String,
    isAfter: Boolean,
    onZoom: (String) -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fileExists = !photoPath.isNullOrBlank() && File(photoPath).exists()
    val statusColors = LocalFieldStatusColors.current
    val accent = if (isAfter) statusColors.afterAccent else statusColors.beforeAccent
    val tint = if (isAfter) statusColors.afterContainer else statusColors.beforeContainer

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
    ) {
        if (fileExists) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clickable { onZoom(photoPath!!) }
            ) {
                AsyncImage(
                    model = File(photoPath!!),
                    contentDescription = badgeLabel,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                PhotoRoleBadge(
                    text = badgeLabel,
                    isAfter = isAfter,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tint.copy(alpha = 0.25f))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PhotoRoleBadge(text = badgeLabel, isAfter = isAfter)
                Icon(
                    imageVector = Icons.Rounded.AddAPhoto,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(30.dp)
                )
                Text(
                    text = if (isAfter) {
                        stringResource(R.string.action_add_after_photo)
                    } else {
                        "Attach Before Photo"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCamera,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("detail_${badgeLabel.lowercase()}_camera_button"),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoCamera,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_take_photo))
                    }
                    OutlinedButton(
                        onClick = onGallery,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("detail_${badgeLabel.lowercase()}_gallery_button"),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_pick_gallery))
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailInfoCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    content: String,
    isEmpty: Boolean
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = content,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isEmpty) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}
