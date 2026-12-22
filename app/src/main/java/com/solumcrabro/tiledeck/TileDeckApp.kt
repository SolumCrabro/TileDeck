package com.solumcrabro.tiledeck

import android.app.Application
import com.solumcrabro.tiledeck.data.TileDeckRepository

class TileDeckApp : Application() {

    lateinit var repository: TileDeckRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        repository = TileDeckRepository(this)
    }

    companion object {
        lateinit var instance: TileDeckApp
            private set
    }
}
