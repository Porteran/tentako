package io.github.professorengineergit.tentako

import android.app.Application
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.widget.WidgetSync
import io.github.professorengineergit.tentako.widget.Widgets
import kotlinx.coroutines.launch

class TentakoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)
        io.github.professorengineergit.tentako.ui.Onboarding.init(this, AppGraph.session.state.value != io.github.professorengineergit.tentako.data.Session.Kind.SIGNED_OUT)
        // Opening the app is a good moment to bring widgets up to date; they limit their own requests.
        AppGraph.scope.launch { if (WidgetSync.anyWidgets(this@TentakoApplication)) Widgets.refreshAll(this@TentakoApplication) }
    }
}
