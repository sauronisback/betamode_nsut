package com.betamode.app.payment

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.betamode.app.MainActivity
import com.betamode.app.R
import com.betamode.app.audio.BetaAudioEngine
import com.betamode.app.data.BetaModePrefs
import java.util.Locale

class PaymentVoiceCoachService : Service() {

    private lateinit var audio: BetaAudioEngine
    private lateinit var prefs: BetaModePrefs
    private var stepIndex = 0

    private fun localizedResources(): Resources {
        val config = Configuration(resources.configuration).apply {
            setLocale(Locale.forLanguageTag(prefs.languageTag))
        }
        return createConfigurationContext(config).resources
    }

    private fun currentSteps(): List<String> {
        val res = localizedResources()
        return listOf(
            res.getString(R.string.pay_coach_step_1),
            res.getString(R.string.pay_coach_step_2),
            res.getString(R.string.pay_coach_step_3),
            res.getString(R.string.pay_coach_step_4),
        )
    }

    override fun onCreate() {
        super.onCreate()
        prefs = BetaModePrefs(this)
        audio = BetaAudioEngine(this, prefs)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                audio.stopPlayback()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_REPEAT -> {
                speakCurrentStep()
            }
            ACTION_NEXT -> {
                stepIndex = (stepIndex + 1) % 4
                speakCurrentStep()
            }
            else -> {
                stepIndex = 0
                startForeground(NOTIF_ID, buildNotification())
                speakCurrentStep()
            }
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification())
        return START_NOT_STICKY
    }

    private fun speakCurrentStep() {
        audio.speakTextOnly(currentSteps()[stepIndex])
    }

    private fun buildNotification(): Notification {
        val repeatIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, PaymentVoiceCoachService::class.java).setAction(ACTION_REPEAT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val nextIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, PaymentVoiceCoachService::class.java).setAction(ACTION_NEXT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val openAppIntent = PendingIntent.getActivity(
            this,
            3,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val res = localizedResources()
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(res.getString(R.string.notif_title))
            .setContentText(currentSteps()[stepIndex])
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .addAction(0, res.getString(R.string.notif_repeat), repeatIntent)
            .addAction(0, res.getString(R.string.notif_next), nextIntent)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Real Payment Voice Coach",
                NotificationManager.IMPORTANCE_LOW,
            )
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        if (::audio.isInitialized) audio.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "beta_mode_payment_coach"
        const val NOTIF_ID = 2001
        const val ACTION_START = "com.betamode.app.payment.START"
        const val ACTION_REPEAT = "com.betamode.app.payment.REPEAT"
        const val ACTION_NEXT = "com.betamode.app.payment.NEXT"
        const val ACTION_STOP = "com.betamode.app.payment.STOP"
    }
}

