package org.disasterrelieveassistant.sync.engine

/**
 * Wanneer een transport (Wi-Fi Aware) zich opnieuw koppelt (change aware-per-peer-recovery, design D1): na [threshold]
 * opeenvolgende mislukkingen naar dezelfde peer, of na [threshold] mislukte antwoorden als responder, maar hooguit eens
 * per [cooldownMs] en nooit zolang er een verbinding open is.
 */
class ReattachPolicy(
    private val threshold: Int = 3,
    private val cooldownMs: Long = 5 * 60_000L,
) {
    private val peerFailures = HashMap<String, Int>()
    private var replyFailures = 0
    private var lastReattach: Long? = null

    @Synchronized
    fun connectFailed(peer: String, now: Long, openConnections: Int): Boolean {
        val n = (peerFailures[peer] ?: 0) + 1
        peerFailures[peer] = n
        if (n < threshold || !allowed(now, openConnections)) return false
        peerFailures[peer] = 0
        lastReattach = now
        return true
    }

    @Synchronized
    fun connected(peer: String) {
        peerFailures.remove(peer)
    }

    @Synchronized
    fun replyFailed(now: Long, openConnections: Int): Boolean {
        replyFailures++
        if (replyFailures < threshold || !allowed(now, openConnections)) return false
        replyFailures = 0
        lastReattach = now
        return true
    }

    @Synchronized
    fun replyOk() {
        replyFailures = 0
    }

    /** Herkoppeling om een andere reden: telt mee voor de rustperiode. */
    @Synchronized
    fun reattached(now: Long) {
        lastReattach = now
    }

    private fun allowed(now: Long, openConnections: Int) =
        openConnections == 0 && lastReattach.let { it == null || now - it >= cooldownMs }
}
