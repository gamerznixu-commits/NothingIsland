package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.example.data.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val pending = goAsync()
        Thread {
            try {
                if (Settings.canDrawOverlays(context)) {
                    val repo = SettingsRepository(context)
                    val cfg = runBlocking { repo.configFlow.first() }
                    if (cfg.overlayEnabled && cfg.autoStartOnBoot) {
                        IslandOverlayService.start(context)
                    }
                }
            } finally {
                pending.finish()
            }
        }.start()
    }
}
