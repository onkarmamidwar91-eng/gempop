package com.gempop.game

import android.app.Application
import com.gempop.game.audio.SoundEngine
import com.gempop.game.data.GameRepository
import com.gempop.game.data.GemPopDatabase
import com.gempop.game.data.PreferencesManager
import com.gempop.game.monetization.AdManager
import com.gempop.game.monetization.BillingManager
import com.gempop.game.notifications.DailyReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GemPopApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: GemPopDatabase
        private set
    lateinit var preferencesManager: PreferencesManager
        private set
    lateinit var repository: GameRepository
        private set
    lateinit var soundEngine: SoundEngine
        private set
    lateinit var adManager: AdManager
        private set
    lateinit var billingManager: BillingManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = GemPopDatabase.getInstance(this)
        preferencesManager = PreferencesManager(this)
        repository = GameRepository(database, preferencesManager)
        soundEngine = SoundEngine()
        adManager = AdManager(this)
        billingManager = BillingManager(this, repository)

        DailyReminderScheduler.ensureChannel(this)
        adManager.initialize()
        billingManager.startConnection()

        appScope.launch {
            repository.ensureSeededData()
        }
    }
}
