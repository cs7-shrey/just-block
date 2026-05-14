package com.anonymous.blocksite

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod
import com.facebook.react.bridge.ReadableArray

class BlockSiteModule(reactContext: ReactApplicationContext) :
  ReactContextBaseJavaModule(reactContext) {
  private val ruleStore = RuleStore(reactContext)

  override fun getName(): String = "BlockSiteModule"

  @ReactMethod
  fun syncBlockRules(hosts: ReadableArray, promise: Promise) {
    try {
      val values = mutableListOf<String>()
      for (index in 0 until hosts.size()) {
        hosts.getString(index)?.let(values::add)
      }
      ruleStore.saveRules(values)
      promise.resolve(null)
    } catch (error: Exception) {
      promise.reject("SYNC_RULES_FAILED", error)
    }
  }

  @ReactMethod
  fun getPermissionStatus(promise: Promise) {
    try {
      val response = Arguments.createMap().apply {
        putBoolean("canDrawOverlays", Settings.canDrawOverlays(reactApplicationContext))
        putBoolean("accessibilityEnabled", isAccessibilityServiceEnabled())
      }
      promise.resolve(response)
    } catch (error: Exception) {
      promise.reject("PERMISSION_STATUS_FAILED", error)
    }
  }

  @ReactMethod
  fun getDebugState(promise: Promise) {
    try {
      val state = ruleStore.getDebugState()
      val response = Arguments.createMap().apply {
        putString("packageName", state.packageName)
        putString("url", state.url)
        putString("host", state.host)
        putString("decision", state.decision)
      }
      promise.resolve(response)
    } catch (error: Exception) {
      promise.reject("DEBUG_STATE_FAILED", error)
    }
  }

  @ReactMethod
  fun openAccessibilitySettings(promise: Promise) {
    try {
      val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      reactApplicationContext.startActivity(intent)
      promise.resolve(null)
    } catch (error: Exception) {
      promise.reject("OPEN_ACCESSIBILITY_FAILED", error)
    }
  }

  @ReactMethod
  fun openOverlaySettings(promise: Promise) {
    try {
      val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${reactApplicationContext.packageName}"),
      ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      reactApplicationContext.startActivity(intent)
      promise.resolve(null)
    } catch (error: Exception) {
      promise.reject("OPEN_OVERLAY_FAILED", error)
    }
  }

  private fun isAccessibilityServiceEnabled(): Boolean {
    val expected = ComponentName(
      reactApplicationContext,
      BlockSiteAccessibilityService::class.java,
    ).flattenToString()

    val enabledServices = Settings.Secure.getString(
      reactApplicationContext.contentResolver,
      Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false

    return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
  }
}
