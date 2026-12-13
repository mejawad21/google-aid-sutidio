package com.example.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.PhotoStorageManager
import com.example.ui.theme.LocalFieldStatusColors
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class PhotoSlot(val key: String) {
    BEFORE("before"),
    AFTER("after")
}

class PhotoPickerController(
    val launchGallery: (PhotoSlot) -> Unit,
    val launchCamera: (PhotoSlot) -> Unit
)

@Composable
fun rememberPhotoPickerController(
    onPhotoPersisted: (PhotoSlot, String) -> Unit,
    onPermissionDenied: () -> Unit,
    onProcessingChanged: (Boolean) -> Unit = {}
): PhotoPickerController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingSlot by remember { mutableStateOf(PhotoSlot.BEFORE) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val slot = pendingSlot
            scope.launch {
                onProcessingChanged(true)
                val savedPath = PhotoStorageManager.persistFromUri(context, uri, slot.key)
                onProcessingChanged(false)
                if (savedPath != null) {
                    onPhotoPersisted(slot, savedPath)
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val tempFile = pendingCameraFile
        pendingCameraFile = null
        if (success && tempFile != null) {
            val slot = pendingSlot
            scope.launch {
                onProcessingChanged(true)
                val savedPath = PhotoStorageManager.persistFromCameraFile(context, tempFile, slot.key)
                onProcessingChanged(false)
                if (savedPath != null) {
                    onPhotoPersisted(slot, savedPath)
                }
            }
        } else {
            tempFile?.delete()
        }
    }

    fun startCamera(ctx: Context, slot: PhotoSlot) {
        pendingSlot = slot
        val (uri, tempFile) = PhotoStorageManager.createCameraCaptureTarget(ctx, slot.key)
        pendingCameraFile = tempFile
        cameraLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startCamera(context, pendingSlot)
        } else {
            onPermissionDenied()
        }
    }

    return remember(context) {
        PhotoPickerController(
            launchGallery = { slot ->
                pendingSlot = slot
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            launchCamera = { slot ->
                pendingSlot = slot
                val hasPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPermission) {
                    startCamera(context, slot)
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            }
        )
    }
}

@Composable
fun StatusBadge(
    isResolved: Boolean,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalFieldStatusColors.current
    val bgColor = if (isResolved) statusColors.afterContainer else statusColors.beforeContainer
    val contentColor = if (isResolved) statusColors.onAfterContainer else statusColors.onBeforeContainer
    val label = if (isResolved) {
        stringResource(R.string.status_resolved)
    } else {
        stringResource(R.string.status_open)
    }

    Surface(
        modifier = modifier,
        color = bgColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (isResolved) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun PriorityBadge(
    priority: String,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalFieldStatusColors.current
    val resolved = com.example.data.ObservationPriority.fromRaw(priority)
    val (bgColor, contentColor) = when (resolved) {
        com.example.data.ObservationPriority.P1 ->
            statusColors.urgentContainer to statusColors.onUrgentContainer
        com.example.data.ObservationPriority.P2 ->
            statusColors.beforeContainer to statusColors.onBeforeContainer
        com.example.data.ObservationPriority.P3 ->
            MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier,
        color = bgColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = resolved.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun PhotoRoleBadge(
    text: String,
    isAfter: Boolean,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalFieldStatusColors.current
    val bgColor = if (isAfter) statusColors.afterAccent else statusColors.beforeAccent

    Surface(
        modifier = modifier,
        color = bgColor,
        contentColor = Color.White,
        shape = RoundedCornerShape(6.dp),
        shadowElevation = 2.dp
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun BeforeAfterComparisonSlider(
    beforePath: String,
    afterPath: String,
    modifier: Modifier = Modifier
) {
    var splitFraction by remember { mutableFloatStateOf(0.5f) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), MaterialTheme.shapes.large)
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    if (size.width > 0) {
                        splitFraction = (splitFraction + dragAmount / size.width.toFloat())
                            .coerceIn(0.06f, 0.94f)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        splitFraction = (offset.x / size.width.toFloat()).coerceIn(0.06f, 0.94f)
                    }
                }
            }
    ) {
        val density = LocalDensity.current
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val splitX = totalWidthPx * splitFraction

        // Base layer: AFTER photo (right side)
        AsyncImage(
            model = File(afterPath),
            contentDescription = stringResource(R.string.label_after_photo),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Clipped overlay: BEFORE photo (left side)
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(with(density) { splitX.toDp() })
                .clipToBounds()
        ) {
            AsyncImage(
                model = File(beforePath),
                contentDescription = stringResource(R.string.label_before_photo),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxHeight()
                    .width(this@BoxWithConstraints.maxWidth)
            )
        }

        // Top badges
        PhotoRoleBadge(
            text = stringResource(R.string.badge_before),
            isAfter = false,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        )
        PhotoRoleBadge(
            text = stringResource(R.string.badge_after),
            isAfter = true,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
        )

        // Vertical divider line + handle
        Canvas(modifier = Modifier.fillMaxSize()) {
            val lineX = size.width * splitFraction
            drawLine(
                color = Color.White,
                start = Offset(lineX, 0f),
                end = Offset(lineX, size.height),
                strokeWidth = 3.dp.toPx()
            )
        }

        Surface(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset {
                    IntOffset(
                        x = (splitX - with(density) { 20.dp.toPx() }).roundToInt(),
                        y = 0
                    )
                }
                .size(40.dp),
            shape = CircleShape,
            color = Color.White,
            shadowElevation = 6.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.CompareArrows,
                    contentDescription = stringResource(R.string.slider_instruction),
                    tint = Color(0xFF141B29),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun FullScreenPhotoDialog(
    photoPath: String,
    badgeLabel: String,
    isAfter: Boolean,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.95f))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = newScale
                        offset = if (newScale > 1f) {
                            offset + pan
                        } else {
                            Offset.Zero
                        }
                    }
                }
        ) {
            AsyncImage(
                model = File(photoPath),
                contentDescription = badgeLabel,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PhotoRoleBadge(text = badgeLabel, isAfter = isAfter)

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color.White.copy(alpha = 0.16f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_back),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun ExportFormatButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun formatRelativeDate(millis: Long): String {
    val formatter = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
    return formatter.format(Date(millis))
}
