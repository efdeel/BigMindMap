package com.example.bigmindmap.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import com.example.bigmindmap.ui.components.SavedMindMapsDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bigmindmap.export.PdfExporter
import com.example.bigmindmap.export.MindMapFileExporter
import com.example.bigmindmap.ui.canvas.MindMapCanvas
import com.example.bigmindmap.ui.components.CanvasControlOverlay
import com.example.bigmindmap.ui.components.ColorPickerDialog
import com.example.bigmindmap.ui.components.ShapePickerDialog
import com.example.bigmindmap.ui.components.NodeEditTextDialog
import com.example.bigmindmap.ui.components.AttachmentDialog
import com.example.bigmindmap.ui.components.MediaViewerDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MindMapScreen(
    viewModel: MindMapViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val selectedNode = uiState.selectedNodeId?.let { uiState.nodes[it] }

    val pdfCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    val success = PdfExporter.exportToPdf(context, uiState.nodes, outputStream)
                    if (success) {
                        Toast.makeText(context, "Mind Map berhasil dieksport ke PDF!", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(context, "Gagal membuat berkas PDF", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal menyimpan PDF: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val bmmExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val title = uiState.nodes.values.find { it.isRoot }?.text ?: "Mind Map"
                val fileUri = MindMapFileExporter.createShareFileUri(context, title, uiState.nodes)
                if (fileUri != null) {
                    context.contentResolver.openInputStream(fileUri)?.use { input ->
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            input.copyTo(output)
                        }
                    }
                    Toast.makeText(context, "Berkas Mind Map berhasil disimpan!", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal menyimpan berkas: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val bmmImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val importedMap = MindMapFileExporter.importFromUri(context, uri)
                if (importedMap != null) {
                    viewModel.importMindMap(importedMap)
                    Toast.makeText(context, "Berhasil mengimpor \"${importedMap.title}\"!", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "Format berkas tidak valid", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal mengimpor berkas: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Big Mind Map",
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                actions = {
                    // Undo action
                    IconButton(
                        onClick = { viewModel.undo() },
                        enabled = uiState.canUndo
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo"
                        )
                    }

                    // Open Saved Mind Maps List
                    IconButton(
                        onClick = { viewModel.setShowSavedMapsDialog(true) }
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = "Daftar Peta Tersimpan"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Interactive 2D Mind Map Canvas with Tapered Bezier Tree Branches
            MindMapCanvas(
                nodes = uiState.nodes,
                selectedNodeId = uiState.selectedNodeId,
                scale = uiState.scale,
                offsetX = uiState.offsetX,
                offsetY = uiState.offsetY,
                onTransformChanged = { scale, offX, offY ->
                    viewModel.onTransformChanged(scale, offX, offY)
                },
                onNodeSelected = { nodeId ->
                    viewModel.selectNode(nodeId)
                },
                onNodeDoubleTapped = { nodeId ->
                    viewModel.selectNode(nodeId)
                    viewModel.setShowTextEditDialog(true)
                },
                onToggleExpand = { nodeId ->
                    viewModel.toggleExpandNode(nodeId)
                },
                onAddChildClick = { nodeId ->
                    viewModel.addChildNode(nodeId)
                },
                onNodeDragStart = {
                    viewModel.saveStateForUndo()
                },
                onNodeDragged = { nodeId, dx, dy ->
                    viewModel.moveNode(nodeId, dx, dy)
                }
            )

            val hasAttachments = selectedNode != null && (
                selectedNode.imageUri != null ||
                selectedNode.videoUri != null ||
                selectedNode.audioUri != null ||
                !selectedNode.noteText.isNullOrBlank()
            )

            // Pinch Zoom, Pan & Action Controls Overlay
            CanvasControlOverlay(
                scale = uiState.scale,
                offsetX = uiState.offsetX,
                offsetY = uiState.offsetY,
                selectedNodeX = selectedNode?.x,
                selectedNodeY = selectedNode?.y,
                selectedNodeHeight = selectedNode?.height,
                hasSelectedNode = selectedNode != null,
                isRootSelected = selectedNode?.isRoot == true,
                selectedNodeScale = selectedNode?.nodeScale ?: 1.0f,
                hasAttachments = hasAttachments,
                onViewAttachments = {
                    viewModel.setShowMediaViewerDialog(true)
                },
                onZoomIn = { viewModel.zoomIn() },
                onZoomOut = { viewModel.zoomOut() },
                onBackToCenter = { viewModel.backToCenter() },
                onAddChild = {
                    selectedNode?.let { viewModel.addChildNode(it.id) }
                },
                onAddSibling = {
                    selectedNode?.let { viewModel.addSiblingNode(it.id) }
                },
                onEditText = {
                    viewModel.setShowTextEditDialog(true)
                },
                onPickColor = {
                    viewModel.setShowColorPickerDialog(true)
                },
                onPickShape = {
                    viewModel.setShowShapePickerDialog(true)
                },
                onAddAttachment = {
                    viewModel.setShowAttachmentDialog(true)
                },
                onDeleteNode = {
                    selectedNode?.let { viewModel.deleteNode(it.id) }
                },
                onNodeScaleChanged = { newScale ->
                    selectedNode?.let { viewModel.updateNodeScale(it.id, newScale) }
                }
            )

            // Edit Text Dialog
            if (uiState.showTextEditDialog && selectedNode != null) {
                NodeEditTextDialog(
                    initialText = selectedNode.text,
                    initialNote = selectedNode.noteText,
                    onDismiss = { viewModel.setShowTextEditDialog(false) },
                    onConfirm = { newText, newNote ->
                        viewModel.updateNodeText(selectedNode.id, newText, newNote)
                    }
                )
            }

            // Pick Color Dialog
            if (uiState.showColorPickerDialog && selectedNode != null) {
                ColorPickerDialog(
                    currentColorHex = selectedNode.colorHex,
                    onDismiss = { viewModel.setShowColorPickerDialog(false) },
                    onColorSelected = { newColor ->
                        viewModel.updateNodeColor(selectedNode.id, newColor)
                    }
                )
            }
            
            // Pick Shape Dialog
            if (uiState.showShapePickerDialog && selectedNode != null) {
                ShapePickerDialog(
                    currentShape = selectedNode.shape ?: com.example.bigmindmap.model.NodeShape.ROUNDED_RECT,
                    onDismiss = { viewModel.setShowShapePickerDialog(false) },
                    onShapeSelected = { newShape ->
                        viewModel.updateNodeShape(selectedNode.id, newShape)
                    }
                )
            }

            // Attachment Dialog
            if (uiState.showAttachmentDialog && selectedNode != null) {
                AttachmentDialog(
                    onDismiss = { viewModel.setShowAttachmentDialog(false) },
                    onAddMedia = { type, uri ->
                        viewModel.updateNodeAttachment(selectedNode.id, type, uri)
                        viewModel.setShowAttachmentDialog(false)
                    }
                )
            }

            // Media Viewer Dialog
            if (uiState.showMediaViewerDialog && selectedNode != null) {
                MediaViewerDialog(
                    node = selectedNode,
                    onDismiss = { viewModel.setShowMediaViewerDialog(false) },
                    onRemoveAttachment = { type ->
                        viewModel.removeAttachment(selectedNode.id, type)
                    },
                    onUpdateNote = { newNote ->
                        viewModel.updateNodeText(selectedNode.id, selectedNode.text, newNote)
                    }
                )
            }

            // Saved Mind Maps Dialog
            if (uiState.showSavedMapsDialog) {
                val activeTitle = uiState.nodes.values.find { it.isRoot }?.text ?: "Mind Map"
                SavedMindMapsDialog(
                    savedMaps = uiState.savedMapsList,
                    currentMapId = uiState.currentMindMapId,
                    onDismiss = { viewModel.setShowSavedMapsDialog(false) },
                    onLoadMap = { id -> viewModel.loadSavedMindMap(id) },
                    onDeleteMap = { id -> viewModel.deleteSavedMindMap(id) },
                    onSaveCurrent = { viewModel.saveCurrentMap() },
                    onSaveCurrentAs = { title -> viewModel.saveCurrentMapAs(title) },
                    onNewMap = { title -> viewModel.createNewMindMap(title) },
                    onExportPdf = { pdfCreateLauncher.launch("${activeTitle}.pdf") },
                    onShareMap = { MindMapFileExporter.shareViaIntent(context, activeTitle, uiState.nodes) },
                    onExportBmmFile = { bmmExportLauncher.launch("${activeTitle}.bmm") },
                    onImportBmmFile = { bmmImportLauncher.launch(arrayOf("*/*", "application/json")) }
                )
            }
        }
    }
}
