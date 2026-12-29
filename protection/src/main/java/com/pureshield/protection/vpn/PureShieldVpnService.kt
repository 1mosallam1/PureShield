package com.pureshield.protection.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.pureshield.core.common.model.ProtectionLayer
import com.pureshield.core.database.DatabaseProvider
import com.pureshield.core.database.entity.ProtectionEventEntity
import com.pureshield.core.security.SecurityPreferences
import com.pureshield.protection.contract.ProtectionEngineContract
import com.pureshield.protection.filter.BlocklistManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Local packet-filtering VPN service that intercepts DNS (UDP port 53) queries,
 * blocks adult domains immediately with NXDOMAIN, enforces SafeSearch overrides,
 * and forwards safe queries to Cloudflare Family (1.1.1.3) or CleanBrowsing (185.228.168.168).
 */
class PureShieldVpnService : VpnService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var vpnInterface: ParcelFileDescriptor? = null
    private var workerJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ProtectionEngineContract.ACTION_STOP_VPN -> {
                stopVpnTunnel()
                SecurityPreferences(this).vpnEnabled = false
                isRunning = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            else -> {
                startForeground(NOTIFICATION_ID, buildPersistentNotification())
                startVpnTunnel()
                SecurityPreferences(this).vpnEnabled = true
                return START_STICKY
            }
        }
    }

    override fun onRevoke() {
        stopVpnTunnel()
        isRunning = false
        super.onRevoke()
    }

    override fun onDestroy() {
        stopVpnTunnel()
        isRunning = false
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startVpnTunnel() {
        if (workerJob?.isActive == true && vpnInterface != null) return

        val builder = Builder()
            .setSession("PureShield DNS Filter")
            .setMtu(1500)
            .addAddress(VPN_ADDRESS, 32)
            .addDnsServer(VPN_DNS_SERVER)
            .addRoute(VPN_DNS_SERVER, 32)
            .setBlocking(true)

        // Exclude self from VPN routing to prevent loops
        runCatching { builder.addDisallowedApplication(packageName) }

        val pfd = runCatching { builder.establish() }.getOrNull() ?: return
        vpnInterface = pfd
        isRunning = true

        workerJob = serviceScope.launch {
            BlocklistManager.ensureLoaded(applicationContext)
            runPacketLoop(pfd)
        }
    }

    private fun stopVpnTunnel() {
        workerJob?.cancel()
        workerJob = null
        runCatching { vpnInterface?.close() }
        vpnInterface = null
    }

    private suspend fun runPacketLoop(pfd: ParcelFileDescriptor) {
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val buffer = ByteArray(32767)
        val db = DatabaseProvider.get(applicationContext)

        while (serviceScope.isActive && vpnInterface != null) {
            val length = try {
                input.read(buffer)
            } catch (_: Exception) {
                break
            }
            if (length <= 0) continue

            val query = DnsPacketCodec.parseIpv4UdpDns(buffer, length) ?: continue

            val dnsResponse: ByteArray = when {
                BlocklistManager.isDomainBlocked(query.domain) -> {
                    serviceScope.launch {
                        runCatching {
                            db.protectionEventDao().insert(
                                ProtectionEventEntity(
                                    layer = ProtectionLayer.VPN_DNS.name,
                                    action = "BLOCKED_DOMAIN",
                                    detail = query.domain
                                )
                            )
                        }
                    }
                    DnsPacketCodec.buildNxDomainDnsResponse(query)
                }

                else -> {
                    val safeSearchIp = BlocklistManager.getSafeSearchOverrideIp(query.domain)
                    val safeSearchResponse = if (safeSearchIp != null) {
                        DnsPacketCodec.buildARecordDnsResponse(query, safeSearchIp)
                    } else {
                        null
                    }
                    safeSearchResponse ?: forwardDnsQuery(query.dnsPayload)
                        ?: DnsPacketCodec.buildNxDomainDnsResponse(query)
                }
            }

            val responsePacket = DnsPacketCodec.wrapIpv4UdpPacket(query, dnsResponse)
            synchronized(output) {
                runCatching { output.write(responsePacket) }
            }
        }
    }

    private fun forwardDnsQuery(dnsPayload: ByteArray): ByteArray? {
        val servers = listOf(
            ProtectionEngineContract.PRIMARY_FAMILY_DNS,
            ProtectionEngineContract.FALLBACK_FAMILY_DNS
        )

        for (serverIp in servers) {
            val response = runCatching {
                DatagramSocket().use { socket ->
                    protect(socket)
                    socket.soTimeout = DNS_TIMEOUT_MS
                    val address = InetAddress.getByName(serverIp)
                    val outPacket = DatagramPacket(dnsPayload, dnsPayload.size, address, 53)
                    socket.send(outPacket)

                    val recvBuf = ByteArray(4096)
                    val inPacket = DatagramPacket(recvBuf, recvBuf.size)
                    socket.receive(inPacket)
                    inPacket.data.copyOf(inPacket.length)
                }
            }.getOrNull()

            if (response != null) return response
        }
        return null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                ProtectionEngineContract.CHANNEL_VPN_STATUS,
                "PureShield Protection",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Persistent status for PureShield local DNS filter"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildPersistentNotification(): Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = if (launchIntent != null) {
            PendingIntent.getActivity(
                this,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            null
        }

        return NotificationCompat.Builder(this, ProtectionEngineContract.CHANNEL_VPN_STATUS)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("PureShield Protection Active")
            .setContentText("Local DNS filter is active (1.1.1.3 / CleanBrowsing)")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .build()
    }

    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val VPN_ADDRESS = "10.88.88.1"
        private const val VPN_DNS_SERVER = "10.88.88.2"
        private const val DNS_TIMEOUT_MS = 2500

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, PureShieldVpnService::class.java).apply {
                action = ProtectionEngineContract.ACTION_START_VPN
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, PureShieldVpnService::class.java).apply {
                action = ProtectionEngineContract.ACTION_STOP_VPN
            }
            context.startService(intent)
        }
    }
}
