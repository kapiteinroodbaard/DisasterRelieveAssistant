package org.disasterrelieveassistant.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.disasterrelieveassistant.core.crypto.hexToBytes
import org.disasterrelieveassistant.core.crypto.toHex
import org.disasterrelieveassistant.sync.engine.PeerAdvert
import org.disasterrelieveassistant.sync.engine.Transport
import org.disasterrelieveassistant.sync.engine.TransportKind
import org.disasterrelieveassistant.sync.engine.TransportListener
import org.disasterrelieveassistant.sync.net.Connection
import org.disasterrelieveassistant.sync.net.ConnectionClosed
import org.disasterrelieveassistant.sync.net.StreamConnection
import java.nio.ByteBuffer
import kotlin.concurrent.thread

/**
 * Bluetooth Low Energy (design D4): ontdekken via BLE-advertenties met community-tag, node-tag, digest en
 * L2CAP-PSM in de service data; data via een L2CAP connection-oriented channel (Android 10+).
 *
 * Advertentie-inhoud (20 bytes): community-tag (4) | node-tag (8) | digest (6) | PSM (2).
 */
@SuppressLint("MissingPermission")
class BleTransport(
    private val context: Context,
    private val communityTag: String,
    private val log: (String) -> Unit = {},
) : Transport {
    override val kind = TransportKind.BLUETOOTH

    private val adapter: BluetoothAdapter? get() = context.getSystemService(BluetoothManager::class.java)?.adapter
    override val isAvailable: Boolean
        get() = adapter?.isEnabled == true && adapter?.bluetoothLeAdvertiser != null && Permissions.hasBluetooth(context)

    private var listener: TransportListener? = null
    private var server: BluetoothServerSocket? = null
    @Volatile private var running = false
    @Volatile private var discovering = false
    private var nodeTag = ""
    private var digest = ""
    private var advertising: AdvertiseCallback? = null
    private var advertisedPayload: String? = null
    private var lastAdvertRestart = 0L
    private var scanning: ScanCallback? = null
    private val tagPrefix = communityTag.take(8)

    override val isRunning: Boolean get() = running

    override fun start(listener: TransportListener) {
        if (running) return
        val a = adapter ?: return
        // Eerst het kanaal openen: lukt dat niet (Bluetooth net uit), dan blijft running onwaar en probeert de
        // engine het de volgende ronde opnieuw.
        val srv = a.listenUsingInsecureL2capChannel()
        reset() // schone toestand: geen onthouden "zoeken aan" of advertentie van vóór de start
        this.listener = listener
        server = srv
        running = true
        thread(name = "ble-accept", isDaemon = true) {
            while (running) {
                val s = runCatching { srv.accept() }.getOrNull()
                if (s == null) {
                    // Kanaal dood (Bluetooth uit of herstart): opruimen; de engine start ons opnieuw.
                    if (running && server === srv) { log("Bluetooth-kanaal gesloten"); reset() }
                    break
                }
                listener.onIncoming(StreamConnection("Bluetooth", s.inputStream, s.outputStream) { s.close() }, kind)
            }
        }
    }

    override fun stop() {
        reset()
        listener = null
    }

    /** Alles terug naar beginstand, zodat een volgende [start] opnieuw adverteert en scant. */
    private fun reset() {
        running = false
        runCatching { server?.close() }
        server = null
        stopAdvertising()
        stopScan()
        discovering = false
        advertisedPayload = null
        lastAdvertRestart = 0L
    }

    override fun setDiscovery(enabled: Boolean) {
        if (enabled == discovering) return
        discovering = enabled
        if (enabled) startScan() else stopScan()
    }

    override fun updateAdvert(nodeTag: String, digest: String) {
        this.nodeTag = nodeTag
        this.digest = digest
        if (!running) return
        val payload = "$nodeTag$digest"
        val now = System.currentTimeMillis()
        // Advertentie herstarten kost tijd; niet vaker dan eens per 5 s.
        if (payload != advertisedPayload && now - lastAdvertRestart > 5_000) {
            lastAdvertRestart = now
            advertisedPayload = payload
            startAdvertising()
        }
    }

    private fun serviceData(): ByteArray {
        val psm = server?.psm ?: 0
        return ByteBuffer.allocate(20)
            .put(tagPrefix.hexToBytes())
            .put(nodeTag.take(16).padEnd(16, '0').hexToBytes())
            .put(digest.take(12).padEnd(12, '0').hexToBytes())
            .putShort(psm.toShort())
            .array()
    }

    private fun startAdvertising() {
        val adv = adapter?.bluetoothLeAdvertiser ?: return
        stopAdvertising()
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setConnectable(true)
            .build()
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addServiceData(SERVICE_UUID, serviceData())
            .build()
        val cb = object : AdvertiseCallback() {
            override fun onStartFailure(errorCode: Int) = log("BLE adverteren mislukt: $errorCode")
        }
        advertising = cb
        runCatching { adv.startAdvertising(settings, data, cb) }.onFailure { log("BLE adverteren: ${it.message}") }
    }

    private fun stopAdvertising() {
        advertising?.let { cb -> runCatching { adapter?.bluetoothLeAdvertiser?.stopAdvertising(cb) } }
        advertising = null
    }

    private fun startScan() {
        val scanner = adapter?.bluetoothLeScanner ?: return
        if (scanning != null) return
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) = handle(result)
            override fun onBatchScanResults(results: MutableList<ScanResult>) = results.forEach { handle(it) }
            override fun onScanFailed(errorCode: Int) = log("BLE scannen mislukt: $errorCode")
        }
        scanning = cb
        val filter = ScanFilter.Builder().setServiceData(SERVICE_UUID, tagPrefix.hexToBytes(), byteArrayOf(-1, -1, -1, -1)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_BALANCED).build()
        runCatching { scanner.startScan(listOf(filter), settings, cb) }.onFailure { log("BLE scan: ${it.message}"); scanning = null }
    }

    private fun stopScan() {
        scanning?.let { cb -> runCatching { adapter?.bluetoothLeScanner?.stopScan(cb) } }
        scanning = null
    }

    private fun handle(r: ScanResult) {
        val data = r.scanRecord?.getServiceData(SERVICE_UUID) ?: return
        if (data.size < 20) return
        val buf = ByteBuffer.wrap(data)
        val tag = ByteArray(4).also { buf.get(it) }.toHex()
        if (tag != tagPrefix) return
        val node = ByteArray(8).also { buf.get(it) }.toHex()
        val dig = ByteArray(6).also { buf.get(it) }.toHex()
        val psm = buf.short.toInt() and 0xffff
        if (node == nodeTag.take(16) || psm == 0) return
        listener?.onPeerSeen(PeerAdvert(node, dig, kind, "${r.device.address}#$psm", System.currentTimeMillis(), r.device))
    }

    override suspend fun connect(advert: PeerAdvert): Connection = withContext(Dispatchers.IO) {
        val device = advert.handle as? BluetoothDevice ?: throw ConnectionClosed("geen Bluetooth-apparaat")
        val psm = advert.address.substringAfter('#').toInt()
        val socket = device.createInsecureL2capChannel(psm)
        socket.connect()
        StreamConnection("Bluetooth ${device.address}", socket.inputStream, socket.outputStream) { socket.close() }
    }

    companion object {
        val SERVICE_UUID: ParcelUuid = ParcelUuid.fromString("0000f0da-0000-1000-8000-00805f9b34fb")
    }
}
