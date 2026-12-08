package io.loopyluci.keyforge

import android.os.Bundle
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import io.loopyluci.keyforge.data.KeyboardPrefs
import io.loopyluci.keyforge.ui.KeyForgeTheme
import io.loopyluci.keyforge.ui.settings.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        io.loopyluci.keyforge.update.UpdateManager.init(this, "keyforge-keyboard")
        val prefs = KeyboardPrefs(applicationContext)
        setContent {
            KeyForgeTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SettingsScreen(prefs)
                }
            }
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 42)
        }
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 43)
        }
    }
}