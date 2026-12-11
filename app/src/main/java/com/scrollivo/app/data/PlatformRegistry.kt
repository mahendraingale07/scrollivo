package com.scrollivo.app.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.scrollivo.app.domain.Platform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlatformAvailability(
    val installedPackages: Map<Platform, Set<String>> = emptyMap(),
    val loaded: Boolean = false
) {
    val installedPlatforms: Set<Platform> get() = installedPackages.keys

    fun isInstalled(platform: Platform): Boolean =
        installedPackages[platform].orEmpty().isNotEmpty()
}

/** Targeted package visibility backed by the package declarations in AndroidManifest.xml. */
class PlatformRegistry(context: Context) {
    private val packageManager = context.applicationContext.packageManager
    private val mutableState = MutableStateFlow(PlatformAvailability())
    val state: StateFlow<PlatformAvailability> = mutableState.asStateFlow()

    init {
        refresh()
    }

    /** Refreshes on process startup and when the app returns to the foreground; no polling. */
    @Synchronized
    fun refresh() {
        val installedNames = Platform.allPackages.filterTo(mutableSetOf(), ::isInstalledPackage)
        mutableState.value = PlatformAvailability(
            installedPackages = Platform.installedPackages(installedNames),
            loaded = true
        )
    }

    private fun isInstalledPackage(packageName: String): Boolean {
        val info = try {
            if (Build.VERSION.SDK_INT >= 33) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0)
            }
        } catch (_: PackageManager.NameNotFoundException) {
            return false
        } catch (_: SecurityException) {
            return false
        }
        return info.applicationInfo?.enabled != false
    }
}
