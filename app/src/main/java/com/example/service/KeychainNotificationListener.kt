package com.example.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.ble.KeychainBleManager
import com.example.core.AppConstants
import com.example.core.BleProtocol
import com.example.data.LocalSettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Mirrors filtered messaging alerts (`MSG:`) honoring Quiet Hours and syncs live
 * `MediaSessionManager` track metadata (`MUSIC:`) from Spotify, YouTube, YouTube Music, etc.
 */
class KeychainNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var bleManager: KeychainBleManager
    private lateinit var settingsStore: LocalSettingsStore
    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private var lastAlertKey: String = ""
    private var lastAlertTime: Long = 0L

    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushControllerState(activeController)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            pushControllerState(activeController)
        }
    }

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            attachController(controllers?.firstOrNull())
        }

    override fun onListenerConnected() {
        super.onListenerConnected()
        bleManager = KeychainBleManager.getInstance(this)
        settingsStore = LocalSettingsStore(this)
        setupMediaObserver()
    }

    private fun setupMediaObserver() {
        try {
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            mediaSessionManager = manager
            val component = ComponentName(this, KeychainNotificationListener::class.java)
            manager.addOnActiveSessionsChangedListener(sessionsChangedListener, component)
            attachController(manager.getActiveSessions(component).firstOrNull())
        } catch (_: SecurityException) {
            // Notification access revoked
        } catch (_: Exception) {
            // Ignore on unsupported devices
        }
    }

    private fun attachController(controller: MediaController?) {
        if (activeController?.sessionToken == controller?.sessionToken) {
            pushControllerState(controller)
            return
        }
        try {
            activeController?.unregisterCallback(mediaCallback)
        } catch (_: Exception) {
        }
        activeController = controller
        if (controller != null) {
            try {
                controller.registerCallback(mediaCallback)
            } catch (_: Exception) {
            }
            pushControllerState(controller)
        }
    }

    private fun pushControllerState(controller: MediaController?) {
        controller ?: return
        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        if (title.isBlank()) return
        val state = controller.playbackState?.state
        val playing = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
        bleManager.updateNowPlayingFromMedia(
            playing = playing,
            title = title,
            artist = artist,
            sourceApp = controller.packageName ?: ""
        )
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (!::bleManager.isInitialized) {
            bleManager = KeychainBleManager.getInstance(this)
            settingsStore = LocalSettingsStore(this)
        }
        if (sbn.packageName == packageName) return
        if (!bleManager.isLinkReady()) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val dedupeKey = "${sbn.packageName}|$title|$text"
        val now = System.currentTimeMillis()
        if (dedupeKey == lastAlertKey && (now - lastAlertTime) < 4_000L) return
        lastAlertKey = dedupeKey
        lastAlertTime = now

        scope.launch {
            val settings = settingsStore.current()
            if (settingsStore.isKeychainMuted(settings)) return@launch
            if (!settings.enabledPackages.contains(sbn.packageName)) return@launch
            val label = AppConstants.DEFAULT_MIRRORED_APPS
                .firstOrNull { it.packageName == sbn.packageName }?.label
                ?: title.ifBlank { "Alert" }
            val sender = title.ifBlank { label }
            val body = text.ifBlank { "New alert" }
            bleManager.sendCommand(BleProtocol.messageCommand(sender, body))
        }
    }

    override fun onListenerDisconnected() {
        try {
            activeController?.unregisterCallback(mediaCallback)
        } catch (_: Exception) {
        }
        try {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        } catch (_: Exception) {
        }
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
