/*
 * Copyright (C) 2026 RisingOS Revived Android Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.rising.scene.lockscreen

import android.provider.Settings
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.keyguard.domain.interactor.KeyguardClockInteractor
import com.android.systemui.keyguard.domain.interactor.KeyguardInteractor
import com.android.systemui.media.controls.domain.pipeline.interactor.MediaCarouselInteractor
import com.android.systemui.shared.settings.data.repository.SecureSettingsRepository
import com.android.systemui.statusbar.notification.domain.interactor.ActiveNotificationsInteractor
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import org.lunaris.clockmaker.ClockLayoutProfile
import org.lunaris.clockmaker.DynamicClockSettings

/**
 * Which lockscreen clock RisingOS draws in the scene container, as KeyguardClockStyleSection and
 * KeyguardClockViewBinder decide it for the legacy lockscreen.
 */
@SysUISingleton
class RisingLockscreenClockInteractor
@Inject
constructor(
    @Application applicationScope: CoroutineScope,
    secureSettings: SecureSettingsRepository,
    keyguardClockInteractor: KeyguardClockInteractor,
    keyguardInteractor: KeyguardInteractor,
    activeNotificationsInteractor: ActiveNotificationsInteractor,
    mediaCarouselInteractor: MediaCarouselInteractor,
) {
    /** Whether the RisingOS clock view (a clock style or the dynamic clock) is shown. */
    val isRisingClockShown: StateFlow<Boolean> =
        combine(
                secureSettings.intSetting(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_STYLE, 0),
                secureSettings.intSetting(DynamicClockSettings.ENABLED, 0),
            ) { style, dynamicClock ->
                style != 0 || dynamicClock != 0
            }
            .stateIn(applicationScope, SharingStarted.Eagerly, false)

    /** Whether the notifications start over the RisingOS clock instead of below it. */
    val areNotificationsAboveClock: StateFlow<Boolean> =
        combine(
                isRisingClockShown,
                secureSettings.intSetting(Settings.Secure.LOCK_SCREEN_NOTIFICATIONS_ABOVE_CLOCK, 0),
            ) { isClockShown, aboveClock ->
                isClockShown && aboveClock != 0
            }
            .stateIn(applicationScope, SharingStarted.Eagerly, false)

    /** Whether a clock style replaces the clock plugin (the stock clock is then not drawn). */
    val replacesStockClock: StateFlow<Boolean> = keyguardClockInteractor.isCustomClockEnabled

    /** Whether each layout of the dynamic clock is a clock style; null if it is turned off. */
    private val dynamicClockLayouts: Flow<DynamicLayouts?> =
        combine(
                secureSettings.intSetting(DynamicClockSettings.ENABLED, 0),
                secureSettings.stringSetting(DynamicClockSettings.LAYOUTS),
                replacesStockClock,
            ) { enabled, setting, isStyle ->
                if (enabled == 0) {
                    null
                } else {
                    val layouts = DynamicClockSettings.decode(setting)
                    fun isLayoutStyle(size: String, small: Boolean): Boolean =
                        ClockLayoutProfile.parse(layouts?.optJSONObject(size)?.toString(), small)
                            ?.let { it.style != 0 } ?: isStyle
                    DynamicLayouts(
                        isSmallStyle = isLayoutStyle(DynamicClockSettings.SMALL, small = true),
                        isLargeStyle = isLayoutStyle(DynamicClockSettings.LARGE, small = false),
                    )
                }
            }
            .distinctUntilChanged()

    /** The dynamic clock uses its small layout with notifications or media. */
    private val isDynamicClockSmall: Flow<Boolean> =
        combine(
            activeNotificationsInteractor.allNotificationsCount,
            mediaCarouselInteractor.hasActiveMedia,
            mediaCarouselInteractor.allowMediaOnLockscreen,
        ) { notificationCount, hasActiveMedia, allowMediaOnLockscreen ->
            notificationCount > 0 || (hasActiveMedia && allowMediaOnLockscreen)
        }

    /**
     * Whether the clock on screen is a clock style. Those draw their own date, so the one of
     * smartspace is hidden, like SmartspaceSection does. The dynamic clock turns into the stock one
     * while dozing, which needs it.
     */
    val drawsOwnDate: StateFlow<Boolean> =
        combine(
                replacesStockClock,
                dynamicClockLayouts,
                isDynamicClockSmall,
                keyguardInteractor.isDozing,
            ) { isStyle, dynamicLayouts, isSmall, isDozing ->
                when {
                    isStyle -> true
                    dynamicLayouts == null || isDozing -> false
                    isSmall -> dynamicLayouts.isSmallStyle
                    else -> dynamicLayouts.isLargeStyle
                }
            }
            .stateIn(applicationScope, SharingStarted.Eagerly, false)

    private data class DynamicLayouts(val isSmallStyle: Boolean, val isLargeStyle: Boolean)
}
