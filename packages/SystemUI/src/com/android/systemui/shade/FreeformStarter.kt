/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.shade

import android.app.WindowConfiguration
import android.content.Context
import android.content.Intent
import android.os.UserHandle
import android.util.Log
import com.android.systemui.shared.system.ActivityManagerWrapper

/** Opens the current app in freeform, for the triple tap gestures. */
object FreeformStarter {
    private const val TAG = "FreeformStarter"
    private val NON_FREEFORM_TYPES =
        setOf(
            WindowConfiguration.ACTIVITY_TYPE_HOME,
            WindowConfiguration.ACTIVITY_TYPE_RECENTS,
            WindowConfiguration.ACTIVITY_TYPE_DREAM,
        )

    /** Asks LMOFreeform to move the task in the foreground into a freeform window. */
    @JvmStatic
    fun openCurrentApp(context: Context, displayId: Int) {
        val task =
            try {
                ActivityManagerWrapper.getInstance().getRunningTask()
            } catch (e: Exception) {
                Log.w(TAG, "Could not get the running task for the freeform gesture", e)
                null
            } ?: return
        val activity = task.topActivity ?: return
        if (task.displayId != displayId || task.activityType in NON_FREEFORM_TYPES) return
        context.sendBroadcastAsUser(
            Intent("com.libremobileos.freeform.START_FREEFORM")
                .setPackage("com.libremobileos.freeform")
                .putExtra("packageName", activity.packageName)
                .putExtra("activityName", activity.className)
                .putExtra("userId", task.userId)
                .putExtra("taskId", task.taskId),
            UserHandle.CURRENT,
        )
    }
}
