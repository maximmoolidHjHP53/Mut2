package com.mut2.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.mut2.app.navigation.Mut2App
import com.mut2.app.update.Mut2InAppUpdateChecker
import com.mut2.core.ui.theme.Mut2Theme
import com.mut2.feature.auth.ui.AuthRoot
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate so the window draws behind the status bar and gesture/nav bar.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            Mut2Theme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    // Signed-out users see sign-in, new users see profile setup,
                    // and only signed-in users with a completed profile reach the app.
                    AuthRoot {
                        Mut2App()
                        Mut2InAppUpdateChecker()
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Mut2 - English")
@Composable
private fun MainActivityPreviewEn() {
    Mut2Theme { Mut2App() }
}

@Preview(showBackground = true, locale = "ar", name = "Mut2 - Arabic RTL")
@Composable
private fun MainActivityPreviewAr() {
    Mut2Theme { Mut2App() }
}
