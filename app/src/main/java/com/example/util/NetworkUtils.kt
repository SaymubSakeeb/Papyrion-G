package com.example.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.UnknownHostException

fun isDeviceOnline(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return true
    val activeNetwork = cm.activeNetwork ?: return false
    val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

fun isOfflineThrowable(throwable: Throwable): Boolean {
    return generateSequence(throwable) { it.cause }.any { err ->
        if (err is UnknownHostException) {
            return@any true
        }
        val msg = err.message.orEmpty().lowercase()
        "unable to resolve host" in msg ||
            "no address associated with hostname" in msg ||
            "network is unreachable" in msg ||
            "err_internet_disconnected" in msg ||
            "you're offline" in msg
    }
}
