package com.example

import com.example.data.crypto.ClashProxyParser
import com.example.data.model.GroupMode
import com.example.data.model.ProxyProtocol
import com.example.data.model.ServiceProvider
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun `supported providers and group modes match specification`() {
        assertEquals(8, ServiceProvider.entries.size)
        assertEquals(3, GroupMode.entries.size)
        assertEquals(6, ProxyProtocol.entries.size)
    }

    @Test
    fun `clash yaml and uri proxy parser extracts supported protocols`() {
        val sampleUriInput = """
            vless://uuid-1@1.1.1.1:443#Node-VLESS
            trojan://pass@8.8.8.8:443#Node-Trojan
            hy2://secret@9.9.9.9:8443#Node-Hy2
            tuic://token@4.4.4.4:443#Node-TUIC
        """.trimIndent()
        val parsed = ClashProxyParser.parseInput(sampleUriInput, "Pool Test")
        assertEquals(4, parsed.size)
        assertEquals(ProxyProtocol.VLESS, parsed[0].protocol)
        assertEquals(ProxyProtocol.TROJAN, parsed[1].protocol)
        assertEquals(ProxyProtocol.HYSTERIA2, parsed[2].protocol)
        assertEquals(ProxyProtocol.TUIC, parsed[3].protocol)

        val clashYaml = """
            proxies:
              - {name: "SG-SS", type: ss, server: 10.0.0.1, port: 8388}
        """.trimIndent()
        val yamlParsed = ClashProxyParser.parseInput(clashYaml, "Pool Clash")
        assertEquals(1, yamlParsed.size)
        assertEquals(ProxyProtocol.SHADOWSOCKS, yamlParsed.first().protocol)
        assertEquals(8388, yamlParsed.first().port)
    }
}
