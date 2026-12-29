package com.pureshield.protection.vpn

import java.net.InetAddress

/**
 * Lightweight IPv4 / UDP / DNS packet parser & synthesizer for the local VPN DNS filter.
 */
object DnsPacketCodec {

    private const val PROTOCOL_UDP = 17
    private const val DNS_PORT = 53

    data class ParsedDnsPacket(
        val ipHeaderLength: Int,
        val srcIp: ByteArray,
        val dstIp: ByteArray,
        val srcPort: Int,
        val dstPort: Int,
        val dnsPayload: ByteArray,
        val domain: String,
        val queryType: Int,
        val questionEndOffset: Int
    )

    fun parseIpv4UdpDns(packet: ByteArray, length: Int): ParsedDnsPacket? {
        if (length < 28) return null
        val version = (packet[0].toInt() shr 4) and 0x0F
        if (version != 4) return null

        val ipHeaderLength = (packet[0].toInt() and 0x0F) * 4
        if (ipHeaderLength < 20 || length < ipHeaderLength + 8 + 12) return null

        val protocol = packet[9].toInt() and 0xFF
        if (protocol != PROTOCOL_UDP) return null

        val srcPort = readUInt16(packet, ipHeaderLength)
        val dstPort = readUInt16(packet, ipHeaderLength + 2)
        if (dstPort != DNS_PORT) return null

        val udpLength = readUInt16(packet, ipHeaderLength + 4)
        val dnsOffset = ipHeaderLength + 8
        val dnsLength = (udpLength - 8).coerceAtMost(length - dnsOffset)
        if (dnsLength < 12) return null

        val dnsPayload = packet.copyOfRange(dnsOffset, dnsOffset + dnsLength)
        val question = parseFirstQuestion(dnsPayload) ?: return null

        return ParsedDnsPacket(
            ipHeaderLength = ipHeaderLength,
            srcIp = packet.copyOfRange(12, 16),
            dstIp = packet.copyOfRange(16, 20),
            srcPort = srcPort,
            dstPort = dstPort,
            dnsPayload = dnsPayload,
            domain = question.first,
            queryType = question.second,
            questionEndOffset = question.third
        )
    }

    private fun parseFirstQuestion(dns: ByteArray): Triple<String, Int, Int>? {
        val qdCount = readUInt16(dns, 4)
        if (qdCount < 1) return null

        var offset = 12
        val labels = ArrayList<String>()
        while (offset < dns.size) {
            val labelLen = dns[offset].toInt() and 0xFF
            if (labelLen == 0) {
                offset += 1
                break
            }
            if ((labelLen and 0xC0) != 0) return null // compressed query name not expected
            offset += 1
            if (offset + labelLen > dns.size) return null
            labels.add(String(dns, offset, labelLen, Charsets.US_ASCII))
            offset += labelLen
        }

        if (offset + 4 > dns.size) return null
        val qType = readUInt16(dns, offset)
        val questionEnd = offset + 4
        val domain = labels.joinToString(".").lowercase()
        if (domain.isEmpty()) return null
        return Triple(domain, qType, questionEnd)
    }

    fun buildNxDomainDnsResponse(query: ParsedDnsPacket): ByteArray {
        val end = query.questionEndOffset.coerceAtMost(query.dnsPayload.size)
        val response = query.dnsPayload.copyOf(end)
        // Flags: QR=1, OPCODE=0, RD=1, RA=1, RCODE=3 (NXDOMAIN)
        response[2] = 0x81.toByte()
        response[3] = 0x83.toByte()
        // ANCOUNT = 0, NSCOUNT = 0, ARCOUNT = 0
        response[6] = 0; response[7] = 0
        response[8] = 0; response[9] = 0
        response[10] = 0; response[11] = 0
        return response
    }

    fun buildARecordDnsResponse(query: ParsedDnsPacket, ipv4Address: String, ttlSeconds: Int = 300): ByteArray? {
        if (query.queryType != 1) return null // Only synthesize A (IPv4) records
        val ipBytes = runCatching { InetAddress.getByName(ipv4Address).address }.getOrNull() ?: return null
        if (ipBytes.size != 4) return null

        val questionEnd = query.questionEndOffset.coerceAtMost(query.dnsPayload.size)
        val response = ByteArray(questionEnd + 16)
        System.arraycopy(query.dnsPayload, 0, response, 0, questionEnd)

        // Flags: QR=1, RD=1, RA=1, NOERROR
        response[2] = 0x81.toByte()
        response[3] = 0x80.toByte()
        // ANCOUNT = 1
        response[6] = 0; response[7] = 1
        response[8] = 0; response[9] = 0
        response[10] = 0; response[11] = 0

        // Answer section using name pointer 0xC00C
        var o = questionEnd
        response[o++] = 0xC0.toByte()
        response[o++] = 0x0C.toByte()
        // Type A (1)
        response[o++] = 0; response[o++] = 1
        // Class IN (1)
        response[o++] = 0; response[o++] = 1
        // TTL (4 bytes)
        response[o++] = ((ttlSeconds shr 24) and 0xFF).toByte()
        response[o++] = ((ttlSeconds shr 16) and 0xFF).toByte()
        response[o++] = ((ttlSeconds shr 8) and 0xFF).toByte()
        response[o++] = (ttlSeconds and 0xFF).toByte()
        // RDLENGTH = 4
        response[o++] = 0; response[o++] = 4
        // RDATA (IPv4)
        System.arraycopy(ipBytes, 0, response, o, 4)
        return response
    }

    fun wrapIpv4UdpPacket(query: ParsedDnsPacket, dnsResponse: ByteArray): ByteArray {
        val ipHeaderLen = 20
        val udpLen = 8 + dnsResponse.size
        val totalLen = ipHeaderLen + udpLen
        val packet = ByteArray(totalLen)

        // IPv4 Header
        packet[0] = 0x45.toByte() // Version 4, IHL 5
        packet[1] = 0x00.toByte()
        writeUInt16(packet, 2, totalLen)
        packet[4] = 0; packet[5] = 0
        packet[6] = 0x40.toByte(); packet[7] = 0 // Don't fragment
        packet[8] = 64.toByte() // TTL
        packet[9] = PROTOCOL_UDP.toByte()
        packet[10] = 0; packet[11] = 0 // Checksum placeholder
        // Swap src and dst IPs
        System.arraycopy(query.dstIp, 0, packet, 12, 4)
        System.arraycopy(query.srcIp, 0, packet, 16, 4)
        val ipChecksum = computeIpv4Checksum(packet, ipHeaderLen)
        writeUInt16(packet, 10, ipChecksum)

        // UDP Header (swap src and dst ports)
        writeUInt16(packet, ipHeaderLen, query.dstPort)
        writeUInt16(packet, ipHeaderLen + 2, query.srcPort)
        writeUInt16(packet, ipHeaderLen + 4, udpLen)
        packet[ipHeaderLen + 6] = 0; packet[ipHeaderLen + 7] = 0 // Optional for IPv4 UDP

        System.arraycopy(dnsResponse, 0, packet, ipHeaderLen + 8, dnsResponse.size)
        return packet
    }

    private fun readUInt16(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF)
    }

    private fun writeUInt16(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = ((value shr 8) and 0xFF).toByte()
        bytes[offset + 1] = (value and 0xFF).toByte()
    }

    private fun computeIpv4Checksum(header: ByteArray, length: Int): Int {
        var sum = 0
        var i = 0
        while (i < length) {
            val word = ((header[i].toInt() and 0xFF) shl 8) or (header[i + 1].toInt() and 0xFF)
            sum += word
            if ((sum and 0xFFFF0000.toInt()) != 0) {
                sum = (sum and 0xFFFF) + (sum shr 16)
            }
            i += 2
        }
        return sum.inv() and 0xFFFF
    }
}
