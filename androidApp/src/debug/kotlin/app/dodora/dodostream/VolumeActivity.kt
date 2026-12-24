package app.dodora.dodostream

import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Shows how long the queries of the screens take on this device with a full library. Exists only in debug builds. */
class VolumeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val view = TextView(this)
        setContentView(view)
        lifecycleScope.launch {
            val report = withContext(Dispatchers.Default) { VolumeMeasurement(applicationContext).report() }
            Log.i("Volume", report)
            view.text = report
        }
    }
}
