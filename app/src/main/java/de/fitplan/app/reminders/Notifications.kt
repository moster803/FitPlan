package de.fitplan.app.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import de.fitplan.app.MainActivity
import de.fitplan.app.R
import de.fitplan.app.core.logic.AlarmKind
import de.fitplan.app.core.logic.daysLeft
import de.fitplan.app.core.logic.estimatedMinutes
import de.fitplan.app.core.model.AppData
import de.fitplan.app.core.model.IntakeHint
import de.fitplan.app.core.model.ReminderSound
import de.fitplan.app.core.model.Settings
import de.fitplan.app.core.model.Supplement
import de.fitplan.app.core.model.TimeSlot
import de.fitplan.app.core.model.WorkoutPlan
import de.fitplan.app.ui.common.label
import java.time.LocalDate

class Notifications(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)
    private val system = context.getSystemService(NotificationManager::class.java)
    private val prefs = context.getSharedPreferences("notification_channels", Context.MODE_PRIVATE)

    /** Beim Start: Kanäle mit dem zuletzt eingestellten Ton anlegen, bis die Daten geladen sind. */
    fun createChannels() {
        system.createNotificationChannel(
            NotificationChannel(CHANNEL_STOCK, context.getString(R.string.channel_stock), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.channel_stock_desc)
            },
        )
        val workout = prefs.getString(KEY_WORKOUT, null)
        val supplements = prefs.getString(KEY_SUPPLEMENTS, null)
        if (workout == null || supplements == null || system.getNotificationChannel(workout) == null || system.getNotificationChannel(supplements) == null) {
            applySound(Settings(), force = true)
        }
    }

    /**
     * Stellt den Erinnerungston ein. Android erlaubt nicht, den Ton eines bestehenden Kanals zu ändern;
     * deshalb bekommt jede Ton-Einstellung eigene Kanäle, und die alten werden entfernt.
     */
    @Synchronized
    fun applySound(settings: Settings, force: Boolean = false) {
        val uri = ReminderSounds.uri(context, settings)
        val key = buildString {
            append(settings.reminderSound.name.lowercase())
            if (settings.reminderSound == ReminderSound.CUSTOM) append('_').append(Integer.toHexString(uri.toString().hashCode()))
            append(if (settings.reminderAlarmVolume) "_laut" else "")
        }
        val workoutId = "${CHANNEL_WORKOUT}_$key"
        val supplementsId = "${CHANNEL_SUPPLEMENTS}_$key"
        val oldWorkout = prefs.getString(KEY_WORKOUT, null)
        val oldSupplements = prefs.getString(KEY_SUPPLEMENTS, null)
        if (!force && oldWorkout == workoutId && oldSupplements == supplementsId &&
            system.getNotificationChannel(workoutId) != null && system.getNotificationChannel(supplementsId) != null
        ) {
            return
        }
        val attributes = ReminderSounds.attributes(settings.reminderAlarmVolume)
        system.createNotificationChannels(
            listOf(
                NotificationChannel(workoutId, context.getString(R.string.channel_workout), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = context.getString(R.string.channel_workout_desc)
                    setSound(uri, attributes)
                },
                NotificationChannel(supplementsId, context.getString(R.string.channel_supplements), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = context.getString(R.string.channel_supplements_desc)
                    setSound(uri, attributes)
                },
            ),
        )
        // Alte Kanäle entfernen, auch die aus Versionen vor der Tonauswahl.
        (setOf(oldWorkout, oldSupplements, CHANNEL_WORKOUT, CHANNEL_SUPPLEMENTS) - setOf(workoutId, supplementsId))
            .filterNotNull()
            .forEach { system.deleteNotificationChannel(it) }
        prefs.edit { putString(KEY_WORKOUT, workoutId).putString(KEY_SUPPLEMENTS, supplementsId) }
    }

    private fun workoutChannel(): String = prefs.getString(KEY_WORKOUT, null) ?: CHANNEL_WORKOUT
    private fun supplementsChannel(): String = prefs.getString(KEY_SUPPLEMENTS, null) ?: CHANNEL_SUPPLEMENTS

    fun canPost(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return manager.areNotificationsEnabled()
    }

    /** Erinnerung an das Training von [plan] am Tag [date]. */
    fun showWorkout(data: AppData, plan: WorkoutPlan, followUp: Boolean, streak: Int, date: LocalDate) {
        val minutes = data.estimatedMinutes(plan)
        val title = if (followUp) {
            context.getString(R.string.notif_workout_followup_title)
        } else {
            context.getString(R.string.notif_workout_title, plan.emoji)
        }
        val text = buildString {
            append(context.getString(R.string.notif_workout_text, plan.name, minutes, plan.steps.size))
            if (streak > 0) append(" · ").append(context.getString(R.string.notif_streak, streak))
        }
        val open = activityIntent(MainActivity.OPEN_PLAYER, plan.id, requestCode = plan.id.hashCode())
        val kind = if (followUp) AlarmKind.WORKOUT_FOLLOW_UP else AlarmKind.WORKOUT
        applySound(data.settings)
        val notification = NotificationCompat.Builder(context, workoutChannel())
            .setSmallIcon(R.drawable.ic_stat_fitplan)
            .setColor(ContextCompat.getColor(context, R.color.brand))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.notif_action_start), open)
            .addAction(0, context.getString(R.string.notif_action_snooze), broadcast(ReminderReceiver.ACTION_SNOOZE, kind.name, plan.id))
            // Der Tag reist mit: „Schon erledigt“ am nächsten Morgen zählt für den Tag der Erinnerung.
            .addAction(0, context.getString(R.string.notif_action_done), broadcast(ReminderReceiver.ACTION_WORKOUT_DONE, kind.name, plan.id, date.toEpochDay()))
            .build()
        post(plan.id, WORKOUT_ID, notification)
    }

    fun showSupplements(slot: TimeSlot, supplements: List<Supplement>, date: LocalDate) {
        val names = supplements.joinToString { it.name }
        val inbox = NotificationCompat.InboxStyle()
        supplements.forEach { supplement ->
            val hint = if (supplement.hint == IntakeHint.ANY) "" else " · ${context.getString(supplement.hint.label)}"
            val dose = if (supplement.dose.isBlank()) "" else " (${supplement.dose})"
            inbox.addLine("${supplement.emoji} ${supplement.name}$dose$hint")
        }
        val title = context.getString(R.string.notif_supplements_title, context.getString(slot.label))
        inbox.setBigContentTitle(title)
        val notification = NotificationCompat.Builder(context, supplementsChannel())
            .setSmallIcon(R.drawable.ic_stat_fitplan)
            .setColor(ContextCompat.getColor(context, R.color.brand))
            .setContentTitle(title)
            .setContentText(names)
            .setStyle(inbox)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(activityIntent(MainActivity.OPEN_SUPPLEMENTS, null, requestCode = 2000 + slot.ordinal))
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.notif_action_take_all), broadcast(ReminderReceiver.ACTION_TAKE_ALL, slot.name, date.toEpochDay().toString()))
            .addAction(0, context.getString(R.string.notif_action_snooze), broadcast(ReminderReceiver.ACTION_SNOOZE, AlarmKind.SUPPLEMENT.name, slot.name))
            .build()
        post(null, supplementId(slot), notification)
    }

    fun showLowStock(supplement: Supplement) {
        val days = supplement.daysLeft() ?: return
        val notification = NotificationCompat.Builder(context, CHANNEL_STOCK)
            .setSmallIcon(R.drawable.ic_stat_fitplan)
            .setColor(ContextCompat.getColor(context, R.color.brand))
            .setContentTitle(context.getString(R.string.notif_stock_title, supplement.emoji, supplement.name))
            .setContentText(context.resources.getQuantityString(R.plurals.notif_stock_text, days, days))
            .setContentIntent(activityIntent(MainActivity.OPEN_SUPPLEMENTS, null, requestCode = 3000))
            .setAutoCancel(true)
            .build()
        post(supplement.id, STOCK_ID, notification)
    }

    fun showTest() {
        val notification = NotificationCompat.Builder(context, workoutChannel())
            .setSmallIcon(R.drawable.ic_stat_fitplan)
            .setColor(ContextCompat.getColor(context, R.color.brand))
            .setContentTitle(context.getString(R.string.notif_test_title))
            .setContentText(context.getString(R.string.notif_test_text))
            .setContentIntent(activityIntent(null, null, requestCode = 9999))
            .setAutoCancel(true)
            .build()
        post(null, TEST_ID, notification)
    }

    fun cancelWorkout(planId: String) = manager.cancel(planId, WORKOUT_ID)

    fun cancelSupplements(slot: TimeSlot) = manager.cancel(supplementId(slot))

    /** Pläne und Supplements unterscheiden sich über das Tag (ihre ID) – so können sich zwei Benachrichtigungen nie überschreiben. */
    private fun post(tag: String?, id: Int, notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        manager.notify(tag, id, notification)
    }

    private fun activityIntent(open: String?, planId: String?, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.EXTRA_OPEN, open)
            .putExtra(MainActivity.EXTRA_PLAN_ID, planId)
        return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun broadcast(action: String, kind: String, ref: String, epochDay: Long? = null): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(action)
            .setData("fitplan://action/$action/$kind/$ref".toUri())
            .putExtra(ReminderReceiver.EXTRA_KIND, kind)
            .putExtra(ReminderReceiver.EXTRA_REF, ref)
        if (epochDay != null) intent.putExtra(ReminderReceiver.EXTRA_DAY, epochDay)
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    companion object {
        const val CHANNEL_WORKOUT = "workout"
        const val CHANNEL_SUPPLEMENTS = "supplements"
        const val CHANNEL_STOCK = "stock"
        private const val KEY_WORKOUT = "workout_channel"
        private const val KEY_SUPPLEMENTS = "supplements_channel"
        private const val TEST_ID = 9999
        private const val WORKOUT_ID = 1000
        private const val STOCK_ID = 3000

        private fun supplementId(slot: TimeSlot) = 2000 + slot.ordinal
    }
}
