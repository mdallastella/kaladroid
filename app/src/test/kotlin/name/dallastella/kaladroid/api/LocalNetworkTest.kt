package name.dallastella.kaladroid.api

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalNetworkTest {
    @Test
    fun `private addresses are local`() {
        val hosts = listOf("10.0.2.2", "172.16.0.1", "192.168.1.10", "169.254.1.1", "100.64.0.1", "100.127.0.1")
        for (host in hosts + listOf("[fe80::1]", "[fd12::1]", "kala.local")) assertTrue(host, isLocal(host))
    }

    @Test
    fun `public addresses and loopback are not`() {
        val hosts =
            listOf("1.1.1.1", "100.63.0.1", "100.128.0.1", "172.32.0.1", "127.0.0.1", "[2606:4700::1111]", "[::1]")
        for (host in hosts) assertFalse(host, isLocal(host))
    }
}
