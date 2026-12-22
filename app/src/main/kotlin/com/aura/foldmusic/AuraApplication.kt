package com.aura.foldmusic

import android.app.Application
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.widget.WidgetSync

class AuraApplication : Application() {
    lateinit var controller: AuraController
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        TroubleLog.start(this)
        controller = AuraController(this)
        WidgetSync.start(this)
    }

    companion object {
        @Volatile
        lateinit var instance: AuraApplication
            private set
    }
}
