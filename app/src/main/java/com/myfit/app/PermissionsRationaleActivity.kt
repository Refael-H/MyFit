package com.myfit.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.myfit.app.ui.components.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.myfit.app.ui.theme.MyFitTheme

/** Health Connect shows this screen when you ask how MyFit uses your data. */
class PermissionsRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyFitTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.safeDrawingPadding().padding(24.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("How MyFit uses your health data", style = MaterialTheme.typography.headlineSmall)
                        Text("MyFit is a personal app. Everything it reads stays on this phone. Nothing is uploaded anywhere.")
                        Text("It reads: weight and body fat (for your body charts), steps, sleep, resting heart rate and active calories (for your daily overview).")
                        Text("It writes: weigh-ins you type in, and your finished gym workouts, so other apps such as Zepp can see them.")
                        Text("You can remove access at any time in Health Connect settings.")
                        Button(onClick = { finish() }) { Text("Close") }
                    }
                }
            }
        }
    }
}
