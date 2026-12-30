/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.navigationbar.gestural

import android.content.Context
import android.graphics.Point
import android.view.InputDevice
import android.view.MotionEvent
import android.view.ViewConfiguration
import com.android.systemui.res.R
import com.android.systemui.shared.system.QuickStepContract
import kotlin.math.abs
import kotlin.math.max

/**
 * Finds a triple tap where the gesture navigation handle is. It works from the touches of the whole
 * display, so the handle does not have to be visible.
 */
class NavHandleTripleTapDetector(private val context: Context) {
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val tapTimeout = ViewConfiguration.getLongPressTimeout()
    private val nextTapTimeout = ViewConfiguration.getDoubleTapTimeout()

    private var taps = 0
    private var tapping = false
    private var downX = 0f
    private var downY = 0f
    private var lastUpTime = 0L

    /** Returns true at the third touch down, which then belongs to this gesture. */
    fun onTouch(
        ev: MotionEvent,
        displaySize: Point,
        gestureHeight: Float,
        sysUiFlags: Long,
    ): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (ev.downTime - lastUpTime > nextTapTimeout) taps = 0
                tapping =
                    ev.isFromSource(InputDevice.SOURCE_TOUCHSCREEN) &&
                        sysUiFlags and BLOCKING_FLAGS == 0L &&
                        isBarShown(sysUiFlags) &&
                        isOnHandle(ev, displaySize, gestureHeight)
                if (!tapping) {
                    taps = 0
                } else if (taps == 2) {
                    reset()
                    return true
                }
                downX = ev.x
                downY = ev.y
            }
            MotionEvent.ACTION_MOVE ->
                if (tapping && (abs(ev.x - downX) > touchSlop || abs(ev.y - downY) > touchSlop)) {
                    reset()
                }
            MotionEvent.ACTION_UP ->
                if (tapping && ev.eventTime - ev.downTime < tapTimeout) {
                    tapping = false
                    taps++
                    lastUpTime = ev.eventTime
                } else {
                    reset()
                }
            MotionEvent.ACTION_POINTER_DOWN,
            MotionEvent.ACTION_CANCEL -> reset()
        }
        return false
    }

    fun reset() {
        taps = 0
        tapping = false
    }

    /** Apps in full screen keep their touches, as with the other gestures of the handle. */
    private fun isBarShown(flags: Long) =
        flags and QuickStepContract.SYSUI_STATE_NAV_BAR_HIDDEN == 0L ||
            flags and QuickStepContract.SYSUI_STATE_ALLOW_GESTURE_IGNORING_BAR_VISIBILITY != 0L

    private fun isOnHandle(ev: MotionEvent, displaySize: Point, gestureHeight: Float): Boolean {
        val res = context.resources
        val halfWidth = res.getDimension(R.dimen.navigation_home_handle_width) / 2
        // The bar can have no height when the handle is hidden.
        val height = max(gestureHeight, MIN_HEIGHT_DP * res.displayMetrics.density)
        return ev.y >= displaySize.y - height && abs(ev.x - displaySize.x / 2f) <= halfWidth
    }

    private companion object {
        const val MIN_HEIGHT_DP = 24
        const val BLOCKING_FLAGS =
            QuickStepContract.SYSUI_STATE_STATUS_BAR_KEYGUARD_SHOWING or
                QuickStepContract.SYSUI_STATE_STATUS_BAR_KEYGUARD_SHOWING_OCCLUDED or
                QuickStepContract.SYSUI_STATE_BOUNCER_SHOWING or
                QuickStepContract.SYSUI_STATE_NOTIFICATION_PANEL_EXPANDED or
                QuickStepContract.SYSUI_STATE_QUICK_SETTINGS_EXPANDED or
                QuickStepContract.SYSUI_STATE_SCREEN_PINNING or
                QuickStepContract.SYSUI_STATE_DEVICE_DOZING or
                // The keyboard reaches down here, triple taps on it are common
                QuickStepContract.SYSUI_STATE_IME_VISIBLE
    }
}
