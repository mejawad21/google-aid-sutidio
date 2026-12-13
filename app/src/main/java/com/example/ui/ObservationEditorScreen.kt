package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ObservationCategory
import com.example.data.ObservationEntity
import com.example.data.ObservationPriority
import com.example.data.PhotoStorageManager
import com.example.ui.theme.LocalFieldStatusColors
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ObservationEditorScreen(
    observationId: Long?,
    viewModel: ObservationViewModel,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val statusColors = LocalFieldStatusColors.current

    var existingEntity by remember { mutableStateOf<ObservationEntity?>(null) }
    var initialized by rememberSaveable { mutableStateOf(observationId == null) }

    var title by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("") }
    var beforePhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var afterPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var category by rememberSaveable { mutableStateOf(ObservationCategory.GENERAL.label) }
    var priority by rememberSaveable { mutableStateOf(ObservationPriority.P2.label) }
    var isResolved by rememberSaveable { mutableStateOf(false) }

    var isProcessingPhoto by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var zoomedPhoto by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    LaunchedEffect(observationId) {
        if (observationId != null) {
            val loaded = viewModel.getObservation(observationId)
            existingEntity = loaded
            if (loaded != null && !initialized) {
                title = loaded.title
                location = loaded.location
                beforePhotoPath = loaded.beforePhotoPath
                afterPhotoPath = loaded.afterPhotoPath
                category = loaded.category
                priority = ObservationPriority.fromRaw(loaded.priority).label
                isResolved = loaded.isResolved
                initialized = true
            }
        }
    }

    val cameraDeniedMsg = stringResource(R.string.error_camera_permission)
    val photoController = rememberPhotoPickerController(
        onPhotoPersisted = { slot, savedPath ->
            when (slot) {
                PhotoSlot.BEFORE -> {
                    if (beforePhotoPath != null && beforePhotoPath != existingEntity?.beforePhotoPath) {
                        PhotoStorageManager.deletePhotoFile(beforePhotoPath)
                    }
                    beforePhotoPath = savedPath
                }
                PhotoSlot.AFTER -> {
                    if (afterPhotoPath != null && afterPhotoPath != existingEntity?.afterPhotoPath) {
                        PhotoStorageManager.deletePhotoFile(afterPhotoPath)
                    }
                    afterPhotoPath = savedPath
                    isResolved = true
                }
            }
        },
        onPermissionDenied = {
            scope.launch { snackbarHostState.showSnackbar(cameraDeniedMsg) }
        },
        onProcessingChanged = { processing ->
            isProcessingPhoto = processing
        }
    )

    val emptyValidationMsg = stringResource(R.string.error_empty_observation)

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
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                title = {
                    Text(
                        text = if (observationId == null) {
                            stringResource(R.string.action_new_observation)
                        } else {
                            "Edit ${existingEntity?.caseCode ?: "Observation"}"
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shadowElevation = 6.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = {
                            if (title.isBlank() && beforePhotoPath == null && afterPhotoPath == null) {
                                scope.launch { snackbarHostState.showSnackbar(emptyValidationMsg) }
                                return@Button
                            }
                            scope.launch {
                                isSaving = true
                                val savedId = if (existingEntity != null) {
                                    viewModel.updateObservation(
                                        existing = existingEntity!!,
                                        title = title,
                                        location = location,
                                        description = "",
                                        beforePhotoPath = beforePhotoPath,
                                        afterPhotoPath = afterPhotoPath,
                                        category = category,
                                        priority = priority,
                                        isResolved = isResolved
                                    )
                                    existingEntity!!.id
                                } else {
                                    viewModel.createObservation(
                                        title = title,
                                        location = location,
                                        description = "",
                                        beforePhotoPath = beforePhotoPath,
                                        afterPhotoPath = afterPhotoPath,
                                        category = category,
                                        priority = priority,
                                        isResolved = isResolved
                                    )
                                }
                                isSaving = false
                                onSaved(savedId)
                            }
                        },
                        enabled = !isSaving && !isProcessingPhoto,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .height(52.dp)
                            .testTag("save_observation_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = stringResource(
                                if (observationId == null) R.string.action_save_observation
                                else R.string.action_update_observation
                            ),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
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
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AnimatedVisibility(visible = isProcessingPhoto) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                // SECTION 1: BEFORE & AFTER PHOTOS
                EditorSectionHeader(
                    icon = Icons.Rounded.AddAPhoto,
                    title = stringResource(R.string.section_photos)
                )

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val sideBySide = maxWidth >= 560.dp
                    if (sideBySide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PhotoSlotEditorCard(
                                label = stringResource(R.string.label_before_photo),
                                badgeText = stringResource(R.string.badge_before),
                                hint = stringResource(R.string.hint_before_photo),
                                photoPath = beforePhotoPath,
                                isAfter = false,
                                onTakePhoto = { photoController.launchCamera(PhotoSlot.BEFORE) },
                                onPickGallery = { photoController.launchGallery(PhotoSlot.BEFORE) },
                                onRemove = {
                                    if (beforePhotoPath != existingEntity?.beforePhotoPath) {
                                        PhotoStorageManager.deletePhotoFile(beforePhotoPath)
                                    }
                                    beforePhotoPath = null
                                },
                                onPhotoClick = { path -> zoomedPhoto = path to false },
                                modifier = Modifier.weight(1f)
                            )
                            PhotoSlotEditorCard(
                                label = stringResource(R.string.label_after_photo),
                                badgeText = stringResource(R.string.badge_after),
                                hint = stringResource(R.string.hint_after_photo),
                                photoPath = afterPhotoPath,
                                isAfter = true,
                                onTakePhoto = { photoController.launchCamera(PhotoSlot.AFTER) },
                                onPickGallery = { photoController.launchGallery(PhotoSlot.AFTER) },
                                onRemove = {
                                    if (afterPhotoPath != existingEntity?.afterPhotoPath) {
                                        PhotoStorageManager.deletePhotoFile(afterPhotoPath)
                                    }
                                    afterPhotoPath = null
                                },
                                onPhotoClick = { path -> zoomedPhoto = path to true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            PhotoSlotEditorCard(
                                label = stringResource(R.string.label_before_photo),
                                badgeText = stringResource(R.string.badge_before),
                                hint = stringResource(R.string.hint_before_photo),
                                photoPath = beforePhotoPath,
                                isAfter = false,
                                onTakePhoto = { photoController.launchCamera(PhotoSlot.BEFORE) },
                                onPickGallery = { photoController.launchGallery(PhotoSlot.BEFORE) },
                                onRemove = {
                                    if (beforePhotoPath != existingEntity?.beforePhotoPath) {
                                        PhotoStorageManager.deletePhotoFile(beforePhotoPath)
                                    }
                                    beforePhotoPath = null
                                },
                                onPhotoClick = { path -> zoomedPhoto = path to false }
                            )
                            PhotoSlotEditorCard(
                                label = stringResource(R.string.label_after_photo),
                                badgeText = stringResource(R.string.badge_after),
                                hint = stringResource(R.string.hint_after_photo),
                                photoPath = afterPhotoPath,
                                isAfter = true,
                                onTakePhoto = { photoController.launchCamera(PhotoSlot.AFTER) },
                                onPickGallery = { photoController.launchGallery(PhotoSlot.AFTER) },
                                onRemove = {
                                    if (afterPhotoPath != existingEntity?.afterPhotoPath) {
                                        PhotoStorageManager.deletePhotoFile(afterPhotoPath)
                                    }
                                    afterPhotoPath = null
                                },
                                onPhotoClick = { path -> zoomedPhoto = path to true }
                            )
                        }
                    }
                }

                // SECTION 2: OBSERVATION
                EditorSectionHeader(
                    icon = Icons.Rounded.Visibility,
                    title = stringResource(R.string.section_observation)
                )

                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("observation_title_input"),
                            label = { Text(stringResource(R.string.section_observation)) },
                            placeholder = { Text(stringResource(R.string.hint_observation_title)) },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.label_category),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ObservationCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = category == cat.label,
                                        onClick = { category = cat.label },
                                        label = { Text(cat.label) }
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.label_priority),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ObservationPriority.entries.forEach { prio ->
                                    FilterChip(
                                        selected = priority == prio.label,
                                        onClick = { priority = prio.label },
                                        label = { Text(prio.label) },
                                        modifier = Modifier.testTag("priority_chip_${prio.label.lowercase()}")
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isResolved) {
                                    stringResource(R.string.status_resolved)
                                } else {
                                    stringResource(R.string.status_open)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isResolved) statusColors.afterAccent else statusColors.beforeAccent
                            )
                            Switch(
                                checked = isResolved,
                                onCheckedChange = { isResolved = it },
                                modifier = Modifier.testTag("resolved_status_switch")
                            )
                        }
                    }
                }

                // SECTION 3: LOCATION
                EditorSectionHeader(
                    icon = Icons.Rounded.LocationOn,
                    title = stringResource(R.string.section_location)
                )

                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        OutlinedTextField(
                            value = location,
                            onValueChange = { location = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("location_input"),
                            label = { Text(stringResource(R.string.section_location)) },
                            placeholder = { Text(stringResource(R.string.hint_location)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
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
private fun EditorSectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun PhotoSlotEditorCard(
    label: String,
    badgeText: String,
    hint: String,
    photoPath: String?,
    isAfter: Boolean,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
    onRemove: () -> Unit,
    onPhotoClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalFieldStatusColors.current
    val accent = if (isAfter) statusColors.afterAccent else statusColors.beforeAccent
    val containerTint = if (isAfter) statusColors.afterContainer else statusColors.beforeContainer
    val onContainer = if (isAfter) statusColors.onAfterContainer else statusColors.onBeforeContainer
    val hasValidPhoto = !photoPath.isNullOrBlank() && File(photoPath).exists()

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, accent.copy(alpha = if (hasValidPhoto) 0.7f else 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = containerTint,
                    contentColor = onContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (hasValidPhoto) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("remove_${badgeText.lowercase()}_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_remove_photo),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (hasValidPhoto) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onPhotoClick(photoPath!!) }
                ) {
                    AsyncImage(
                        model = File(photoPath!!),
                        contentDescription = label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    PhotoRoleBadge(
                        text = badgeText,
                        isAfter = isAfter,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(MaterialTheme.shapes.medium)
                        .background(containerTint.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            imageVector = if (isAfter) Icons.Rounded.CheckCircle else Icons.Rounded.AddAPhoto,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onTakePhoto,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("${badgeText.lowercase()}_camera_button"),
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.action_take_photo))
                }

                OutlinedButton(
                    onClick = onPickGallery,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("${badgeText.lowercase()}_gallery_button"),
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.action_pick_gallery))
                }
            }
        }
    }
}
