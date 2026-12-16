package com.example

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import com.example.data.local.AppPreferences
import com.example.data.local.FirozaDatabase
import com.example.data.remote.SupabaseHttpTransport
import com.example.data.repository.FirozaRepository
import com.example.util.AlertNotifier
import com.example.widget.WidgetUpdater
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class FirozaApplication : Application() {
    private val scopeExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e("FirozaApplication", "Unhandled coroutine error", throwable)
    }
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + scopeExceptionHandler)

    val database: FirozaDatabase by lazy { FirozaDatabase.getInstance(this) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }
    val repository: FirozaRepository by lazy {
        FirozaRepository(
            db = database,
            prefs = preferences,
            cloudTransport = SupabaseHttpTransport(),
            onRemoteDataMerged = { requestWidgetRefresh() }
        )
    }

    override fun onCreate() {
        super.onCreate()
        registerCloudConnectivityObserver()
        applicationScope.launch {
            runCatching { repository.ensureSeededAccounts() }
            runCatching { repository.startCloudRealtimeAndAutoSync() }
            runCatching { WidgetUpdater.refreshAll(this@FirozaApplication) }
            val alertsOn = runCatching { preferences.alertsEnabledFlow.first() }.getOrDefault(false)
            runCatching { AlertNotifier.schedulePeriodicChecks(this@FirozaApplication, alertsOn) }
        }
    }

    fun requestWidgetRefresh() {
        applicationScope.launch {
            runCatching { WidgetUpdater.refreshAll(this@FirozaApplication) }
        }
    }

    private fun registerCloudConnectivityObserver() {
        runCatching {
            val cm = getSystemService(ConnectivityManager::class.java) ?: return
            fun checkCurrentOnline(): Boolean {
                return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val net = cm.activeNetwork ?: return false
                    val caps = cm.getNetworkCapabilities(net) ?: return false
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                } else {
                    @Suppress("DEPRECATION")
                    cm.activeNetworkInfo?.isConnected == true
                }
            }
            repository.setCloudNetworkOnline(checkCurrentOnline())

            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    repository.setCloudNetworkOnline(true)
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    val hasNet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    repository.setCloudNetworkOnline(hasNet)
                }

                override fun onLost(network: Network) {
                    repository.setCloudNetworkOnline(checkCurrentOnline())
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                cm.registerDefaultNetworkCallback(callback)
            } else {
                val request = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                cm.registerNetworkCallback(request, callback)
            }
        }
    }
}
