package com.axisplayer

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var player: MediaController? = null
    private lateinit var status: TextView
    private lateinit var timerLabel: TextView
    private var videoWeb: WebView? = null
    private var timer: CountDownTimer? = null
    private var deadlineMs: Long = 0L

    private val audioPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            runCatching { contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val currentPlayer = player
            if (currentPlayer == null) {
                Toast.makeText(this, "Music service is still starting. Please try again.", Toast.LENGTH_SHORT).show()
            } else {
                currentPlayer.setMediaItem(MediaItem.fromUri(it))
                currentPlayer.prepare()
                currentPlayer.play()
                status.text = "Playing local audio"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            buildUi()
            connectPlayer()
            requestRuntimePermissions()
        } catch (error: Exception) {
            android.util.Log.e("AxisPlayer", "Startup initialization failed", error)
            showStartupError(error)
        }
    }

    private fun buildUi() {
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 28)
            setBackgroundColor(0xFF101827.toInt())
        }
        scroll.addView(root)
        setContentView(scroll)

        fun label(text: String, size: Float = 16f): TextView =
            TextView(this).apply {
                this.text = text
                textSize = size
                setTextColor(0xFFFFFFFF.toInt())
                setPadding(0, 10, 0, 10)
            }
        fun button(text: String, action: () -> Unit) =
            Button(this).apply { this.text = text; setOnClickListener { action() } }
        fun add(view: View) { root.addView(view, LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT)) }

        add(label("AXIS PLAYER", 28f))
        add(label("Separate music and video players", 14f))
        add(label("MUSIC PLAYER", 20f))
        add(button("Choose music from phone") {
            audioPicker.launch(arrayOf("audio/*"))
        })
        val musicControls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        musicControls.addView(button("Play") { player?.play() }, LinearLayout.LayoutParams(0, -2, 1f))
        musicControls.addView(button("Pause") { player?.pause() }, LinearLayout.LayoutParams(0, -2, 1f))
        musicControls.addView(button("Stop") { player?.stop(); status.text = "Stopped" }, LinearLayout.LayoutParams(0, -2, 1f))
        add(musicControls)
        status = label("Music service connecting…", 13f)
        add(status)

        add(label("VIDEO PLAYER – YOUTUBE", 20f))
        val url = EditText(this).apply {
            hint = "Paste a YouTube video URL"
            setHintTextColor(0xFFBBBBBB.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setSingleLine(true)
        }
        add(url)
        add(button("Load video") {
            val id = youtubeId(url.text.toString())
            if (id == null) {
                Toast.makeText(this, "Enter a valid YouTube video URL", Toast.LENGTH_SHORT).show()
            } else {
                val web = videoWeb
                if (web == null) {
                    Toast.makeText(this, "YouTube view is unavailable on this device", Toast.LENGTH_LONG).show()
                } else {
                    web.loadUrl("https://www.youtube.com/embed/$id?playsinline=1&autoplay=1")
                    status.text = "Video open – it pauses when you leave this screen"
                }
            }
        })
        try {
            videoWeb = WebView(this).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webChromeClient = WebChromeClient()
                webViewClient = WebViewClient()
                setBackgroundColor(0xFF000000.toInt())
                layoutParams = LinearLayout.LayoutParams(-1, 560)
            }
            add(videoWeb!!)
        } catch (error: Exception) {
            android.util.Log.e("AxisPlayer", "WebView initialization failed", error)
            add(label("YouTube video is unavailable: ${error.javaClass.simpleName}", 13f))
        }
        add(button("Stop video") { stopVideo() })

        add(label("GLOBAL SLEEP TIMER", 20f))
        add(label("When it expires, Axis Player pauses music and stops video.", 13f))
        val fields = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun numberField(hintText: String): EditText = EditText(this).apply {
            hint = hintText
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFFBBBBBB.toInt())
            setSingleLine(true)
        }
        val hours = numberField("Hours")
        val minutes = numberField("Minutes")
        val seconds = numberField("Seconds")
        listOf(hours, minutes, seconds).forEach {
            fields.addView(it, LinearLayout.LayoutParams(0, -2, 1f))
        }
        add(fields)
        timerLabel = label("Timer not running", 16f)
        add(timerLabel)
        add(button("Start timer") {
            val h = hours.text.toString().toLongOrNull() ?: 0L
            val m = minutes.text.toString().toLongOrNull() ?: 0L
            val s = seconds.text.toString().toLongOrNull() ?: 0L
            val total = h * 3600 + m * 60 + s
            if (total <= 0L) {
                Toast.makeText(this, "Enter a time greater than zero", Toast.LENGTH_SHORT).show()
            } else startTimer(total * 1000L)
        })
        val timerControls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        timerControls.addView(button("Cancel timer") { cancelTimer() }, LinearLayout.LayoutParams(0, -2, 1f))
        timerControls.addView(button("Pause music") { player?.pause() }, LinearLayout.LayoutParams(0, -2, 1f))
        add(timerControls)

        add(label("Background behaviour", 18f))
        add(label("Music: continues through the Android media service. Video: stops when Axis Player is backgrounded."))
        add(label("Spotify and YouTube service integrations are not included in this starter build; see README for setup and platform restrictions.", 12f))
    }

    private fun connectPlayer() {
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync()
        controllerFuture?.addListener({
            try {
                player = controllerFuture?.get()
                if (!isFinishing && !isDestroyed) {
                    status.text = "Background music service ready"
                    restoreTimer()
                }
            } catch (e: Exception) {
                android.util.Log.e("AxisPlayer", "Media3 connection failed", e)
                if (!isFinishing && !isDestroyed) status.text = "Music service unavailable: ${e.cause?.javaClass?.simpleName ?: e.javaClass.simpleName}"
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun youtubeId(raw: String): String? {
        val uri = runCatching { Uri.parse(raw.trim()) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        val id = when {
            host == "youtu.be" -> uri.lastPathSegment
            host.endsWith("youtube.com") -> when {
                uri.path == "/watch" -> uri.getQueryParameter("v")
                uri.path?.startsWith("/embed/") == true -> uri.pathSegments.getOrNull(1)
                uri.path?.startsWith("/shorts/") == true -> uri.pathSegments.getOrNull(1)
                else -> null
            }
            else -> null
        }
        return id?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{11}")) }
    }

    private fun stopVideo() {
        videoWeb?.let { web ->
            runCatching { web.stopLoading(); web.loadUrl("about:blank"); web.onPause() }
                .onFailure { android.util.Log.w("AxisPlayer", "Unable to stop WebView", it) }
        }
    }

    private fun startTimer(duration: Long) {
        timer?.cancel()
        deadlineMs = System.currentTimeMillis() + duration
        getSharedPreferences("axis", MODE_PRIVATE).edit().putLong("timer_deadline", deadlineMs).apply()
        runTimer(duration)
    }

    private fun runTimer(duration: Long) {
        timer?.cancel()
        timer = object : CountDownTimer(duration, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                timerLabel.text = "Time remaining: " + formatTime(millisUntilFinished)
            }
            override fun onFinish() {
                player?.pause()
                stopVideo()
                deadlineMs = 0L
                getSharedPreferences("axis", MODE_PRIVATE).edit().remove("timer_deadline").apply()
                timerLabel.text = "Sleep timer finished – playback paused"
            }
        }.start()
    }

    private fun restoreTimer() {
        val saved = getSharedPreferences("axis", MODE_PRIVATE).getLong("timer_deadline", 0L)
        if (saved > System.currentTimeMillis()) {
            deadlineMs = saved
            runTimer(saved - System.currentTimeMillis())
        } else if (saved != 0L) {
            player?.pause()
            getSharedPreferences("axis", MODE_PRIVATE).edit().remove("timer_deadline").apply()
        }
    }

    private fun cancelTimer() {
        timer?.cancel()
        timer = null
        deadlineMs = 0L
        getSharedPreferences("axis", MODE_PRIVATE).edit().remove("timer_deadline").apply()
        timerLabel.text = "Timer cancelled"
    }

    private fun formatTime(ms: Long): String {
        val total = TimeUnit.MILLISECONDS.toSeconds(ms)
        return "%02d:%02d:%02d".format(total / 3600, (total % 3600) / 60, total % 60)
    }

    override fun onStop() {
        stopVideo()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        videoWeb?.onResume()
    }

    private fun showStartupError(error: Exception) {
        val message = TextView(this).apply {
            text = "Axis Player could not initialize.\n\n${error.javaClass.simpleName}: ${error.message ?: "Unknown error"}\n\nPlease share this message for troubleshooting."
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(32, 48, 32, 32)
        }
        setContentView(message)
    }

    private fun requestRuntimePermissions() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }
    }

    override fun onDestroy() {
        timer?.cancel()
        stopVideo()
        videoWeb?.let { web ->
            runCatching { (web.parent as? android.view.ViewGroup)?.removeView(web); web.destroy() }
        }
        videoWeb = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        player = null
        super.onDestroy()
    }
}
