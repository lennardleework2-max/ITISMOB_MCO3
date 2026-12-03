package com.trashtotreasure.app.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.TaskStackBuilder
import androidx.core.content.ContextCompat
import com.trashtotreasure.app.ItemStoryActivity
import com.trashtotreasure.app.MainActivity
import com.trashtotreasure.app.R
import com.trashtotreasure.app.data.SubmissionRecord
import com.trashtotreasure.app.data.SubmissionRepository
import com.trashtotreasure.app.data.SubmissionStages

/** Pickup reminders and status-change notifications. */
object Notifications {

    const val CHANNEL_PICKUPS = "pickups"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_PICKUPS, "Pickups and item status", NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Pickup reminders and updates on where your items are" }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    /** Android 13+ needs the POST_NOTIFICATIONS permission; older versions only the app setting. */
    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** Shows a notification that opens the item's story (with the main screen behind it). */
    @SuppressLint("MissingPermission") // checked by canPost()
    fun show(context: Context, submissionId: String, title: String, text: String, tag: String) {
        if (!canPost(context)) return
        ensureChannel(context)

        val pending = TaskStackBuilder.create(context)
            .addNextIntent(Intent(context, MainActivity::class.java))
            .addNextIntent(ItemStoryActivity.intent(context, submissionId))
            .getPendingIntent(
                "$tag$submissionId".hashCode(),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

        val notification = NotificationCompat.Builder(context, CHANNEL_PICKUPS)
            .setSmallIcon(R.drawable.ic_recycle)
            .setColor(ContextCompat.getColor(context, R.color.primary))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(tag, submissionId.hashCode(), notification)
        } catch (e: SecurityException) {
            // Permission was revoked between the check and notify(); nothing to do.
        }
    }
}

/**
 * Remembers the last stage seen for each submission (SharedPreferences) and posts a
 * notification when it changes: from the "admin/demo" button, the Firestore console, etc.
 * Called by the live Firestore listeners (app open) and StatusCheckWorker (app closed).
 */
object StatusNotifier {

    private const val PREFS = "submission_stages"
    private const val CANCELLED = -1

    @Synchronized
    fun process(context: Context, records: List<SubmissionRecord>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        for (r in records) {
            val current = if (r.isCancelled) CANCELLED else r.stage
            val known = if (prefs.contains(r.id)) prefs.getInt(r.id, current) else null
            // First time we see an item: just remember it. Cancelling is done by the user: no notification.
            if (known != null && known != current && current != CANCELLED) notifyChange(context, r)
            editor.putInt(r.id, current)

            // Completed outside the app (e.g. console edit): give the points once
            if (r.isCompleted && !r.pointsAwarded) SubmissionRepository.awardPointsIfNeeded(r.id)
        }
        editor.apply()
    }

    private fun notifyChange(context: Context, r: SubmissionRecord) {
        val (title, text) = when (r.stage) {
            SubmissionStages.PICKED_UP -> "Item picked up" to "Our pickup team collected your ${r.name}."
            SubmissionStages.AT_PARTNER -> "At our partner" to "Your ${r.name} arrived at ${r.partner}."
            SubmissionStages.COMPLETED ->
                "${r.route.doneLabel}! +${r.points} eco-points" to "Your ${r.name} was ${r.route.doneLabel.lowercase()}. Thanks for giving it a second life!"
            else -> "Status updated" to "${r.name}: ${r.status}"
        }
        Notifications.show(context, r.id, title, text, tag = "status")
    }
}
