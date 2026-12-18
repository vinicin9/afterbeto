package com.vinicin9.afterbeto

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.material3.MaterialTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                NovaHome()
            }
        }
    }
}

@Composable
fun NovaHome() {

    var showExt by remember { mutableStateOf(false) }

    val projects = remember {
        mutableStateListOf<String>()
    }

    if (showExt) {
        ExtensionsScreen(projects) {
            showExt = false
        }
        return
    }

    // Sua tela principal será integrada aqui.
}
