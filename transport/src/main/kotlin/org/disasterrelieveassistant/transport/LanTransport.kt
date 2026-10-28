package org.disasterrelieveassistant.transport

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.disasterrelieveassistant.sync.engine.PeerAdvert
import org.disasterrelieveassistant.sync.engine.Transport
import org.disasterrelieveassistant.sync.engine.TransportKind
import org.disasterrelieveassistant.sync.engine.TransportListener
import org.disasterrelieveassistant.sync.net.Connection
import org.disasterrelieveassistant.sync.net.StreamConnection
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/**
 * Synchronisatie via een gewoon wifi-netwerk, ook zonder internet (design D4, spec peer-sync).
 *
 * - Data: TCP op een vaste poort ([TCP_PORT], terugval op een vrije poort).
 * - Vinden: een UDP-broadcast-baken elke paar seconden (snel, draagt de actuele digest) én mDNS/NSD als tweede weg.
 * - Uitwijkpad bij client-isolatie of geblokkeerde broadcast/multicast: [addManualPeer] met IP en poort uit een QR-code.
 */
class LanTransport(
    private val context: Context,
    private val communityTag: String,
    private val log: (String) -> Unit = {},
) : Transport {
    override val kind = TransportKind.LAN
    override val isAvailable = true

    private var listener: TransportListener? = null
    private var server: ServerSocket? = null
    private var beaconSocket: DatagramSocket? = null
    @Volatile private var running = false
    @Volatile private var discovering = false
    @Volatile private var nodeTag = ""
    @Volatile private var digest = ""
    private val manualPeers = ConcurrentHashMap<String, Int>()
    private val nsd by lazy { context.getSystemService(NsdManager::class.java) }
    private var nsdRegistration: NsdManager.RegistrationListener? = null
    private var nsdDiscovery: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    val port: Int get() = server?.localPort ?: 0

    override fun start(listener: TransportListener) {
        if (running) return
        this.listener = listener
        running = true
        val srv = runCatching { ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress(TCP_PORT)) } }
            .getOrElse { ServerSocket(0) }
        server = srv
        thread(name = "lan-accept", isDaemon = true) {
            while (running) {
                val s = runCatching { srv.accept() }.getOrNull() ?: break
                s.tcpNoDelay = true
                listener.onIncoming(socketConnection(s), kind)
            }
        }
        multicastLock = runCatching {
            context.applicationContext.getSystemService(WifiManager::class.java)
                .createMulticastLock("dra-lan").apply { setReferenceCounted(false); acquire() }
        }.getOrNull()
        startBeacon()
        registerNsd()
    }

    override fun stop() {
        running = false
        runCatching { server?.close() }
        runCatching { beaconSocket?.close() }
        runCatching { nsdRegistration?.let { nsd.unregisterService(it) } }
        runCatching { nsdDiscovery?.let { nsd.stopServiceDiscovery(it) } }
        nsdRegistration = null; nsdDiscovery = null
        runCatching { multicastLock?.release() }
        listener = null
    }

    override fun setDiscovery(enabled: Boolean) {
        if (enabled == discovering) return
        discovering = enabled
        if (enabled) startNsdDiscovery() else runCatching { nsdDiscovery?.let { nsd.stopServiceDiscovery(it) }; nsdDiscovery = null }
    }

    override fun updateAdvert(nodeTag: String, digest: String) {
        val changedNode = nodeTag != this.nodeTag
        this.nodeTag = nodeTag
        this.digest = digest
        if (changedNode && running) registerNsd()
    }

    /** Peer die via een netwerk-QR is opgegeven. */
    fun addManualPeer(host: String, port: Int) {
        manualPeers[host] = port
    }

    override suspend fun connect(advert: PeerAdvert): Connection = withContext(Dispatchers.IO) {
        val (host, port) = advert.address.split(":").let { it[0] to it[1].toInt() }
        val s = Socket()
        s.connect(InetSocketAddress(host, port), 5_000)
        s.tcpNoDelay = true
        socketConnection(s)
    }

    private fun socketConnection(s: Socket) =
        StreamConnection("LAN ${s.inetAddress.hostAddress}", s.getInputStream(), s.getOutputStream()) { s.close() }

    // --- UDP-baken ---

    private fun startBeacon() {
        val sock = runCatching {
            DatagramSocket(null).apply { reuseAddress = true; broadcast = true; bind(InetSocketAddress(BEACON_PORT)) }
        }.getOrElse { log("baken: poort bezet (${it.message})"); return }
        beaconSocket = sock
        thread(name = "lan-beacon-rx", isDaemon = true) {
            val buf = ByteArray(512)
            while (running) {
                val p = DatagramPacket(buf, buf.size)
                runCatching { sock.receive(p) }.getOrNull() ?: break
                val parts = String(p.data, 0, p.length).split("|")
                // DRA1|community|node|digest|port
                if (parts.size != 5 || parts[0] != "DRA1" || parts[1] != communityTag || parts[2] == nodeTag) continue
                if (!discovering) continue
                val host = p.address.hostAddress ?: continue
                listener?.onPeerSeen(PeerAdvert(parts[2], parts[3], kind, "$host:${parts[4]}", System.currentTimeMillis()))
            }
        }
        thread(name = "lan-beacon-tx", isDaemon = true) {
            while (running) {
                if (nodeTag.isNotEmpty()) {
                    val msg = "DRA1|$communityTag|$nodeTag|$digest|$port".toByteArray()
                    broadcastAddresses().forEach { addr ->
                        runCatching { sock.send(DatagramPacket(msg, msg.size, addr, BEACON_PORT)) }
                    }
                    manualPeers.forEach { (host, port) ->
                        if (discovering) listener?.onPeerSeen(PeerAdvert("manual-$host", "?", kind, "$host:$port", System.currentTimeMillis()))
                    }
                }
                Thread.sleep(BEACON_INTERVAL_MS)
            }
        }
    }

    private fun broadcastAddresses(): List<InetAddress> =
        runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.interfaceAddresses }
                .mapNotNull { it.broadcast }
        }.getOrDefault(emptyList()).ifEmpty { listOf(InetAddress.getByName("255.255.255.255")) }

    // --- mDNS / NSD ---

    private fun registerNsd() {
        if (nodeTag.isEmpty() || server == null) return
        runCatching { nsdRegistration?.let { nsd.unregisterService(it) } }
        val info = NsdServiceInfo().apply {
            serviceName = "dra-$communityTag-$nodeTag"
            serviceType = SERVICE_TYPE
            port = this@LanTransport.port
        }
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(i: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(i: NsdServiceInfo, e: Int) = log("NSD registratie mislukt: $e")
            override fun onServiceUnregistered(i: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(i: NsdServiceInfo, e: Int) = Unit
        }
        nsdRegistration = l
        runCatching { nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, l) }
    }

    private fun startNsdDiscovery() {
        if (nsdDiscovery != null) return
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(t: String) = Unit
            override fun onDiscoveryStopped(t: String) = Unit
            override fun onStartDiscoveryFailed(t: String, e: Int) { nsdDiscovery = null }
            override fun onStopDiscoveryFailed(t: String, e: Int) = Unit
            override fun onServiceLost(i: NsdServiceInfo) = Unit
            override fun onServiceFound(i: NsdServiceInfo) {
                val parts = i.serviceName.split("-")
                if (parts.size != 3 || parts[1] != communityTag || parts[2] == nodeTag) return
                @Suppress("DEPRECATION")
                runCatching {
                    nsd.resolveService(i, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(s: NsdServiceInfo, e: Int) = Unit
                        override fun onServiceResolved(s: NsdServiceInfo) {
                            val host = s.host?.hostAddress ?: return
                            if (s.host !is Inet4Address) return
                            // Digest onbekend via NSD: "?" zorgt dat de peer als kandidaat telt; het baken geeft de echte.
                            listener?.onPeerSeen(PeerAdvert(parts[2], "?", kind, "$host:${s.port}", System.currentTimeMillis()))
                        }
                    })
                }
            }
        }
        nsdDiscovery = l
        runCatching { nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, l) }.onFailure { nsdDiscovery = null }
    }

    companion object {
        const val TCP_PORT = 47811
        const val BEACON_PORT = 47812
        const val BEACON_INTERVAL_MS = 3_000L
        const val SERVICE_TYPE = "_dra._tcp."

        /** Namen van de actieve netwerkinterfaces met een IPv4-adres; voor [hotspotAddress]. */
        fun interfaceNames(): Set<String> =
            runCatching {
                NetworkInterface.getNetworkInterfaces().toList()
                    .filter { i -> i.isUp && !i.isLoopback && i.inetAddresses.toList().any { it is Inet4Address } }
                    .map { it.name }.toSet()
            }.getOrDefault(emptySet())

        /**
         * Adres van de eigen hotspot (LocalOnlyHotspot). De interface heet per toestel anders (ap0, swlan0, softap0,
         * wlan1, wlan2 op een Pixel 9) en het adres eindigt niet altijd op .1. Daarom eerst een interface die er
         * vóór het starten ([before], leeg als er toen geen netwerk was) nog niet was, dan bekende namen, dan een adres op .1.
         */
        fun hotspotAddress(before: Set<String>? = null): String? =
            runCatching {
                val ifaces = NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }
                fun v4(i: NetworkInterface) = i.inetAddresses.toList().filterIsInstance<Inet4Address>().mapNotNull { it.hostAddress }
                val added = if (before == null) emptyList() else ifaces.filter { it.name !in before }.flatMap(::v4)
                val named = ifaces.filter { i -> listOf("ap", "swlan", "softap", "wlan1", "wigig").any { i.name.startsWith(it) } }.flatMap(::v4)
                added.firstOrNull() ?: named.firstOrNull() ?: ifaces.flatMap(::v4).firstOrNull { it.endsWith(".1") }
            }.getOrNull()

        /** IPv4-adressen van dit toestel op lokale netwerken, voor de netwerk-QR. */
        fun localAddresses(): List<String> =
            runCatching {
                NetworkInterface.getNetworkInterfaces().toList()
                    .filter { it.isUp && !it.isLoopback }
                    .sortedBy { if (it.name.startsWith("wlan")) 0 else if (it.name.startsWith("ap") || it.name.startsWith("swlan")) 1 else 2 }
                    .flatMap { it.inetAddresses.toList() }
                    .filterIsInstance<Inet4Address>()
                    .mapNotNull { it.hostAddress }
            }.getOrDefault(emptyList())
    }
}
