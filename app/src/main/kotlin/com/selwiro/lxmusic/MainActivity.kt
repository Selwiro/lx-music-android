package com.selwiro.lxmusic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.selwiro.lxmusic.ui.LxMusicApp
import com.selwiro.lxmusic.ui.theme.LxMusicTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LxMusicTheme {
                LxMusicApp()
            }
        }
    }
}
