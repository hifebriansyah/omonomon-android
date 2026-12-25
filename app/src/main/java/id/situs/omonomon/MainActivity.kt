package id.situs.omonomon

import android.graphics.Color
import android.net.http.HttpResponseCache
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import id.situs.omonomon.ui.App
import java.io.File

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // keeps the pictures of the whispers
        if (HttpResponseCache.getInstalled() == null) runCatching { HttpResponseCache.install(File(cacheDir, "http"), 60L * 1024 * 1024) }
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        setContent { App(model) }
    }
}
