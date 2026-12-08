package com.example.bigmindmap.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.bigmindmap.layout.TreeLayoutCalculator
import com.example.bigmindmap.model.MindMapColors
import com.example.bigmindmap.model.MindMapNode
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

import com.example.bigmindmap.model.SavedMindMap
import java.util.UUID

data class MindMapUiState(
    val nodes: Map<String, MindMapNode> = emptyMap(),
    val selectedNodeId: String? = null,
    val scale: Float = 0.5f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val showTextEditDialog: Boolean = false,
    val showColorPickerDialog: Boolean = false,
    val showAttachmentDialog: Boolean = false,
    val showShapePickerDialog: Boolean = false,
    val showSavedMapsDialog: Boolean = false,
    val showMediaViewerDialog: Boolean = false,
    val currentMindMapId: String? = null,
    val savedMapsList: List<SavedMindMap> = emptyList(),
    val canUndo: Boolean = false
)

class MindMapViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("mindmap_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()
    private var saveJob: Job? = null

    private val historyStack = ArrayDeque<Map<String, MindMapNode>>()
    private val MAX_HISTORY = 30
    private var preScaleState: Map<String, MindMapNode>? = null

    fun saveStateForUndo() {
        historyStack.addLast(_uiState.value.nodes)
        if (historyStack.size > MAX_HISTORY) {
            historyStack.removeFirst()
        }
        _uiState.value = _uiState.value.copy(canUndo = true)
    }

    fun undo() {
        if (historyStack.isNotEmpty()) {
            val prevNodes = historyStack.removeLast()
            val selectedId = _uiState.value.selectedNodeId
            _uiState.value = _uiState.value.copy(
                nodes = prevNodes,
                canUndo = historyStack.isNotEmpty(),
                selectedNodeId = if (prevNodes.containsKey(selectedId)) selectedId else null
            )
            saveNodes(prevNodes)
        }
    }

    private val _uiState = MutableStateFlow(MindMapUiState())
    val uiState: StateFlow<MindMapUiState> = _uiState.asStateFlow()

    init {
        loadFromPrefs()
    }

    private fun loadFromPrefs() {
        val listJson = prefs.getString("saved_mindmaps_list", null)
        if (listJson != null) {
            try {
                val type = object : TypeToken<List<SavedMindMap>>() {}.type
                val list: List<SavedMindMap> = gson.fromJson(listJson, type)
                val activeId = prefs.getString("active_mindmap_id", list.firstOrNull()?.id)
                val activeMap = list.find { it.id == activeId } ?: list.firstOrNull()

                if (activeMap != null) {
                    _uiState.value = _uiState.value.copy(
                        nodes = activeMap.nodes,
                        currentMindMapId = activeMap.id,
                        savedMapsList = list
                    )
                    return
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Fallback: load preset map if no saved list exists yet
        loadPresetMindMap()
    }

    private fun saveNodes(nodes: Map<String, MindMapNode>) {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(300) // Debounce save to avoid stuttering during rapid drag

            var currentId = _uiState.value.currentMindMapId
            val currentTitle = nodes.values.find { it.isRoot }?.text ?: "Pohon Mind Map"

            if (currentId == null) {
                currentId = UUID.randomUUID().toString()
                _uiState.value = _uiState.value.copy(currentMindMapId = currentId)
            }

            val currentSavedMap = SavedMindMap(
                id = currentId,
                title = currentTitle,
                lastModified = System.currentTimeMillis(),
                nodes = nodes
            )

            val updatedList = _uiState.value.savedMapsList.filter { it.id != currentId } + currentSavedMap
            _uiState.value = _uiState.value.copy(savedMapsList = updatedList)

            val listJson = gson.toJson(updatedList)
            prefs.edit()
                .putString("saved_mindmaps_list", listJson)
                .putString("active_mindmap_id", currentId)
                .apply()
        }
    }

    fun loadSavedMindMap(id: String) {
        val targetMap = _uiState.value.savedMapsList.find { it.id == id } ?: return
        _uiState.value = _uiState.value.copy(
            nodes = targetMap.nodes,
            currentMindMapId = targetMap.id,
            selectedNodeId = null,
            scale = 0.5f,
            offsetX = 0f,
            offsetY = 0f
        )
        prefs.edit().putString("active_mindmap_id", id).apply()
        setShowSavedMapsDialog(false)
    }

    fun importMindMap(savedMap: SavedMindMap) {
        saveStateForUndo()
        val updatedList = _uiState.value.savedMapsList.filter { it.id != savedMap.id } + savedMap
        _uiState.value = _uiState.value.copy(
            nodes = savedMap.nodes,
            currentMindMapId = savedMap.id,
            savedMapsList = updatedList,
            selectedNodeId = null,
            scale = 0.5f,
            offsetX = 0f,
            offsetY = 0f
        )
        val listJson = gson.toJson(updatedList)
        prefs.edit()
            .putString("saved_mindmaps_list", listJson)
            .putString("active_mindmap_id", savedMap.id)
            .apply()
    }

    fun deleteSavedMindMap(id: String) {
        saveStateForUndo()
        val updatedList = _uiState.value.savedMapsList.filter { it.id != id }
        _uiState.value = _uiState.value.copy(savedMapsList = updatedList)

        val listJson = gson.toJson(updatedList)
        prefs.edit().putString("saved_mindmaps_list", listJson).apply()

        if (_uiState.value.currentMindMapId == id) {
            val nextMap = updatedList.firstOrNull()
            if (nextMap != null) {
                loadSavedMindMap(nextMap.id)
            } else {
                createNewMindMap("Pohon Mind Map Baru")
            }
        }
    }

    fun saveCurrentMap() {
        saveNodes(_uiState.value.nodes)
    }

    fun saveCurrentMapAs(title: String) {
        val rootNode = _uiState.value.nodes.values.find { it.isRoot }
        val updatedNodes = if (rootNode != null) {
            _uiState.value.nodes + (rootNode.id to rootNode.copy(text = title))
        } else _uiState.value.nodes

        val newId = UUID.randomUUID().toString()
        val newMap = SavedMindMap(
            id = newId,
            title = title,
            lastModified = System.currentTimeMillis(),
            nodes = updatedNodes
        )

        val updatedList = _uiState.value.savedMapsList + newMap
        _uiState.value = _uiState.value.copy(
            nodes = updatedNodes,
            currentMindMapId = newId,
            savedMapsList = updatedList
        )

        val listJson = gson.toJson(updatedList)
        prefs.edit()
            .putString("saved_mindmaps_list", listJson)
            .putString("active_mindmap_id", newId)
            .apply()
    }

    /**
     * Loads a sample preset mind map tree to demonstrate the tree branch tapering and layout.
     */
    fun loadPresetMindMap() {
        val root = MindMapNode(
            text = "Pohon Ide Utama",
            colorHex = 0xFF3F51B5
        )

        val branch1 = MindMapNode(
            text = "Strategi Bisnis",
            parentId = root.id,
            nodeScale = 1.5f,
            colorHex = MindMapColors.getColorForBranchIndex(0)
        )
        val branch1_1 = MindMapNode(
            text = "Riset Pasar",
            parentId = branch1.id,
            colorHex = branch1.colorHex
        )
        val branch1_2 = MindMapNode(
            text = "Model Pendapatan",
            parentId = branch1.id,
            colorHex = branch1.colorHex
        )

        val branch2 = MindMapNode(
            text = "Desain & UX",
            parentId = root.id,
            nodeScale = 1.5f,
            colorHex = MindMapColors.getColorForBranchIndex(1)
        )
        val branch2_1 = MindMapNode(
            text = "Sistem Warna",
            parentId = branch2.id,
            colorHex = branch2.colorHex
        )
        val branch2_2 = MindMapNode(
            text = "Komponen Compose",
            parentId = branch2.id,
            colorHex = branch2.colorHex
        )

        val branch3 = MindMapNode(
            text = "Pemasaran Digital",
            parentId = root.id,
            nodeScale = 1.5f,
            colorHex = MindMapColors.getColorForBranchIndex(2)
        )
        val branch3_1 = MindMapNode(
            text = "Media Sosial",
            parentId = branch3.id,
            colorHex = branch3.colorHex
        )
        val branch3_2 = MindMapNode(
            text = "Kampanye Iklan",
            parentId = branch3.id,
            colorHex = branch3.colorHex
        )

        val branch4 = MindMapNode(
            text = "Fitur Aplikasi",
            parentId = root.id,
            nodeScale = 1.5f,
            colorHex = MindMapColors.getColorForBranchIndex(3)
        )
        val branch4_1 = MindMapNode(
            text = "Zoom & Pan 2D",
            parentId = branch4.id,
            colorHex = branch4.colorHex
        )
        val branch4_2 = MindMapNode(
            text = "Cabang Pohon Tapered",
            parentId = branch4.id,
            colorHex = branch4.colorHex
        )

        val nodeMap = mutableMapOf(
            root.id to root.copy(childrenIds = listOf(branch1.id, branch2.id, branch3.id, branch4.id)),
            branch1.id to branch1.copy(childrenIds = listOf(branch1_1.id, branch1_2.id)),
            branch1_1.id to branch1_1,
            branch1_2.id to branch1_2,

            branch2.id to branch2.copy(childrenIds = listOf(branch2_1.id, branch2_2.id)),
            branch2_1.id to branch2_1,
            branch2_2.id to branch2_2,

            branch3.id to branch3.copy(childrenIds = listOf(branch3_1.id, branch3_2.id)),
            branch3_1.id to branch3_1,
            branch3_2.id to branch3_2,

            branch4.id to branch4.copy(childrenIds = listOf(branch4_1.id, branch4_2.id)),
            branch4_1.id to branch4_1,
            branch4_2.id to branch4_2
        )

        val presetMapId = UUID.randomUUID().toString()
        _uiState.value = _uiState.value.copy(currentMindMapId = presetMapId)

        recalculateLayout(nodeMap, resetView = true)
    }

    /**
     * Updates individual node position and its entire subtree when dragged by user.
     * Root node cannot be moved.
     */
    fun moveNode(nodeId: String, dx: Float, dy: Float) {
        val nodes = _uiState.value.nodes.toMutableMap()
        val node = nodes[nodeId] ?: return
        if (node.isRoot) return
        
        moveSubtree(nodeId, dx, dy, nodes)
        _uiState.value = _uiState.value.copy(nodes = nodes)
        saveNodes(nodes)
    }

    private fun moveSubtree(nodeId: String, dx: Float, dy: Float, nodes: MutableMap<String, MindMapNode>) {
        val node = nodes[nodeId] ?: return
        nodes[nodeId] = node.copy(x = node.x + dx, y = node.y + dy)
        node.childrenIds.forEach { childId ->
            moveSubtree(childId, dx, dy, nodes)
        }
    }

    /**
     * Updates scale of an individual node.
     */
    fun updateNodeScale(nodeId: String, newScale: Float) {
        if (preScaleState == null) {
            preScaleState = _uiState.value.nodes
        }
        val nodes = _uiState.value.nodes.toMutableMap()
        val node = nodes[nodeId] ?: return
        nodes[nodeId] = node.copy(
            nodeScale = newScale,
            width = TreeLayoutCalculator.getNodeWidthForNode(node.text, node.depth, newScale),
            height = TreeLayoutCalculator.getNodeHeightForNode(node.text, node.depth, newScale)
        )
        
        _uiState.value = _uiState.value.copy(nodes = nodes)
        saveNodes(nodes)
    }

    fun finalizeNodeScale() {
        preScaleState?.let {
            historyStack.addLast(it)
            if (historyStack.size > MAX_HISTORY) {
                historyStack.removeFirst()
            }
            _uiState.value = _uiState.value.copy(canUndo = true)
            preScaleState = null
        }
    }

    fun updateNodeShape(nodeId: String, shape: com.example.bigmindmap.model.NodeShape) {
        saveStateForUndo()
        val nodes = _uiState.value.nodes.toMutableMap()
        val node = nodes[nodeId] ?: return
        nodes[nodeId] = node.copy(shape = shape)
        
        _uiState.value = _uiState.value.copy(nodes = nodes, selectedNodeId = null)
        saveNodes(nodes)
        setShowShapePickerDialog(false)
    }

    /**
     * Updates canvas zoom scale and pan offset.
     */
    fun onTransformChanged(scale: Float, offsetX: Float, offsetY: Float) {
        _uiState.value = _uiState.value.copy(
            scale = scale,
            offsetX = offsetX,
            offsetY = offsetY
        )
    }

    /**
     * Zooms canvas in by factor.
     */
    fun zoomIn() {
        val currentScale = _uiState.value.scale
        val newScale = (currentScale * 1.25f).coerceAtMost(3.5f)
        _uiState.value = _uiState.value.copy(scale = newScale)
    }

    /**
     * Zooms canvas out by factor.
     */
    fun zoomOut() {
        val currentScale = _uiState.value.scale
        val newScale = (currentScale * 0.8f).coerceAtLeast(0.25f)
        _uiState.value = _uiState.value.copy(scale = newScale)
    }

    /**
     * Resets canvas view back to center (scale = 1.0f, offsetX = 0f, offsetY = 0f).
     */
    fun backToCenter() {
        _uiState.value = _uiState.value.copy(
            scale = 0.5f,
            offsetX = 0f,
            offsetY = 0f
        )
    }

    /**
     * Auto-fits canvas view to bound all nodes in map.
     */
    fun fitScreen() {
        val nodes = _uiState.value.nodes
        if (nodes.isEmpty()) return
        backToCenter()
    }

    /**
     * Selects node by ID.
     */
    fun selectNode(nodeId: String) {
        _uiState.value = _uiState.value.copy(
            selectedNodeId = if (nodeId.isEmpty()) null else nodeId
        )
    }

    /**
     * Toggle branch expansion.
     */
    fun toggleExpandNode(nodeId: String) {
        saveStateForUndo()
        val nodes = _uiState.value.nodes.toMutableMap()
        val node = nodes[nodeId] ?: return
        nodes[nodeId] = node.copy(isExpanded = !node.isExpanded)
        
        _uiState.value = _uiState.value.copy(nodes = nodes)
        saveNodes(nodes)
    }

    /**
     * Adds a child node under [parentId].
     */
    fun addChildNode(parentId: String) {
        saveStateForUndo()
        val nodes = _uiState.value.nodes.toMutableMap()
        val parentNode = nodes[parentId] ?: return

        val nextColor = if (parentNode.isRoot) {
            MindMapColors.getColorForBranchIndex(parentNode.childrenIds.size)
        } else {
            parentNode.colorHex
        }
        
        val isRightSide = parentNode.x >= 0
        val direction = if (parentNode.isRoot) {
            if (parentNode.childrenIds.size % 2 == 0) 1f else -1f
        } else {
            if (isRightSide) 1f else -1f
        }
        
        val newNodeDepth = parentNode.depth + 1
        val newNodeScale = if (newNodeDepth == 1) 1.5f else 1.0f
        val newText = "Cabang Baru"
        val newNodeWidth = TreeLayoutCalculator.getNodeWidthForNode(newText, newNodeDepth, newNodeScale)
        val newNodeHeight = TreeLayoutCalculator.getNodeHeightForNode(newText, newNodeDepth, newNodeScale)
        
        val yOffset = (parentNode.childrenIds.size * (newNodeHeight + 20f)) - 30f

        val newNode = MindMapNode(
            text = newText,
            parentId = parentId,
            colorHex = nextColor,
            depth = newNodeDepth,
            nodeScale = newNodeScale,
            width = newNodeWidth,
            height = newNodeHeight,
            x = parentNode.x + direction * TreeLayoutCalculator.LEVEL_GAP_X,
            y = parentNode.y + yOffset
        )

        nodes[newNode.id] = newNode
        nodes[parentId] = parentNode.copy(
            childrenIds = parentNode.childrenIds + newNode.id,
            isExpanded = true
        )

        _uiState.value = _uiState.value.copy(nodes = nodes, selectedNodeId = newNode.id)
        saveNodes(nodes)
    }

    /**
     * Adds a sibling node adjacent to [targetNodeId].
     */
    fun addSiblingNode(targetNodeId: String) {
        val targetNode = _uiState.value.nodes[targetNodeId] ?: return
        val parentId = targetNode.parentId
        if (parentId != null) {
            addChildNode(parentId)
        }
    }

    /**
     * Updates text and note of node.
     */
    fun updateNodeText(nodeId: String, newText: String, newNote: String?) {
        saveStateForUndo()
        val nodes = _uiState.value.nodes.toMutableMap()
        val node = nodes[nodeId] ?: return
        nodes[nodeId] = node.copy(
            text = newText, 
            noteText = newNote,
            width = TreeLayoutCalculator.getNodeWidthForNode(newText, node.depth, node.nodeScale),
            height = TreeLayoutCalculator.getNodeHeightForNode(newText, node.depth, node.nodeScale)
        )
        
        _uiState.value = _uiState.value.copy(nodes = nodes, selectedNodeId = null)
        saveNodes(nodes)
        setShowTextEditDialog(false)
    }

    /**
     * Set node media attachment simulation (audio/video/image)
     */
    fun updateNodeAttachment(nodeId: String, attachmentType: String, uri: String) {
        saveStateForUndo()
        val nodes = _uiState.value.nodes.toMutableMap()
        val node = nodes[nodeId] ?: return
        
        val updatedNode = when (attachmentType) {
            "image" -> node.copy(imageUri = uri)
            "video" -> node.copy(videoUri = uri)
            "audio" -> node.copy(audioUri = uri)
            else -> node
        }
        
        nodes[nodeId] = updatedNode
        _uiState.value = _uiState.value.copy(nodes = nodes, selectedNodeId = null)
        saveNodes(nodes)
    }

    /**
     * Updates color of node and all descendant child nodes.
     */
    fun updateNodeColor(nodeId: String, colorHex: Long) {
        saveStateForUndo()
        val nodes = _uiState.value.nodes.toMutableMap()
        updateSubtreeColor(nodeId, colorHex, nodes)
        
        _uiState.value = _uiState.value.copy(nodes = nodes, selectedNodeId = null)
        saveNodes(nodes)
        setShowColorPickerDialog(false)
    }

    private fun updateSubtreeColor(nodeId: String, colorHex: Long, nodes: MutableMap<String, MindMapNode>) {
        val node = nodes[nodeId] ?: return
        nodes[nodeId] = node.copy(colorHex = colorHex)
        node.childrenIds.forEach { childId ->
            updateSubtreeColor(childId, colorHex, nodes)
        }
    }

    /**
     * Deletes node and all its subtrees.
     */
    fun deleteNode(nodeId: String) {
        saveStateForUndo()
        val nodes = _uiState.value.nodes.toMutableMap()
        val nodeToDelete = nodes[nodeId] ?: return

        // Cannot delete root node
        if (nodeToDelete.isRoot) return

        // Remove reference from parent
        val parentId = nodeToDelete.parentId
        if (parentId != null) {
            val parentNode = nodes[parentId]
            if (parentNode != null) {
                nodes[parentId] = parentNode.copy(
                    childrenIds = parentNode.childrenIds - nodeId
                )
            }
        }

        // Delete node and subtrees
        deleteSubtree(nodeId, nodes)

        _uiState.value = _uiState.value.copy(nodes = nodes, selectedNodeId = parentId)
        saveNodes(nodes)
    }

    private fun deleteSubtree(nodeId: String, nodes: MutableMap<String, MindMapNode>) {
        val node = nodes.remove(nodeId) ?: return
        node.childrenIds.forEach { childId ->
            deleteSubtree(childId, nodes)
        }
    }

    /**
     * Creates a new blank mind map with custom root title, ensuring previous map is safely preserved in saved list.
     */
    fun createNewMindMap(rootTitle: String = "Pohon Mind Map") {
        saveStateForUndo()

        // 1. Force save current active mind map so it is safely preserved in saved list
        val currentNodes = _uiState.value.nodes
        if (currentNodes.isNotEmpty()) {
            val currentId = _uiState.value.currentMindMapId ?: UUID.randomUUID().toString()
            val currentTitle = currentNodes.values.find { it.isRoot }?.text ?: "Pohon Mind Map"
            val currentSavedMap = SavedMindMap(
                id = currentId,
                title = currentTitle,
                lastModified = System.currentTimeMillis(),
                nodes = currentNodes
            )
            val updatedList = _uiState.value.savedMapsList.filter { it.id != currentId } + currentSavedMap
            _uiState.value = _uiState.value.copy(savedMapsList = updatedList)
            prefs.edit().putString("saved_mindmaps_list", gson.toJson(updatedList)).apply()
        }

        // 2. Assign a BRAND NEW unique ID for the new mind map
        val newMindMapId = UUID.randomUUID().toString()
        _uiState.value = _uiState.value.copy(currentMindMapId = newMindMapId)

        // 3. Create new root node
        val root = MindMapNode(
            text = rootTitle,
            colorHex = 0xFF3F51B5
        )
        val nodeMap = mutableMapOf(root.id to root)
        recalculateLayout(nodeMap, resetView = true)
    }

    fun setShowTextEditDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showTextEditDialog = show)
    }

    fun setShowColorPickerDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showColorPickerDialog = show)
    }

    fun setShowAttachmentDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showAttachmentDialog = show)
    }

    fun setShowShapePickerDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showShapePickerDialog = show)
    }

    fun setShowSavedMapsDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showSavedMapsDialog = show)
    }

    fun setShowMediaViewerDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showMediaViewerDialog = show)
    }

    fun removeAttachment(nodeId: String, attachmentType: String) {
        saveStateForUndo()
        val nodes = _uiState.value.nodes.toMutableMap()
        val node = nodes[nodeId] ?: return

        val updatedNode = when (attachmentType) {
            "image" -> node.copy(imageUri = null)
            "video" -> node.copy(videoUri = null)
            "audio" -> node.copy(audioUri = null)
            "note" -> node.copy(noteText = null)
            else -> node
        }

        nodes[nodeId] = updatedNode
        _uiState.value = _uiState.value.copy(nodes = nodes)
        saveNodes(nodes)

        if (updatedNode.imageUri == null && updatedNode.videoUri == null && updatedNode.audioUri == null && updatedNode.noteText.isNullOrBlank()) {
            setShowMediaViewerDialog(false)
        }
    }

    private fun recalculateLayout(nodes: Map<String, MindMapNode>, resetView: Boolean = false) {
        val layoutResult = TreeLayoutCalculator.calculateLayout(nodes)
        _uiState.value = _uiState.value.copy(
            nodes = layoutResult.nodePositions,
            scale = if (resetView) 0.5f else _uiState.value.scale,
            offsetX = if (resetView) 0f else _uiState.value.offsetX,
            offsetY = if (resetView) 0f else _uiState.value.offsetY
        )
        saveNodes(layoutResult.nodePositions)
    }
}
