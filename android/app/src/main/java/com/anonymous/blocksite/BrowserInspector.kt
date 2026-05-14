package com.anonymous.blocksite

import android.view.accessibility.AccessibilityNodeInfo

class BrowserInspector {
  data class UrlObservation(
    val url: String?,
    val isEditingAddressBar: Boolean,
  )

  fun inspect(packageName: String, root: AccessibilityNodeInfo): UrlObservation {
    return when (packageName) {
      CHROME_PACKAGE -> inspectChromium(root)
      else -> UrlObservation(url = null, isEditingAddressBar = false)
    }
  }

  private fun inspectChromium(root: AccessibilityNodeInfo): UrlObservation {
    val urlBarNode = root.findAccessibilityNodeInfosByViewId(CHROME_URL_BAR_ID).firstOrNull()
    if (urlBarNode != null) {
      return UrlObservation(
        url = readNodeText(urlBarNode),
        isEditingAddressBar = urlBarNode.isFocused || urlBarNode.isAccessibilityFocused,
      )
    }

    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)

    while (queue.isNotEmpty()) {
      val node = queue.removeFirst()
      val text = readNodeText(node)
      if (looksLikeUrl(text)) {
        return UrlObservation(
          url = text,
          isEditingAddressBar = node.isEditable && (node.isFocused || node.isAccessibilityFocused),
        )
      }

      for (index in 0 until node.childCount) {
        node.getChild(index)?.let(queue::add)
      }
    }

    return UrlObservation(url = null, isEditingAddressBar = false)
  }

  private fun readNodeText(node: AccessibilityNodeInfo): String? {
    val text = node.text?.toString()?.trim()
    if (!text.isNullOrBlank()) {
      return text
    }

    val description = node.contentDescription?.toString()?.trim()
    if (!description.isNullOrBlank()) {
      return description
    }

    return null
  }

  private fun looksLikeUrl(value: String?): Boolean {
    if (value.isNullOrBlank()) {
      return false
    }

    val candidate = value.lowercase()
    return candidate.contains(".") && !candidate.contains(" ")
  }

  companion object {
    const val CHROME_PACKAGE = "com.android.chrome"
    private const val CHROME_URL_BAR_ID = "com.android.chrome:id/url_bar"
  }
}
