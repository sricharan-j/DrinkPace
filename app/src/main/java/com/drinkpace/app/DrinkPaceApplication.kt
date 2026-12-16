package com.drinkpace.app

import android.app.Application

class DrinkPaceApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

fun appContainer(context: android.content.Context): AppContainer =
    (context.applicationContext as DrinkPaceApplication).container
