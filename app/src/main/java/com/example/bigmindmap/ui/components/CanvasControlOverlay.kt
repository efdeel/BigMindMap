package com.example.bigmindmap.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Attachment
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CanvasControlOverlay(
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    selectedNodeX: Float?,
    selectedNodeY: Float?,
    selectedNodeHeight: Float?,
    hasSelectedNode: Boolean,
    isRootSelected: Boolean,
    selectedNodeScale: Float,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onBackToCenter: () -> Unit,
    onAddChild: () -> Unit,
    onAddSibling: () -> Unit,
    onEditText: () -> Unit,
    onPickColor: () -> Unit,
    onPickShape: () -> Unit,
    onAddAttachment: () -> Unit,
    onDeleteNode: () -> Unit,
    onNodeScaleChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val centerXPx = maxWidth.value * density.density / 2f
        val centerYPx = maxHeight.value * density.density / 2f

        // Navigation Controls (Bottom Right)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.BottomEnd
        ) {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(
                    modifier = Modifier.padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SmallFloatingActionButton(
                        onClick = onZoomIn,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In")
                    }

                    Text(
                        text = "${(scale * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )

                    SmallFloatingActionButton(
                        onClick = onZoomOut,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out")
                    }

                    FloatingActionButton(
                        onClick = onBackToCenter,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(
                            Icons.Default.CenterFocusStrong,
                            contentDescription = "Kembali ke Tengah (Back to Center)"
                        )
                    }
                }
            }
        }

        // Quick Actions Bar (Positioned relatively to the selected node)
        if (hasSelectedNode && selectedNodeX != null && selectedNodeY != null && selectedNodeHeight != null) {
            val nodeXPx = with(density) { selectedNodeX.dp.toPx() }
            val nodeYPx = with(density) { selectedNodeY.dp.toPx() }
            val nodeHeightPx = with(density) { selectedNodeHeight.dp.toPx() }

            val screenXPx = centerXPx + nodeXPx * scale + offsetX
            val screenYPx = centerYPx + nodeYPx * scale + offsetY

            val maxXPx = with(density) { maxWidth.toPx() }
            
            // Calculate Y offset so the menu is drawn above the node.
            val menuYOffsetPx = screenYPx - (nodeHeightPx * selectedNodeScale * scale / 2f) - with(density) { 135.dp.toPx() }

            Box(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(
                    visible = hasSelectedNode,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier.offset {
                        IntOffset(
                            // Center horizontally relative to node. Width is roughly 250dp
                            x = (screenXPx - with(density) { 125.dp.toPx() }).roundToInt().coerceIn(
                                16.dp.toPx().roundToInt(),
                                (maxXPx - 266.dp.toPx()).roundToInt()
                            ),
                            // Prevent clipping at the top
                            y = menuYOffsetPx.roundToInt().coerceAtLeast(16.dp.toPx().roundToInt())
                        )
                    }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Node Scale Slider Card
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Skala Kotak: ${String.format(Locale.getDefault(), "%.1f", selectedNodeScale)}x",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Slider(
                                    value = selectedNodeScale,
                                    onValueChange = onNodeScaleChanged,
                                    valueRange = 0.5f..3.0f,
                                    steps = 24,
                                    modifier = Modifier.width(120.dp),
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary,
                                        activeTrackColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }
                        }

                        // Quick Actions Toolbar
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(onClick = onAddChild) {
                                    Icon(Icons.Default.Add, contentDescription = "Tambah Sub-Cabang", tint = MaterialTheme.colorScheme.primary)
                                }
                                if (!isRootSelected) {
                                    IconButton(onClick = onAddSibling) {
                                        Icon(Icons.Default.AddCircle, contentDescription = "Tambah Cabang Sejajar", tint = MaterialTheme.colorScheme.secondary)
                                    }
                                }
                                IconButton(onClick = onEditText) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Teks", tint = MaterialTheme.colorScheme.tertiary)
                                }
                                IconButton(onClick = onPickColor) {
                                    Icon(Icons.Default.Palette, contentDescription = "Ubah Warna", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = onPickShape) {
                                    Icon(Icons.Default.Category, contentDescription = "Ubah Bentuk", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = onAddAttachment) {
                                    Icon(Icons.Default.Attachment, contentDescription = "Tambah Lampiran", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (!isRootSelected) {
                                    IconButton(onClick = onDeleteNode) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus Node", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
