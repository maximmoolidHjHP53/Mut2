package com.mut2.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.mut2.app.navigation.Mut2App
import com.mut2.core.ui.theme.Mut2Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Mut2Theme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Mut2App()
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
