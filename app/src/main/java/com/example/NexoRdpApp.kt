package com.example

import android.app.Application
import com.example.core.rdp.PersistentBitmapCache
import com.example.data.db.ConnectionRepository
import com.example.data.db.NexoDatabase
import com.example.data.prefs.SettingsStore

class NexoRdpApp : Application() {
    lateinit var database: NexoDatabase
        private set
    lateinit var repository: ConnectionRepository
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var bitmapCache: PersistentBitmapCache
        private set

    override fun onCreate() {
        super.onCreate()
        database = NexoDatabase.getInstance(this)
        repository = ConnectionRepository(
            profileDao = database.connectionProfileDao(),
            macroDao = database.macroDao(),
            historyDao = database.sessionHistoryDao(),
        )
        settingsStore = SettingsStore(this)
        bitmapCache = PersistentBitmapCache(this)
    }
}
