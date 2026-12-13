package org.forescoop.ventus.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import org.forescoop.ventus.data.remote.RemoteConfigSync
import org.forescoop.ventus.ui.common.ProvideClockFormat

class WearActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RemoteConfigSync.start(this)
        setContent { ProvideClockFormat { WearApp() } }
    }
}
