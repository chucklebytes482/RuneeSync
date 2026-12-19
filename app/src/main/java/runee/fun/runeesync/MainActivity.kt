package runee.`fun`.runeesync

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import runee.`fun`.runeesync.drive.GoogleAuthManager
import runee.`fun`.runeesync.drive.findActivity
import runee.`fun`.runeesync.remote.Source
import runee.`fun`.runeesync.ui.RemoteViewModel
import runee.`fun`.runeesync.ui.components.StoragePermissionHelper
import runee.`fun`.runeesync.ui.screens.FolderUploadDialog
import runee.`fun`.runeesync.ui.screens.HomeScreen
import runee.`fun`.runeesync.ui.theme.SyncBebasTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: RemoteViewModel = viewModel()
            SyncBebasTheme {
                SyncBebasRootApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SyncBebasRootApp(viewModel: RemoteViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    val driveAccounts by viewModel.driveAccounts.collectAsStateWithLifecycle()
    val githubAccounts by viewModel.githubAccounts.collectAsStateWithLifecycle()
    val repos by viewModel.repos.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var hasStoragePermission by remember { mutableStateOf(StoragePermissionHelper.hasAllFilesAccess(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasStoragePermission = StoragePermissionHelper.hasAllFilesAccess(context)
                viewModel.refreshNetworkStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val driveAuthResolutionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        GoogleAuthManager.extractAccessTokenFromResult(context, activityResult.data)
            .onSuccess { token -> viewModel.onDriveAccessTokenReceived(token) }
            .onFailure { err ->
                viewModel.onDriveAuthError(
                    err.localizedMessage ?: context.getString(R.string.drive_auth_cancelled)
                )
            }
    }

    val accountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        val email = GoogleAuthManager.emailFromPickerResult(activityResult.data)
        val activity = context.findActivity()
        when {
            email == null -> viewModel.onDriveConnectingCancelled()
            activity == null -> viewModel.onDriveAuthError(context.getString(R.string.activity_missing))
            else -> GoogleAuthManager.authorizeDriveInteractive(
                activity = activity,
                resolutionLauncher = driveAuthResolutionLauncher,
                email = email,
                onAccessToken = { token -> viewModel.onDriveAccessTokenReceived(token) },
                onError = { err -> viewModel.onDriveAuthError(err) }
            )
        }
    }

    val startDriveAuth: () -> Unit = {
        if (context.findActivity() == null) {
            viewModel.onDriveAuthError(context.getString(R.string.activity_missing))
        } else {
            viewModel.onDriveConnectingStarted()
            accountPickerLauncher.launch(GoogleAuthManager.buildAccountPickerIntent())
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        snackbarHostState.showSnackbar(message = msg)
        viewModel.consumeSnackbar()
    }

    var pendingDownload by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun finishStorageRequest() {
        hasStoragePermission = StoragePermissionHelper.hasAllFilesAccess(context)
        val download = pendingDownload ?: return
        pendingDownload = null
        if (hasStoragePermission) download()
        else viewModel.showMessage(context.getString(R.string.storage_permission_needed))
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        finishStorageRequest()
    }
    val storageSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        finishStorageRequest()
    }
    // Unduhan memerlukan akses semua file. Bila belum ada, minta izin dulu lalu jalankan [download].
    fun downloadWithStorage(download: () -> Unit) {
        if (hasStoragePermission) {
            download()
            return
        }
        pendingDownload = download
        if (android.os.Build.VERSION.SDK_INT < 30) {
            permissionLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            runCatching {
                storageSettings.launch(StoragePermissionHelper.buildAllFilesSettingsIntent(context))
            }.onFailure {
                pendingDownload = null
                viewModel.showMessage(context.getString(R.string.open_all_files_settings))
            }
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        viewModel.uploadSelected(it)
    }

    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        viewModel.uploadZip(it)
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
        viewModel.onFolderPicked(it)
    }
    val addFolder: () -> Unit = {
        if (viewModel.beginAddingFolder()) {
            runCatching { folderPicker.launch(null) }.onFailure {
                viewModel.onFolderPicked(null, context.getString(R.string.folder_picker_unavailable))
            }
        }
    }
    uiState.folderUpload?.let { queue ->
        FolderUploadDialog(queue, uiState.location?.source is Source.Drive, viewModel::cancelFolderUpload, addFolder,
            viewModel::removePickedFolder, viewModel::setFolderUploadMirror,
            viewModel::uploadPickedFolders)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        HomeScreen(
            modifier = Modifier.padding(innerPadding),
            state = uiState,
            driveAccounts = driveAccounts,
            githubAccounts = githubAccounts,
            repos = repos,
            viewModel = viewModel,
            onConnectDrive = startDriveAuth,
            onUploadFiles = {
                if (viewModel.preparePicker()) {
                    runCatching { filePicker.launch(arrayOf("*/*")) }.onFailure {
                        viewModel.uploadSelected(emptyList())
                        viewModel.showMessage(context.getString(R.string.file_picker_unavailable))
                    }
                }
            },
            onUploadFolders = { if (viewModel.beginFolderUpload()) addFolder() },
            onUploadZip = {
                if (viewModel.beginZipUpload()) {
                    runCatching { zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }.onFailure {
                        viewModel.uploadZip(null)
                        viewModel.showMessage(context.getString(R.string.file_picker_unavailable))
                    }
                }
            },
            onDownload = { entry -> downloadWithStorage { viewModel.download(entry) } },
            onDownloadRepo = { repo -> downloadWithStorage { viewModel.downloadRepoZip(repo) } }
        )
    }
}
