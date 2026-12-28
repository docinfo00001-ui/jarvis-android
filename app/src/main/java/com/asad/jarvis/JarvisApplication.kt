package com.asad.jarvis

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.asad.jarvis.actions.AndroidActionEngine
import com.asad.jarvis.agents.JarvisOrchestrator
import com.asad.jarvis.data.db.JarvisDatabase
import com.asad.jarvis.data.repository.JarvisRepository
import com.asad.jarvis.data.security.SecurityManager

class JarvisApplication : Application() {

    lateinit var database: JarvisDatabase
        private set
    lateinit var securityManager: SecurityManager
        private set
    lateinit var repository: JarvisRepository
        private set
    lateinit var actionEngine: AndroidActionEngine
        private set
    lateinit var orchestrator: JarvisOrchestrator
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannels()

        database = JarvisDatabase.getInstance(this)
        securityManager = SecurityManager(this)
        repository = JarvisRepository(database)
        actionEngine = AndroidActionEngine(this, securityManager, repository)
        orchestrator = JarvisOrchestrator(this, repository, securityManager, actionEngine)

        installCrashRecorder()
    }

    private fun installCrashRecorder() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                securityManager.recordLastCrash(throwable.stackTraceToString().take(2000))
            } catch (_: Throwable) {
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val serviceChannel = NotificationChannel(
                CHANNEL_SERVICE,
                getString(R.string.channel_service_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.channel_service_desc)
                setShowBadge(false)
            }

            val alertsChannel = NotificationChannel(
                CHANNEL_ALERTS,
                getString(R.string.channel_alerts_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.channel_alerts_desc)
            }

            nm.createNotificationChannel(serviceChannel)
            nm.createNotificationChannel(alertsChannel)
        }
    }

    companion object {
        const val CHANNEL_SERVICE = "jarvis_service_channel"
        const val CHANNEL_ALERTS = "jarvis_alerts_channel"

        @Volatile
        lateinit var instance: JarvisApplication
            private set
    }
}
