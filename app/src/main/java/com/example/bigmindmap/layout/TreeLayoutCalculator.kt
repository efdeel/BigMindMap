package com.example.bigmindmap.layout

import com.example.bigmindmap.model.MindMapNode
import kotlin.math.max

/**
 * Calculates auto-layout positions for a MindMap tree structure.
 * Places Root at center (0,0) in DP space and distributes child subtrees to the Left and Right
 * with guaranteed vertical and horizontal padding to prevent any node box overlapping.
 */
object TreeLayoutCalculator {

    const val LEVEL_GAP_X = 280f // Horizontal distance in DP between parent and child node centers
    const val VERTICAL_NODE_PADDING = 48f // Clear vertical gap in DP between adjacent subtrees

    data class LayoutResult(
        val nodePositions: Map<String, MindMapNode>,
        val minX: Float,
        val minY: Float,
        val maxX: Float,
        val maxY: Float
    )

    fun calculateLayout(nodes: Map<String, MindMapNode>): LayoutResult {
        if (nodes.isEmpty()) {
            return LayoutResult(emptyMap(), 0f, 0f, 0f, 0f)
        }

        val root = nodes.values.find { it.isRoot } ?: return LayoutResult(nodes, 0f, 0f, 0f, 0f)

        // Split top-level main branches into right side and left side
        val rootChildren = root.childrenIds.mapNotNull { nodes[it] }
        val rightChildren = mutableListOf<MindMapNode>()
        val leftChildren = mutableListOf<MindMapNode>()

        rootChildren.forEachIndexed { index, node ->
            if (index % 2 == 0) {
                rightChildren.add(node)
            } else {
                leftChildren.add(node)
            }
        }

        val updatedNodes = nodes.toMutableMap()

        // Size root node dynamically based on text length
        val rootWidth = getNodeWidthForNode(root.text, 0, root.nodeScale)
        val rootHeight = getNodeHeightForNode(root.text, 0, root.nodeScale)
        updatedNodes[root.id] = root.copy(x = 0f, y = 0f, width = rootWidth, height = rootHeight, depth = 0)

        // Calculate layout for right subtrees
        val rightSubtreeHeights = rightChildren.map { calculateSubtreeHeight(it.id, updatedNodes) }
        val totalRightHeight = rightSubtreeHeights.sum() + (rightChildren.size - 1).coerceAtLeast(0) * VERTICAL_NODE_PADDING
        var currentRightY = -totalRightHeight / 2f

        rightChildren.forEachIndexed { index, child ->
            val subtreeHeight = rightSubtreeHeights[index]
            val centerY = currentRightY + subtreeHeight / 2f
            layoutSubtree(
                nodeId = child.id,
                parentX = 0f,
                centerY = centerY,
                direction = 1f, // Right direction
                depth = 1,
                nodes = updatedNodes
            )
            currentRightY += subtreeHeight + VERTICAL_NODE_PADDING
        }

        // Calculate layout for left subtrees
        val leftSubtreeHeights = leftChildren.map { calculateSubtreeHeight(it.id, updatedNodes) }
        val totalLeftHeight = leftSubtreeHeights.sum() + (leftChildren.size - 1).coerceAtLeast(0) * VERTICAL_NODE_PADDING
        var currentLeftY = -totalLeftHeight / 2f

        leftChildren.forEachIndexed { index, child ->
            val subtreeHeight = leftSubtreeHeights[index]
            val centerY = currentLeftY + subtreeHeight / 2f
            layoutSubtree(
                nodeId = child.id,
                parentX = 0f,
                centerY = centerY,
                direction = -1f, // Left direction
                depth = 1,
                nodes = updatedNodes
            )
            currentLeftY += subtreeHeight + VERTICAL_NODE_PADDING
        }

        // Compute layout bounds
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE

        updatedNodes.values.forEach { node ->
            val halfW = node.width / 2f
            val halfH = node.height / 2f
            if (node.x - halfW < minX) minX = node.x - halfW
            if (node.x + halfW > maxX) maxX = node.x + halfW
            if (node.y - halfH < minY) minY = node.y - halfH
            if (node.y + halfH > maxY) maxY = node.y + halfH
        }

        return LayoutResult(updatedNodes, minX, minY, maxX, maxY)
    }

    private fun calculateSubtreeHeight(nodeId: String, nodes: Map<String, MindMapNode>): Float {
        val node = nodes[nodeId] ?: return 0f
        val nodeHeight = getNodeHeightForNode(node.text, node.depth, node.nodeScale)

        if (!node.isExpanded || node.childrenIds.isEmpty()) {
            return nodeHeight
        }

        val childrenHeights = node.childrenIds.map { calculateSubtreeHeight(it, nodes) }
        val totalChildrenHeight = childrenHeights.sum() + (childrenHeights.size - 1) * VERTICAL_NODE_PADDING

        return max(nodeHeight, totalChildrenHeight)
    }

    private fun layoutSubtree(
        nodeId: String,
        parentX: Float,
        centerY: Float,
        direction: Float, // +1 for Right, -1 for Left
        depth: Int,
        nodes: MutableMap<String, MindMapNode>
    ) {
        val node = nodes[nodeId] ?: return
        val nodeWidth = getNodeWidthForNode(node.text, depth, node.nodeScale)
        val nodeHeight = getNodeHeightForNode(node.text, depth, node.nodeScale)

        val nodeX = parentX + direction * LEVEL_GAP_X

        nodes[nodeId] = node.copy(
            x = nodeX,
            y = centerY,
            width = nodeWidth,
            height = nodeHeight,
            depth = depth
        )

        if (!node.isExpanded || node.childrenIds.isEmpty()) {
            return
        }

        val children = node.childrenIds.mapNotNull { nodes[it] }
        val childrenHeights = children.map { calculateSubtreeHeight(it.id, nodes) }
        val totalChildrenHeight = childrenHeights.sum() + (children.size - 1).coerceAtLeast(0) * VERTICAL_NODE_PADDING

        var currentY = centerY - totalChildrenHeight / 2f

        children.forEachIndexed { index, child ->
            val childSubtreeHeight = childrenHeights[index]
            val childCenterY = currentY + childSubtreeHeight / 2f
            layoutSubtree(
                nodeId = child.id,
                parentX = nodeX,
                centerY = childCenterY,
                direction = direction,
                depth = depth + 1,
                nodes = nodes
            )
            currentY += childSubtreeHeight + VERTICAL_NODE_PADDING
        }
    }

    fun getNodeWidthForNode(text: String, depth: Int, scale: Float = 1.0f): Float {
        val baseWidth = when (depth) {
            0 -> 190f * 1.70f // Increased root node size by 170%
            1 -> 150f
            else -> 130f
        }
        val extraWidth = if (text.length > 10) (text.length - 10) * 7f else 0f
        return (baseWidth + extraWidth).coerceAtMost(350f) * scale
    }

    fun getNodeHeightForNode(text: String, depth: Int, scale: Float = 1.0f): Float {
        val baseHeight = when (depth) {
            0 -> 64f * 1.70f // Increased root node size by 170%
            1 -> 52f
            else -> 44f
        }
        return (if (text.length > 20) baseHeight + 16f else baseHeight) * scale
    }

    fun getBranchThickness(parentDepth: Int): Pair<Float, Float> = when (parentDepth) {
        0 -> Pair(33f, 13.5f) // Increased 150%
        1 -> Pair(13.5f, 6.75f) // Increased 150%
        else -> Pair(6.75f, 3.75f) // Increased 150%
    }
}
