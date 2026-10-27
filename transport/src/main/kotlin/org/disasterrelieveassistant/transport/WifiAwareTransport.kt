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
import android.os.Handler
import android.os.HandlerThread
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.disasterrelieveassistant.core.crypto.hexToBytes
import org.disasterrelieveassistant.core.crypto.toHex
import org.disasterrelieveassistant.sync.engine.PeerAdvert
import org.disasterrelieveassistant.sync.engine.Transport
import org.disasterrelieveassistant.sync.engine.TransportKind
import org.disasterrelieveassistant.sync.engine.TransportListener
import org.disasterrelieveassistant.sync.net.Connection
import org.disasterrelieveassistant.sync.net.ConnectionClosed
import org.disasterrelieveassistant.sync.net.StreamConnection
import java.net.Inet6Address
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import kotlin.concurrent.thread

/**
 * Wi-Fi Aware (NAN): toestellen vinden elkaar en maken een directe wifi-verbinding zonder router (design D4).
 *
 * Elk toestel publiceert én abonneert op dienst "dra". De service-info draagt community-tag, node-tag en digest.
 * Verbinden: de initiatiefnemer stuurt via zijn abonnement een bericht; de ontvanger opent een serversocket en
 * vraagt het Aware-datapad aan als responder; de initiatiefnemer vraagt het datapad aan als initiator en verbindt
 * via TCP over het link-local IPv6-adres. De PSK wordt afgeleid van de community-tag-sleutel.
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

    override fun start(listener: TransportListener) {
        val m = manager ?: return
        this.listener = listener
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
        runCatching { publish?.close() }
        runCatching { subscribe?.close() }
        runCatching { session?.close() }
        publish = null; subscribe = null; session = null
        listener = null
    }

    override fun setDiscovery(enabled: Boolean) {
        if (enabled == discovering) return
        discovering = enabled
        handler.post {
            if (enabled) startSubscribe() else { runCatching { subscribe?.close() }; subscribe = null }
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
            override fun onPublishStarted(p: PublishDiscoverySession) { publish = p }
            override fun onMessageReceived(peer: PeerHandle, message: ByteArray) {
                if (String(message) == CONNECT_MSG) respond(peer)
            }
        }, handler)
    }

    private fun startSubscribe() {
        val s = session ?: return
        if (subscribe != null) return
        s.subscribe(SubscribeConfig.Builder().setServiceName(SERVICE).build(), object : DiscoverySessionCallback() {
            override fun onSubscribeStarted(sub: SubscribeDiscoverySession) { subscribe = sub }
            override fun onServiceDiscovered(peer: PeerHandle, ssi: ByteArray, filter: MutableList<ByteArray>?) {
                if (ssi.size < 18) return
                val buf = ByteBuffer.wrap(ssi)
                val tag = ByteArray(4).also { buf.get(it) }.toHex()
                if (tag != tagPrefix) return
                val node = ByteArray(8).also { buf.get(it) }.toHex()
                val dig = ByteArray(6).also { buf.get(it) }.toHex()
                if (node == nodeTag.take(16)) return
                listener?.onPeerSeen(PeerAdvert(node, dig, kind, "aware:$node", System.currentTimeMillis(), peer))
            }
        }, handler)
    }

    /** Responder: serversocket openen en het datapad voor deze peer aanvragen. */
    private fun respond(peer: PeerHandle) {
        val p = publish ?: return
        val server = ServerSocket(0)
        val spec = WifiAwareNetworkSpecifier.Builder(p, peer)
            .setPskPassphrase(passphrase)
            .setPort(server.localPort)
            .build()
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI_AWARE).setNetworkSpecifier(spec).build()
        val cb = object : ConnectivityManager.NetworkCallback() {}
        connectivity.requestNetwork(request, cb)
        thread(name = "aware-accept", isDaemon = true) {
            try {
                server.soTimeout = 30_000
                val s = server.accept()
                listener?.onIncoming(StreamConnection("Wi-Fi Aware", s.getInputStream(), s.getOutputStream()) {
                    s.close(); runCatching { connectivity.unregisterNetworkCallback(cb) }
                }, kind)
            } catch (e: Exception) {
                runCatching { connectivity.unregisterNetworkCallback(cb) }
            } finally {
                runCatching { server.close() }
            }
        }
    }

    override suspend fun connect(advert: PeerAdvert): Connection {
        val sub = subscribe ?: throw ConnectionClosed("Wi-Fi Aware niet actief")
        val peer = advert.handle as? PeerHandle ?: throw ConnectionClosed("geen Aware-peer")
        sub.sendMessage(peer, 0, CONNECT_MSG.toByteArray())
        val spec = WifiAwareNetworkSpecifier.Builder(sub, peer).setPskPassphrase(passphrase).build()
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI_AWARE).setNetworkSpecifier(spec).build()
        val ready = CompletableDeferred<Pair<Network, WifiAwareNetworkInfo>>()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                val info = caps.transportInfo as? WifiAwareNetworkInfo ?: return
                if (info.peerIpv6Addr != null && info.port > 0) ready.complete(network to info)
            }

            override fun onUnavailable() { ready.completeExceptionally(ConnectionClosed("Aware-datapad niet beschikbaar")) }
        }
        connectivity.requestNetwork(request, cb)
        return try {
            val (network, info) = withTimeout(20_000) { ready.await() }
            withContext(Dispatchers.IO) {
                val socket: Socket = network.socketFactory.createSocket()
                socket.connect(InetSocketAddress(info.peerIpv6Addr as Inet6Address, info.port), 10_000)
                StreamConnection("Wi-Fi Aware", socket.getInputStream(), socket.getOutputStream()) {
                    socket.close(); runCatching { connectivity.unregisterNetworkCallback(cb) }
                }
            }
        } catch (e: Exception) {
            runCatching { connectivity.unregisterNetworkCallback(cb) }
            throw e
        }
    }

    companion object {
        const val SERVICE = "dra"
        private const val CONNECT_MSG = "C"
    }
}
