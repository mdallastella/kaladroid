package name.dallastella.kaladroid.ui

import android.content.res.Resources
import java.io.IOException
import name.dallastella.kaladroid.R
import name.dallastella.kaladroid.api.ApiException

/** The tags worth showing in the list, shortened as in kala's web app. */
fun tagLabels(tags: List<String>): List<String> =
    tags.filter { !it.startsWith("priority:") && it != "status:open" }.map { it.removePrefix("project:") }

/** Explains a failed request. */
fun errorText(resources: Resources, error: IOException): String = when (error) {
    is ApiException.Unauthorized -> resources.getString(R.string.error_unauthorized)
    is ApiException.Rejected -> error.message
    is ApiException.Redirected -> resources.getString(R.string.error_redirected, error.location.orEmpty())
    is ApiException.LocalNetworkBlocked -> resources.getString(R.string.error_local_network)
    is ApiException.NotKala -> resources.getString(R.string.error_not_kala, error.status)
    else -> resources.getString(R.string.error_unreachable)
}
