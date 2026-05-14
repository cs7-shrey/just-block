package com.anonymous.blocksite

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class BlockSiteAccessibilityService : AccessibilityService() {
  private lateinit var ruleStore: RuleStore
  private lateinit var browserInspector: BrowserInspector
  private lateinit var overlayController: OverlayController

  private var lastHandledHost: String? = null
  private var lastHandledAt: Long = 0L
  private var pendingTypedHost: String? = null
  private var suppressedHost: String? = null
  private var suppressedUntil: Long = 0L

  override fun onServiceConnected() {
    super.onServiceConnected()
    ruleStore = RuleStore(applicationContext)
    browserInspector = BrowserInspector()
    overlayController = OverlayController(applicationContext) {
      handleGoBack()
    }
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    val packageName = event?.packageName?.toString() ?: return
    if (packageName != BrowserInspector.CHROME_PACKAGE) {
      overlayController.hide()
      ruleStore.saveDebugState(
        RuleStore.DebugState(
          packageName = packageName,
          url = null,
          host = null,
          decision = "ignored-package",
        ),
      )
      return
    }

    val root = rootInActiveWindow ?: return
    val observation = browserInspector.inspect(packageName, root)
    val rawUrl = observation.url
    val host = RuleStore.normalizeHost(rawUrl)

    if (host == null) {
      pendingTypedHost = null
      ruleStore.saveDebugState(
        RuleStore.DebugState(
          packageName = packageName,
          url = rawUrl,
          host = null,
          decision = "no-host",
        ),
      )
      return
    }

    if (observation.isEditingAddressBar) {
      pendingTypedHost = host
      overlayController.hide()
      ruleStore.saveDebugState(
        RuleStore.DebugState(
          packageName = packageName,
          url = rawUrl,
          host = host,
          decision = "editing-url",
        ),
      )
      return
    }

    val blocked = ruleStore.isBlocked(host)
    val now = System.currentTimeMillis()

    if (blocked && host == suppressedHost && now < suppressedUntil) {
      overlayController.hide()
      ruleStore.saveDebugState(
        RuleStore.DebugState(
          packageName = packageName,
          url = rawUrl,
          host = host,
          decision = "suppressed-after-back",
        ),
      )
      return
    }

    ruleStore.saveDebugState(
      RuleStore.DebugState(
        packageName = packageName,
        url = rawUrl,
        host = host,
        decision = if (blocked) "blocked" else "allowed",
      ),
    )

    if (!blocked) {
      overlayController.hide()
      lastHandledHost = null
      pendingTypedHost = null
      return
    }

    val hasVisitIntent = pendingTypedHost == null || pendingTypedHost == host
    if (!hasVisitIntent) {
      pendingTypedHost = null
      overlayController.hide()
      ruleStore.saveDebugState(
        RuleStore.DebugState(
          packageName = packageName,
          url = rawUrl,
          host = host,
          decision = "host-shifted-before-visit",
        ),
      )
      return
    }

    if (host == lastHandledHost && now - lastHandledAt < 1000L) {
      return
    }

    pendingTypedHost = null
    lastHandledHost = host
    lastHandledAt = now
    overlayController.show(host)
  }

  private fun handleGoBack() {
    val host = lastHandledHost
    overlayController.hide()
    pendingTypedHost = null

    if (host != null) {
      suppressedHost = host
      suppressedUntil = System.currentTimeMillis() + BACK_SUPPRESSION_MS
    }

    val wentBack = performGlobalAction(GLOBAL_ACTION_BACK)
    if (!wentBack) {
      performGlobalAction(GLOBAL_ACTION_HOME)
    }
  }

  override fun onInterrupt() = Unit

  override fun onDestroy() {
    overlayController.destroy()
    super.onDestroy()
  }

  companion object {
    private const val BACK_SUPPRESSION_MS = 1500L
  }
}
