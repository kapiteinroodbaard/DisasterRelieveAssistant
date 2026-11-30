package org.disasterrelieveassistant.sync

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.disasterrelieveassistant.core.event.TaskCompleted
import org.disasterrelieveassistant.core.event.TaskUpdatePosted
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.ui.newId
import org.disasterrelieveassistant.core.i18n.tr

/**
 * "Nog bezig" of "Klaar" vanuit de melding "Hoe gaat het met je taak?", zonder de app te openen. "Nog bezig" is een
 * gewoon bericht bij de taak, zodat ook oudere versies het zien en de taak weer als actief geldt.
 */
class TaskStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(EXTRA_TASK) ?: return
        val repo = Repository.get(context)
        val me = repo.me ?: return
        val task = repo.state.value.tasks[taskId]
        if (task != null && me in task.helpers && task.completedAt == null) {
            when (intent.action) {
                ACTION_BUSY -> repo.emit(TaskUpdatePosted(taskId, newId(), tr("Nog bezig")))
                ACTION_DONE -> repo.emit(TaskCompleted(taskId))
            }
        }
        context.getSystemService(NotificationManager::class.java).cancel(notifId(taskId))
    }

    companion object {
        const val ACTION_BUSY = "org.disasterrelieveassistant.TASK_BUSY"
        const val ACTION_DONE = "org.disasterrelieveassistant.TASK_DONE"
        private const val EXTRA_TASK = "task_id"

        fun notifId(taskId: String) = "quiet:$taskId".hashCode()

        fun intent(context: Context, taskId: String, action: String): PendingIntent = PendingIntent.getBroadcast(
            context, "$action:$taskId".hashCode(),
            Intent(context, TaskStatusReceiver::class.java).setAction(action).putExtra(EXTRA_TASK, taskId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
