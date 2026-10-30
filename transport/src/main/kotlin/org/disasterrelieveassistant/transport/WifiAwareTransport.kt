package org.disasterrelieveassistant.transport

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.aware.AttachCallback
import android.net.wifi.aware.DiscoverySessionCallback
import android.net.wifi.aware.PeerHandle
import android.net.wifi.aware.PublishConfig
import android.net.wifi.aware.PublishDiscoverySession
import android.net.wifi.aware.SubscribeConfig
import android.net.wifi.aware.SubscribeDiscoverySession
import android.net.wifi.aware.WifiAwareManager
import android.net.wifi.aware.WifiAwareNetworkInfo
import android.net.wifi.aware.WifiAwareNetworkSpecifier
import android.net.wifi.aware.WifiAwareSession
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.disasterrelieveassistant.core.crypto.hexToBytes
import org.disasterrelieveassistant.core.crypto.toHex
import org.disasterrelieveassistant.sync.engine.AwareRoles
import org.disasterrelieveassistant.sync.engine.PeerAdvert
import org.disasterrelieveassistant.sync.engine.Transport
import org.disasterrelieveassistant.sync.engine.TransportKind
import org.disasterrelieveassistant.sync.engine.TransportListener
import org.disasterrelieveassistant.sync.net.Connection
import org.disasterrelieveassistant.sync.net.ConnectionClosed
import org.disasterrelieveassistant.sync.net.StreamConnection
import java.net.Inet6Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * Wi-Fi Aware (NAN): toestellen vinden elkaar en maken een directe wifi-verbinding zonder router (design D4).
 *
 * Elk toestel publiceert én abonneert op dienst "dra". De service-info draagt community-tag, node-tag en digest.
 * Verbinden (change fix-wifi-aware-sync): alleen het toestel met de laagste node-tag start ([AwareRoles]). Het stuurt
 * via zijn abonnement "C"; de ontvanger opent een serversocket, vraagt het Aware-datapad aan als responder en
 * antwoordt "R". Pas daarna vraagt de initiatiefnemer het datapad aan als initiator (zonder "R" na [READY_TIMEOUT_MS]
 * toch, voor oudere versies) en verbindt via TCP over het link-local IPv6-adres. De PSK wordt afgeleid van de
 * community-tag-sleutel. Aware meldt een peer maar één keer; bekende peers worden daarom periodiek opnieuw gemeld, en
 * een toestel met een hogere tag stuurt bij een nieuwe digest "P" naar de peers die hem bellen.
 */
@SuppressLint("MissingPermission")
class WifiAwareTransport(
    private val context: Context,
    private val communityTag: String,
    private val passphrase: String,
    private val log: (String) -> Unit = {},
) : Transport {
    override val kind = TransportKind.WIFI_AWARE

    private val manager: WifiAwareManager? =
        if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_AWARE)) context.getSystemService(WifiAwareManager::class.java) else null
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    override val isAvailable: Boolean
        get() = manager?.isAvailable == true && Permissions.hasWifiAware(context)

    private val handlerThread = HandlerThread("wifi-aware").apply { start() }
    private val handler = Handler(handlerThread.looper)
    private var listener: TransportListener? = null
    private var session: WifiAwareSession? = null
    private var publish: PublishDiscoverySession? = null
    private var subscribe: SubscribeDiscoverySession? = null
    @Volatile private var discovering = false
    private var nodeTag = ""
    private var digest = ""
    private var published = ""
    private val tagPrefix = communityTag.take(8)

    /** Peers die het abonnement meldde (alleen die wij zelf mogen bellen), per node-tag. */
    private class KnownPeer(val handle: PeerHandle, val digest: String, val discoveredAt: Long)
    private val known = HashMap<String, KnownPeer>() // alleen op de Aware-handler

    /** Peers met een lagere tag (die ons bellen), per node-tag: krijgen "P" als onze digest verandert. */
    private val callers = HashMap<String, PeerHandle>() // alleen op de Aware-handler

    /** Initiator: wachten op "R" per peer (handle van het abonnement). */
    private val readyWaiters = ConcurrentHashMap<PeerHandle, CompletableDeferred<Unit>>()

    /** Responder: hooguit één openstaande aanvraag per peer (handle van de publicatie). */
    private val responders = ConcurrentHashMap<PeerHandle, ServerSocket>()

    private val refresh = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            // Vanaf Android 12 meldt Aware een verdwenen peer (onServiceLost); daarvoor een grens zonder nieuwe melding.
            if (Build.VERSION.SDK_INT < 31) known.entries.removeAll { now - it.value.discoveredAt > KNOWN_MAX_AGE_MS }
            known.forEach { (node, k) -> listener?.onPeerSeen(PeerAdvert(node, k.digest, kind, "aware:$node", now, k.handle)) }
            handler.postDelayed(this, REFRESH_MS)
        }
    }

    /** Opeenvolgende mislukte verbindingen; bij [REATTACH_AFTER] wordt Aware opnieuw gekoppeld (design D7). */
    private val failures = AtomicInteger()

    override fun start(listener: TransportListener) {
        this.listener = listener
        attach()
    }

    private fun attach() {
        val m = manager ?: return
        m.attach(object : AttachCallback() {
            override fun onAttached(s: WifiAwareSession) {
                session = s
                startPublish()
                if (discovering) startSubscribe()
            }

            override fun onAttachFailed() = log("Wi-Fi Aware koppelen mislukt")
        }, handler)
    }

    override fun stop() {
        detach()
        listener = null
    }

    private fun detach() {
        handler.removeCallbacks(refresh)
        handler.post { known.clear(); callers.clear() }
        readyWaiters.values.forEach { it.cancel() }
        readyWaiters.clear()
        responders.values.forEach { runCatching { it.close() } }
        responders.clear()
        runCatching { publish?.close() }
        runCatching { subscribe?.close() }
        runCatching { session?.close() }
        publish = null; subscribe = null; session = null
        published = ""
    }

    /**
     * Zelfherstel: peer-handles worden ongeldig als Aware zijn MAC-adres wisselt, en dan mislukt elke poging. Opnieuw
     * koppelen geeft nieuwe sessies en een verse ontdekking, zoals een herstart van de inzet.
     */
    private fun reattach() {
        if (listener == null) return
        log("Wi-Fi Aware: opnieuw koppelen na $REATTACH_AFTER mislukte pogingen")
        detach()
        handler.post { attach() }
    }

    override fun setDiscovery(enabled: Boolean) {
        if (enabled == discovering) return
        discovering = enabled
        handler.post {
            if (enabled) startSubscribe() else {
                runCatching { subscribe?.close() }; subscribe = null
                known.clear(); callers.clear(); handler.removeCallbacks(refresh)
            }
        }
    }

    override fun updateAdvert(nodeTag: String, digest: String) {
        this.nodeTag = nodeTag
        this.digest = digest
        handler.post {
            val info = "$nodeTag$digest"
            if (info != published) {
                published = info
                publish?.updatePublish(publishConfig())
                // Een nieuwe advertentie bereikt de peer soms pas na minuten; peers die ons bellen direct laten weten.
                val sub = subscribe
                if (sub != null) callers.values.forEach { peer ->
                    runCatching { sub.sendMessage(peer, 0, (POKE_MSG + nodeTag.take(16) + digest.take(12)).toByteArray()) }
                }
            }
        }
    }

    private fun serviceInfo(): ByteArray =
        ByteBuffer.allocate(18)
            .put(tagPrefix.hexToBytes())
            .put(nodeTag.take(16).padEnd(16, '0').hexToBytes())
            .put(digest.take(12).padEnd(12, '0').hexToBytes())
            .array()

    private fun publishConfig() = PublishConfig.Builder()
        .setServiceName(SERVICE)
        .setServiceSpecificInfo(serviceInfo())
        .build()

    private fun startPublish() {
        val s = session ?: return
        s.publish(publishConfig(), object : DiscoverySessionCallback() {
            override fun onPublishStarted(p: PublishDiscoverySession) {
                publish = p
                published = "$nodeTag$digest"
            }
            override fun onMessageReceived(peer: PeerHandle, message: ByteArray) {
                val text = String(message)
                when {
                    text == CONNECT_MSG -> respond(peer)
                    text.startsWith(POKE_MSG) && text.length >= 1 + 16 + 12 -> onPoke(text.substring(1, 17), text.substring(17, 29))
                }
            }
            override fun onMessageSendFailed(messageId: Int) = log("Wi-Fi Aware: antwoord niet verzonden")
            override fun onSessionTerminated() { log("Wi-Fi Aware: publicatie beëindigd"); publish = null }
        }, handler)
    }

    private fun startSubscribe() {
        val s = session ?: return
        if (subscribe != null) return
        s.subscribe(SubscribeConfig.Builder().setServiceName(SERVICE).build(), object : DiscoverySessionCallback() {
            override fun onSubscribeStarted(sub: SubscribeDiscoverySession) {
                subscribe = sub
                handler.removeCallbacks(refresh)
                handler.postDelayed(refresh, REFRESH_MS)
            }

            override fun onServiceDiscovered(peer: PeerHandle, ssi: ByteArray, filter: MutableList<ByteArray>?) {
                if (ssi.size < 18) return
                val buf = ByteBuffer.wrap(ssi)
                val tag = ByteArray(4).also { buf.get(it) }.toHex()
                if (tag != tagPrefix) return
                val node = ByteArray(8).also { buf.get(it) }.toHex()
                val dig = ByteArray(6).also { buf.get(it) }.toHex()
                val own = nodeTag.take(16)
                if (node == own) return
                // Alleen peers die wij bellen als kandidaat; de peer met de lagere tag belt ons zelf.
                if (!AwareRoles.initiates(own, node)) {
                    if (callers.put(node, peer) != peer) log("Wi-Fi Aware: $node gezien (belt ons)")
                    return
                }
                val now = System.currentTimeMillis()
                if (known[node]?.handle != peer) log("Wi-Fi Aware: $node gezien (wij bellen)")
                known[node] = KnownPeer(peer, dig, now)
                listener?.onPeerSeen(PeerAdvert(node, dig, kind, "aware:$node", now, peer))
            }

            override fun onServiceLost(peer: PeerHandle, reason: Int) {
                log("Wi-Fi Aware: peer verdwenen ($reason)")
                known.entries.removeAll { it.value.handle == peer }
                callers.entries.removeAll { it.value == peer }
            }

            override fun onMessageReceived(peer: PeerHandle, message: ByteArray) {
                if (String(message) == READY_MSG) readyWaiters.remove(peer)?.complete(Unit)
            }

            override fun onMessageSendFailed(messageId: Int) = log("Wi-Fi Aware: bericht niet verzonden")
            override fun onSessionTerminated() {
                log("Wi-Fi Aware: abonnement beëindigd")
                subscribe = null; known.clear(); callers.clear()
            }
        }, handler)
    }

    /**
     * Datapad pas na [LINGER_MS] vrijgeven: wie als eerste klaar is, breekt anders de verbinding af terwijl de ander de
     * sessie nog afsluit ("Software caused connection abort").
     */
    private fun releaseLater(cb: ConnectivityManager.NetworkCallback) {
        handler.postDelayed({ runCatching { connectivity.unregisterNetworkCallback(cb) } }, LINGER_MS)
    }

    /** Een peer die wij bellen meldt een nieuwe digest: meteen doorgeven, dan belt de engine bij de volgende ronde. */
    private fun onPoke(node: String, digest: String) {
        val k = known[node] ?: return
        known[node] = KnownPeer(k.handle, digest, k.discoveredAt)
        listener?.onPeerSeen(PeerAdvert(node, digest, kind, "aware:$node", System.currentTimeMillis(), k.handle))
    }

    /**
     * Responder: serversocket openen en het datapad voor deze peer aanvragen, en dan "R" antwoorden. Een herhaalde "C"
     * van dezelfde peer hergebruikt de openstaande aanvraag.
     */
    private fun respond(peer: PeerHandle) {
        val p = publish ?: return
        if (responders.containsKey(peer)) {
            runCatching { p.sendMessage(peer, 0, READY_MSG.toByteArray()) }
            return
        }
        val server = ServerSocket(0)
        responders[peer] = server
        val spec = WifiAwareNetworkSpecifier.Builder(p, peer)
            .setPskPassphrase(passphrase)
            .setPort(server.localPort)
            .build()
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI_AWARE).setNetworkSpecifier(spec).build()
        val cb = object : ConnectivityManager.NetworkCallback() {}
        connectivity.requestNetwork(request, cb)
        runCatching { p.sendMessage(peer, 0, READY_MSG.toByteArray()) }
        thread(name = "aware-accept", isDaemon = true) {
            try {
                server.soTimeout = 30_000
                val s = server.accept()
                listener?.onIncoming(StreamConnection("Wi-Fi Aware", s.getInputStream(), s.getOutputStream()) {
                    s.close(); releaseLater(cb)
                }, kind)
            } catch (e: Exception) {
                runCatching { connectivity.unregisterNetworkCallback(cb) }
            } finally {
                responders.remove(peer, server)
                runCatching { server.close() }
            }
        }
    }

    override suspend fun connect(advert: PeerAdvert): Connection {
        val sub = subscribe ?: throw ConnectionClosed("Wi-Fi Aware niet actief")
        val peer = advert.handle as? PeerHandle ?: throw ConnectionClosed("geen Aware-peer")
        // Eerst moet de responder zijn aanvraag hebben klaarstaan; anders weigert het framework ons datapad.
        val ready = CompletableDeferred<Unit>()
        readyWaiters[peer] = ready
        sub.sendMessage(peer, 0, CONNECT_MSG.toByteArray())
        val confirmed = withTimeoutOrNull(READY_TIMEOUT_MS) { ready.await() } != null
        readyWaiters.remove(peer, ready)
        if (!confirmed) log("Wi-Fi Aware: geen antwoord van ${advert.nodeTag}, toch verbinden")
        val spec = WifiAwareNetworkSpecifier.Builder(sub, peer).setPskPassphrase(passphrase).build()
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI_AWARE).setNetworkSpecifier(spec).build()
        val path = CompletableDeferred<Pair<Network, WifiAwareNetworkInfo>>()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                val info = caps.transportInfo as? WifiAwareNetworkInfo ?: return
                if (info.peerIpv6Addr != null && info.port > 0) path.complete(network to info)
            }

            override fun onUnavailable() { path.completeExceptionally(ConnectionClosed("Aware-datapad niet beschikbaar")) }
        }
        connectivity.requestNetwork(request, cb)
        return try {
            val (network, info) = withTimeout(15_000) { path.await() }
            failures.set(0)
            withContext(Dispatchers.IO) {
                // Link-local adres heeft de interface (scope) nodig, anders EINVAL bij connect.
                val ifName = connectivity.getLinkProperties(network)?.interfaceName
                val raw = info.peerIpv6Addr as Inet6Address
                val address = ifName?.let { NetworkInterface.getByName(it) }
                    ?.let { Inet6Address.getByAddress(null, raw.address, it) } ?: raw
                val socket: Socket = network.socketFactory.createSocket()
                socket.connect(InetSocketAddress(address, info.port), 5_000)
                StreamConnection("Wi-Fi Aware", socket.getInputStream(), socket.getOutputStream()) {
                    socket.close(); releaseLater(cb)
                }
            }
        } catch (e: Exception) {
            runCatching { connectivity.unregisterNetworkCallback(cb) }
            if (failures.incrementAndGet() >= REATTACH_AFTER) {
                failures.set(0)
                handler.post { reattach() }
            }
            throw e
        }
    }

    companion object {
        const val SERVICE = "dra"
        private const val CONNECT_MSG = "C"
        private const val READY_MSG = "R"
        /** "P" + node-tag (16 hex) + digest (12 hex): onze data is veranderd. */
        private const val POKE_MSG = "P"
        private const val READY_TIMEOUT_MS = 8_000L
        private const val REFRESH_MS = 30_000L
        private const val LINGER_MS = 3_000L
        private const val REATTACH_AFTER = 3
        private const val KNOWN_MAX_AGE_MS = 10 * 60_000L
    }
}
