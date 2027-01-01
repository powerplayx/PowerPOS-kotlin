package com.powerpos.mobile.ui.screens

import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import com.powerpos.mobile.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.powerpos.mobile.domain.Category
import com.powerpos.mobile.domain.FolderImportFolder
import com.powerpos.mobile.domain.FolderImportFolderReport
import com.powerpos.mobile.domain.FolderImportReport
import com.powerpos.mobile.domain.FolderImportScan
import com.powerpos.mobile.ui.AppUiState
import com.powerpos.mobile.ui.PosViewModel
import com.powerpos.mobile.ui.components.Pill
import com.powerpos.mobile.ui.theme.BrandSoft

/**
 * Imports product photos organised like PowerPOS-online's folder importer:
 * immediate subfolders become (or map to) categories and filenames supply the
 * barcode, description, stock, unit and prices.
 */
@Composable
fun FolderImportDialog(
    state: AppUiState,
    viewModel: PosViewModel,
    onDismiss: () -> Unit,
) {
    var scan by remember { mutableStateOf<FolderImportScan?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var mappings by remember { mutableStateOf<Map<String, Long?>>(emptyMap()) }
    var updateStock by remember { mutableStateOf(true) }
    var report by remember { mutableStateOf<FolderImportReport?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val activeReport = report
    val activeScan = scan

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            scanning = true
            error = null
            report = null
            scan = null
            selected = emptySet()
            mappings = emptyMap()
            viewModel.scanFolderTree(uri) { result ->
                scanning = false
                result.onSuccess { scanned ->
                    scan = scanned
                    selected = scanned.folders.filter { it.ready > 0 }.map { it.name }.toSet()
                    mappings = scanned.folders.associate { folder ->
                        folder.name to state.categories.firstOrNull {
                            it.slug == folder.slug || it.name.equals(folder.name, ignoreCase = true)
                        }?.id
                    }
                }.onFailure { failure ->
                    error = failure.message ?: "The folder could not be scanned."
                }
            }
        }
    }

    fun chooseFolder() {
        error = null
        val initial = runCatching {
            DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Download")
        }.getOrNull()
        folderPicker.launch(initial)
    }

    Dialog(
        onDismissRequest = { if (!importing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 56.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxWidth(0.97f)
                    .heightIn(max = 830.dp),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(shape = RoundedCornerShape(14.dp), color = BrandSoft, modifier = Modifier.size(44.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Import from folder", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Each immediate subfolder becomes or maps to a category.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { if (!importing) onDismiss() }, enabled = !importing) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close folder import")
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        error?.let { message -> ErrorBanner(message) }
                        when {
                            activeReport != null -> FolderImportReportContent(activeReport)
                            activeScan != null -> FolderImportScanContent(
                                scan = activeScan,
                                scanning = scanning,
                                importing = importing,
                                selected = selected,
                                onSelectedChange = { selected = it },
                                mappings = mappings,
                                onMappingChange = { folder, categoryId ->
                                    mappings = mappings + (folder to categoryId)
                                },
                                categories = state.categories,
                                updateStock = updateStock,
                                onUpdateStockChange = { updateStock = it },
                                onChooseFolder = { chooseFolder() },
                            )
                            scanning -> ScanningCard()
                            else -> FolderImportIntro(onChooseFolder = { chooseFolder() })
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val allFolderNames = scan?.folders?.map { it.name }?.toSet().orEmpty()
                    val selectedFolders = scan?.folders?.filter { it.name in selected }.orEmpty()
                    val selectedCount = selectedFolders.size
                    val selectedReady = selectedFolders.sumOf { it.ready }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (activeReport != null) {
                            TextButton(onClick = {
                                report = null
                                scan = null
                                selected = emptySet()
                                mappings = emptyMap()
                                error = null
                            }) { Text("Import more folders") }
                            Spacer(Modifier.weight(1f))
                            Button(onClick = onDismiss, shape = RoundedCornerShape(13.dp)) { Text("Done") }
                        } else {
                            TextButton(onClick = onDismiss, enabled = !importing) { Text("Close") }
                            Spacer(Modifier.weight(1f))
                            Button(
                                onClick = {
                                    val active = scan ?: return@Button
                                    if (importing) return@Button
                                    importing = true
                                    error = null
                                    viewModel.importFolder(active, selected, mappings, updateStock) { result ->
                                        importing = false
                                        result.onSuccess { report = it }
                                            .onFailure { error = it.message ?: "The folders could not be imported." }
                                    }
                                },
                                enabled = !importing && !scanning && selectedCount > 0 && selectedReady > 0,
                                shape = RoundedCornerShape(13.dp),
                            ) {
                                if (importing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Importing…")
                                } else {
                                    Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        when (selectedCount) {
                                            0 -> "Import folders"
                                            1 -> "Import 1 folder"
                                            else -> "Import $selectedCount folders"
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderImportIntro(onChooseFolder: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text("How the folder is read", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "barcode_description_qty_[unit_]",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
            )
            Text(
                "price1_price2_price3.jpg",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Choose a folder whose immediate subfolders are categories, for example Menu/Drinks/885100100009_Thai Iced Tea_42_glass_45_50_55.jpg. Only .jpg and .jpeg files inside those subfolders are scanned; root-level images are ignored.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "A missing barcode receives a stable CNN-AUTO-… barcode. Extra underscores before the three prices are repaired into the unit. Existing products are matched by barcode, preferring the same description.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onChooseFolder, shape = RoundedCornerShape(13.dp)) {
                Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Choose folder")
            }
        }
    }
}

@Composable
private fun ScanningCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
        Spacer(Modifier.height(12.dp))
        Text("Scanning folder…", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun FolderImportScanContent(
    scan: FolderImportScan,
    scanning: Boolean,
    importing: Boolean,
    selected: Set<String>,
    onSelectedChange: (Set<String>) -> Unit,
    mappings: Map<String, Long?>,
    onMappingChange: (String, Long?) -> Unit,
    categories: List<Category>,
    updateStock: Boolean,
    onUpdateStockChange: (Boolean) -> Unit,
    onChooseFolder: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    scan.treeName.ifBlank { "Selected folder" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${countLabel(scan.folders.size, "category folder")} · ${countLabel(scan.totalImages, "JPG")} · ${scan.readyImages} ready",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = onChooseFolder,
                enabled = !scanning && !importing,
                shape = RoundedCornerShape(11.dp),
            ) { Text("Change") }
        }
    }

    if (scan.folders.isEmpty()) {
        Spacer(Modifier.height(14.dp))
        Surface(
            shape = RoundedCornerShape(15.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("No category subfolders with JPG images", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Choose a folder whose immediate subfolders contain product JPGs. Images placed directly in the chosen folder are ignored.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onChooseFolder, enabled = !scanning && !importing) { Text("Choose another folder") }
            }
        }
        return
    }

    val allNames = scan.folders.map { it.name }.toSet()
    val allSelected = selected.containsAll(allNames)
    val selectedCount = scan.folders.count { it.name in selected }
    val selectedReady = scan.folders.filter { it.name in selected }.sumOf { it.ready }

    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = allSelected,
                enabled = !importing,
                role = Role.Checkbox,
                onValueChange = { checked -> onSelectedChange(if (checked) allNames else emptySet()) },
            )
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = allSelected, onCheckedChange = null, enabled = !importing)
        Spacer(Modifier.width(4.dp))
        Text("Select all", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            "$selectedCount of ${scan.folders.size} selected",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    scan.folders.forEach { folder ->
        FolderImportRow(
            folder = folder,
            selected = folder.name in selected,
            onSelectedChange = { checked ->
                onSelectedChange(if (checked) selected + folder.name else selected - folder.name)
            },
            mapping = mappings[folder.name],
            onMappingChange = { categoryId -> onMappingChange(folder.name, categoryId) },
            categories = categories,
            enabled = !importing,
        )
    }

    if (selectedReady == 0) {
        Text(
            "Select at least one folder with a ready JPG image to import.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 6.dp),
        )
    }

    Spacer(Modifier.height(4.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = updateStock,
                enabled = !importing,
                role = Role.Checkbox,
                onValueChange = onUpdateStockChange,
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Checkbox(checked = updateStock, onCheckedChange = null, enabled = !importing)
        Spacer(Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Update stock for existing products",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "Use the quantity encoded in the filename. Existing products are matched by barcode; unmatched barcodes create new products.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FolderImportRow(
    folder: FolderImportFolder,
    selected: Boolean,
    onSelectedChange: (Boolean) -> Unit,
    mapping: Long?,
    onMappingChange: (Long?) -> Unit,
    categories: List<Category>,
    enabled: Boolean,
) {
    var menuOpen by remember(folder.name) { mutableStateOf(false) }
    val mappingLabel = mapping?.let { id -> categories.firstOrNull { it.id == id }?.name }
        ?: "Create / use \"${folder.name}\""

    Surface(
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(modifier = Modifier.padding(start = 8.dp, end = 10.dp, top = 6.dp, bottom = 9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = onSelectedChange,
                    enabled = enabled,
                    modifier = Modifier.semantics { contentDescription = "Import ${folder.name}" },
                )
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        folder.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        folderSummary(folder),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.padding(start = 6.dp, top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Destination",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { menuOpen = true },
                        enabled = enabled,
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            mappingLabel,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Start,
                        )
                        Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Create / use \"${folder.name}\"") },
                            onClick = {
                                onMappingChange(null)
                                menuOpen = false
                            },
                        )
                        categories.forEach { category ->
                            DropdownMenuItem(
                                text = { Text(category.name) },
                                onClick = {
                                    onMappingChange(category.id)
                                    menuOpen = false
                                },
                            )
                        }
                    }
                }
            }
            if (folder.errors > 0) {
                Text(
                    countLabel(folder.errors, "filename problem"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 6.dp, top = 6.dp),
                )
                folder.files.filter { !it.parsed.ok }.take(3).forEach { file ->
                    Text(
                        "${file.name} — ${file.parsed.error ?: "Invalid filename."}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 6.dp, top = 2.dp),
                    )
                }
                if (folder.errors > 3) {
                    Text(
                        "…and ${folder.errors - 3} more",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 6.dp, top = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderImportReportContent(report: FolderImportReport) {
    val clean = report.errors == 0 && report.globalErrors.isEmpty()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (clean) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = if (clean) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(26.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(if (clean) "Import complete" else "Completed with warnings", style = MaterialTheme.typography.titleLarge)
    }
    Spacer(Modifier.height(8.dp))
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                "${countLabel(report.imported, "product")} created · ${countLabel(report.updated, "product")} updated · ${countLabel(report.errors, "issue")}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${countLabel(report.categoriesCreated, "new category", "new categories")} · ${countLabel(report.autoBarcodes, "auto barcode")}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    report.globalErrors.forEach { message ->
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    Spacer(Modifier.height(6.dp))
    report.folders.forEach { folder -> FolderImportReportRow(folder) }
}

@Composable
private fun FolderImportReportRow(folder: FolderImportFolderReport) {
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    folder.folder,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (folder.categoryCreated) Pill("New category")
            }
            Text(
                "Category: ${folder.categoryName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${folder.imported} created · ${folder.updated} updated · ${countLabel(folder.errors, "issue")}" +
                    if (folder.autoBarcodes > 0) " · ${countLabel(folder.autoBarcodes, "auto barcode")}" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            folder.errorDetails.forEach { detail ->
                Text(
                    detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(message, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun folderSummary(folder: FolderImportFolder): String {
    val parts = mutableListOf(countLabel(folder.total, "JPG"), "${folder.ready} ready")
    if (folder.autoBarcodes > 0) parts += countLabel(folder.autoBarcodes, "auto barcode")
    if (folder.repaired > 0) parts += "${folder.repaired} repaired"
    if (folder.errors > 0) parts += countLabel(folder.errors, "issue")
    return parts.joinToString(" · ")
}

private fun countLabel(count: Int, singular: String, plural: String = "${singular}s"): String =
    "$count ${if (count == 1) singular else plural}"
