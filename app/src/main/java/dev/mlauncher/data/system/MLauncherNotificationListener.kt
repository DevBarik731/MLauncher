package dev.mlauncher.data.system

import android.service.notification.NotificationListenerService

/**
 * Pass-through listener component required by [android.media.session.MediaSessionManager]
 * to observe active external media sessions when granted Notification Access by the user.
 */
class MLauncherNotificationListener : NotificationListenerService()
