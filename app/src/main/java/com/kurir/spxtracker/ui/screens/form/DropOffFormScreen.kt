package com.kurir.spxtracker.ui.screens.form

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kurir.spxtracker.util.DateFormatter
import java.io.File

private val QUICK_LOCATION_NOTES = listOf(
    "Diterima langsung",
    "Ditaruh di teras",
    "Titip satpam/keluarga",
    "Masuk pagar"
)

/**
 * Layar form untuk mencatat drop-off baru atau mengedit catatan beserta foto bukti lokal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DropOffFormScreen(
    viewModel: DropOffFormViewModel,
    onNavigateBack: () -> Unit,
    onSavedSuccess: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val tempFile = pendingCameraFilePath?.let(::File)
        pendingCameraFilePath = null
        viewModel.onCameraCaptureResult(success = success, tempFile = tempFile)
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        viewModel.onGalleryPhotoSelected(uri)
    }

    val launchCamera: () -> Unit = {
        viewModel.createCameraCaptureTarget().onSuccess { target ->
            pendingCameraFilePath = target.tempFile.absolutePath
            try {
                takePictureLauncher.launch(target.contentUri)
            } catch (_: ActivityNotFoundException) {
                pendingCameraFilePath = null
                runCatching { if (target.tempFile.exists()) target.tempFile.delete() }
                viewModel.onPhotoActionFailed("Aplikasi kamera tidak tersedia di perangkat ini.")
            }
        }.onFailure {
            viewModel.onPhotoActionFailed("Gagal menyiapkan kamera. Coba pilih dari galeri.")
        }
    }

    val launchGallery: () -> Unit = {
        try {
            pickPhotoLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (_: ActivityNotFoundException) {
            viewModel.onPhotoActionFailed("Pemilih foto galeri tidak tersedia di perangkat ini.")
        }
    }

    LaunchedEffect(uiState.saveSuccess) {
        if (uiState.saveSuccess) {
            val message = if (uiState.isEditMode) {
                "Perubahan catatan berhasil disimpan."
            } else {
                "Catatan drop-off berhasil disimpan."
            }
            viewModel.consumeSaveSuccess()
            onSavedSuccess(message)
        }
    }

    LaunchedEffect(uiState.generalError) {
        val error = uiState.generalError
        if (error != null) {
            snackbarHostState.showSnackbar(error)
            viewModel.clearGeneralError()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.isEditMode) "Edit Drop-Off" else "Catat Drop-Off",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        if (uiState.isLoadingExisting) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = uiState.noResi,
                    onValueChange = viewModel::onNoResiChange,
                    label = { Text("No. Resi *") },
                    placeholder = { Text("Contoh: SPXID0123456789") },
                    isError = uiState.noResiError != null,
                    supportingText = uiState.noResiError?.let { error ->
                        { Text(error) }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = uiState.kodePaket,
                    onValueChange = viewModel::onKodePaketChange,
                    label = { Text("Kode Paket *") },
                    placeholder = { Text("Contoh: A-14 / Instant") },
                    isError = uiState.kodePaketError != null,
                    supportingText = uiState.kodePaketError?.let { error ->
                        { Text(error) }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = uiState.namaPenerima,
                    onValueChange = viewModel::onNamaPenerimaChange,
                    label = { Text("Nama Penerima *") },
                    placeholder = { Text("Nama customer penerima paket") },
                    isError = uiState.namaPenerimaError != null,
                    supportingText = uiState.namaPenerimaError?.let { error ->
                        { Text(error) }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = uiState.alamatRumah,
                    onValueChange = viewModel::onAlamatRumahChange,
                    label = { Text("Alamat Rumah *") },
                    placeholder = { Text("Jalan, nomor rumah, RT/RW, atau patokan") },
                    isError = uiState.alamatRumahError != null,
                    supportingText = uiState.alamatRumahError?.let { error ->
                        { Text(error) }
                    },
                    minLines = 2,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = uiState.noTelp,
                    onValueChange = viewModel::onNoTelpChange,
                    label = { Text("No. Telepon (Opsional)") },
                    placeholder = { Text("08xxxxxxxxxx (boleh dikosongkan)") },
                    supportingText = { Text("Opsional — kosong atau spasi tetap aman disimpan") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Keterangan Cepat Lokasi Taruh (Opsional)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QUICK_LOCATION_NOTES.forEach { preset ->
                            val isSelected = uiState.catatanLokasi.trim() == preset
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    viewModel.onCatatanLokasiChange(if (isSelected) "" else preset)
                                },
                                label = { Text(preset) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = uiState.catatanLokasi,
                    onValueChange = viewModel::onCatatanLokasiChange,
                    label = { Text("Catatan Lokasi Tambahan (Opsional)") },
                    placeholder = { Text("Misal: ditaruh di rak sepatu teras") },
                    minLines = 2,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                PhotoEvidenceSection(
                    fotoPath = uiState.fotoPath,
                    isProcessingPhoto = uiState.isProcessingPhoto,
                    photoError = uiState.photoError,
                    onCaptureCameraClick = launchCamera,
                    onPickGalleryClick = launchGallery,
                    onRemovePhotoClick = viewModel::removePhoto
                )

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { viewModel.submitDropOff() },
                    enabled = !uiState.isSaving && !uiState.isProcessingPhoto,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    if (uiState.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Menyimpan...")
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (uiState.isEditMode) "Simpan Perubahan" else "Simpan Catatan",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    uiState.duplicateResiConflict?.let { existing ->
        val formattedTime = DateFormatter.formatDateTime(existing.droppedOffAt)
        AlertDialog(
            onDismissRequest = viewModel::dismissDuplicatePrompt,
            title = { Text("No. Resi Sudah Tercatat") },
            text = {
                Text(
                    "No. Resi ${existing.noResi} sudah tercatat pada $formattedTime atas nama ${existing.namaPenerima}. Tetap simpan sebagai catatan baru?"
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDuplicateSave) {
                    Text("Tetap Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDuplicatePrompt) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun PhotoEvidenceSection(
    fotoPath: String?,
    isProcessingPhoto: Boolean,
    photoError: String?,
    onCaptureCameraClick: () -> Unit,
    onPickGalleryClick: () -> Unit,
    onRemovePhotoClick: () -> Unit
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Foto Bukti Drop-Off (Opsional)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            when {
                isProcessingPhoto -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Mengompresi & menyimpan foto...",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                !fotoPath.isNullOrBlank() -> {
                    AsyncImage(
                        model = File(fotoPath),
                        contentDescription = "Pratinjau foto bukti drop-off",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }

                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Belum ada foto bukti (dikompresi otomatis maks. 1280px)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }

            if (photoError != null) {
                Text(
                    text = photoError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCaptureCameraClick,
                    enabled = !isProcessingPhoto,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (fotoPath != null) "Foto Ulang" else "Ambil Foto")
                }

                OutlinedButton(
                    onClick = onPickGalleryClick,
                    enabled = !isProcessingPhoto,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Galeri")
                }
            }

            if (!fotoPath.isNullOrBlank() && !isProcessingPhoto) {
                TextButton(
                    onClick = onRemovePhotoClick,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Hapus Foto",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
