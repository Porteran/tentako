package io.github.professorengineergit.tentako

import android.app.Application
import io.github.professorengineergit.tentako.data.AppGraph

class TentakoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)
    }
}
