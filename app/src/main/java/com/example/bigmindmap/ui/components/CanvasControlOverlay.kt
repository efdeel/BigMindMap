package com.example.bigmindmap.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.filled.Visibility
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
    hasAttachments: Boolean = false,
    onViewAttachments: () -> Unit = {},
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

        // Quick Actions Bar (Always Horizontally Centered on Screen)
        if (hasSelectedNode && selectedNodeX != null && selectedNodeY != null && selectedNodeHeight != null) {
            val nodeYPx = with(density) { selectedNodeY.dp.toPx() }
            val nodeHeightPx = with(density) { selectedNodeHeight.dp.toPx() }

            val screenYPx = centerYPx + nodeYPx * scale + offsetY
            val maxYPx = with(density) { maxHeight.toPx() }

            // Calculate Y offset so the menu is drawn above the node, staying within screen bounds.
            val menuYOffsetPx = screenYPx - (nodeHeightPx * selectedNodeScale * scale / 2f) - with(density) { 135.dp.toPx() }
            val clampedYPx = menuYOffsetPx.roundToInt().coerceIn(
                with(density) { 16.dp.toPx() }.roundToInt(),
                (maxYPx - with(density) { 150.dp.toPx() }).roundToInt()
            )

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                AnimatedVisibility(
                    visible = hasSelectedNode,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier.offset {
                        IntOffset(x = 0, y = clampedYPx)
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

                        // Quick Actions Toolbar (Compact layout with horizontal scroll support)
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                IconButton(
                                    onClick = onAddChild,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Tambah Sub-Cabang", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                }
                                if (!isRootSelected) {
                                    IconButton(
                                        onClick = onAddSibling,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(Icons.Default.AddCircle, contentDescription = "Tambah Cabang Sejajar", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                                    }
                                }
                                IconButton(
                                    onClick = onEditText,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Teks", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = onPickColor,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Default.Palette, contentDescription = "Ubah Warna", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = onPickShape,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Default.Category, contentDescription = "Ubah Bentuk", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                }
                                if (hasAttachments) {
                                    IconButton(
                                        onClick = onViewAttachments,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(Icons.Default.Visibility, contentDescription = "Lihat Lampiran Media", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    }
                                }
                                IconButton(
                                    onClick = onAddAttachment,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Default.Attachment, contentDescription = "Tambah Lampiran", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                }
                                if (!isRootSelected) {
                                    IconButton(
                                        onClick = onDeleteNode,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus Node", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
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
