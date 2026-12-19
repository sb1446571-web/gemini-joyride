package com.gemini.joyride.core

import android.graphics.Rect

/** A compressed, deduplicated screenshot ready to send to Gemini. */
data class ScreenFrame(
    val width: Int,
    val height: Int,
    val jpeg: ByteArray,
    val digest: String,
    val timestampMs: Long,
)

/** One permitted, visible accessibility node. */
data class UiNode(
    val text: String?,
    val className: String?,
    val resourceId: String?,
    val bounds: Rect,
    val clickable: Boolean,
    val editable: Boolean,
    val scrollable: Boolean,
)

data class UiSnapshot(
    val packageName: String?,
    val nodes: List<UiNode>,
    val capturedAtMs: Long,
) {
    /** Bounded text form so screenshots + UI context stay cheap on the free tier. */
    fun compact(limit: Int = 4000): String = buildString {
        append("package=").append(packageName ?: "?").append('\n')
        nodes.take(120).forEach { node ->
            val label = node.text?.take(120)?.replace('\n', ' ') ?: ""
            val id = node.resourceId?.substringAfterLast('/') ?: ""
            append(label).append(" | ").append(id).append(" | ")
            append(node.bounds.toShortString()).append(" | ")
            append(if (node.clickable) "clickable " else "")
            append(if (node.editable) "editable " else "")
            append(if (node.scrollable) "scrollable" else "").append('\n')
            if (length >= limit) return@buildString
        }
    }
}
