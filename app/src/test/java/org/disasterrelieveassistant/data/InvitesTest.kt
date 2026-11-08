package org.disasterrelieveassistant.data

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.Hlc
import org.disasterrelieveassistant.core.event.MemberAdded
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class InvitesTest {
    private val admin = Identity.generate()
    private val added = Event.create(admin, Hlc(1000, 0), MemberAdded("nieuw", "Ria"))

    @Test
    fun `uitnodiging zonder voorstel`() {
        val code = Invites.parseJoin(Invites.joinCode(Invites.JoinCode("c", "Stadje", "k", added)))
        assertNotNull(code)
        assertNull(code!!.suggestedPerson)
    }

    @Test
    fun `uitnodiging met voorstel`() {
        val hint = Invites.PersonHint("ria", "Ria Jansen", "Kerkstraat 4", listOf("Piet Jansen"))
        val code = Invites.parseJoin(Invites.joinCode(Invites.JoinCode("c", "Stadje", "k", added, hint)))
        assertEquals(hint, code!!.suggestedPerson)
        assertEquals(hint, Invites.decodeHint(Invites.encodeHint(hint)))
    }

    @Test
    fun `oude uitnodiging zonder het veld blijft leesbaar`() {
        // Zoals 2.8 hem maakt: zonder suggestedPerson in de JSON.
        val old = Invites.joinCode(Invites.JoinCode("c", "Stadje", "k", added)).let { Invites.parseJoin(it) }
        assertEquals("Stadje", old!!.communityName)
    }
}
