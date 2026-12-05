package com.example.booxpageturner

import android.app.Application

class BooxPageTurnerApp : Application() {
    val hidController: BluetoothHidController by lazy {
        BluetoothHidController(this)
    }
}
