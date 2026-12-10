package org.iseroff.flowssh

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.iseroff.flowssh.ui.navigation.FlowSshNavGraph
import org.iseroff.flowssh.ui.theme.FlowSshTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as FlowSshApplication).appContainer
        setContent {
            FlowSshTheme {
                FlowSshNavGraph(appContainer = appContainer)
            }
        }
    }
}
