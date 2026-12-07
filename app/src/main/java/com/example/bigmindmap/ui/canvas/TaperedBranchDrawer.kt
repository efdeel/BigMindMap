package com.example.bigmindmap.ui.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.bigmindmap.layout.TreeLayoutCalculator
import com.example.bigmindmap.model.MindMapNode
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Draws organic tree-like tapered branches connecting parent and child nodes on a Canvas.
 * Dynamically computes border edge connection points so branches touch parent and child boxes seamlessly,
 * even when non-root nodes are dragged to custom positions.
 */
object TaperedBranchDrawer {

    fun drawBranches(
        drawScope: DrawScope,
        nodes: Map<String, MindMapNode>,
        densityFactor: Float
    ) {
        nodes.values.forEach { parentNode ->
            if (parentNode.isExpanded) {
                parentNode.childrenIds.forEach { childId ->
                    val childNode = nodes[childId]
                    if (childNode != null) {
                        drawTaperedBranch(
                            drawScope = drawScope,
                            parent = parentNode,
                            child = childNode,
                            densityFactor = densityFactor
                        )
                    }
                }
            }
        }
    }

    private fun drawTaperedBranch(
        drawScope: DrawScope,
        parent: MindMapNode,
        child: MindMapNode,
        densityFactor: Float
    ) {
        val dx = child.x - parent.x
        val dy = child.y - parent.y

        // Determine edge connection points on parent and child boundary rectangles (now directly center-to-center)
        val startX = parent.x
        val startY = parent.y
        val endX = child.x
        val endY = child.y

        // Branch thickness scaled by screen density
        val (baseStartThick, baseEndThick) = TreeLayoutCalculator.getBranchThickness(parent.depth)
        val startThickness = baseStartThick * densityFactor
        val endThickness = baseEndThick * densityFactor

        // Bezier control points for natural organic curve
        val controlDx = (endX - startX) * 0.5f
        val controlDy = (endY - startY) * 0.5f

        val c1X: Float
        val c1Y: Float
        val c2X: Float
        val c2Y: Float

        if (abs(dx) >= abs(dy)) {
            // Horizontal branch dominant
            c1X = startX + controlDx
            c1Y = startY
            c2X = endX - controlDx
            c2Y = endY
        } else {
            // Vertical branch dominant
            c1X = startX
            c1Y = startY + controlDy
            c2X = endX
            c2Y = endY - controlDy
        }

        // Tangent & Normal vectors for ribbon geometry
        val tangentX1 = (c1X - startX).coerceAtLeast(0.001f)
        val tangentY1 = (c1Y - startY)
        val len1 = sqrt(tangentX1 * tangentX1 + tangentY1 * tangentY1).coerceAtLeast(0.001f)
        val normX1 = -tangentY1 / len1
        val normY1 = tangentX1 / len1

        val tangentX2 = (endX - c2X).coerceAtLeast(0.001f)
        val tangentY2 = (endY - c2Y)
        val len2 = sqrt(tangentX2 * tangentX2 + tangentY2 * tangentY2).coerceAtLeast(0.001f)
        val normX2 = -tangentY2 / len2
        val normY2 = tangentX2 / len2

        val rStart = startThickness / 2f
        val rEnd = endThickness / 2f

        // Ribbon boundary offset points
        val topStartX = startX + normX1 * rStart
        val topStartY = startY + normY1 * rStart
        val topEndX = endX + normX2 * rEnd
        val topEndY = endY + normY2 * rEnd

        val topC1X = c1X + normX1 * rStart
        val topC1Y = c1Y + normY1 * rStart
        val topC2X = c2X + normX2 * rEnd
        val topC2Y = c2Y + normY2 * rEnd

        val botStartX = startX - normX1 * rStart
        val botStartY = startY - normY1 * rStart
        val botEndX = endX - normX2 * rEnd
        val botEndY = endY - normY2 * rEnd

        val botC1X = c1X - normX1 * rStart
        val botC1Y = c1Y - normY1 * rStart
        val botC2X = c2X - normX2 * rEnd
        val botC2Y = c2Y - normY2 * rEnd

        // Filled tapered ribbon path
        val branchPath = Path().apply {
            moveTo(topStartX, topStartY)
            cubicTo(topC1X, topC1Y, topC2X, topC2Y, topEndX, topEndY)
            lineTo(botEndX, botEndY)
            cubicTo(botC2X, botC2Y, botC1X, botC1Y, botStartX, botStartY)
            close()
        }

        // Center spine curve path to ensure solid connection line
        val centerSpinePath = Path().apply {
            moveTo(startX, startY)
            cubicTo(c1X, c1Y, c2X, c2Y, endX, endY)
        }

        val branchColor = child.color.copy(alpha = 0.90f)

        // Draw center spine stroke first
        drawScope.drawPath(
            path = centerSpinePath,
            color = branchColor,
            style = Stroke(width = endThickness * 0.8f)
        )

        // Draw filled tapered ribbon
        drawScope.drawPath(
            path = branchPath,
            color = branchColor
        )
    }

    /**
     * Calculates the exact border edge point of node box facing target coordinate (targetX, targetY).
     */
    private fun getEdgePoint(node: MindMapNode, targetX: Float, targetY: Float): Pair<Float, Float> {
        val dx = targetX - node.x
        val dy = targetY - node.y

        val halfW = node.width / 2f
        val halfH = node.height / 2f

        return if (abs(dx) * halfH >= abs(dy) * halfW) {
            // Intersects left or right edge
            if (dx >= 0) {
                Pair(node.x + halfW, node.y) // Right edge
            } else {
                Pair(node.x - halfW, node.y) // Left edge
            }
        } else {
            // Intersects top or bottom edge
            if (dy >= 0) {
                Pair(node.x, node.y + halfH) // Bottom edge
            } else {
                Pair(node.x, node.y - halfH) // Top edge
            }
        }
    }
}
