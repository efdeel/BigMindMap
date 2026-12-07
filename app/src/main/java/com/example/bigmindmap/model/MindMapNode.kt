package com.example.bigmindmap.model

import androidx.compose.ui.graphics.Color
import java.util.UUID
import com.google.gson.annotations.SerializedName

enum class NodeShape {
    @SerializedName("ROUNDED_RECT") ROUNDED_RECT, 
    @SerializedName("CIRCLE") CIRCLE, 
    @SerializedName("PERFECT_CIRCLE") PERFECT_CIRCLE,
    @SerializedName("ELLIPSE") ELLIPSE, 
    @SerializedName("PARALLELOGRAM") PARALLELOGRAM
}

/**
 * Data class representing a node in the Mind Map tree structure.
 */
data class MindMapNode(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val noteText: String? = null,
    val imageUri: String? = null,
    val videoUri: String? = null,
    val audioUri: String? = null,
    val parentId: String? = null,
    val childrenIds: List<String> = emptyList(),
    val depth: Int = 0,
    val isExpanded: Boolean = true,
    val nodeScale: Float = 1.0f,
    val shape: NodeShape? = NodeShape.ROUNDED_RECT,
    val colorHex: Long = 0xFF4CAF50, // Default branch color (Green)
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 140f,
    val height: Float = 60f
) {
    val isRoot: Boolean get() = parentId == null

    val color: Color get() = Color(colorHex)
}

/**
 * Default color palette for mind map main branches.
 */
object MindMapColors {
    val Palette = listOf(
        0xFF4CAF50, // Vibrant Green
        0xFF2196F3, // Bright Blue
        0xFFFF9800, // Warm Orange
        0xFF9C27B0, // Royal Purple
        0xFFE91E63, // Soft Pink / Magenta
        0xFF00BCD4, // Cyan / Turquoise
        0xFFFFC107, // Amber / Yellow
        0xFF795548  // Warm Brown
    )

    fun getColorForBranchIndex(index: Int): Long {
        return Palette[index % Palette.size]
    }
}
