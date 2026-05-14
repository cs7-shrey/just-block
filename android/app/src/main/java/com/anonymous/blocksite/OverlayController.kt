package com.anonymous.blocksite

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView

class OverlayController(
  private val context: Context,
  private val onGoBack: () -> Unit,
) {
  private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
  private var overlayView: View? = null

  fun show(host: String) {
    if (!Settings.canDrawOverlays(context)) {
      return
    }

    val view = overlayView ?: createView().also {
      overlayView = it
      windowManager.addView(it, createLayoutParams())
    }

    view.findViewById<TextView>(R.id.overlayHost).text = host
    view.visibility = View.VISIBLE
  }

  fun hide() {
    overlayView?.visibility = View.GONE
  }

  fun destroy() {
    overlayView?.let { view ->
      runCatching { windowManager.removeView(view) }
    }
    overlayView = null
  }

  private fun createView(): View {
    val view = LayoutInflater.from(context).inflate(R.layout.block_overlay, null)
    view.findViewById<Button>(R.id.overlayBackButton).setOnClickListener {
      onGoBack()
    }
    return view
  }

  private fun createLayoutParams(): WindowManager.LayoutParams {
    return WindowManager.LayoutParams(
      WindowManager.LayoutParams.MATCH_PARENT,
      WindowManager.LayoutParams.MATCH_PARENT,
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
      },
      WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
      PixelFormat.TRANSLUCENT,
    ).apply {
      gravity = Gravity.CENTER
    }
  }
}
