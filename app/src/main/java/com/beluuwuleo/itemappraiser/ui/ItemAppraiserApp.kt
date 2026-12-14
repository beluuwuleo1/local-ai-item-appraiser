package com.beluuwuleo.itemappraiser.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.beluuwuleo.itemappraiser.AppUiState
import com.beluuwuleo.itemappraiser.AppViewModel
import com.beluuwuleo.itemappraiser.data.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private val suggestedModels = listOf(
    AppSettings.DEFAULT_MODEL,
    "meta-llama/llama-3.2-11b-vision-instruct:free",
    "qwen/qwen2.5-vl-7b-instruct:free",
    "google/gemini-2.5-flash",
)

private enum class PhotoSide(val label: String) {
    Front("Front of item"),
    Back("Back of item"),
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun ItemAppraiserApp(viewModel: AppViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current
    var frontPhoto by remember { mutableStateOf<Uri?>(null) }
    var backPhoto by remember { mutableStateOf<Uri?>(null) }
    var contextNotes by remember { mutableStateOf("") }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.settingsOpen) "OpenRouter setup" else "Item Appraiser") },
                navigationIcon = {
                    if (state.settingsOpen && state.settings.isConfigured) {
                        IconButton(onClick = viewModel::closeSettings) {
                            Icon(Icons.Outlined.ArrowBack, contentDescription = "Back to scanner")
                        }
                    }
                },
                actions = {
                    if (!state.settingsOpen && !state.loading) {
                        IconButton(onClick = viewModel::openSettings) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when {
            state.loading -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            state.settingsOpen || !state.settings.isConfigured -> SettingsScreen(
                state = state,
                modifier = Modifier.padding(padding),
                onSave = viewModel::saveSettings,
                onTest = viewModel::testConnection,
            )

            else -> ScannerScreen(
                state = state,
                frontPhoto = frontPhoto,
                backPhoto = backPhoto,
                contextNotes = contextNotes,
                modifier = Modifier.padding(padding),
                onFrontPhotoChange = { frontPhoto = it },
                onBackPhotoChange = { backPhoto = it },
                onContextNotesChange = { contextNotes = it },
                onAppraise = { front, back -> viewModel.appraise(front, back, contextNotes) },
                onReset = {
                    frontPhoto = null
                    backPhoto = null
                    contextNotes = ""
                    viewModel.resetScan()
                },
                onCopy = { text ->
                    clipboardManager.setText(AnnotatedString(text))
                    Toast.makeText(context, "Listing details copied", Toast.LENGTH_SHORT).show()
                },
            )
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun SettingsScreen(
    state: AppUiState,
    modifier: Modifier = Modifier,
    onSave: (String, String) -> Unit,
    onTest: (String, String) -> Unit,
) {
    var apiKey by remember(state.settings) { mutableStateOf(state.settings.apiKey) }
    var model by remember(state.settings) { mutableStateOf(state.settings.model) }
    var showKey by remember { mutableStateOf(false) }
    var modelMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = if (state.settings.isConfigured) "Connection settings" else "Connect OpenRouter",
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            "Use your own OpenRouter API key. It is encrypted on this device and sent only to OpenRouter when you request a test or appraisal.",
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("OpenRouter API key") },
            singleLine = true,
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showKey = !showKey }) {
                    Icon(
                        if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (showKey) "Hide API key" else "Show API key",
                    )
                }
            },
        )
        ExposedDropdownMenuBox(
            expanded = modelMenuExpanded,
            onExpandedChange = { modelMenuExpanded = it },
        ) {
            OutlinedTextField(
                value = model,
                onValueChange = {
                    model = it
                    modelMenuExpanded = true
                },
                modifier = Modifier.fillMaxWidth().menuAnchor(),
                label = { Text("Vision model ID") },
                supportingText = { Text("Choose a suggestion or enter any OpenRouter model ID.") },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelMenuExpanded)
                },
                singleLine = true,
            )
            ExposedDropdownMenu(
                expanded = modelMenuExpanded,
                onDismissRequest = { modelMenuExpanded = false },
            ) {
                suggestedModels
                    .filter { it.contains(model, ignoreCase = true) || model.isBlank() }
                    .forEach { suggestion ->
                        DropdownMenuItem(
                            text = { Text(suggestion) },
                            onClick = {
                                model = suggestion
                                modelMenuExpanded = false
                            },
                        )
                    }
            }
        }

        state.connectionMessage?.let { message ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.testingConnection) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else if (state.connectionSucceeded) {
                    Icon(
                        Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = message,
                    color = if (state.connectionSucceeded) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        Button(
            onClick = { onTest(apiKey, model) },
            enabled = apiKey.isNotBlank() && model.isNotBlank() &&
                !state.testingConnection && !state.savingSettings,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (state.testingConnection) "Testing connection..." else "Test Connection")
        }
        OutlinedButton(
            onClick = { onSave(apiKey, model) },
            enabled = apiKey.isNotBlank() && model.isNotBlank() &&
                !state.testingConnection && !state.savingSettings,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (state.settings.isConfigured) "Save Settings" else "Save and Continue")
        }
        if (state.savingSettings) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun ScannerScreen(
    state: AppUiState,
    frontPhoto: Uri?,
    backPhoto: Uri?,
    contextNotes: String,
    modifier: Modifier = Modifier,
    onFrontPhotoChange: (Uri?) -> Unit,
    onBackPhotoChange: (Uri?) -> Unit,
    onContextNotesChange: (String) -> Unit,
    onAppraise: (Uri, Uri) -> Unit,
    onReset: () -> Unit,
    onCopy: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cameraMessage by remember { mutableStateOf<String?>(null) }
    var cameraTarget by remember { mutableStateOf<PhotoSide?>(null) }
    val updatePhoto: (PhotoSide, Uri?) -> Unit = { side, uri ->
        if (side == PhotoSide.Front) onFrontPhotoChange(uri) else onBackPhotoChange(uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview(),
    ) { bitmap ->
        val target = cameraTarget
        if (bitmap == null) {
            cameraMessage = "The camera did not return a photo. Try again or choose one from your library."
        } else if (target != null) {
            scope.launch {
                try {
                    val uri = withContext(Dispatchers.IO) { saveCameraPhoto(context, bitmap) }
                    updatePhoto(target, uri)
                    cameraMessage = null
                } catch (failure: Exception) {
                    cameraMessage = "Could not save the camera photo: ${failure.message ?: "unknown error"}"
                } finally {
                    bitmap.recycle()
                }
            }
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            cameraLauncher.launch(null)
        } else {
            cameraMessage = "Camera permission was denied. You can still select a photo from your library."
        }
    }
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val target = cameraTarget
        if (uri != null && target != null) updatePhoto(target, uri)
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Photograph both sides", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Add clear front and back photos. The images are sent to OpenRouter with your request for an estimate.",
            style = MaterialTheme.typography.bodyMedium,
        )
        PhotoSlot(
            title = PhotoSide.Front.label,
            photo = frontPhoto,
            onCamera = {
                cameraTarget = PhotoSide.Front
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                ) {
                    cameraLauncher.launch(null)
                } else {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onGallery = {
                cameraTarget = PhotoSide.Front
                photoPicker.launch(
                    androidx.activity.result.PickVisualMediaRequest(
                        ActivityResultContracts.PickVisualMedia.ImageOnly,
                    ),
                )
            },
            onRemove = { onFrontPhotoChange(null) },
        )
        PhotoSlot(
            title = PhotoSide.Back.label,
            photo = backPhoto,
            onCamera = {
                cameraTarget = PhotoSide.Back
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                ) {
                    cameraLauncher.launch(null)
                } else {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onGallery = {
                cameraTarget = PhotoSide.Back
                photoPicker.launch(
                    androidx.activity.result.PickVisualMediaRequest(
                        ActivityResultContracts.PickVisualMedia.ImageOnly,
                    ),
                )
            },
            onRemove = { onBackPhotoChange(null) },
        )
        cameraMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        OutlinedTextField(
            value = contextNotes,
            onValueChange = onContextNotesChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Extra context (optional)") },
            placeholder = { Text("Brand, age, known flaws, or condition notes") },
            minLines = 2,
            maxLines = 4,
        )
        Button(
            onClick = {
                val front = frontPhoto
                val back = backPhoto
                if (front != null && back != null) onAppraise(front, back)
            },
            enabled = frontPhoto != null && backPhoto != null && !state.appraising,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (state.appraising) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.size(10.dp))
            }
            Text(if (state.appraising) "Appraising item..." else "Get Appraisal")
        }
        if (state.appraising) {
            Text(
                "Sending compressed photos to OpenRouter. This may take a little while.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        state.appraisal?.let { result ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Appraisal", style = MaterialTheme.typography.titleLarge)
                    SelectionContainer {
                        Text(result, style = MaterialTheme.typography.bodyLarge)
                    }
                    OutlinedButton(
                        onClick = { onCopy(result) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text("Copy Listing Details")
                    }
                    TextButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) {
                        Text("Scan Another Item")
                    }
                }
            }
        }
        Text(
            "Estimates are AI-generated and are not guarantees of authenticity or sale price.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}

@Composable
private fun PhotoSlot(
    title: String,
    photo: Uri?,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onRemove: () -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (photo != null) {
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Outlined.Close, contentDescription = "Remove $title photo")
                    }
                }
            }
            if (photo != null) {
                AsyncImage(
                    model = photo,
                    contentDescription = title,
                    modifier = Modifier.fillMaxWidth().height(190.dp),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Text("No photo selected", style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCamera, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.AddAPhoto, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text(if (photo == null) "Camera" else "Retake")
                }
                OutlinedButton(onClick = onGallery, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text(if (photo == null) "Choose photo" else "Replace")
                }
            }
        }
    }
}

private suspend fun saveCameraPhoto(context: Context, bitmap: Bitmap): Uri {
    val file = File.createTempFile("item_photo_", ".jpg", context.cacheDir)
    try {
        withContext(Dispatchers.IO) {
            FileOutputStream(file).use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output)) {
                    throw IllegalStateException("Image compression failed.")
                }
            }
        }
        return Uri.fromFile(file)
    } catch (failure: Exception) {
        file.delete()
        throw failure
    }
}
