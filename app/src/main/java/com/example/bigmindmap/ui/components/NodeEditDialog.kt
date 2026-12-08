package com.example.bigmindmap.ui.components

import android.widget.Toast
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.IconButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Slider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.TextButton
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable
import com.example.bigmindmap.model.NodeShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.bigmindmap.model.MindMapColors

@Composable
fun NodeEditTextDialog(
    initialText: String,
    initialNote: String?,
    onDismiss: () -> Unit,
    onConfirm: (newText: String, newNote: String?) -> Unit
) {
    var text by remember { mutableStateOf(initialText) }
    var note by remember { mutableStateOf(initialNote ?: "") }

    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Edit Teks Cabang & Catatan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Nama Node / Cabang") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan / Note") },
                    maxLines = 4,
                    trailingIcon = {
                        if (note.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(note))
                                    Toast.makeText(context, "Catatan berhasil disalin!", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Salin Catatan",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (text.isNotBlank()) {
                        val finalNote = note.trim().ifEmpty { null }
                        onConfirm(text.trim(), finalNote)
                    }
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun ColorPickerDialog(
    currentColorHex: Long,
    onDismiss: () -> Unit,
    onColorSelected: (Long) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Pilih Warna Cabang") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    items(MindMapColors.Palette) { colorHex ->
                        val isSelected = colorHex == currentColorHex
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(colorHex))
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { onColorSelected(colorHex) }
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun AttachmentDialog(
    onDismiss: () -> Unit,
    onAddMedia: (type: String, uri: String) -> Unit
) {
    val context = LocalContext.current

    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val permanentUri = copyUriToInternalStorage(context, uri, "image")
            onAddMedia("image", permanentUri)
        }
    }
    val videoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val permanentUri = copyUriToInternalStorage(context, uri, "video")
            onAddMedia("video", permanentUri)
        }
    }
    val audioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val permanentUri = copyUriToInternalStorage(context, uri, "audio")
            onAddMedia("audio", permanentUri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Tambah Lampiran Media") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { imageLauncher.launch(arrayOf("image/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text("Pilih Gambar")
                }
                Button(
                    onClick = { videoLauncher.launch(arrayOf("video/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.VideoFile, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text("Pilih Video")
                }
                Button(
                    onClick = { audioLauncher.launch(arrayOf("audio/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Audiotrack, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text("Pilih Audio")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

private fun copyUriToInternalStorage(context: android.content.Context, uri: android.net.Uri, mediaType: String): String {
    return try {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {}

        val attachmentsDir = java.io.File(context.filesDir, "attachments").apply { mkdirs() }
        val ext = when (mediaType) {
            "image" -> "jpg"
            "video" -> "mp4"
            "audio" -> "m4a"
            else -> "bin"
        }
        val targetFile = java.io.File(attachmentsDir, "attach_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}.$ext")

        context.contentResolver.openInputStream(uri)?.use { input ->
            java.io.FileOutputStream(targetFile).use { output ->
                input.copyTo(output)
            }
        }

        android.net.Uri.fromFile(targetFile).toString()
    } catch (e: Exception) {
        e.printStackTrace()
        uri.toString()
    }
}

@Composable
fun ShapePickerDialog(
    currentShape: NodeShape,
    onDismiss: () -> Unit,
    onShapeSelected: (NodeShape) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Pilih Bentuk Kotak") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    val shapes = listOf(
                        NodeShape.ROUNDED_RECT,
                        NodeShape.CIRCLE,
                        NodeShape.PERFECT_CIRCLE,
                        NodeShape.ELLIPSE,
                        NodeShape.PARALLELOGRAM
                    )
                    items(shapes) { shape ->
                        val isSelected = shape == currentShape
                        
                        val composeShape = when(shape) {
                            NodeShape.ROUNDED_RECT -> RoundedCornerShape(12.dp)
                            NodeShape.CIRCLE -> CircleShape // Pill shape
                            NodeShape.PERFECT_CIRCLE -> GenericShape { size, _ ->
                                val diameter = minOf(size.width, size.height)
                                val dx = (size.width - diameter) / 2f
                                val dy = (size.height - diameter) / 2f
                                addOval(Rect(dx, dy, dx + diameter, dy + diameter))
                            }
                            NodeShape.ELLIPSE -> GenericShape { size, _ ->
                                addOval(Rect(0f, 0f, size.width, size.height))
                            }
                            NodeShape.PARALLELOGRAM -> GenericShape { size, _ ->
                                val offset = size.width * 0.15f
                                moveTo(offset, 0f)
                                lineTo(size.width, 0f)
                                lineTo(size.width - offset, size.height)
                                lineTo(0f, size.height)
                                close()
                            }
                        }
                        
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                                .clip(composeShape)
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isSelected) 1f else 0.4f))
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = composeShape
                                )
                                .clickable { onShapeSelected(shape) }
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
