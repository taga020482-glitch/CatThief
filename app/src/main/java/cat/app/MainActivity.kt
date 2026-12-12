package cat.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                @Suppress("DEPRECATION")
                val maxMode = windowManager.defaultDisplay?.supportedModes?.maxByOrNull { it.refreshRate }
                if (maxMode != null) {
                    window.attributes = window.attributes.apply { preferredDisplayModeId = maxMode.modeId }
                }
            } catch (e: Exception) {}
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(44, 44, 44, 44)
            setBackgroundColor(0xFF100C14.toInt())
        }

        val title = TextView(this).apply {
            text = "CAT THIEF // iQOO 15R (144Hz)"
            textSize = 20f
            setTextColor(0xFFFFB703.toInt())
            setPadding(0, 0, 0, 28)
        }

        val btnStart = Button(this).apply {
            text = "Выпустить кота-воришку"
            textSize = 15f
            setOnClickListener { checkAndStart() }
        }

        val btnStop = Button(this).apply {
            text = "Убрать кота с экрана"
            textSize = 14f
            setOnClickListener { stopService(Intent(this@MainActivity, CatService::class.java)) }
        }

        val lblTimer = TextView(this).apply {
            text = "Интервал кражи:"
            setTextColor(0xFFCCCCCC.toInt())
            setPadding(0, 24, 0, 8)
        }

        val rowTimer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        listOf("10 сек" to 10, "30 сек" to 30, "1 мин" to 60).forEach { (label, sec) ->
            rowTimer.addView(Button(this).apply {
                text = label
                textSize = 13f
                setOnClickListener {
                    CatService.sendJS("window.setIntervalSec && window.setIntervalSec($sec)")
                    Toast.makeText(this@MainActivity, "Таймер: $label", Toast.LENGTH_SHORT).show()
                }
            })
        }

        val lblGrid = TextView(this).apply {
            text = "Сетка экрана iQOO 15R:"
            setTextColor(0xFFCCCCCC.toInt())
            setPadding(0, 20, 0, 8)
        }

        val rowGrid = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        listOf("4x6" to "4,6", "4x7" to "4,7", "5x7" to "5,7").forEach { (label, args) ->
            rowGrid.addView(Button(this).apply {
                text = label
                textSize = 13f
                setOnClickListener {
                    CatService.sendJS("window.setGrid && window.setGrid($args)")
                    Toast.makeText(this@MainActivity, "Сетка: $label", Toast.LENGTH_SHORT).show()
                }
            })
        }

        val btnReturn = Button(this).apply {
            text = "Вернуть все украденные иконки"
            textSize = 13f
            setOnClickListener { CatService.sendJS("window.restoreAll && window.restoreAll()") }
        }

        val btnCatColor = Button(this).apply {
            text = "Окрас лапы (Чёрный / Рыжий / Белый)"
            textSize = 13f
            setOnClickListener { CatService.sendJS("window.nextCat && window.nextCat()") }
        }

        layout.addView(title)
        layout.addView(btnStart)
        layout.addView(btnStop)
        layout.addView(lblTimer)
        layout.addView(rowTimer)
        layout.addView(lblGrid)
        layout.addView(rowGrid)
        layout.addView(btnReturn)
        layout.addView(btnCatColor)
        setContentView(layout)
    }

    private fun checkAndStart() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Разреши показ поверх других окон!", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        val i = Intent(this, CatService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
        moveTaskToBack(true)
    }
}class CatService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var web: WebView
    private lateinit var touchSensor: View

    companion object {
        var instance: CatService? = null
        fun sendJS(js: String) {
            instance?.let {
                if (it::web.isInitialized) it.web.evaluateJavascript(js, null)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP_CAT") {
            stopSelf()
            return START_NOT_STICKY
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        val chId = "cat_ch"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(chId, "Cat Thief", NotificationManager.IMPORTANCE_LOW)
            )
        }

        val stopIntent = Intent(this, CatService::class.java).apply { action = "STOP_CAT" }
        val stopPending = PendingIntent.getService(this, 0, stopIntent, PendingIntent.FLAG_IMMUTABLE)

        startForeground(
            7,
            NotificationCompat.Builder(this, chId)
                .setContentTitle("Кот-воришка на охоте")
                .setContentText("Нажми СТОП, чтобы убрать")
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "СТОП", stopPending)
                .build()
        )

        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val webParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            flag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                try {
                    @Suppress("DEPRECATION")
                    val maxMode = wm.defaultDisplay?.supportedModes?.maxByOrNull { it.refreshRate }
                    if (maxMode != null) preferredDisplayModeId = maxMode.modeId
                } catch (e: Exception) {}
            }
        }

        web = WebView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            settings.javaScriptEnabled = true
            webViewClient = WebViewClient()
            loadUrl("file:///android_asset/index.html")
        }

        val sensorParams = WindowManager.LayoutParams(
            1, 1, flag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }

        touchSensor = View(this).apply {
            setOnTouchListener { _, e ->
                if (e.action == MotionEvent.ACTION_OUTSIDE) {
                    web.evaluateJavascript("window.onTap && window.onTap(${e.rawX}, ${e.rawY})", null)
                }
                false
            }
        }

        wm.addView(web, webParams)
        wm.addView(touchSensor, sensorParams)
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        if (::web.isInitialized) { wm.removeView(web); web.destroy() }
        if (::touchSensor.isInitialized) wm.removeView(touchSensor)
    }
}
