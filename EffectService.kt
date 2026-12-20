package com.example.eq21

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.os.Build
import android.os.IBinder

class EffectService : Service() {

    companion object {
        const val ACTION_RELOAD = "com.example.eq21.RELOAD"
        const val ACTION_ATTACH = "com.example.eq21.ATTACH"
        const val EXTRA_SESSION = "session"
        const val PREFS = "eq21"
    }

    private class Fx(val eq: Equalizer?, val bass: BassBoost?, val virt: Virtualizer?) {
        fun release() {
            try { eq?.release() } catch (_: Exception) {}
            try { bass?.release() } catch (_: Exception) {}
            try { virt?.release() } catch (_: Exception) {}
        }
    }

    private val sessions = HashMap<Int, Fx>()
    private lateinit var prefs: SharedPreferences

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val id = i.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, AudioEffect.ERROR_BAD_VALUE)
            if (id == AudioEffect.ERROR_BAD_VALUE || id == 0) return
            when (i.action) {
                AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> attach(id)
                AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> detach(id)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE)

        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("eq21", "2.1 Equalizer", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, "eq21")
            .setContentTitle("2.1 Equalizer running")
            .setContentText("Spotify-yil music play cheyyumbol effect apply aakum")
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(1, n)
        }

        val filter = IntentFilter().apply {
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }

        // Fallback: global mix (chila phones-il maathram work cheyyum)
        attach(0)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_RELOAD -> sessions.values.forEach { apply(it) }
            ACTION_ATTACH -> {
                val s = intent.getIntExtra(EXTRA_SESSION, AudioEffect.ERROR_BAD_VALUE)
                if (s != AudioEffect.ERROR_BAD_VALUE) attach(s)
            }
        }
        return START_STICKY
    }

    private fun attach(id: Int) {
        if (sessions.containsKey(id)) return
        val e = try { Equalizer(0, id).apply { enabled = true } } catch (_: Exception) { null }
        val b = try { BassBoost(0, id).apply { enabled = true } } catch (_: Exception) { null }
        val v = try { Virtualizer(0, id).apply { enabled = true } } catch (_: Exception) { null }
        if (e == null && b == null && v == null) return
        val fx = Fx(e, b, v)
        sessions[id] = fx
        apply(fx)
    }

    private fun detach(id: Int) {
        sessions.remove(id)?.release()
    }

    private fun apply(fx: Fx) {
        try {
            fx.eq?.let { e ->
                val r = e.bandLevelRange
                for (b in 0 until e.numberOfBands) {
                    val lvl = prefs.getInt("band$b", 0).coerceIn(r[0].toInt(), r[1].toInt())
                    e.setBandLevel(b.toShort(), lvl.toShort())
                }
            }
        } catch (_: Exception) {}
        try {
            fx.bass?.let { if (it.strengthSupported) it.setStrength(prefs.getInt("sub", 0).toShort()) }
        } catch (_: Exception) {}
        try {
            fx.virt?.let { if (it.strengthSupported) it.setStrength(prefs.getInt("virt", 0).toShort()) }
        } catch (_: Exception) {}
    }

    override fun onDestroy() {
        try { unregisterReceiver(receiver) } catch (_: Exception) {}
        sessions.values.forEach { it.release() }
        sessions.clear()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
