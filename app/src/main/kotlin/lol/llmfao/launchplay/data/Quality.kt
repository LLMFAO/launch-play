package lol.llmfao.launchplay.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

object Quality {
  fun opus(context: Context, mode: String): Boolean {
    if (mode == "opus") return true
    if (mode == "original") return false
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val network = manager.activeNetwork ?: return true
    val caps = manager.getNetworkCapabilities(network) ?: return true
    val wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    val ethernet = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    return !wifi && !ethernet
  }
}
