package com.example.eq21

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.audiofx.AudioEffect
import android.media.audiofx.Equalizer
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {

    private lateinit var prefs: SharedPreferences

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences(EffectService.PREFS, Context.MODE_PRIVATE)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
        startForegroundService(Intent(this, EffectService::class.java))
        handleIntent(intent)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(40), dp(20), dp(24))
        }
        setContentView(ScrollView(this).apply { addView(root) })

        root.addView(TextView(this).apply {
            text = "2.1 Equalizer"
            textSize = 26f
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "Use cheyyunna reethi:\n" +
                "1. Ee app open cheythu vekkuka (notification kaanum).\n" +
                "2. Spotify-yil song play cheyyuka. Effect thaanae apply aakum.\n" +
                "3. Effect kelkkunnilla enkil: Spotify > Settings > Playback > Equalizer " +
                "tap cheyyuka, ee app open aakum."
            setPadding(0, dp(12), 0, dp(8))
        })

        section(root, ".1 Channel (Sub / Bass)")
        seekRow(root, "Sub bass: ${prefs.getInt("sub", 0) / 10}%", 1000, prefs.getInt("sub", 0)) { p ->
            save("sub", p); "Sub bass: ${p / 10}%"
        }
        seekRow(root, "Surround: ${prefs.getInt("virt", 0) / 10}%", 1000, prefs.getInt("virt", 0)) { p ->
            save("virt", p); "Surround: ${p / 10}%"
        }

        section(root, "2 Channel Equalizer bands")
        buildBands(root)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    // Spotify "Equalizer" button thutarnnaal session id ivide varum
    private fun handleIntent(i: Intent?) {
        if (i?.action == AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL) {
            val s = i.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, AudioEffect.ERROR_BAD_VALUE)
            if (s != AudioEffect.ERROR_BAD_VALUE) {
                startService(Intent(this, EffectService::class.java).apply {
                    action = EffectService.ACTION_ATTACH
                    putExtra(EffectService.EXTRA_SESSION, s)
                })
            }
        }
    }

    private fun save(key: String, value: Int) {
        prefs.edit().putInt(key, value).apply()
        startService(Intent(this, EffectService::class.java).setAction(EffectService.ACTION_RELOAD))
    }

    private fun buildBands(parent: LinearLayout) {
        // Bands ariyaan oru tharam equalizer instance (udane release cheyyum)
        val probe = try { Equalizer(0, 0) } catch (e: Exception) { null }
        if (probe == null) {
            parent.addView(TextView(this).apply { text = "Equalizer ee device-il support illa" })
            return
        }
        val range = probe.bandLevelRange
        val min = range[0].toInt()
        val max = range[1].toInt()
        for (b in 0 until probe.numberOfBands) {
            val hz = probe.getCenterFreq(b.toShort()) / 1000
            val freq = if (hz >= 1000) "${hz / 1000} kHz" else "$hz Hz"
            val cur = prefs.getInt("band$b", 0).coerceIn(min, max)
            seekRow(parent, "$freq: ${cur / 100} dB", max - min, cur - min) { p ->
                val level = p + min
                save("band$b", level)
                "$freq: ${level / 100} dB"
            }
        }
        probe.release()
    }

    private fun section(parent: LinearLayout, title: String) {
        parent.addView(TextView(this).apply {
            text = title
            textSize = 18f
            setPadding(0, dp(24), 0, dp(4))
        })
    }

    private fun seekRow(
        parent: LinearLayout, label: String, max: Int, start: Int,
        onChange: (Int) -> String
    ) {
        val title = TextView(this).apply { text = label; setPadding(0, dp(10), 0, 0) }
        val bar = SeekBar(this).apply {
            this.max = max
            progress = start
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                    if (fromUser) title.text = onChange(p)
                }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) {}
            })
        }
        parent.addView(title)
        parent.addView(bar)
    }
}
