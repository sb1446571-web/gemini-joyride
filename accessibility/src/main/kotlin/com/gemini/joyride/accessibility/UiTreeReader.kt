package com.gemini.joyride.accessibility

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import com.gemini.joyride.core.UiNode
import com.gemini.joyride.core.UiSnapshot

/** Reads only what the user can already see. Password fields are skipped. */
object UiTreeReader {
    private const val MAX_NODES = 120

    fun read(service: AccessibilityService): UiSnapshot {
        val root = service.rootInActiveWindow
        val nodes = mutableListOf<UiNode>()
        if (root != null) {
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(root)
            val seen = mutableSetOf<Int>()
            while (queue.isNotEmpty() && nodes.size < MAX_NODES) {
                val node = queue.removeFirst()
                if (node.isPassword || !node.isVisibleToUser) continue
                if (!seen.add(System.identityHashCode(node))) continue
                val bounds = android.graphics.Rect()
                node.getBoundsInScreen(bounds)
                nodes.add(
                    UiNode(
                        text = node.text?.toString()?.take(200) ?: node.contentDescription?.toString()?.take(200),
                        className = node.className?.toString(),
                        resourceId = node.viewIdResourceName,
                        bounds = bounds,
                        clickable = node.isClickable,
                        editable = node.isEditable,
                        scrollable = node.isScrollable,
                    ),
                )
                for (i in 0 until node.childCount) node.getChild(i)?.let { queue.add(it) }
            }
        }
        return UiSnapshot(root?.packageName?.toString(), nodes, System.currentTimeMillis())
    }
}
