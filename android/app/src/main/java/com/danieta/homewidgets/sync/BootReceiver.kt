package com.danieta.homewidgets.sync
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
class BootReceiver : BroadcastReceiver() { override fun onReceive(context: Context, intent: Intent) { SyncWorker.schedule(context); SyncWorker.now(context, "boot") } }

