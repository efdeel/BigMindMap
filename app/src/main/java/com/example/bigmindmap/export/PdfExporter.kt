package com.example.bigmindmap.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.example.bigmindmap.layout.TreeLayoutCalculator
import com.example.bigmindmap.model.MindMapNode
import com.example.bigmindmap.model.NodeShape
import java.io.OutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * PDF Exporter providing 100% WYSIWYG reproduction of the Mind Map Canvas.
 * Correctly matches node dimensions, text centering, tapered organic Bezier branches,
 * custom shape geometries, and pastel fill colors.
 */
object PdfExporter {

    fun exportToPdf(
        context: Context,
        nodes: Map<String, MindMapNode>,
        outputStream: OutputStream
    ): Boolean {
        if (nodes.isEmpty()) return false

        val pdfDocument = PdfDocument()

        try {
            // 1. Filter visible nodes based on expand/collapse state
            val visibleNodes = mutableMapOf<String, MindMapNode>()
            val root = nodes.values.find { it.isRoot } ?: return false
            fun traverse(node: MindMapNode) {
                visibleNodes[node.id] = node
                if (node.isExpanded) {
                    node.childrenIds.forEach { childId ->
                        nodes[childId]?.let { traverse(it) }
                    }
                }
            }
            traverse(root)

            if (visibleNodes.isEmpty()) return false

            // 2. Calculate exact bounding box of all visible nodes
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE

            visibleNodes.values.forEach { node ->
                val halfW = node.width / 2f
                val halfH = node.height / 2f
                if (node.x - halfW < minX) minX = node.x - halfW
                if (node.x + halfW > maxX) maxX = node.x + halfW
                if (node.y - halfH < minY) minY = node.y - halfH
                if (node.y + halfH > maxY) maxY = node.y + halfH
            }

            val margin = 120f
            val mapWidth = max(400f, (maxX - minX) + margin * 2f)
            val mapHeight = max(400f, (maxY - minY) + margin * 2f)

            // PDF page dimensions matching aspect ratio (min 1200x800 for high resolution)
            val pdfWidth = max(1200f, mapWidth).toInt()
            val pdfHeight = max(800f, mapHeight).toInt()

            val pageInfo = PdfDocument.PageInfo.Builder(pdfWidth, pdfHeight, 1).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas

            // Fill clean soft surface background
            canvas.drawColor(0xFFF8F9FA.toInt())

            // Translate canvas to center map on PDF page
            val mapCenterX = (minX + maxX) / 2f
            val mapCenterY = (minY + maxY) / 2f

            canvas.save()
            canvas.translate(pdfWidth / 2f, pdfHeight / 2f)
            canvas.translate(-mapCenterX, -mapCenterY)

            // 3. Draw organic tapered tree branches
            visibleNodes.values.forEach { parentNode ->
                if (parentNode.isExpanded) {
                    parentNode.childrenIds.forEach { childId ->
                        val childNode = visibleNodes[childId]
                        if (childNode != null) {
                            drawWySiywgTaperedBranch(canvas, parentNode, childNode)
                        }
                    }
                }
            }

            // 4. Draw node cards
            visibleNodes.values.forEach { node ->
                drawWySiywgNodeCard(canvas, node)
            }

            canvas.restore()

            pdfDocument.finishPage(page)
            pdfDocument.writeTo(outputStream)
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Draws a 100% WYSIWYG tapered organic tree branch matching TaperedBranchDrawer.
     */
    private fun drawWySiywgTaperedBranch(canvas: android.graphics.Canvas, parent: MindMapNode, child: MindMapNode) {
        val dx = child.x - parent.x
        val dy = child.y - parent.y

        val startX = parent.x
        val startY = parent.y
        val endX = child.x
        val endY = child.y

        val (baseStartThick, baseEndThick) = TreeLayoutCalculator.getBranchThickness(parent.depth)
        val startThickness = baseStartThick
        val endThickness = baseEndThick

        val controlDx = (endX - startX) * 0.5f
        val controlDy = (endY - startY) * 0.5f

        val c1X: Float
        val c1Y: Float
        val c2X: Float
        val c2Y: Float

        if (abs(dx) >= abs(dy)) {
            c1X = startX + controlDx
            c1Y = startY
            c2X = endX - controlDx
            c2Y = endY
        } else {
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

        // Ribbon path
        val branchPath = Path().apply {
            moveTo(topStartX, topStartY)
            cubicTo(topC1X, topC1Y, topC2X, topC2Y, topEndX, topEndY)
            lineTo(botEndX, botEndY)
            cubicTo(botC2X, botC2Y, botC1X, botC1Y, botStartX, botStartY)
            close()
        }

        // Center spine curve
        val centerSpinePath = Path().apply {
            moveTo(startX, startY)
            cubicTo(c1X, c1Y, c2X, c2Y, endX, endY)
        }

        val branchColorInt = child.colorHex.toInt()

        // Spine paint
        val spinePaint = Paint().apply {
            isAntiAlias = true
            color = branchColorInt
            style = Paint.Style.STROKE
            strokeWidth = endThickness * 0.8f
            strokeCap = Paint.Cap.ROUND
        }

        // Filled ribbon paint
        val ribbonPaint = Paint().apply {
            isAntiAlias = true
            color = branchColorInt
            style = Paint.Style.FILL
            alpha = (255 * 0.90f).toInt()
        }

        canvas.drawPath(centerSpinePath, spinePaint)
        canvas.drawPath(branchPath, ribbonPaint)
    }

    /**
     * Draws a 100% WYSIWYG Node Card matching NodeCard in MindMapCanvas.
     */
    private fun drawWySiywgNodeCard(canvas: android.graphics.Canvas, node: MindMapNode) {
        val width = node.width
        val height = node.height
        val left = node.x - width / 2f
        val top = node.y - height / 2f
        val right = node.x + width / 2f
        val bottom = node.y + height / 2f

        val rectF = RectF(left, top, right, bottom)

        val cornerRadius = when (node.depth) {
            0 -> 24f
            1 -> 18f
            else -> 14f
        }

        val nodeColorInt = node.colorHex.toInt()

        val backgroundColorInt = if (node.isRoot) {
            0xFFE8EAF6.toInt() // Root primaryContainer pastel tint
        } else {
            blendColorWithWhite(node.colorHex, 0.15f)
        }

        val borderColorInt = if (node.isRoot) {
            0xFF3F51B5.toInt() // Root primary blue
        } else {
            nodeColorInt
        }

        val fillPaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.FILL
            color = backgroundColorInt
        }

        val strokePaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = borderColorInt
        }

        val shape = node.shape ?: NodeShape.ROUNDED_RECT

        // Draw shape fill and border
        when (shape) {
            NodeShape.ROUNDED_RECT -> {
                canvas.drawRoundRect(rectF, cornerRadius, cornerRadius, fillPaint)
                canvas.drawRoundRect(rectF, cornerRadius, cornerRadius, strokePaint)
            }
            NodeShape.CIRCLE -> {
                val r = height / 2f
                canvas.drawRoundRect(rectF, r, r, fillPaint)
                canvas.drawRoundRect(rectF, r, r, strokePaint)
            }
            NodeShape.PERFECT_CIRCLE -> {
                val diameter = minOf(width, height)
                val cx = node.x
                val cy = node.y
                canvas.drawCircle(cx, cy, diameter / 2f, fillPaint)
                canvas.drawCircle(cx, cy, diameter / 2f, strokePaint)
            }
            NodeShape.ELLIPSE -> {
                canvas.drawOval(rectF, fillPaint)
                canvas.drawOval(rectF, strokePaint)
            }
            NodeShape.PARALLELOGRAM -> {
                val offset = width * 0.15f
                val pPath = Path().apply {
                    moveTo(left + offset, top)
                    lineTo(right, top)
                    lineTo(right - offset, bottom)
                    lineTo(left, bottom)
                    close()
                }
                canvas.drawPath(pPath, fillPaint)
                canvas.drawPath(pPath, strokePaint)
            }
        }

        // Font calculation matching MindMapCanvas
        val baseFontSize = when (node.depth) {
            0 -> 24f
            1 -> 14f
            else -> 12f
        }
        val isCircle = shape == NodeShape.CIRCLE || shape == NodeShape.PERFECT_CIRCLE
        val shapeTextScale = if (isCircle) 0.70f else 1.0f
        val fontSize = baseFontSize * node.nodeScale * shapeTextScale

        val fontColorInt = if (node.isRoot) {
            0xFF1A237E.toInt()
        } else {
            0xFF212121.toInt()
        }

        val textPaint = TextPaint().apply {
            isAntiAlias = true
            color = fontColorInt
            textSize = fontSize
            isFakeBoldText = node.isRoot || node.depth == 1
        }

        var textToDraw = node.text
        if (isCircle && !textToDraw.contains("\n") && textToDraw.contains(" ")) {
            val midPoint = textToDraw.length / 2
            val spaceIndex = textToDraw.indexOf(' ', midPoint).takeIf { it != -1 } ?: textToDraw.lastIndexOf(' ', midPoint)
            if (spaceIndex != -1) {
                textToDraw = textToDraw.substring(0, spaceIndex) + "\n" + textToDraw.substring(spaceIndex + 1)
            }
        }

        val availableWidth = (width - 16f).toInt().coerceAtLeast(10)
        val staticLayout = StaticLayout.Builder.obtain(
            textToDraw, 0, textToDraw.length, textPaint, availableWidth
        ).setAlignment(Layout.Alignment.ALIGN_CENTER)
         .setLineSpacing(0f, 1.3f) // 1.3x Line Height matching Compose
         .setMaxLines(if (isCircle) 4 else 2)
         .setEllipsize(TextUtils.TruncateAt.END)
         .build()

        // Center text layout inside node card
        canvas.save()
        canvas.translate(node.x - availableWidth / 2f, node.y - staticLayout.height / 2f)
        staticLayout.draw(canvas)
        canvas.restore()

        // Draw media attachment indicators if present
        if (node.noteText != null || node.imageUri != null || node.videoUri != null || node.audioUri != null) {
            val iconPaint = Paint().apply {
                isAntiAlias = true
                color = fontColorInt
                textSize = 9f * node.nodeScale
                textAlign = Paint.Align.CENTER
            }
            var badges = ""
            if (node.noteText != null) badges += "📝 "
            if (node.imageUri != null) badges += "📷 "
            if (node.videoUri != null) badges += "🎥 "
            if (node.audioUri != null) badges += "🎵 "
            canvas.drawText(badges.trim(), node.x, node.y + staticLayout.height / 2f + 12f, iconPaint)
        }

        // Draw expand / collapse indicator if node has children
        if (node.childrenIds.isNotEmpty()) {
            val toggleRadius = 10f
            val toggleCx = right - 4f
            val toggleCy = node.y

            val toggleBgPaint = Paint().apply {
                isAntiAlias = true
                style = Paint.Style.FILL
                color = nodeColorInt
            }
            canvas.drawCircle(toggleCx, toggleCy, toggleRadius, toggleBgPaint)

            // Draw arrow icon inside circle
            val arrowPaint = Paint().apply {
                isAntiAlias = true
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = Color.WHITE
            }
            val arrowPath = Path()
            if (node.isExpanded) {
                arrowPath.moveTo(toggleCx - 4f, toggleCy + 2f)
                arrowPath.lineTo(toggleCx, toggleCy - 3f)
                arrowPath.lineTo(toggleCx + 4f, toggleCy + 2f)
            } else {
                arrowPath.moveTo(toggleCx - 4f, toggleCy - 2f)
                arrowPath.lineTo(toggleCx, toggleCy + 3f)
                arrowPath.lineTo(toggleCx + 4f, toggleCy - 2f)
            }
            canvas.drawPath(arrowPath, arrowPaint)
        }
    }

    private fun blendColorWithWhite(colorHex: Long, alpha: Float): Int {
        val r = ((colorHex shr 16) and 0xFF).toInt()
        val g = ((colorHex shr 8) and 0xFF).toInt()
        val b = (colorHex and 0xFF).toInt()

        val blendedR = (r * alpha + 255 * (1 - alpha)).toInt().coerceIn(0, 255)
        val blendedG = (g * alpha + 255 * (1 - alpha)).toInt().coerceIn(0, 255)
        val blendedB = (b * alpha + 255 * (1 - alpha)).toInt().coerceIn(0, 255)

        return Color.rgb(blendedR, blendedG, blendedB)
    }
}
