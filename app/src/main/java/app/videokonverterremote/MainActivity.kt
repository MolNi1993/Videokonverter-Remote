package app.videokonverterremote

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import app.videokonverterremote.data.PairLink
import app.videokonverterremote.service.Notifications
import app.videokonverterremote.ui.Controller
import app.videokonverterremote.ui.RemoteApp
import app.videokonverterremote.ui.RemoteTheme
import kotlinx.coroutines.Job

class MainActivity : ComponentActivity() {
    lateinit var controller: Controller
        private set
    private val wantedTab = mutableStateOf<String?>(null)
    private var job: Job? = null

    override fun attachBaseContext(base: android.content.Context) = super.attachBaseContext(Language.wrap(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        controller = Controller(app)
        job = controller.observe(this)
        if (savedInstanceState == null) handle(intent)
        setContent { RemoteTheme { RemoteApp(controller, wantedTab) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        wantedTab.value = i?.getStringExtra(EXTRA_TAB) ?: wantedTab.value
        // Kopplungslink, z. B. mit der Kamera-App gescannt
        if (i?.action == Intent.ACTION_VIEW && i.data?.scheme == PairLink.SCHEME && app.prefs.pc.value == null) controller.pair(i.dataString)
    }

    override fun onStart() {
        super.onStart()
        app.onVisible()
        Notifications.clearFinished(this)
    }

    override fun onStop() {
        app.onHidden()
        super.onStop()
    }

    override fun onDestroy() {
        job?.cancel()
        super.onDestroy()
    }

    companion object { const val EXTRA_TAB = "tab" }
}
