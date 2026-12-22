package com.remotecontrol.tv.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.remotecontrol.tv.MainActivity
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.net.URL

class RemoteKeepAliveService : Service() {

    private var mediaSession: MediaSessionCompat? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var artworkJob: Job? = null
    private var lastArtworkUrl: String? = null
    private var cachedArtwork: Bitmap? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        mediaSession = MediaSessionCompat(this, "WebOsRemoteMediaSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    onPlayPauseAction?.invoke()
                }

                override fun onPause() {
                    onPlayPauseAction?.invoke()
                }

                override fun onSkipToNext() {
                    onNextAction?.invoke()
                }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PLAY_PAUSE -> {
                onPlayPauseAction?.invoke()
                return START_STICKY
            }
            ACTION_NEXT -> {
                onNextAction?.invoke()
                return START_STICKY
            }
        }

        val title = intent?.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: "webOS Remote"
        val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE).orEmpty()
        val isPlaying = intent?.getBooleanExtra(EXTRA_IS_PLAYING, false) == true
        val artworkUrl = intent?.getStringExtra(EXTRA_ARTWORK_URL)?.takeIf { it.isNotBlank() }

        updateSessionAndNotification(title, subtitle, isPlaying, cachedArtwork.takeIf { artworkUrl == lastArtworkUrl })

        if (artworkUrl != lastArtworkUrl) {
            lastArtworkUrl = artworkUrl
            cachedArtwork = null
            artworkJob?.cancel()
            if (artworkUrl != null) {
                artworkJob = serviceScope.launch {
                    val bitmap = runCatching {
                        URL(artworkUrl).openStream().use { BitmapFactory.decodeStream(it) }
                    }.getOrNull()
                    if (bitmap != null && artworkUrl == lastArtworkUrl) {
                        cachedArtwork = bitmap
                        updateSessionAndNotification(title, subtitle, isPlaying, bitmap)
                    }
                }
            }
        }

        return START_STICKY
    }

    private fun updateSessionAndNotification(
        title: String,
        subtitle: String,
        isPlaying: Boolean,
        artwork: Bitmap?
    ) {
        val session = mediaSession ?: return
        val metadataBuilder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, subtitle)
        if (artwork != null) {
            metadataBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, artwork)
            metadataBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_DISPLAY_ICON, artwork)
        }
        session.setMetadata(metadataBuilder.build())

        val playbackState = if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or
                        PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT
                )
                .setState(playbackState, PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, if (isPlaying) 1f else 0f)
                .build()
        )

        val notification = buildNotification(title, subtitle, isPlaying, artwork, session)
        startForeground(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(
        title: String,
        subtitle: String,
        isPlaying: Boolean,
        artwork: Bitmap?,
        session: MediaSessionCompat
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, RemoteKeepAliveService::class.java).setAction(ACTION_PLAY_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, RemoteKeepAliveService::class.java).setAction(ACTION_NEXT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, RemoteKeepAliveService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseIcon = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseLabel = if (isPlaying) "Pause" else "Play"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setLargeIcon(artwork)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(playPauseIcon, playPauseLabel, playPauseIntent)
            .addAction(android.R.drawable.ic_media_next, "Next", nextIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Close", stopIntent)
            .setStyle(
                MediaStyle()
                    .setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(0, 1)
            )
            .build()
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                AppLocaleManager.tr(
                    ru = "Активный пульт и плеер",
                    en = "Active Remote & Media",
                    fr = "Télécommande et lecteur actifs",
                    es = "Control y reproductor activos",
                    de = "Aktive Fernbedienung & Medien",
                    ar = "الريموت والمشغل النشط",
                    zhHant = "使用中的遙控器與媒體",
                    ko = "활성 리모컨 및 미디어",
                    ja = "アクティブなリモコンとメディア"
                ),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            nm.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        artworkJob?.cancel()
        serviceScope.cancel()
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "remote_keep_alive"
        private const val NOTIFICATION_ID = 4201
        private const val ACTION_PLAY_PAUSE = "dev.zu1952.webosremote.action.MEDIA_PLAY_PAUSE"
        private const val ACTION_NEXT = "dev.zu1952.webosremote.action.MEDIA_NEXT"
        private const val ACTION_STOP = "dev.zu1952.webosremote.action.MEDIA_STOP"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_IS_PLAYING = "extra_is_playing"
        private const val EXTRA_ARTWORK_URL = "extra_artwork_url"

        @Volatile
        var onPlayPauseAction: (() -> Unit)? = null

        @Volatile
        var onNextAction: (() -> Unit)? = null

        fun startOrUpdate(
            context: Context,
            title: String,
            subtitle: String,
            isPlaying: Boolean,
            artworkUrl: String?
        ) {
            val intent = Intent(context.applicationContext, RemoteKeepAliveService::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                putExtra(EXTRA_IS_PLAYING, isPlaying)
                putExtra(EXTRA_ARTWORK_URL, artworkUrl)
            }
            runCatching {
                context.startForegroundService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context.applicationContext, RemoteKeepAliveService::class.java)
                .setAction(ACTION_STOP)
            runCatching {
                context.stopService(intent)
            }
        }
    }
}
