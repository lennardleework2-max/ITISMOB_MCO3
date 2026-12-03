package com.trashtotreasure.app.notify

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.FirebaseFirestore
import com.trashtotreasure.app.data.ImpactRepository
import com.trashtotreasure.app.data.PickupSlots
import com.trashtotreasure.app.data.SubmissionRecord
import com.trashtotreasure.app.data.SubmissionStages
import com.trashtotreasure.app.data.UserRepository
import java.util.Date
import java.util.concurrent.TimeUnit

/** "Your pickup is tomorrow" notification, scheduled for 6:00 PM the day before. */
class PickupReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val id = inputData.getString(KEY_ID) ?: return Result.success()
        val name = inputData.getString(KEY_NAME) ?: "your item"
        val date = inputData.getString(KEY_DATE) ?: "tomorrow"
        val time = inputData.getString(KEY_TIME) ?: ""

        // Skip the reminder if the pickup was cancelled or already happened
        try {
            val doc = Tasks.await(
                FirebaseFirestore.getInstance().collection(ImpactRepository.SUBMISSIONS).document(id).get(),
                20, TimeUnit.SECONDS
            )
            val record = SubmissionRecord.from(doc)
            if (record == null || record.isCancelled || record.stage >= SubmissionStages.PICKED_UP) {
                return Result.success()
            }
        } catch (e: Exception) {
            // Offline: still remind (better than missing the pickup)
        }

        Notifications.show(
            applicationContext, id,
            title = "Pickup tomorrow",
            text = "We'll pick up your $name on $date, $time. Please have it ready.",
            tag = "reminder"
        )
        return Result.success()
    }

    companion object {
        private const val KEY_ID = "id"
        private const val KEY_NAME = "name"
        private const val KEY_DATE = "date"
        private const val KEY_TIME = "time"

        private fun workName(id: String) = "pickup-reminder-$id"

        /** Schedules the reminder; does nothing if 6 PM the day before has already passed. */
        fun schedule(context: Context, id: String, name: String, dateLabel: String, timeLabel: String, pickupStart: Date) {
            val delay = PickupSlots.reminderTime(pickupStart).time - System.currentTimeMillis()
            if (delay <= 0) return
            val request = OneTimeWorkRequestBuilder<PickupReminderWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(KEY_ID to id, KEY_NAME to name, KEY_DATE to dateLabel, KEY_TIME to timeLabel))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(workName(id), ExistingWorkPolicy.REPLACE, request)
        }

        fun cancel(context: Context, id: String) {
            WorkManager.getInstance(context).cancelUniqueWork(workName(id))
        }
    }
}

/**
 * Checks the user's submissions every 15 minutes (the WorkManager minimum) while the app is
 * closed, and notifies about stage changes (see StatusNotifier).
 */
class StatusCheckWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val uid = UserRepository.currentUid ?: return Result.success()
        return try {
            val snapshot = Tasks.await(
                FirebaseFirestore.getInstance().collection(ImpactRepository.SUBMISSIONS)
                    .whereEqualTo("userId", uid).get(),
                30, TimeUnit.SECONDS
            )
            StatusNotifier.process(applicationContext, snapshot.documents.mapNotNull { SubmissionRecord.from(it) })
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val NAME = "submission-status-check"

        /** Safe to call often: KEEP leaves an already scheduled check alone. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<StatusCheckWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
