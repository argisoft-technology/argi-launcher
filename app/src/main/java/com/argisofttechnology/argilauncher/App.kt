package com.argisofttechnology.argilauncher

import android.app.Application

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        // Un telefono restaurado de una copia, o una instalacion que ya estaba configurada, no pasa
        // por la configuracion inicial: el margen de los primeros minutos se abre aqui. Si ya hay
        // licencia, o margen, o prueba, no hace nada.
        if (Prefs.setupDone) {
            com.argisofttechnology.argisecurity.LicenseManager.startGrace(this)
        }
    }
}
