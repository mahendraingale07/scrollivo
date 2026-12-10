package com.scrollivo.app.engine

import com.scrollivo.app.domain.Platform

data class PlatformCount(val platform: Platform, val count: Int)

/** Shared, Android-free filtering and ordering for the Home list and floating popup state. */
object PlatformPresentation {
    fun eligible(
        installedPlatforms: Collection<Platform>,
        enabledPlatforms: Collection<Platform>
    ): List<Platform> {
        val installed = installedPlatforms.toSet()
        val enabled = enabledPlatforms.toSet()
        return Platform.entries.filter { it in installed && it in enabled }
    }

    /** Home includes eligible platforms with zero counts and sorts by count, then display name. */
    fun home(
        installedPlatforms: Collection<Platform>,
        enabledPlatforms: Collection<Platform>,
        counts: Map<Platform, Int>
    ): List<PlatformCount> =
        eligible(installedPlatforms, enabledPlatforms)
            .map { PlatformCount(it, counts[it]?.coerceAtLeast(0) ?: 0) }
            .sortedWith(compareByDescending<PlatformCount> { it.count }.thenBy { it.platform.displayName })

    /** Popup only includes platforms with at least one estimated item today. */
    fun popup(
        installedPlatforms: Collection<Platform>,
        enabledPlatforms: Collection<Platform>,
        counts: Map<Platform, Int>
    ): List<PlatformCount> = home(installedPlatforms, enabledPlatforms, counts).filter { it.count > 0 }

    fun total(
        installedPlatforms: Collection<Platform>,
        enabledPlatforms: Collection<Platform>,
        counts: Map<Platform, Int>
    ): Int = home(installedPlatforms, enabledPlatforms, counts).sumOf { it.count }
}
