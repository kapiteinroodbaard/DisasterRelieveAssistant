package org.disasterrelieveassistant.sync

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.disasterrelieveassistant.core.event.ContactKind
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.PersonContact
import org.disasterrelieveassistant.core.event.PersonHealthSet
import org.disasterrelieveassistant.data.Repository

/** "Ik ben in orde" vanuit de notificatie "Hoe gaat het met jou?": gezond en zelf contact, zonder de app te openen. */
class SelfStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repo = Repository.get(context)
        val me = repo.me ?: return
        repo.state.value.personOf(me)?.let { mine ->
            repo.emit(PersonHealthSet(mine.id, Health.HEALTHY))
            repo.emit(PersonContact(mine.id, ContactKind.SELF))
        }
        context.getSystemService(NotificationManager::class.java).cancel(DeploymentService.SELF_NOTIF_ID)
    }
}
