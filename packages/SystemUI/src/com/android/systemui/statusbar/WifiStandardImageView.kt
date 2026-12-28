/*
 * Copyright (C) 2023-2024 The risingOS Android Project
 * Copyright (C) 2025 The AxionAOSP Android Project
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
 * limitations under the License
 */
package com.android.systemui.statusbar

import android.content.Context
import android.util.AttributeSet
import android.view.ViewGroup.MarginLayoutParams
import android.widget.ImageView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle

import com.android.systemui.lifecycle.repeatWhenAttached
import com.android.systemui.res.R

class WifiStandardImageView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : ImageView(context, attrs, defStyleAttr) {

    init {
        repeatWhenAttached(assertOnUiThread = false) {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                WifiStandardController.wifiStandard(context).collect(::updateWifiStatus)
            }
        }
    }

    private fun updateWifiStatus(wifiStandard: Int) {
        val drawableId = WifiStandardController.iconRes(wifiStandard)

        if (drawableId == null) {
            visibility = GONE
            layoutParams = (layoutParams as MarginLayoutParams).apply { marginEnd = 0 }
        } else {
            setImageResource(drawableId)
            visibility = VISIBLE
            layoutParams = (layoutParams as MarginLayoutParams).apply {
                marginEnd = resources.getDimensionPixelSize(R.dimen.status_bar_airplane_spacer_width)
            }
        }
    }
}
