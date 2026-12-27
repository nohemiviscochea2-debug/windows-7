package com.example.core.tv

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.view.Display

enum class DeviceFormFactor(val label: String) {
    PHONE("Móvil"),
    TABLET("Tablet / Escritorio"),
    ANDROID_TV("Android TV / Google TV"),
}

object DeviceFormFactorDetector {
    fun detect(context: Context): DeviceFormFactor {
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTvMode = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            (context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
        if (isTvMode) return DeviceFormFactor.ANDROID_TV

        val smallestWidthDp = context.resources.configuration.smallestScreenWidthDp
        return if (smallestWidthDp >= 600) DeviceFormFactor.TABLET else DeviceFormFactor.PHONE
    }

    fun getCurrentRotation(context: Context): Int {
        val dm = context.getSystemService(DisplayManager::class.java)
        return dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: android.view.Surface.ROTATION_0
    }
}
