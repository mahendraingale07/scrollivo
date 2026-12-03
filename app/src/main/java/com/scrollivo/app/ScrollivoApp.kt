package com.scrollivo.app

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.room.Room
import com.scrollivo.app.data.AppDatabase
import com.scrollivo.app.data.AppSettings
import com.scrollivo.app.data.MIGRATION_1_2
import com.scrollivo.app.engine.*

/** Manual DI: small enough that a framework would be overhead. */
class AppContainer(app: Application) {
    /** Keeps the in-memory active-item session across AccessibilityService reconnects. */
    val shortVideoSessionDetector = ShortVideoSessionDetector()

    val prefs: SharedPreferences = app.getSharedPreferences("scrollivo", Context.MODE_PRIVATE)
    val settings = AppSettings(prefs)
    val db: AppDatabase = Room.databaseBuilder(app, AppDatabase::class.java, "scrollivo.db")
        .addMigrations(MIGRATION_1_2)
        .build()
    val coordinator = TrackingCoordinator(
        AndroidUsageEventSource(app), SessionReconstructor(), ShortVideoClassifier(), db.sessionDao(), prefs
    )
}

class ScrollivoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
