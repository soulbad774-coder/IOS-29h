package com.glass.launcher

import android.app.Notification
import android.content.Intent
import android.media.session.MediaController
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Bridges active media-session events to the launcher's animated Dynamic Island. */
class MediaIslandService : NotificationListenerService() {
    private var activeController: MediaController? = null
    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publish(activeController)
        }
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publish(activeController)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val extras = sbn.notification.extras
        val token = if (android.os.Build.VERSION.SDK_INT >= 33) {
            extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
        } else {
            @Suppress("DEPRECATION")
            extras.getParcelable(Notification.EXTRA_MEDIA_SESSION) as? MediaSession.Token
        } ?: return
        try {
            activeController?.unregisterCallback(callback)
            activeController = MediaController(this, token).also { it.registerCallback(callback) }
            publish(activeController)
        } catch (_: Exception) {
            sendIsland(false, "")
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        val hasMedia = activeNotifications.any { it.notification.extras.containsKey(Notification.EXTRA_MEDIA_SESSION) }
        if (!hasMedia) sendIsland(false, "")
    }

    override fun onListenerDisconnected() {
        activeController?.unregisterCallback(callback)
        activeController = null
        sendIsland(false, "")
        super.onListenerDisconnected()
    }

    private fun publish(controller: MediaController?) {
        if (controller == null) return
        val state = controller.playbackState?.state
        val playing = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
        val label = listOfNotNull(title, artist).filter { it.isNotBlank() }.joinToString(" · ")
        sendIsland(playing, if (label.isBlank()) "♫ Playing" else "♫ $label")
    }

    private fun sendIsland(show: Boolean, text: String) {
        sendBroadcast(Intent("com.glass.launcher.MEDIA_ISLAND")
            .setPackage(packageName)
            .putExtra("show", show)
            .putExtra("text", text))
    }
}
