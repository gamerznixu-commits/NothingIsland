package com.example.service

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.data.ActiveNotification
import com.example.data.CallInfo
import com.example.data.IslandEventType
import com.example.data.IslandStateHub
import com.example.data.LiveActivityInfo
import com.example.util.ColorExtractor

/**
 * Real NotificationListenerService capturing incoming notifications, RemoteInput quick reply,
 * ongoing call metadata, live sports/delivery/Maps navigation activities, and binding
 * MediaSessionManager for live playback tracking.
 */
class IslandNotificationListenerService : NotificationListenerService() {

    private var mediaManager: MediaControllerManager? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        val mgr = MediaControllerManager(applicationContext)
        mediaManager = mgr
        mgr.start(ComponentName(applicationContext, IslandNotificationListenerService::class.java))
        IslandStateHub.updateRuntime { st ->
            st.copy(permissions = st.permissions.copy(notificationListenerGranted = true))
        }
    }

    override fun onListenerDisconnected() {
        mediaManager?.stop()
        mediaManager = null
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        val pkg = posted.packageName ?: return
        if (pkg == packageName) return
        val notification = posted.notification ?: return

        // Ignore silent group summaries
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: ""

        if (title.isBlank() && text.isBlank()) return

        val appLabel = runCatching {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(pkg)

        val appIconDrawable = runCatching {
            packageManager.getApplicationIcon(pkg)
        }.getOrNull()
        val appIconBmp = ColorExtractor.drawableToBitmap(appIconDrawable, targetSize = 72)
        val dominant = ColorExtractor.extractDominantColor(appIconBmp, 0xFFD71921L)

        // Check for active/incoming call notifications
        if (notification.category == Notification.CATEGORY_CALL) {
            val actions = notification.actions.orEmpty()
            val answerAction = actions.firstOrNull { a ->
                val l = a.title?.toString()?.lowercase().orEmpty()
                l.contains("answer") || l.contains("accept")
            }
            val declineAction = actions.firstOrNull { a ->
                val l = a.title?.toString()?.lowercase().orEmpty()
                l.contains("decline") || l.contains("hang") || l.contains("end") || l.contains("reject")
            }
            val call = CallInfo(
                key = posted.key,
                packageName = pkg,
                callerName = title.ifBlank { "Incoming Call" },
                statusText = text.ifBlank { if (answerAction != null) "Incoming call" else "Ongoing call" },
                isIncoming = answerAction != null,
                startedAtMs = if (notification.`when` > 0) notification.`when` else System.currentTimeMillis(),
                answerIntent = answerAction?.actionIntent,
                declineIntent = declineAction?.actionIntent,
                contentIntent = notification.contentIntent
            )
            IslandStateHub.updateRuntime {
                it.copy(activeCall = call, activeEvent = IslandEventType.CALL)
            }
            IslandStateHub.triggerEdgeLight(appColorArgb = 0xFF2EE57DL, packageName = pkg)
            return
        }

        // Check for Live Activity pinning (sports score, delivery ETA, Maps navigation)
        val liveActivity = extractLiveActivity(posted, pkg, title, text, dominant, appIconBmp)
        if (liveActivity != null && IslandStateHub.config.value.liveActivityPinningEnabled) {
            IslandStateHub.updateRuntime { st ->
                st.copy(
                    liveActivity = liveActivity,
                    activeEvent = if (st.activeCall == null && st.activeEvent == IslandEventType.IDLE) {
                        IslandEventType.LIVE_ACTIVITY
                    } else st.activeEvent
                )
            }
        }

        // Extract RemoteInput reply action if present
        val replyAction = notification.actions?.firstOrNull { action ->
            !action.remoteInputs.isNullOrEmpty()
        }

        val activeNotif = ActiveNotification(
            key = posted.key,
            packageName = pkg,
            appName = appLabel,
            title = title.ifBlank { appLabel },
            text = text,
            timestamp = posted.postTime,
            appIcon = appIconBmp,
            dominantColorArgb = dominant,
            contentIntent = notification.contentIntent,
            replyIntent = replyAction?.actionIntent,
            remoteInputs = replyAction?.remoteInputs?.toList().orEmpty(),
            isLiveActivity = liveActivity != null,
            liveBadge = liveActivity?.category
        )

        IslandStateHub.onNotificationPosted(activeNotif)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val key = sbn?.key ?: return
        IslandStateHub.onNotificationRemoved(key)
    }

    private fun extractLiveActivity(
        sbn: StatusBarNotification,
        pkg: String,
        title: String,
        text: String,
        dominantColor: Long,
        iconBmp: android.graphics.Bitmap?
    ): LiveActivityInfo? {
        val lowerPkg = pkg.lowercase()
        val combined = "$title $text".lowercase()
        val isOngoing = (sbn.notification.flags and Notification.FLAG_ONGOING_EVENT) != 0

        val isMapsNav = lowerPkg.contains("maps") || lowerPkg.contains("waze") ||
            (isOngoing && (combined.contains("turn ") || combined.contains("head ") || combined.contains("arriving")))
        val isDelivery = combined.contains("eta") || combined.contains("arriving in") ||
            combined.contains("out for delivery") || combined.contains("minutes away") ||
            combined.contains("driver") || lowerPkg.contains("doordash") ||
            lowerPkg.contains("ubereats") || lowerPkg.contains("zomato") || lowerPkg.contains("swiggy")
        val isSports = (combined.contains(" vs ") || combined.contains(" live ") ||
            combined.contains("q1") || combined.contains("q2") || combined.contains("q3") ||
            combined.contains("q4") || combined.contains("score")) &&
            (isOngoing || sbn.notification.category == Notification.CATEGORY_EVENT)

        return when {
            isMapsNav -> LiveActivityInfo(
                key = sbn.key,
                packageName = pkg,
                category = "MAPS",
                title = title.ifBlank { "Navigation" },
                detail = text,
                accentColorArgb = 0xFF2EE57DL,
                contentIntent = sbn.notification.contentIntent,
                appIcon = iconBmp
            )
            isDelivery -> LiveActivityInfo(
                key = sbn.key,
                packageName = pkg,
                category = "DELIVERY",
                title = title.ifBlank { "Delivery ETA" },
                detail = text,
                accentColorArgb = 0xFFFFB300L,
                contentIntent = sbn.notification.contentIntent,
                appIcon = iconBmp
            )
            isSports -> LiveActivityInfo(
                key = sbn.key,
                packageName = pkg,
                category = "SPORTS",
                title = title.ifBlank { "Live Score" },
                detail = text,
                accentColorArgb = dominantColor,
                contentIntent = sbn.notification.contentIntent,
                appIcon = iconBmp
            )
            else -> null
        }
    }

    override fun onDestroy() {
        mediaManager?.stop()
        mediaManager = null
        super.onDestroy()
    }
}
