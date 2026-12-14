package name.dallastella.kaladroid.api

import org.junit.Assert.assertEquals
import org.junit.Test

class ServerUrlTest {
    private fun parse(input: String, allowHttp: Boolean = false) = parseServerUrl(input, allowHttp)

    @Test
    fun `addresses are cleaned up`() {
        assertEquals(ServerUrl.Valid("https://kala.example.com"), parse(" kala.example.com/ "))
        assertEquals(
            ServerUrl.Valid("https://kala.example.com:8443/kala"),
            parse("HTTPS://kala.example.com:8443/kala/"),
        )
    }

    @Test
    fun `plain http is only accepted when allowed`() {
        assertEquals(ServerUrl.Insecure, parse("http://10.0.2.2:8080"))
        assertEquals(ServerUrl.Valid("http://10.0.2.2:8080"), parse("http://10.0.2.2:8080", allowHttp = true))
    }

    @Test
    fun `anything but a plain address is refused`() {
        val inputs = listOf("", "  ", "https://", "ka la", "ftp://kala.example.com", "https://me:pw@kala.example.com")
        for (input in inputs + listOf("kala.example.com?q=1", "kala.example.com/#/tasks")) {
            assertEquals(input, ServerUrl.Invalid, parse(input, allowHttp = true))
        }
    }
}
