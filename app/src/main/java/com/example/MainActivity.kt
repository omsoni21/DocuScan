package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.DocumentEntity
import com.example.data.FolderEntity
import com.example.documents.DocumentsViewModel
import com.example.scanner.ScannerViewModel
import com.example.storage.FileProviderHelper
import com.example.ui.components.BottomTab
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DocuScanBottomBar
import com.example.ui.components.MoveDestinationDialog
import com.example.ui.components.TextInputDialog
import com.example.ui.screens.CameraScannerScreen
import com.example.ui.screens.CropEditScreen
import com.example.ui.screens.DocumentViewerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyDocumentsScreen
import com.example.ui.screens.OcrResultScreen
import com.example.ui.screens.PreviewScreen
import com.example.ui.screens.ProcessingScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.DocuScanTheme

private object Routes {
  const val HOME = "home"
  const val DOCUMENTS = "documents"
  const val SEARCH = "search"
  const val SETTINGS = "settings"
  const val SCANNER = "scanner"
  const val CROP_EDIT = "crop_edit"
  const val PREVIEW = "preview"
  const val OCR_RESULT = "ocr_result"
  const val VIEWER = "viewer/{docId}"

  fun viewer(docId: Long): String = "viewer/$docId"
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      DocuScanRoot()
    }
  }
}

@Composable
fun DocuScanRoot(
  documentsViewModel: DocumentsViewModel = viewModel(),
  scannerViewModel: ScannerViewModel = viewModel(),
) {
  val context = LocalContext.current
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route ?: Routes.HOME

  val settings by documentsViewModel.userSettings.collectAsStateWithLifecycle()
  val recentDocuments by documentsViewModel.recentDocuments.collectAsStateWithLifecycle()
  val currentFolderId by documentsViewModel.currentFolderId.collectAsStateWithLifecycle()
  val breadcrumbs by documentsViewModel.breadcrumbs.collectAsStateWithLifecycle()
  val foldersInCurrent by documentsViewModel.foldersInCurrent.collectAsStateWithLifecycle()
  val documentsInCurrent by documentsViewModel.documentsInCurrent.collectAsStateWithLifecycle()
  val allDocuments by documentsViewModel.allDocuments.collectAsStateWithLifecycle()
  val allFolders by documentsViewModel.allFolders.collectAsStateWithLifecycle()
  val activeFilter by documentsViewModel.filter.collectAsStateWithLifecycle()
  val activeSort by documentsViewModel.sortOrder.collectAsStateWithLifecycle()
  val searchQuery by documentsViewModel.searchQuery.collectAsStateWithLifecycle()
  val searchDocs by documentsViewModel.searchDocumentsResult.collectAsStateWithLifecycle()
  val searchFolders by documentsViewModel.searchFoldersResult.collectAsStateWithLifecycle()
  val storageBytes by documentsViewModel.storageBytes.collectAsStateWithLifecycle()
  val ocrState by documentsViewModel.ocrState.collectAsStateWithLifecycle()
  val uiMessage by documentsViewModel.uiMessage.collectAsStateWithLifecycle()
  val isBusy by documentsViewModel.isBusy.collectAsStateWithLifecycle()

  val scannerState by scannerViewModel.uiState.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(uiMessage) {
    val msg = uiMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg.message)
    documentsViewModel.clearMessage()
  }

  LaunchedEffect(scannerState.errorMessage) {
    val err = scannerState.errorMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(err)
    scannerViewModel.clearError()
  }

  // Modal dialog states
  var showCreateFolderDialog by remember { mutableStateOf(false) }
  var docToRename by remember { mutableStateOf<DocumentEntity?>(null) }
  var docToMove by remember { mutableStateOf<DocumentEntity?>(null) }
  var docToDelete by remember { mutableStateOf<DocumentEntity?>(null) }
  var docToExport by remember { mutableStateOf<DocumentEntity?>(null) }
  var folderToRename by remember { mutableStateOf<FolderEntity?>(null) }
  var folderToMove by remember { mutableStateOf<FolderEntity?>(null) }
  var folderToDelete by remember { mutableStateOf<FolderEntity?>(null) }

  // Launchers
  val imagePickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      scannerViewModel.startNewSession(folderId = null)
      scannerViewModel.importImageUriForScanning(uri) {
        navController.navigate(Routes.PREVIEW) {
          launchSingleTop = true
        }
      }
    }
  }

  val pdfPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenMultipleDocuments(),
  ) { uris ->
    if (uris.isNotEmpty()) {
      documentsViewModel.importFiles(uris, targetFolderId = currentFolderId)
    }
  }

  val mixedFilePickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenMultipleDocuments(),
  ) { uris ->
    if (uris.isNotEmpty()) {
      documentsViewModel.importFiles(uris, targetFolderId = currentFolderId)
    }
  }

  val exportFileLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("*/*"),
  ) { targetUri ->
    val doc = docToExport
    docToExport = null
    if (targetUri != null && doc != null) {
      documentsViewModel.exportDocument(doc, targetUri)
    }
  }

  fun launchExport(doc: DocumentEntity) {
    docToExport = doc
    val ext = if (doc.fileType.equals("PDF", true)) "pdf" else "jpg"
    exportFileLauncher.launch("${doc.name}.$ext")
  }

  fun switchBottomTab(tab: BottomTab) {
    navController.navigate(tab.route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  val showBottomBar = currentRoute in setOf(
    Routes.HOME,
    Routes.DOCUMENTS,
    Routes.SEARCH,
    Routes.SETTINGS,
  )

  DocuScanTheme(themeMode = settings.themeMode) {
    Box(modifier = Modifier.fillMaxSize()) {
      Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
          if (showBottomBar) {
            DocuScanBottomBar(
              currentRoute = currentRoute,
              onSelectTab = { switchBottomTab(it) },
            )
          }
        },
      ) { innerPadding ->
        NavHost(
          navController = navController,
          startDestination = Routes.HOME,
          modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
          composable(Routes.HOME) {
            HomeScreen(
              recentDocuments = recentDocuments,
              onScanDocument = {
                scannerViewModel.startNewSession(folderId = null)
                navController.navigate(Routes.SCANNER)
              },
              onImportImage = {
                imagePickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
              },
              onImportPdf = {
                pdfPickerLauncher.launch(arrayOf("application/pdf"))
              },
              onOpenMyFiles = {
                documentsViewModel.openFolder(null)
                switchBottomTab(BottomTab.DOCUMENTS)
              },
              onOpenSearch = {
                switchBottomTab(BottomTab.SEARCH)
              },
              onOpenSettings = {
                switchBottomTab(BottomTab.SETTINGS)
              },
              onSeeAllDocuments = {
                documentsViewModel.openFolder(null)
                switchBottomTab(BottomTab.DOCUMENTS)
              },
              onOpenDocument = { doc ->
                navController.navigate(Routes.viewer(doc.id))
              },
              onExtractOcr = { doc ->
                documentsViewModel.openOcrForDocument(doc)
                navController.navigate(Routes.OCR_RESULT)
              },
              onRenameDocument = { docToRename = it },
              onMoveDocument = { docToMove = it },
              onShareDocument = { doc ->
                FileProviderHelper.shareDocument(context, doc.filePath, doc.fileType, doc.name)
              },
              onExportDocument = { launchExport(it) },
              onDeleteDocument = { docToDelete = it },
            )
          }

          composable(Routes.DOCUMENTS) {
            MyDocumentsScreen(
              currentFolderId = currentFolderId,
              breadcrumbs = breadcrumbs,
              folders = foldersInCurrent,
              documents = documentsInCurrent,
              activeFilter = activeFilter,
              activeSort = activeSort,
              onBackFolder = { documentsViewModel.navigateUpFolder() },
              onOpenFolder = { documentsViewModel.openFolder(it) },
              onSelectFilter = { documentsViewModel.setFilter(it) },
              onSelectSort = { documentsViewModel.setSortOrder(it) },
              onOpenSearch = { switchBottomTab(BottomTab.SEARCH) },
              onCreateFolderClick = { showCreateFolderDialog = true },
              onImportFileClick = {
                mixedFilePickerLauncher.launch(
                  arrayOf("application/pdf", "image/jpeg", "image/png", "image/jpg")
                )
              },
              onScanInCurrentFolder = {
                scannerViewModel.startNewSession(folderId = currentFolderId)
                navController.navigate(Routes.SCANNER)
              },
              onRenameFolder = { folderToRename = it },
              onMoveFolder = { folderToMove = it },
              onDeleteFolder = { folderToDelete = it },
              onOpenDocument = { doc ->
                navController.navigate(Routes.viewer(doc.id))
              },
              onExtractOcr = { doc ->
                documentsViewModel.openOcrForDocument(doc)
                navController.navigate(Routes.OCR_RESULT)
              },
              onRenameDocument = { docToRename = it },
              onMoveDocument = { docToMove = it },
              onShareDocument = { doc ->
                FileProviderHelper.shareDocument(context, doc.filePath, doc.fileType, doc.name)
              },
              onExportDocument = { launchExport(it) },
              onDeleteDocument = { docToDelete = it },
            )
          }

          composable(Routes.SEARCH) {
            SearchScreen(
              query = searchQuery,
              matchingFolders = searchFolders,
              matchingDocuments = searchDocs,
              onQueryChange = { documentsViewModel.setSearchQuery(it) },
              onOpenFolder = { folder ->
                documentsViewModel.openFolder(folder.id)
                switchBottomTab(BottomTab.DOCUMENTS)
              },
              onOpenDocument = { doc ->
                navController.navigate(Routes.viewer(doc.id))
              },
            )
          }

          composable(Routes.SETTINGS) {
            SettingsScreen(
              settings = settings,
              storageBytes = storageBytes,
              onSelectTheme = { documentsViewModel.updateThemeMode(it) },
              onSelectQuality = { documentsViewModel.updatePdfQuality(it) },
              onSelectLanguage = { documentsViewModel.updateLanguage(it) },
              onUpdateProfile = { name, sub -> documentsViewModel.updateProfile(name, sub) },
              onClearAllData = { documentsViewModel.clearAllData() },
            )
          }

          composable(Routes.SCANNER) {
            CameraScannerScreen(
              uiState = scannerState,
              onDetectionResult = { result, autoCapture ->
                scannerViewModel.onCameraDetection(result, autoCapture)
              },
              onToggleFlash = { scannerViewModel.toggleFlash() },
              onToggleAutoCapture = { scannerViewModel.toggleAutoCapture() },
              onToggleCameraLens = { scannerViewModel.toggleCameraLens() },
              onUpdateCameraSettings = { scannerViewModel.updateCameraSettings(it) },
              onToggleSettingsBottomSheet = { scannerViewModel.toggleSettingsBottomSheet(it) },
              onPhotoCaptured = { bitmap, quad ->
                scannerViewModel.processCapturedBitmap(bitmap, quad) {
                  navController.navigate(Routes.CROP_EDIT) {
                    launchSingleTop = true
                  }
                }
              },
              onImportFromGallery = { uri ->
                scannerViewModel.importImageUriForScanning(uri) {
                  navController.navigate(Routes.CROP_EDIT) {
                    launchSingleTop = true
                  }
                }
              },
              onClose = { navController.popBackStack() },
            )
          }

          composable(Routes.CROP_EDIT) {
            val activePage = scannerState.pages.getOrNull(scannerState.activeEditIndex)
            CropEditScreen(
              page = activePage,
              onRotate = { scannerViewModel.rotateActivePage() },
              onApplyCorners = { scannerViewModel.updateActiveCorners(it) },
              onResetCrop = { scannerViewModel.resetActiveCrop() },
              onSelectEnhancement = { mode, b, c ->
                scannerViewModel.applyEnhancementToActivePage(mode, b, c)
              },
              onBack = { navController.popBackStack() },
              onConfirm = {
                navController.navigate(Routes.PREVIEW) {
                  popUpTo(Routes.SCANNER) { inclusive = true }
                  launchSingleTop = true
                }
              },
            )
          }

          composable(Routes.PREVIEW) {
            PreviewScreen(
              uiState = scannerState,
              defaultPdfName = scannerViewModel.defaultScanName(),
              defaultQuality = settings.pdfQuality,
              onSelectPage = { scannerViewModel.setPreviewPageIndex(it) },
              onEditPage = { idx ->
                scannerViewModel.selectPageForEdit(idx)
                navController.navigate(Routes.CROP_EDIT)
              },
              onRotateCurrentPage = {
                scannerViewModel.selectPageForEdit(scannerState.previewPageIndex)
                scannerViewModel.rotateActivePage()
              },
              onRetakePage = { idx ->
                scannerViewModel.prepareRetakePage(idx)
                navController.navigate(Routes.SCANNER)
              },
              onMovePage = { from, to -> scannerViewModel.movePage(from, to) },
              onAddPage = { navController.navigate(Routes.SCANNER) },
              onDeleteCurrentPage = {
                scannerViewModel.deletePage(scannerState.previewPageIndex)
              },
              onExtractOcr = {
                scannerViewModel.extractOcrFromCurrentPages { text ->
                  documentsViewModel.setDirectOcrText("Scanned Document", text)
                  navController.navigate(Routes.OCR_RESULT)
                }
              },
              onSavePdf = { fileName, quality ->
                scannerViewModel.saveSessionAsPdf(fileName, quality) { savedDoc ->
                  documentsViewModel.refreshStorageStats()
                  documentsViewModel.openFolder(savedDoc.parentFolderId)
                  navController.navigate(Routes.DOCUMENTS) {
                    popUpTo(Routes.HOME) { inclusive = false }
                    launchSingleTop = true
                  }
                }
              },
              onBack = { navController.popBackStack() },
            )
          }

          composable(Routes.OCR_RESULT) {
            OcrResultScreen(
              ocrState = ocrState,
              activeLanguage = settings.ocrLanguage,
              onSelectLanguageAndRerun = { lang ->
                documentsViewModel.updateLanguage(lang.label)
                documentsViewModel.reRunOcrForCurrentDocument(lang)
              },
              onSaveEditedText = { documentsViewModel.saveEditedOcrText(it) },
              onCopiedFeedback = {
                // Snackbar feedback is triggered cleanly if needed
              },
              onBack = { navController.popBackStack() },
            )
          }

          composable(
            route = Routes.VIEWER,
            arguments = listOf(navArgument("docId") { type = NavType.LongType }),
          ) { entry ->
            val docId = entry.arguments?.getLong("docId") ?: -1L
            val doc = allDocuments.firstOrNull { it.id == docId }
            DocumentViewerScreen(
              document = doc,
              onExtractOcr = {
                documentsViewModel.openOcrForDocument(it)
                navController.navigate(Routes.OCR_RESULT)
              },
              onShare = {
                FileProviderHelper.shareDocument(context, it.filePath, it.fileType, it.name)
              },
              onExport = { launchExport(it) },
              onRename = { docToRename = it },
              onMove = { docToMove = it },
              onDelete = {
                docToDelete = it
              },
              onBack = { navController.popBackStack() },
            )
          }
        }
      }

      // Processing Overlay matching Screen 4 in the reference
      if (scannerState.isProcessing || isBusy) {
        ProcessingScreen(
          title = if (isBusy) "Importing…" else scannerState.processingTitle,
          subtitle = if (isBusy) "Preparing document & thumbnail…" else scannerState.processingSubtitle,
        )
      }
    }
  }

  // Shared Dialogs
  if (showCreateFolderDialog) {
    TextInputDialog(
      title = "Create Folder",
      label = "Folder Name",
      initialValue = "",
      confirmLabel = "Create",
      onDismiss = { showCreateFolderDialog = false },
      onConfirm = { name ->
        documentsViewModel.createFolder(name) { ok ->
          if (ok) showCreateFolderDialog = false
        }
      },
    )
  }

  docToRename?.let { doc ->
    TextInputDialog(
      title = "Rename Document",
      label = "Document Name",
      initialValue = doc.name,
      confirmLabel = "Rename",
      onDismiss = { docToRename = null },
      onConfirm = { newName ->
        documentsViewModel.renameDocument(doc.id, newName)
        docToRename = null
      },
    )
  }

  folderToRename?.let { folder ->
    TextInputDialog(
      title = "Rename Folder",
      label = "Folder Name",
      initialValue = folder.name,
      confirmLabel = "Rename",
      onDismiss = { folderToRename = null },
      onConfirm = { newName ->
        documentsViewModel.renameFolder(folder.id, newName)
        folderToRename = null
      },
    )
  }

  docToMove?.let { doc ->
    MoveDestinationDialog(
      title = "Move \"${doc.name}\"",
      folders = allFolders,
      onDismiss = { docToMove = null },
      onSelectFolder = { targetId ->
        documentsViewModel.moveDocument(doc.id, targetId)
        docToMove = null
      },
    )
  }

  folderToMove?.let { folder ->
    MoveDestinationDialog(
      title = "Move \"${folder.name}\"",
      folders = allFolders,
      excludedFolderId = folder.id,
      onDismiss = { folderToMove = null },
      onSelectFolder = { targetId ->
        documentsViewModel.moveFolder(folder.id, targetId)
        folderToMove = null
      },
    )
  }

  docToDelete?.let { doc ->
    ConfirmDeleteDialog(
      title = "Delete Document?",
      message = "Delete \"${doc.name}\" permanently from local storage?",
      onDismiss = { docToDelete = null },
      onConfirm = {
        documentsViewModel.deleteDocument(doc)
        docToDelete = null
        if (currentRoute.startsWith("viewer")) {
          navController.popBackStack()
        }
      },
    )
  }

  folderToDelete?.let { folder ->
    ConfirmDeleteDialog(
      title = "Delete Folder?",
      message = "Delete folder \"${folder.name}\" and all documents inside it?",
      onDismiss = { folderToDelete = null },
      onConfirm = {
        documentsViewModel.deleteFolder(folder.id)
        folderToDelete = null
      },
    )
  }
}
