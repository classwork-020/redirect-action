package com.classwork.redirectaction

import org.junit.Assert.*
import org.junit.Test

class DnsPacketTest {
    @Test
    fun parsesDnsQuestionHost() {
        val question = DnsPacket.readQuestion(query("www.shopee.co.th"))
        assertNotNull(question)
        assertEquals("www.shopee.co.th", question?.host)
    }

    @Test
    fun createsNxdomainWithoutForwardingQuery() {
        val original = query("shopee.co.th")
        val parsed = DnsPacket.readQuestion(original)!!
        val response = DnsPacket.nxdomain(original, parsed)

        assertEquals(DnsPacket.u16(original, 0), DnsPacket.u16(response, 0))
        assertTrue(DnsPacket.u16(response, 2) and 0x8000 != 0)
        assertEquals(3, DnsPacket.u16(response, 2) and 0x000f)
        assertEquals(1, DnsPacket.u16(response, 4))
        assertEquals(0, DnsPacket.u16(response, 6))
        assertEquals(parsed.questionEnd, response.size)
    }

    @Test
    fun rejectsMalformedAndResponseMessages() {
        assertNull(DnsPacket.readQuestion(byteArrayOf(1, 2, 3)))
        val response = query("example.com").also {
            it[2] = 0x80.toByte()
        }
        assertNull(DnsPacket.readQuestion(response))
    }

    @Test
    fun matchesShopeeAndCustomBlockedHosts() {
        assertTrue(DestinationPolicy.isBlockedHost("api.shopee.co.th", true, emptySet()))
        assertTrue(DestinationPolicy.isBlockedHost("ads.example.net", false, setOf("example.net")))
        assertFalse(DestinationPolicy.isBlockedHost("notshopee.co.th", true, emptySet()))
    }

    @Test
    fun parsesIpv4UdpDnsPacket() {
        val dns = query("example.com")
        val packet = ipv4UdpPacket(dns)
        val parsed = Ipv4UdpCodec.parse(packet)

        assertNotNull(parsed)
        assertEquals(53000, parsed?.sourcePort)
        assertEquals(53, parsed?.destinationPort)
        assertArrayEquals(dns, parsed?.payload)
    }

    @Test
    fun buildsIpv4UdpResponseWithSwappedEndpoints() {
        val dns = query("example.com")
        val packet = ipv4UdpPacket(dns)
        val response = Ipv4UdpCodec.response(packet, DnsPacket.nxdomain(
            dns, DnsPacket.readQuestion(dns)!!
        ))!!

        assertEquals(53, DnsPacket.u16(response, 20))
        assertEquals(53000, DnsPacket.u16(response, 22))
        assertEquals(10, response[12].toInt() and 0xff)
        assertEquals(2, response[15].toInt() and 0xff)
        assertEquals(10, response[16].toInt() and 0xff)
        assertEquals(1, response[19].toInt() and 0xff)
    }

    private fun query(host: String): ByteArray {
        val bytes = ArrayList<Byte>()
        bytes += listOf(0x12, 0x34, 0x01, 0x00, 0x00, 0x01, 0, 0, 0, 0, 0, 0)
            .map { it.toByte() }
        host.split('.').forEach { label ->
            val encoded = label.toByteArray(Charsets.US_ASCII)
            bytes += encoded.size.toByte()
            bytes += encoded.toList()
        }
        bytes += 0.toByte()
        bytes += listOf(0, 1, 0, 1).map { it.toByte() }
        return bytes.toByteArray()
    }

    private fun ipv4UdpPacket(payload: ByteArray): ByteArray {
        val udpLength = 8 + payload.size
        val packet = ByteArray(20 + udpLength)
        packet[0] = 0x45
        DnsPacket.writeU16(packet, 2, packet.size)
        packet[8] = 64
        packet[9] = 17
        packet[12] = 10
        packet[15] = 1
        packet[16] = 10
        packet[19] = 2
        DnsPacket.writeU16(packet, 20, 53000)
        DnsPacket.writeU16(packet, 22, 53)
        DnsPacket.writeU16(packet, 24, udpLength)
        payload.copyInto(packet, 28)
        return packet
    }
}
