package com.glass.launcher.service

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import com.glass.launcher.data.NowPlaying

/**
 * Listens to the media sessions that apps like Netflix, YouTube and Prime Video
 * publish while they play, and saves what they report. The notification-listener
 * role is only what Android requires to see media sessions; notifications
 * themselves are not read or stored.
 */
class MediaWatcher : NotificationListenerService() {
    private val main = Handler(Looper.getMainLooper())
    private var manager: MediaSessionManager? = null
    private val tracked = ArrayList<Pair<MediaController, MediaController.Callback>>()

    private val onSessions = MediaSessionManager.OnActiveSessionsChangedListener { track(it) }

    override fun onListenerConnected() {
        val m = getSystemService(MediaSessionManager::class.java) ?: return
        manager = m
        val me = ComponentName(this, MediaWatcher::class.java)
        try {
            m.addOnActiveSessionsChangedListener(onSessions, me, main)
            track(m.getActiveSessions(me))
        } catch (_: SecurityException) { }
    }

    override fun onListenerDisconnected() {
        try { manager?.removeOnActiveSessionsChangedListener(onSessions) } catch (_: Exception) { }
        untrackAll()
    }

    private fun untrackAll() {
        for ((c, cb) in tracked) try { c.unregisterCallback(cb) } catch (_: Exception) { }
        tracked.clear()
    }

    private fun track(list: List<MediaController>?) {
        untrackAll()
        com.glass.launcher.data.Diagnostics.sessionLog = (list ?: emptyList()).joinToString("; ") { c ->
            c.packageName + " title=" + c.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) +
                " keys=" + (c.metadata?.keySet()?.joinToString(",") ?: "none") + " state=" + c.playbackState?.state
        }
        for (c in list ?: emptyList()) {
            val pkg = c.packageName
            val cb = object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    NowPlaying.save(this@MediaWatcher, pkg, metadata, c.playbackState)
                }
                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    NowPlaying.save(this@MediaWatcher, pkg, c.metadata, state)
                }
            }
            try {
                c.registerCallback(cb, main)
                tracked += c to cb
                NowPlaying.save(this, pkg, c.metadata, c.playbackState)
            } catch (_: Exception) { }
        }
    }
}
