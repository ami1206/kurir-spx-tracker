package com.kurir.spxtracker.ui.screens.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kurir.spxtracker.data.local.StatusKlaim
import com.kurir.spxtracker.ui.components.DropOffCard
import com.kurir.spxtracker.ui.model.DropOffItem
import com.kurir.spxtracker.util.DateFormatter
import java.io.File

/**
 * Layar utama berisi ringkasan paket, pencarian real-time, filter, dan daftar riwayat drop-off.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    externalStatusMessage: String? = null,
    onConsumeExternalMessage: () -> Unit = {},
    onAddClick: () -> Unit,
    onEditClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var itemPendingDelete by remember { mutableStateOf<DropOffItem?>(null) }
    var photoPreviewItem by remember { mutableStateOf<DropOffItem?>(null) }

    LaunchedEffect(uiState.statusMessage, uiState.errorMessage) {
        val message = uiState.statusMessage ?: uiState.errorMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(externalStatusMessage) {
        if (externalStatusMessage != null) {
            snackbarHostState.showSnackbar(externalStatusMessage)
            onConsumeExternalMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Riwayat Drop-Off SPX",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Arsip bukti pengiriman offline-first",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddClick,
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null
                    )
                },
                text = { Text("Catat Drop-Off") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            SummaryRow(
                todayCount = uiState.todayCount,
                totalCount = uiState.totalCount,
                claimedCount = uiState.claimedCount
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Cari no. resi, kode paket, nama, atau alamat") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Hapus pencarian"
                            )
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            FilterChipsSection(
                selectedDateFilter = uiState.selectedDateFilter,
                selectedStatusFilter = uiState.selectedStatusFilter,
                onDateFilterSelected = viewModel::onDateFilterChange,
                onStatusFilterSelected = viewModel::onStatusFilterChange
            )

            Spacer(modifier = Modifier.height(8.dp))

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                uiState.items.isEmpty() -> {
                    EmptyDropOffState(
                        hasActiveFilters = uiState.searchQuery.isNotBlank() ||
                            uiState.selectedDateFilter != DateFilter.SEMUA ||
                            uiState.selectedStatusFilter != StatusFilter.SEMUA,
                        onResetFilters = {
                            viewModel.onSearchQueryChange("")
                            viewModel.onDateFilterChange(DateFilter.SEMUA)
                            viewModel.onStatusFilterChange(StatusFilter.SEMUA)
                        }
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = uiState.items,
                            key = { it.id }
                        ) { item ->
                            DropOffCard(
                                item = item,
                                onEditClick = { onEditClick(item.id) },
                                onDeleteClick = { itemPendingDelete = item },
                                onStatusChange = { newStatus: StatusKlaim ->
                                    viewModel.updateStatusKlaim(item.id, newStatus)
                                },
                                onPhotoClick = { photoPreviewItem = item }
                            )
                        }
                    }
                }
            }
        }
    }

    itemPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { itemPendingDelete = null },
            title = { Text("Hapus Catatan Drop-Off?") },
            text = {
                Text(
                    "Catatan untuk resi ${target.noResi} (${target.namaPenerima}) akan dihapus permanen dari penyimpanan lokal."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteDropOff(target.id)
                        itemPendingDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { itemPendingDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }

    photoPreviewItem?.let { previewItem ->
        val path = previewItem.fotoPath
        if (!path.isNullOrBlank()) {
            Dialog(onDismissRequest = { photoPreviewItem = null }) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = previewItem.noResi,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        AsyncImage(
                            model = File(path),
                            contentDescription = "Foto bukti ${previewItem.noResi}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Text(
                            text = "${previewItem.namaPenerima} • ${DateFormatter.formatDateTime(previewItem.droppedOffAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = { photoPreviewItem = null },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Tutup")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(
    todayCount: Int,
    totalCount: Int,
    claimedCount: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SummaryCard(
            label = "Hari Ini",
            value = todayCount.toString(),
            modifier = Modifier.weight(1f)
        )
        SummaryCard(
            label = "Total Arsip",
            value = totalCount.toString(),
            modifier = Modifier.weight(1f)
        )
        SummaryCard(
            label = "Diklaim",
            value = claimedCount.toString(),
            highlightWarning = claimedCount > 0,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SummaryCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlightWarning: Boolean = false
) {
    val containerColor = if (highlightWarning) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = if (highlightWarning) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 12.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor
            )
        }
    }
}

@Composable
private fun FilterChipsSection(
    selectedDateFilter: DateFilter,
    selectedStatusFilter: StatusFilter,
    onDateFilterSelected: (DateFilter) -> Unit,
    onStatusFilterSelected: (StatusFilter) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DateFilter.entries.forEach { filter ->
                FilterChip(
                    selected = selectedDateFilter == filter,
                    onClick = { onDateFilterSelected(filter) },
                    label = { Text(filter.label) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusFilter.entries.forEach { filter ->
                FilterChip(
                    selected = selectedStatusFilter == filter,
                    onClick = { onStatusFilterSelected(filter) },
                    label = { Text(filter.label) }
                )
            }
        }
    }
}

@Composable
private fun EmptyDropOffState(
    hasActiveFilters: Boolean,
    onResetFilters: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.Inventory2,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = if (hasActiveFilters) {
                "Tidak ada catatan yang cocok"
            } else {
                "Belum ada catatan drop-off"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (hasActiveFilters) {
                "Coba ubah kata kunci pencarian atau reset filter yang aktif."
            } else {
                "Tap tombol \"+ Catat Drop-Off\" di kanan bawah untuk menyimpan bukti pengantaran pertama."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (hasActiveFilters) {
            Spacer(modifier = Modifier.height(12.dp))
            TextButton(onClick = onResetFilters) {
                Text("Reset Filter")
            }
        }
    }
}
