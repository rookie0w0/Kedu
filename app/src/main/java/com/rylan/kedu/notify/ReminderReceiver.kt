package com.rylan.kedu.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 闹钟触发时发通知，并把下一天的闹钟排上。
 *
 * 之所以要在这里重排，是因为 setExactAndAllowWhileIdle 只响一次。
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_FIRE -> {
                Reminder.notifyDueCards(context)
                // 排下一天
                Reminder.schedule(context)
            }

            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> Reminder.rescheduleIfNeeded(context)
        }
    }

    companion object {
        const val ACTION_FIRE = "com.rylan.kedu.REMINDER_FIRE"
    }
}
