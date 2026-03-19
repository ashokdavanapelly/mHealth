package com.example.mhealth

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

class FallAlertActivity : AppCompatActivity() {

    private val TAG = "FallAlertActivity"
    private lateinit var tvTimer: TextView
    private lateinit var tvFallTitle: TextView
    private lateinit var tvCountdownLabel: TextView
    private lateinit var timerProgressBar: ProgressBar
    private lateinit var btnImOkay: MaterialButton
    private var countDownTimer: CountDownTimer? = null
    private val COUNTDOWN_TIME_MS = 60000L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "onCreate: Activity started")

        // Configure window to show over everything
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            keyguardManager.requestDismissKeyguard(this, null)
        }
        
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON
        )

        try {
            setContentView(R.layout.activity_fall_alert)
            Log.d(TAG, "onCreate: Layout set successfully")

            tvFallTitle = findViewById(R.id.tvFallTitle)
            tvCountdownLabel = findViewById(R.id.tvCountdownLabel)
            tvTimer = findViewById(R.id.tvCountdownTimer)
            timerProgressBar = findViewById(R.id.timerProgressBar)
            btnImOkay = findViewById(R.id.btnImOkay)

            timerProgressBar.max = COUNTDOWN_TIME_MS.toInt()
            
            startCountdown()

            btnImOkay.setOnClickListener {
                Log.d(TAG, "I'm Okay clicked")
                cancelSOS()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in onCreate", e)
        }
    }

    private fun startCountdown() {
        countDownTimer = object : CountDownTimer(COUNTDOWN_TIME_MS, 50) {
            override fun onTick(millisUntilFinished: Long) {
                val secondsRemaining = (millisUntilFinished / 1000) + 1
                tvTimer.text = secondsRemaining.toString()
                timerProgressBar.progress = millisUntilFinished.toInt()
            }

            override fun onFinish() {
                tvTimer.text = "SOS!"
                timerProgressBar.progress = 0
                Log.d(TAG, "Countdown finished")
                triggerEmergencySOS()
            }
        }.start()
    }

    private fun triggerEmergencySOS() {
        Log.d(TAG, "SOS Triggered")
        
        // Update UI to reflect that SOS has been sent
        tvFallTitle.text = "HELP IS ON THE WAY"
        tvCountdownLabel.text = "Emergency SOS has been sent!"
        btnImOkay.text = "I'M SAFE NOW"
        
        // Trigger SOS in Service
        val intent = Intent(this, SensorService::class.java).apply {
            action = "com.example.mhealth.ACTION_TRIGGER_SOS"
        }
        startService(intent)
    }

    private fun cancelSOS() {
        countDownTimer?.cancel()
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "onDestroy")
        countDownTimer?.cancel()
    }
}
