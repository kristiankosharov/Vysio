package com.androidengineers.agent_quickstart_android.data

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

private const val NETWORK_TIMEOUT_SECONDS = 15L

/**
 * One client for every call to the voice server: each client has its own threads and connections. For other
 * timeouts use `newBuilder()`, which keeps sharing them.
 */
val sharedHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()
}
