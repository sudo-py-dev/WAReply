// Opens the report in a separate process if the main app crashed at startup.
package com.wareply.app.crash

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.wareply.app.AppPrefs
import com.wareply.app.MainActivity
import com.wareply.app.ui.theme.AppTheme
import com.wareply.app.withAppLanguage

class CrashReportActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(newBase.withAppLanguage())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val mode = AppPrefs(this).themeMode
        setContent {
            AppTheme(mode) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    CrashReportScreen(onBack = ::finish, onContinue = ::continueToApp)
                }
            }
        }
    }

    private fun continueToApp() {
        startActivity(Intent(this, MainActivity::class.java).putExtra(MainActivity.SKIP_CRASH_REPORT, true))
        finish()
    }

    companion object {
        internal fun intent(context: Context): Intent = Intent(context, CrashReportActivity::class.java)
    }
}
