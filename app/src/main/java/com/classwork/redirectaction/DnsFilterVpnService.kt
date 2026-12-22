package com.classwork.redirectaction

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.content.pm.ServiceInfo
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicBoolean

class DnsFilterVpnService : VpnService() {
    @Volatile private var tunnel: ParcelFileDescriptor? = null
    private val running = AtomicBoolean(false)
    private var worker: Thread? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopVpn()
            stopSelf()
            return START_NOT_STICKY
        }
        if (running.get()) return START_STICKY

        val established = runCatching {
            Builder()
                .setSession("Redirect Guard DNS protection")
                .setMtu(1500)
                .addAddress(VPN_ADDRESS, 32)
                .addDnsServer(DNS_ADDRESS)
                .addRoute(DNS_ADDRESS, 32)
                .establish()
        }.getOrNull()

        if (established == null) {
            AppPrefs.setDnsVpnEnabled(this, false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        try {
            startAsForeground()
        } catch (_: Exception) {
            runCatching { established.close() }
            AppPrefs.setDnsVpnEnabled(this, false)
            stopSelf()
            return START_NOT_STICKY
        }

        tunnel = established
        AppPrefs.setDnsVpnEnabled(this, true)
        running.set(true)
        worker = Thread({ packetLoop(established) }, "RedirectGuard-DNS").apply {
            isDaemon = true
            start()
        }
        return START_STICKY
    }

    private fun packetLoop(descriptor: ParcelFileDescriptor) {
        val input = FileInputStream(descriptor.fileDescriptor)
        val output = FileOutputStream(descriptor.fileDescriptor)
        val buffer = ByteArray(32767)
        try {
            while (running.get()) {
                val count = input.read(buffer)
                if (count <= 0) break
                val packet = buffer.copyOf(count)
                val parsed = Ipv4UdpCodec.parse(packet) ?: continue
                if (parsed.destinationPort != 53) continue
                val question = DnsPacket.readQuestion(parsed.payload) ?: continue

                val reply = if (DestinationPolicy.isBlockedHost(
                        question.host,
                        AppPrefs.blocksShopee(this),
                        DestinationPolicy.normalizeCustomHosts(AppPrefs.customHosts(this))
                    )
                ) {
                    DnsPacket.nxdomain(parsed.payload, question)
                } else {
                    forwardDns(parsed.payload) ?: servfail(parsed.payload, question)
                }

                val responsePacket = Ipv4UdpCodec.response(packet, reply) ?: continue
                output.write(responsePacket)
            }
        } catch (_: Exception) {
            // The service is stopped or the OS revoked the VPN descriptor.
        } finally {
            running.set(false)
            runCatching { input.close() }
            runCatching { output.close() }
            AppPrefs.setDnsVpnEnabled(this, false)
            stopSelf()
        }
    }

    private fun forwardDns(query: ByteArray): ByteArray? {
        val candidates = runCatching {
            val connectivity = getSystemService(ConnectivityManager::class.java)
            connectivity.allNetworks
                .filter { network ->
                    val capabilities = connectivity.getNetworkCapabilities(network)
                    capabilities != null &&
                        !capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) &&
                        capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
                }
                .flatMap { network ->
                    connectivity.getLinkProperties(network)?.dnsServers.orEmpty()
                        .filterNot { it.isLoopbackAddress || it.isAnyLocalAddress || it.hostAddress == DNS_ADDRESS }
                        .map { server -> network to server }
                }
                .distinct()
        }.getOrDefault(emptyList())

        for ((network, server) in candidates) {
            val response = runCatching {
                DatagramSocket().use { socket ->
                    network.bindSocket(socket)
                    if (!protect(socket)) return@use null
                    socket.soTimeout = DNS_TIMEOUT_MS
                    val address = InetSocketAddress(server, 53)
                    socket.connect(address)
                    socket.send(DatagramPacket(query, query.size, address))
                    val responseBuffer = ByteArray(MAX_DNS_RESPONSE)
                    val incoming = DatagramPacket(responseBuffer, responseBuffer.size)
                    socket.receive(incoming)
                    responseBuffer.copyOf(incoming.length).takeIf {
                        it.size >= 12 && DnsPacket.u16(it, 0) == DnsPacket.u16(query, 0)
                    }
                }
            }.getOrNull()
            if (response != null) return response
        }
        return null
    }

    private fun servfail(query: ByteArray, question: DnsQuestion): ByteArray {
        val result = query.copyOf(question.questionEnd)
        val originalFlags = DnsPacket.u16(result, 2)
        val flags = (originalFlags and 0x7900) or 0x8082 // QR + RA + SERVFAIL
        DnsPacket.writeU16(result, 2, flags)
        DnsPacket.writeU16(result, 6, 0)
        DnsPacket.writeU16(result, 8, 0)
        DnsPacket.writeU16(result, 10, 0)
        return result
    }

    private fun startAsForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "DNS protection", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val stopIntent = Intent(this, DnsFilterVpnService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }.setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("Redirect Guard")
            .setContentText(Texts.get(this, "กำลังกรองคำขอ DNS ในเครื่อง", "Filtering DNS requests on this device"))
            .setOngoing(true)
            .addAction(Notification.Action.Builder(
                null, Texts.get(this, "หยุด", "Stop"), stopPending
            ).build())
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopVpn() {
        AppPrefs.setDnsVpnEnabled(this, false)
        running.set(false)
        runCatching { tunnel?.close() }
        tunnel = null
        worker?.interrupt()
        worker = null
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onRevoke() {
        stopVpn()
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopVpn()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.classwork.redirectaction.action.START_DNS_VPN"
        const val ACTION_STOP = "com.classwork.redirectaction.action.STOP_DNS_VPN"
        private const val VPN_ADDRESS = "10.77.0.1"
        private const val DNS_ADDRESS = "10.77.0.2"
        private const val DNS_TIMEOUT_MS = 2500
        private const val MAX_DNS_RESPONSE = 4096
        private const val CHANNEL_ID = "redirect_guard_dns"
        private const val NOTIFICATION_ID = 4102
    }
}
