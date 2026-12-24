package com.scrollivo.app.ui

import androidx.annotation.DrawableRes
import com.scrollivo.app.R
import com.scrollivo.app.domain.Platform

/** Shared drawable mapping for platform marks on Home and Profile. */
@DrawableRes
fun platformIconResource(platform: Platform): Int = when (platform) {
    Platform.INSTAGRAM -> R.drawable.ic_instagram
    Platform.YOUTUBE -> R.drawable.ic_youtube
    Platform.TIKTOK -> R.drawable.ic_tiktok
    Platform.SNAPCHAT -> R.drawable.ic_snapchat
    Platform.FACEBOOK -> R.drawable.ic_facebook
}
