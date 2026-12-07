package com.example.bigmindmap.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bigmindmap.model.MindMapNode
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.geometry.Rect
import com.example.bigmindmap.model.NodeShape

@Composable
fun MindMapCanvas(
    nodes: Map<String, MindMapNode>,
    selectedNodeId: String?,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    onTransformChanged: (scale: Float, offsetX: Float, offsetY: Float) -> Unit,
    onNodeSelected: (String) -> Unit,
    onNodeDoubleTapped: (String) -> Unit,
    onToggleExpand: (String) -> Unit,
    onAddChildClick: (String) -> Unit,
    onNodeDragStart: () -> Unit,
    onNodeDragged: (nodeId: String, dx: Float, dy: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    // Keep local gesture state updated continuously so pinch zoom accumulates without stale closure state bug
    var currentScale by remember { mutableFloatStateOf(scale) }
    var currentOffsetX by remember { mutableFloatStateOf(offsetX) }
    var currentOffsetY by remember { mutableFloatStateOf(offsetY) }

    // Synchronize local gesture state when parameters are updated externally (e.g. Back to Center or Zoom +/- buttons)
    LaunchedEffect(scale, offsetX, offsetY) {
        currentScale = scale
        currentOffsetX = offsetX
        currentOffsetY = offsetY
    }

    val density = LocalDensity.current
    val densityFactor = density.density

    // Filter only visible nodes based on expand/collapse state
    val visibleNodes = remember(nodes) {
        val result = mutableMapOf<String, MindMapNode>()
        val root = nodes.values.find { it.isRoot }
        fun traverse(node: MindMapNode) {
            result[node.id] = node
            if (node.isExpanded) {
                node.childrenIds.forEach { childId ->
                    nodes[childId]?.let { traverse(it) }
                }
            }
        }
        if (root != null) traverse(root)
        result
    }

    var isTransforming by remember { mutableStateOf(false) }

    // Advanced gesture management to perfectly distinguish dragging a node vs pinching/panning the canvas
    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val oldScale = currentScale
                    val newScale = (oldScale * zoom).coerceIn(0.15f, 6.0f)

                    val focalX = centroid.x - size.width / 2f
                    val focalY = centroid.y - size.height / 2f

                    val scaleRatio = newScale / oldScale
                    val newOffsetX = (currentOffsetX - focalX) * scaleRatio + focalX + pan.x
                    val newOffsetY = (currentOffsetY - focalY) * scaleRatio + focalY + pan.y

                    currentScale = newScale
                    currentOffsetX = newOffsetX
                    currentOffsetY = newOffsetY

                    onTransformChanged(newScale, newOffsetX, newOffsetY)
                }
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        val pressedCount = event.changes.count { it.pressed }
                        
                        if (pressedCount > 1) {
                            isTransforming = true
                            // Simply mark as transformed without consuming to keep detectTransformGestures alive
                        } else if (pressedCount == 0) {
                            isTransforming = false
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        if (!isTransforming) {
                            // Tap on empty canvas background deselects current node
                            onNodeSelected("")
                        }
                    }
                )
            }
    ) {
        // Hardware-accelerated Unlimited Canvas Container
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = currentScale
                    scaleY = currentScale
                    translationX = currentOffsetX
                    translationY = currentOffsetY
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                },
            contentAlignment = Alignment.Center
        ) {
            // 1. Draw organic tapered tree branches on Canvas in DP space
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerPx = Offset(size.width / 2f, size.height / 2f)

                // Convert DP positions to PX inside Canvas draw scope for branch rendering
                val nodesInPx = visibleNodes.mapValues { (_, node) ->
                    node.copy(
                        x = node.x * densityFactor,
                        y = node.y * densityFactor,
                        width = node.width * densityFactor,
                        height = node.height * densityFactor
                    )
                }

                withTransform({
                    translate(left = centerPx.x, top = centerPx.y)
                }) {
                    TaperedBranchDrawer.drawBranches(
                        drawScope = this,
                        nodes = nodesInPx,
                        densityFactor = densityFactor
                    )
                }
            }

            // 2. Render Node Cards in uniform DP coordinates centered around (0,0)
            visibleNodes.values.forEach { node ->
                val isSelected = node.id == selectedNodeId

                Box(
                    modifier = Modifier
                        .offset(x = node.x.dp, y = node.y.dp)
                        .size(width = node.width.dp, height = node.height.dp)
                ) {
                    NodeCard(
                        node = node,
                        isSelected = isSelected,
                        densityFactor = densityFactor,
                        onSelect = { onNodeSelected(node.id) },
                        onDoubleTap = { onNodeDoubleTapped(node.id) },
                        onToggleExpand = { if (!isTransforming) onToggleExpand(node.id) },
                        onDragNodeStart = { onNodeDragStart() },
                        onDragNode = { dx, dy ->
                            onNodeDragged(node.id, dx, dy)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun NodeCard(
    node: MindMapNode,
    isSelected: Boolean,
    densityFactor: Float,
    onSelect: () -> Unit,
    onDoubleTap: () -> Unit,
    onToggleExpand: () -> Unit,
    onDragNodeStart: () -> Unit,
    onDragNode: (dxDp: Float, dyDp: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val cornerRadius = when (node.depth) {
        0 -> 24.dp
        1 -> 18.dp
        else -> 14.dp
    }

    val nodeShapeEnum = node.shape ?: NodeShape.ROUNDED_RECT
    val nodeShape = when (nodeShapeEnum) {
        NodeShape.ROUNDED_RECT -> RoundedCornerShape(cornerRadius)
        NodeShape.CIRCLE -> CircleShape // Stadium/Pill shape depending on width/height
        NodeShape.PERFECT_CIRCLE -> GenericShape { size, _ ->
            // Draw a perfect circle based on the smaller dimension (height usually)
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

    val backgroundColor = if (node.isRoot) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        node.color.copy(alpha = 0.15f)
    }

    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else if (node.isRoot) {
        MaterialTheme.colorScheme.primary
    } else {
        node.color
    }

    val borderWidth = if (isSelected) 3.5.dp else 2.dp
    val baseFontSize = when (node.depth) {
        0 -> 24f
        1 -> 14f
        else -> 12f
    }
    
    // Shape based constraints
    val isCircle = node.shape == com.example.bigmindmap.model.NodeShape.CIRCLE || node.shape == com.example.bigmindmap.model.NodeShape.PERFECT_CIRCLE
    val maxLinesAllowed = if (isCircle) 4 else 2
    
    // Scale text down to 70% for circular shapes to prevent clipping
    val shapeTextScale = if (isCircle) 0.7f else 1.0f
    val fontSize = (baseFontSize * node.nodeScale * shapeTextScale).sp

    val fontColor = if (node.isRoot) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .shadow(
                elevation = if (isSelected) 8.dp else 3.dp,
                shape = nodeShape
            )
            .clip(nodeShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = borderWidth,
                color = borderColor,
                shape = nodeShape
            )
            .pointerInput(node.id) {
                detectTapGestures(
                    onTap = { onSelect() },
                    onDoubleTap = { onDoubleTap() }
                )
            }
            .then(
                if (!node.isRoot) {
                    Modifier.pointerInput(node.id) {
                        detectDragGestures(
                            onDragStart = { onDragNodeStart() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val dxDp = dragAmount.x / densityFactor
                                val dyDp = dragAmount.y / densityFactor
                                onDragNode(dxDp, dyDp)
                            },
                            onDragCancel = {},
                            onDragEnd = {}
                        )
                    }
                } else Modifier
            ),
        color = backgroundColor,
        shape = nodeShape
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center
                ) {
                Text(
                    text = if (isCircle && !node.text.contains("\n") && node.text.contains(" ")) {
                        // Force multi-line for circle shapes if space exists
                        val midPoint = node.text.length / 2
                        val spaceIndex = node.text.indexOf(' ', midPoint).takeIf { it != -1 } ?: node.text.lastIndexOf(' ', midPoint)
                        if (spaceIndex != -1) {
                            node.text.substring(0, spaceIndex) + "\n" + node.text.substring(spaceIndex + 1)
                        } else node.text
                    } else {
                        node.text
                    },
                    fontSize = fontSize,
                    fontWeight = if (node.isRoot || node.depth == 1) FontWeight.Bold else FontWeight.Medium,
                    color = fontColor,
                    textAlign = TextAlign.Center,
                    lineHeight = fontSize * 1.3f, // Add breathing space between text lines
                    maxLines = maxLinesAllowed,
                    overflow = TextOverflow.Ellipsis
                )
                }
                
                // Media Attachment Indicators
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
                ) {
                    val iconSize = (12 * node.nodeScale).coerceAtLeast(10f).dp
                    if (node.noteText != null) {
                        Icon(Icons.Default.Notes, contentDescription = "Catatan", modifier = Modifier.size(iconSize), tint = fontColor.copy(alpha = 0.7f))
                    }
                    if (node.imageUri != null) {
                        Icon(Icons.Default.Image, contentDescription = "Gambar", modifier = Modifier.size(iconSize), tint = fontColor.copy(alpha = 0.7f))
                    }
                    if (node.videoUri != null) {
                        Icon(Icons.Default.VideoFile, contentDescription = "Video", modifier = Modifier.size(iconSize), tint = fontColor.copy(alpha = 0.7f))
                    }
                    if (node.audioUri != null) {
                        Icon(Icons.Default.Audiotrack, contentDescription = "Audio", modifier = Modifier.size(iconSize), tint = fontColor.copy(alpha = 0.7f))
                    }
                }
            }

            // Expand / Collapse button if node has children
            if (node.childrenIds.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset(x = 10.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(node.color)
                        .clickable { onToggleExpand() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (node.isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Toggle Branch",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
