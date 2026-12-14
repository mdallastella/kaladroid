package name.dallastella.kaladroid.api

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.net.Inet6Address
import java.net.InetAddress
import java.net.UnknownHostException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Since Android 17 an app needs a permission to reach addresses on the local network, where a self-hosted kala may
 * well be. Without it connections just time out.
 */
fun interface LocalNetwork {
    /** Whether [host] is on the local network and the app lacks the permission for it. */
    suspend fun blocks(host: String): Boolean

    companion object {
        /** Only exists since Android 17; nothing is blocked before that. */
        @SuppressLint("InlinedApi")
        const val PERMISSION = Manifest.permission.ACCESS_LOCAL_NETWORK
    }
}

class AndroidLocalNetwork(private val context: Context) : LocalNetwork {
    override suspend fun blocks(host: String): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN &&
        context.checkSelfPermission(LocalNetwork.PERMISSION) != PackageManager.PERMISSION_GRANTED &&
        withContext(Dispatchers.IO) { isLocal(host) }
}

/** Looks [host] up, so it must not be called on the main thread. */
internal fun isLocal(host: String): Boolean = host.endsWith(".local", ignoreCase = true) || try {
    InetAddress.getAllByName(host).any { it.isLocal() }
} catch (_: UnknownHostException) {
    false
}

private fun InetAddress.isLocal(): Boolean {
    val first = address[0].toUByte().toInt()
    val second = address[1].toUByte().toInt()
    return when {
        isSiteLocalAddress || isLinkLocalAddress -> true

        this is Inet6Address -> first and ULA_MASK == ULA_PREFIX

        // Carrier-grade NAT, 100.64.0.0/10, which VPNs such as Tailscale use too.
        else -> first == CGNAT_FIRST && second and CGNAT_MASK == CGNAT_SECOND
    }
}

private const val ULA_MASK = 0xfe
private const val ULA_PREFIX = 0xfc
private const val CGNAT_FIRST = 100
private const val CGNAT_MASK = 0xc0
private const val CGNAT_SECOND = 64
