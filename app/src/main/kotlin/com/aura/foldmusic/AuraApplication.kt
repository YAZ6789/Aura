package com.aura.foldmusic

import android.app.Application
import com.aura.foldmusic.services.AuraController

class AuraApplication : Application() {
    lateinit var controller: AuraController
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        controller = AuraController(this)
    }

    companion object {
        @Volatile
        lateinit var instance: AuraApplication
            private set
    }
}
