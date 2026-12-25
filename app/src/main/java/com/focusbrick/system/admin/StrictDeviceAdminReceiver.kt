package com.focusbrick.system.admin

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import com.focusbrick.data.repo.LogRepo
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class StrictDeviceAdminReceiver : DeviceAdminReceiver() {
    @Inject lateinit var logRepo: LogRepo

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        CoroutineScope(Dispatchers.IO).launch { logRepo.log("device_admin_enabled") }
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        CoroutineScope(Dispatchers.IO).launch { logRepo.log("device_admin_disabled") }
    }
}
