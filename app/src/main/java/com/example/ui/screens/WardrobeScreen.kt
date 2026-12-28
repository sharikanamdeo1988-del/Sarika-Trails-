package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.core.ImageUtils
import com.example.data.BodyProfile
import com.example.data.FitStyle
import com.example.data.GarmentCategory
import com.example.data.GarmentItem
import com.example.data.SavedLookEntity
import com.example.ui.components.BeforeAfterCompareSlider
import com.example.ui.components.GarmentCatalogCard

enum class WardrobeTab(val label: String) {
    LOOKS("Looks"),
    CLOSET("Closet"),
    SIZING("Sizing")
}

@Composable
fun WardrobeScreen(
    initialTab: WardrobeTab,
    savedLooks: List<SavedLookEntity>,
    userGarments: List<GarmentItem>,
    bodyProfile: BodyProfile,
    userDisplayName: String?,
    userEmail: String?,
    userPhoneNumber: String? = null,
    onSignOut: () -> Unit,
    onAddGarment: (Uri, String, GarmentCategory, String) -> Unit,
    onDeleteGarment: (GarmentItem) -> Unit,
    onTryInAr: (GarmentItem) -> Unit,
    onTryInStudio: (GarmentItem) -> Unit,
    onShareLook: (SavedLookEntity) -> Unit,
    onDeleteLook: (SavedLookEntity) -> Unit,
    onSaveBodyProfile: (BodyProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var inspectingLook by remember { mutableStateOf<SavedLookEntity?>(null) }

    // State for Add Garment dialog triggered from zero-permission Photo Picker
    var pendingGarmentUri by remember { mutableStateOf<Uri?>(null) }
    val garmentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) pendingGarmentUri = uri }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Text(
                text = "PERSONAL ATELIER",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.wardrobe_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(14.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                WardrobeTab.entries.forEachIndexed { index, tab ->
                    SegmentedButton(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = WardrobeTab.entries.size
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("wardrobe_tab_${tab.name.lowercase()}")
                    ) {
                        Text(tab.label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        when (activeTab) {
            WardrobeTab.LOOKS -> SavedLooksContent(
                looks = savedLooks,
                onInspect = { inspectingLook = it },
                onShare = onShareLook,
                onDelete = onDeleteLook
            )

            WardrobeTab.CLOSET -> UserClosetContent(
                userGarments = userGarments,
                onAddClick = {
                    garmentPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onTryInAr = onTryInAr,
                onTryInStudio = onTryInStudio,
                onDelete = onDeleteGarment
            )

            WardrobeTab.SIZING -> BodySizingContent(
                currentProfile = bodyProfile,
                userDisplayName = userDisplayName,
                userEmail = userEmail,
                userPhoneNumber = userPhoneNumber,
                onSignOut = onSignOut,
                onSave = onSaveBodyProfile
            )
        }
    }

    pendingGarmentUri?.let { uri ->
        AddGarmentDialog(
            uri = uri,
            onDismiss = { pendingGarmentUri = null },
            onConfirm = { name, category, note ->
                onAddGarment(uri, name, category, note)
                pendingGarmentUri = null
                activeTab = WardrobeTab.CLOSET
            }
        )
    }

    inspectingLook?.let { look ->
        SavedLookDetailDialog(
            look = look,
            onDismiss = { inspectingLook = null },
            onShare = { onShareLook(look) },
            onDelete = {
                onDeleteLook(look)
                inspectingLook = null
            }
        )
    }
}

@Composable
private fun SavedLooksContent(
    looks: List<SavedLookEntity>,
    onInspect: (SavedLookEntity) -> Unit,
    onShare: (SavedLookEntity) -> Unit,
    onDelete: (SavedLookEntity) -> Unit
) {
    if (looks.isEmpty()) {
        EmptyWardrobeCard(
            icon = Icons.Rounded.BookmarkBorder,
            title = stringResource(R.string.empty_looks_title),
            body = stringResource(R.string.empty_looks_body)
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val rows = looks.chunked(2)
        items(rows) { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems.forEach { look ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("saved_look_card_${look.id}")
                            .clickable { onInspect(look) },
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(3f / 3.8f)
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                AsyncImage(
                                    model = look.resultImagePath,
                                    contentDescription = look.garmentName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.92f)
                                ) {
                                    Text(
                                        text = "SIZE ${look.recommendedSize}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiary,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = look.garmentName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${look.fitStyle} · ${look.fitScore}% fit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    IconButton(onClick = { onShare(look) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = stringResource(R.string.content_desc_share_item),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = { onDelete(look) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.content_desc_delete_item),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun UserClosetContent(
    userGarments: List<GarmentItem>,
    onAddClick: () -> Unit,
    onTryInAr: (GarmentItem) -> Unit,
    onTryInStudio: (GarmentItem) -> Unit,
    onDelete: (GarmentItem) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = onAddClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("closet_add_piece_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Upload Outfit Photo to Closet",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        if (userGarments.isEmpty()) {
            item {
                EmptyWardrobeCard(
                    icon = Icons.Rounded.Checkroom,
                    title = stringResource(R.string.empty_closet_title),
                    body = stringResource(R.string.empty_closet_body)
                )
            }
        } else {
            val rows = userGarments.chunked(2)
            items(rows) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowItems.forEach { garment ->
                        GarmentCatalogCard(
                            item = garment,
                            onTryInAr = { onTryInAr(garment) },
                            onTryInPhoto = { onTryInStudio(garment) },
                            onDelete = { onDelete(garment) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun BodySizingContent(
    currentProfile: BodyProfile,
    userDisplayName: String?,
    userEmail: String?,
    userPhoneNumber: String?,
    onSignOut: () -> Unit,
    onSave: (BodyProfile) -> Unit
) {
    var heightCm by remember(currentProfile) { mutableIntStateOf(currentProfile.heightCm) }
    var chestCm by remember(currentProfile) { mutableIntStateOf(currentProfile.chestCm) }
    var waistCm by remember(currentProfile) { mutableIntStateOf(currentProfile.waistCm) }
    var shoulderCm by remember(currentProfile) { mutableIntStateOf(currentProfile.shoulderCm) }
    var preferredFit by remember(currentProfile) { mutableStateOf(currentProfile.preferredFit) }
    var useMetric by remember(currentProfile) { mutableStateOf(currentProfile.useMetric) }

    val draft = BodyProfile(
        heightCm = heightCm,
        chestCm = chestCm,
        waistCm = waistCm,
        shoulderCm = shoulderCm,
        preferredFit = preferredFit,
        useMetric = useMetric
    )

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "ESTIMATED BASE SIZE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                        )
                        Text(
                            text = "Size ${draft.recommendedSize.code}",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Text(
                            text = "${draft.preferredFit.label} silhouette calibrated",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondary
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Straighten,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier
                                .padding(14.dp)
                                .size(28.dp)
                        )
                    }
                }
            }
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Metric Units (cm)", style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = useMetric,
                            onCheckedChange = { useMetric = it },
                            modifier = Modifier.testTag("metric_units_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    MeasurementSlider(
                        label = "Height",
                        valueText = draft.formattedHeight(),
                        value = heightCm.toFloat(),
                        range = 145f..210f,
                        onChange = { heightCm = it.toInt() }
                    )
                    MeasurementSlider(
                        label = "Chest",
                        valueText = draft.formattedMeasure(chestCm),
                        value = chestCm.toFloat(),
                        range = 76f..130f,
                        onChange = { chestCm = it.toInt() }
                    )
                    MeasurementSlider(
                        label = "Waist",
                        valueText = draft.formattedMeasure(waistCm),
                        value = waistCm.toFloat(),
                        range = 58f..120f,
                        onChange = { waistCm = it.toInt() }
                    )
                    MeasurementSlider(
                        label = "Shoulder Width",
                        valueText = draft.formattedMeasure(shoulderCm),
                        value = shoulderCm.toFloat(),
                        range = 34f..56f,
                        onChange = { shoulderCm = it.toInt() }
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "PREFERRED DRAPE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(FitStyle.entries) { fit ->
                            FilterChip(
                                selected = preferredFit == fit,
                                onClick = { preferredFit = fit },
                                label = { Text(fit.label) },
                                modifier = Modifier.height(48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = { onSave(draft) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_measurements_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save Measurements", style = MaterialTheme.typography.labelLarge)
            }
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SIGNED IN ACCOUNT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Drape AR Member",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val accountHandle = userEmail?.takeIf { it.isNotBlank() }
                            ?: userPhoneNumber?.takeIf { it.isNotBlank() }
                        accountHandle?.let { handle ->
                            Text(
                                text = handle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("sign_out_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Sign Out", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun MeasurementSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range
        )
    }
}

@Composable
private fun EmptyWardrobeCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(34.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AddGarmentDialog(
    uri: Uri,
    onDismiss: () -> Unit,
    onConfirm: (String, GarmentCategory, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var fabricNote by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(GarmentCategory.TOPS) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to Your Closet", style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AsyncImage(
                    model = uri,
                    contentDescription = "Selected outfit photo preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Garment name") },
                    placeholder = { Text("e.g. Linen Overshirt") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_garment_name_input")
                )
                OutlinedTextField(
                    value = fabricNote,
                    onValueChange = { fabricNote = it },
                    label = { Text("Fabric or color (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(GarmentCategory.TOPS, GarmentCategory.OUTERWEAR, GarmentCategory.DRESSES)) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        name.ifBlank { "Custom Outfit" },
                        category,
                        fabricNote.ifBlank { "Uploaded garment" }
                    )
                },
                modifier = Modifier.testTag("confirm_add_garment_button")
            ) {
                Text("Save Piece")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SavedLookDetailDialog(
    look: SavedLookEntity,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    var beforeBmp by remember(look.beforeImagePath) { mutableStateOf<Bitmap?>(null) }
    var afterBmp by remember(look.resultImagePath) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(look.id) {
        afterBmp = ImageUtils.decodeScaledBitmapFromPath(look.resultImagePath, 1024)
        beforeBmp = look.beforeImagePath?.let { ImageUtils.decodeScaledBitmapFromPath(it, 1024) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(look.garmentName, style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "Size ${look.recommendedSize} · ${look.fitStyle} · ${look.fitVerdict}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.content_desc_close)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                if (beforeBmp != null && afterBmp != null) {
                    BeforeAfterCompareSlider(
                        beforeBitmap = beforeBmp!!,
                        afterBitmap = afterBmp!!,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(3f / 3.8f)
                    )
                } else {
                    AsyncImage(
                        model = look.resultImagePath,
                        contentDescription = look.garmentName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(3f / 3.8f)
                            .clip(MaterialTheme.shapes.large)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = look.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onShare, modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                    OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
