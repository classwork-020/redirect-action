package com.classwork.redirectaction

internal data class DnsQuestion(
    val host: String,
    val questionEnd: Int
)

internal object DnsPacket {
    fun readQuestion(message: ByteArray): DnsQuestion? {
        if (message.size < 17) return null
        val flags = u16(message, 2)
        val questionCount = u16(message, 4)
        if (flags and 0x8000 != 0 || questionCount < 1) return null

        var offset = 12
        val labels = mutableListOf<String>()
        while (offset < message.size) {
            val length = message[offset].toInt() and 0xff
            offset++
            if (length == 0) break
            // DNS question names in client queries should be literal labels.
            // Reject compression and malformed labels rather than guessing.
            if (length > 63 || offset + length > message.size) return null
            val label = runCatching {
                String(message, offset, length, Charsets.US_ASCII)
            }.getOrNull() ?: return null
            if (label.any { it.code !in 33..126 || it == '.' }) return null
            labels += label
            offset += length
        }
        if (labels.isEmpty() || offset + 4 > message.size) return null
        return DnsQuestion(labels.joinToString(".").lowercase(), offset + 4)
    }

    fun nxdomain(query: ByteArray, question: DnsQuestion): ByteArray {
        val result = query.copyOf(question.questionEnd)
        val originalFlags = readU16(result, 2)
        val flags = (originalFlags and 0x7900) or 0x8083 // QR + RA + NXDOMAIN
        writeU16(result, 2, flags)
        writeU16(result, 6, 0)  // ANCOUNT
        writeU16(result, 8, 0)  // NSCOUNT
        writeU16(result, 10, 0) // ARCOUNT (drop optional EDNS record)
        return result
    }

    internal fun u16(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xff) shl 8) or (bytes[offset + 1].toInt() and 0xff)

    internal fun readU16(bytes: ByteArray, offset: Int): Int = u16(bytes, offset)

    internal fun writeU16(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = (value ushr 8).toByte()
        bytes[offset + 1] = value.toByte()
    }
}

internal data class Ipv4UdpPacket(
    val headerLength: Int,
    val sourcePort: Int,
    val destinationPort: Int,
    val payload: ByteArray
)

internal object Ipv4UdpCodec {
    fun parse(packet: ByteArray): Ipv4UdpPacket? {
        if (packet.size < 28 || packet[0].toInt().ushr(4) != 4) return null
        val headerLength = (packet[0].toInt() and 0x0f) * 4
        if (headerLength < 20 || packet.size < headerLength + 8) return null
        val totalLength = DnsPacket.u16(packet, 2)
        if (totalLength > packet.size || totalLength < headerLength + 8) return null
        if (packet[9].toInt() and 0xff != 17) return null // UDP only
        val fragment = DnsPacket.u16(packet, 6)
        if (fragment and 0x3fff != 0) return null // Ignore fragmented IPv4 datagrams.
        val udpOffset = headerLength
        val udpLength = DnsPacket.u16(packet, udpOffset + 4)
        if (udpLength < 8 || udpOffset + udpLength > totalLength) return null
        return Ipv4UdpPacket(
            headerLength,
            DnsPacket.u16(packet, udpOffset),
            DnsPacket.u16(packet, udpOffset + 2),
            packet.copyOfRange(udpOffset + 8, udpOffset + udpLength)
        )
    }

    fun response(original: ByteArray, dnsPayload: ByteArray): ByteArray? {
        val parsed = parse(original) ?: return null
        if (parsed.destinationPort != 53) return null
        val originalLength = DnsPacket.u16(original, 2)
        val headerLength = parsed.headerLength
        val udpLength = 8 + dnsPayload.size
        val totalLength = headerLength + udpLength
        if (totalLength > 65535) return null

        val result = ByteArray(totalLength)
        original.copyInto(result, 0, 0, headerLength)
        // Swap IPv4 source and destination addresses.
        for (i in 0 until 4) {
            result[12 + i] = original[16 + i]
            result[16 + i] = original[12 + i]
        }
        DnsPacket.writeU16(result, 2, totalLength)
        result[10] = 0
        result[11] = 0

        val udp = headerLength
        DnsPacket.writeU16(result, udp, parsed.destinationPort)
        DnsPacket.writeU16(result, udp + 2, parsed.sourcePort)
        DnsPacket.writeU16(result, udp + 4, udpLength)
        result[udp + 6] = 0
        result[udp + 7] = 0
        dnsPayload.copyInto(result, udp + 8)

        val udpChecksum = checksumUdp(result, headerLength, udpLength)
        DnsPacket.writeU16(result, udp + 6, if (udpChecksum == 0) 0xffff else udpChecksum)
        DnsPacket.writeU16(result, 10, checksum(result, 0, headerLength))
        return result
    }

    private fun checksumUdp(packet: ByteArray, offset: Int, length: Int): Int {
        var sum = 0L
        for (i in 12 until 20 step 2) sum += DnsPacket.u16(packet, i).toLong()
        sum += 17
        sum += length.toLong()
        sum += checksumSum(packet, offset, length)
        return finishChecksum(sum)
    }

    private fun checksum(bytes: ByteArray, offset: Int, length: Int): Int =
        finishChecksum(checksumSum(bytes, offset, length))

    private fun checksumSum(bytes: ByteArray, offset: Int, length: Int): Long {
        var sum = 0L
        var i = 0
        while (i + 1 < length) {
            sum += (((bytes[offset + i].toInt() and 0xff) shl 8) or
                (bytes[offset + i + 1].toInt() and 0xff)).toLong()
            i += 2
        }
        if (i < length) sum += ((bytes[offset + i].toInt() and 0xff) shl 8).toLong()
        return sum
    }

    private fun finishChecksum(initial: Long): Int {
        var sum = initial
        while (sum ushr 16 != 0L) sum = (sum and 0xffff) + (sum ushr 16)
        return sum.inv().toInt() and 0xffff
    }
}
