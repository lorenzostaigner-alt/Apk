package com.myspotify.android.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.myspotify.android.MainActivity

/**
 * Foreground media service that keeps audio playback alive in the background
 * and exposes lock-screen / notification media controls via MediaSessionCompat.
 */
class PlaybackService : Service() {

    companion object {
        const val CHANNEL_ID = "myspotify_playback"
        const val NOTIFICATION_ID = 1001

        const val ACTION_UPDATE = "com.myspotify.android.ACTION_UPDATE"
        const val ACTION_PLAY_PAUSE = "com.myspotify.android.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.myspotify.android.ACTION_NEXT"
        const val ACTION_PREV = "com.myspotify.android.ACTION_PREV"

        const val EXTRA_TITLE = "title"
        const val EXTRA_ARTIST = "artist"
        const val EXTRA_IS_PLAYING = "is_playing"

        var onMediaAction: ((String) -> Unit)? = null

        fun updateNotification(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean
        ) {
            val intent = Intent(context, PlaybackService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ARTIST, artist)
                putExtra(EXTRA_IS_PLAYING, isPlaying)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private lateinit var mediaSession: MediaSessionCompat

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        mediaSession = MediaSessionCompat(this, "MySpotifySession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() { onMediaAction?.invoke(ACTION_PLAY_PAUSE) }
                override fun onPause() { onMediaAction?.invoke(ACTION_PLAY_PAUSE) }
                override fun onSkipToNext() { onMediaAction?.invoke(ACTION_NEXT) }
                override fun onSkipToPrevious() { onMediaAction?.invoke(ACTION_PREV) }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE, ACTION_NEXT, ACTION_PREV -> {
                onMediaAction?.invoke(intent.action!!)
            }
            ACTION_UPDATE -> {
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "MySpotify" }
                val artist = intent.getStringExtra(EXTRA_ARTIST).orEmpty()
                val isPlaying = intent.getBooleanExtra(EXTRA_IS_PLAYING, false)
                updateSession(title, artist, isPlaying)
                startForeground(NOTIFICATION_ID, buildNotification(title, artist, isPlaying))
            }
        }
        return START_STICKY
    }

    private fun updateSession(title: String, artist: String, isPlaying: Boolean) {
        mediaSession.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, artist)
                .build()
        )
        val state = if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY_PAUSE or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                        PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
                )
                .setState(state, PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 1f)
                .build()
        )
    }

    private fun buildNotification(title: String, artist: String, isPlaying: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        fun actionIntent(action: String, code: Int): PendingIntent =
            PendingIntent.getService(
                this,
                code,
                Intent(this, PlaybackService::class.java).setAction(action),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

        val playPauseIcon = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseLabel = if (isPlaying) "Pausar" else "Tocar"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(artist)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(openIntent)
            .setOngoing(isPlaying)
            .addAction(android.R.drawable.ic_media_previous, "Anterior", actionIntent(ACTION_PREV, 1))
            .addAction(playPauseIcon, playPauseLabel, actionIntent(ACTION_PLAY_PAUSE, 2))
            .addAction(android.R.drawable.ic_media_next, "Próxima", actionIntent(ACTION_NEXT, 3))
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Reprodução de Música",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Controles de reprodução do MySpotify"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        mediaSession.release()
        super.onDestroy()
    }
}
