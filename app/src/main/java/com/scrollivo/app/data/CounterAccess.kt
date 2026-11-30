package com.scrollivo.app.data

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import com.scrollivo.app.service.ShortVideoAccessibilityService

object CounterAccess {
    /** True only if the user has actually enabled our accessibility service in system settings. */
    fun isEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        val cn = ComponentName(context, ShortVideoAccessibilityService::class.java)
        return enabled.split(':').any {
            it.equals(cn.flattenToString(), ignoreCase = true) || it.equals(cn.flattenToShortString(), ignoreCase = true)
        }
    }
}
